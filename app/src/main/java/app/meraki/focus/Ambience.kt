package app.meraki.focus

import android.app.Notification
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import app.meraki.MainActivity
import app.meraki.R
import app.meraki.core.model.sound.Sound
import app.meraki.core.model.sound.SoundLayer
import app.meraki.core.model.sound.SoundMixer
import app.meraki.core.model.sound.Synth

/** O que tocar: camadas, volume geral e, se houver, o instante em que o som deve parar sozinho. */
data class SoundPlan(val layers: List<SoundLayer>, val master: Int, val stopAt: Long? = null)

/**
 * Ambiente sonoro do foco (D-044, D-045). O som é sintetizado ([SoundMixer]) numa linha de execução
 * própria e entregue por um `AudioTrack` em modo de economia de energia. Um serviço em primeiro
 * plano do tipo mídia mantém o processo vivo com a tela apagada. Tudo que encerra o foco
 * (pausar, parar, concluir, alarme com o app fechado) chama [stop].
 */
object Ambience {
    private const val FADE_IN = 2.0f
    private const val FADE_OUT = 1.5f
    private const val PREVIEW_LIMIT_MS = 10 * 60_000L

    private val lock = Object()
    private var thread: Thread? = null
    private var mixer: SoundMixer? = null
    private var plan: SoundPlan? = null
    @Volatile private var wantStop = false
    @Volatile private var held = false
    private var appCtx: Context? = null

    /** Há som tocando (ou a caminho do silêncio)? */
    val active: Boolean @Synchronized get() = thread?.isAlive == true && !wantStop

    /** Nomes dos sons em uso, para a notificação. */
    fun summary(ctx: Context): String = (plan?.layers ?: emptyList()).mapNotNull { Sound.byKey(it.key) }.joinToString(" · ") { ctx.getString(soundName(it)) }

    /** Inicia ou atualiza o ambiente. Chamar com o app aberto (toque do usuário). */
    @Synchronized
    fun start(ctx: Context, newPlan: SoundPlan) {
        val app = ctx.applicationContext
        appCtx = app
        if (newPlan.layers.isEmpty()) { stop(app); return }
        plan = newPlan.copy(stopAt = newPlan.stopAt ?: (System.currentTimeMillis() + PREVIEW_LIMIT_MS))
        val running = thread?.isAlive == true && !wantStop
        if (running) { mixer?.let { it.set(newPlan.layers, newPlan.master); it.fadeTo(1f, 0.4f) }; return }
        wantStop = false; held = false
        val m = SoundMixer(seed = System.nanoTime()).also { it.set(newPlan.layers, newPlan.master); it.fadeTo(1f, FADE_IN) }
        mixer = m
        runCatching { ContextCompat.startForegroundService(app, Intent(app, AmbienceService::class.java)) }
        thread = Thread({ loop(app, m) }, "meraki-ambience").also { it.isDaemon = true; it.start() }
    }

    /** Atualiza camadas e volumes sem reiniciar. */
    @Synchronized
    fun update(layers: List<SoundLayer>, master: Int) {
        val p = plan ?: return
        plan = p.copy(layers = layers, master = master)
        if (layers.isEmpty()) { stop(appCtx ?: return); return }
        mixer?.set(layers, master)
    }

    /** Baixa o som em ~1,5 s e encerra tudo (linha, áudio, serviço). Pode ser chamado a qualquer hora. */
    @Synchronized
    fun stop(ctx: Context) {
        appCtx = ctx.applicationContext
        if (thread?.isAlive != true) { runCatching { ctx.applicationContext.stopService(Intent(ctx.applicationContext, AmbienceService::class.java)) }; return }
        wantStop = true
        mixer?.fadeTo(0f, FADE_OUT)
        synchronized(lock) { lock.notifyAll() }
    }

    /** Tira o som por um tempo (outro app pediu o áudio), sem encerrar. */
    private fun hold(on: Boolean) {
        held = on
        mixer?.fadeTo(if (on) 0f else 1f, if (on) 0.6f else FADE_IN)
        if (!on) synchronized(lock) { lock.notifyAll() }
    }

    private fun loop(app: Context, m: SoundMixer) {
        val am = app.getSystemService(AudioManager::class.java)
        val attrs = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
        val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).setAudioAttributes(attrs)
            .setOnAudioFocusChangeListener { change ->
                when (change) {
                    AudioManager.AUDIOFOCUS_LOSS -> synchronized(this) { stop(app) }
                    AudioManager.AUDIOFOCUS_LOSS_TRANSIENT, AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> hold(true)
                    AudioManager.AUDIOFOCUS_GAIN -> hold(false)
                }
            }.build()
        val sr = Synth.SAMPLE_RATE
        val chunk = sr / 8
        val minBuf = AudioTrack.getMinBufferSize(sr, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val track = runCatching {
            AudioTrack.Builder().setAudioAttributes(attrs)
                .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(sr).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setBufferSizeInBytes(maxOf(minBuf, chunk * 2 * 4)).setTransferMode(AudioTrack.MODE_STREAM)
                .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_POWER_SAVING).build()
        }.getOrNull()
        if (track == null) { finish(app); return }
        runCatching { am.requestAudioFocus(focus) }
        val noisy = object : BroadcastReceiver() { override fun onReceive(c: Context, i: Intent) { stop(app) } }
        runCatching { ContextCompat.registerReceiver(app, noisy, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY), ContextCompat.RECEIVER_NOT_EXPORTED) }
        val f = FloatArray(chunk); val s = ShortArray(chunk)
        try {
            track.play()
            while (true) {
                val limit = plan?.stopAt
                if (limit != null && System.currentTimeMillis() > limit + 2_000 && !wantStop) { synchronized(this) { stop(app) } }
                if (wantStop && m.silent) break
                if (held && m.silent) {
                    track.pause()
                    synchronized(lock) { while (held && !wantStop) lock.wait(1000) }
                    if (wantStop) break
                    track.play()
                }
                m.render(f)
                for (i in f.indices) s[i] = (f[i] * 32767f).toInt().coerceIn(-32768, 32767).toShort()
                if (track.write(s, 0, chunk) < 0) break
            }
        } catch (_: Throwable) {
        } finally {
            runCatching { track.stop() }; runCatching { track.release() }
            runCatching { am.abandonAudioFocusRequest(focus) }
            runCatching { app.unregisterReceiver(noisy) }
            finish(app)
        }
    }

    @Synchronized
    private fun finish(app: Context) {
        thread = null; mixer = null; wantStop = false; held = false
        runCatching { app.stopService(Intent(app, AmbienceService::class.java)) }
    }

    fun soundName(s: Sound): Int = when (s) {
        Sound.Rain -> R.string.sound_rain; Sound.Forest -> R.string.sound_forest; Sound.Birds -> R.string.sound_birds
        Sound.Wind -> R.string.sound_wind; Sound.Stream -> R.string.sound_stream; Sound.Waves -> R.string.sound_waves
        Sound.Fireplace -> R.string.sound_fireplace; Sound.WindowRain -> R.string.sound_window_rain; Sound.Clock -> R.string.sound_clock
        Sound.White -> R.string.sound_white; Sound.Pink -> R.string.sound_pink; Sound.Brown -> R.string.sound_brown
        Sound.Piano -> R.string.sound_piano; Sound.Ambient -> R.string.sound_ambient; Sound.Bowls -> R.string.sound_bowls
    }

    const val ACTION_STOP = "app.meraki.action.STOP_SOUND"
}

/** Serviço de mídia em primeiro plano: só mantém o processo vivo e a notificação com "Parar som". */
class AmbienceService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == Ambience.ACTION_STOP) { Ambience.stop(this); return START_NOT_STICKY }
        val n = Focus.runningNotification(this, withStopSound = true) ?: fallback()
        runCatching {
            startForeground(Focus.NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        }.onFailure { stopSelf() }
        return START_NOT_STICKY
    }

    private fun fallback(): Notification {
        Focus.ensureChannels(this)
        return NotificationCompat.Builder(this, Focus.CHANNEL_RUNNING)
            .setSmallIcon(R.drawable.ic_stat_meraki)
            .setContentTitle(getString(R.string.sound_notification_title))
            .setContentText(Ambience.summary(this))
            .setOngoing(true).setSilent(true)
            .setContentIntent(Focus.openAppIntent(this))
            .addAction(0, getString(R.string.sound_stop_action), Focus.stopSoundIntent(this))
            .build()
    }

    override fun onDestroy() {
        // se o sistema derrubar o serviço, o som não pode ficar solto
        if (Ambience.active) Ambience.stop(this)
        super.onDestroy()
    }
}

/** Botão "Parar som" da notificação. */
class StopSoundReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) { Ambience.stop(context) }
}
