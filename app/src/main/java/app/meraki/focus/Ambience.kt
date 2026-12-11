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
import java.util.concurrent.Executors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import app.meraki.MainActivity
import app.meraki.R
import app.meraki.core.model.sound.LoopCache
import app.meraki.core.model.sound.Sound
import app.meraki.core.model.sound.SoundLayer
import app.meraki.core.model.sound.SoundMixer
import app.meraki.core.model.sound.Synth

/** O que tocar: camadas, volume geral e, se houver, o instante em que o som deve parar sozinho. */
data class SoundPlan(val layers: List<SoundLayer>, val master: Int, val stopAt: Long? = null)

/**
 * Ambiente sonoro do foco (D-044, D-045). O som é sintetizado ([SoundMixer]) numa linha de execução
 * própria e entregue por um `AudioTrack` de buffer curto (resposta rápida ao toque). Um serviço em primeiro
 * plano do tipo mídia mantém o processo vivo com a tela apagada. Tudo que encerra o foco
 * (pausar, parar, concluir, alarme com o app fechado) chama [stop].
 */
object Ambience {
    private const val FADE_IN = 2.0f
    private const val FADE_OUT = 1.5f
    /** Troca de som e prévia: rápidas, para o toque responder na hora. */
    private const val QUICK_FADE = 0.3f
    private const val QUICK_RAMP = 0.3f
    private const val PREVIEW_LIMIT_MS = 10 * 60_000L

    /** Uma execução do som: tem a sua mistura e as suas bandeiras, para que uma nova nunca se confunda com a que está acabando. */
    private class Run(val mixer: SoundMixer, @Volatile var plan: SoundPlan) {
        @Volatile var stopping = false
        @Volatile var held = false
        @Volatile var ramp = SoundMixer.DEFAULT_RAMP
        @Volatile var service = false
        val lock = Object()
        var thread: Thread? = null
        fun wake() = synchronized(lock) { lock.notifyAll() }
    }

    private var current: Run? = null
    private var appCtx: Context? = null
    private var loops: LoopCache? = null

    /**
     * Duas filas, de propósito: [loader] aplica a escolha do usuário (carrega só o que falta e troca as camadas);
     * [warmer] prepara com antecedência os sons do grupo à vista, em baixa prioridade. Se fosse uma fila só,
     * um toque esperaria atrás de todas as decodificações de aquecimento (vários segundos).
     */
    private val loader = Executors.newSingleThreadExecutor { r -> Thread(r, "meraki-ambience-load").also { it.isDaemon = true } }
    private val warmer = Executors.newSingleThreadExecutor { r -> Thread(r, "meraki-ambience-warm").also { it.isDaemon = true; it.priority = Thread.MIN_PRIORITY } }

    private val activeState = MutableStateFlow(false)
    /** Há som tocando (ou prestes a tocar)? Observável, para a tela não guardar uma cópia que fica velha. */
    val activeFlow: StateFlow<Boolean> get() = activeState

    /** Há som tocando (ou prestes a tocar)? */
    val active: Boolean @Synchronized get() = isActive()

    private fun isActive() = current?.let { !it.stopping && it.thread?.isAlive == true } == true
    private fun publish() { activeState.value = isActive() }

    @Synchronized
    private fun cache(app: Context): LoopCache = loops ?: LoopCache(AmbienceSamples(app), Synth.SAMPLE_RATE).also { loops = it }

    /** Deixa prontos, em segundo plano, os sons que o usuário pode escolher a seguir. */
    fun warm(ctx: Context, sounds: Collection<Sound>) {
        val c = cache(ctx.applicationContext)
        warmer.execute { runCatching { c.warm(sounds) } }
    }

    /** Aplica o plano mais recente ao [Run] (carrega o que falta, depois troca as camadas sem esperar). */
    private fun enqueueApply(run: Run, ramp: Float) {
        run.ramp = ramp
        loader.execute {
            if (run.stopping) return@execute
            var p: SoundPlan
            do { p = run.plan; runCatching { run.mixer.prepare(p.layers) } } while (p !== run.plan && !run.stopping)
            if (!run.stopping) runCatching { run.mixer.set(run.plan.layers, run.plan.master, run.ramp) }
        }
    }

    private fun ensureService(app: Context, run: Run) {
        if (run.service) return
        run.service = true
        runCatching { ContextCompat.startForegroundService(app, Intent(app, AmbienceService::class.java)) }
    }

    /** Nomes dos sons em uso, para a notificação. */
    @Synchronized
    fun summary(ctx: Context): String = (current?.plan?.layers ?: emptyList()).mapNotNull { Sound.byKey(it.key) }.joinToString(" · ") { ctx.getString(soundName(it)) }

    /**
     * Inicia ou atualiza o ambiente. Chamar com o app aberto (toque do usuário). Volta na hora: o
     * carregamento das gravações e a troca das camadas acontecem em segundo plano. Sem [SoundPlan.stopAt]
     * é uma prévia (sem serviço em primeiro plano, entrada rápida); com ele, é uma sessão de foco.
     */
    @Synchronized
    fun start(ctx: Context, newPlan: SoundPlan) {
        val app = ctx.applicationContext
        appCtx = app
        if (newPlan.layers.isEmpty()) { stop(app); return }
        val preview = newPlan.stopAt == null
        val plan = newPlan.copy(stopAt = newPlan.stopAt ?: (System.currentTimeMillis() + PREVIEW_LIMIT_MS))
        current?.takeIf { !it.stopping && it.thread?.isAlive == true }?.let { run ->
            run.plan = plan
            if (!preview) ensureService(app, run)
            run.mixer.fadeTo(1f, QUICK_FADE)
            enqueueApply(run, QUICK_RAMP)
            publish()
            return
        }
        // uma execução que está se apagando termina sozinha; a nova é independente dela
        current?.let { it.stopping = true; it.mixer.fadeTo(0f, FADE_OUT); it.wake() }
        val m = SoundMixer(seed = System.nanoTime(), loops = cache(app)).also { it.fadeTo(1f, if (preview) QUICK_FADE else FADE_IN) }
        val run = Run(m, plan)
        current = run
        if (!preview) ensureService(app, run)
        run.thread = Thread({ loop(app, run) }, "meraki-ambience").also { it.isDaemon = true; it.start() }
        enqueueApply(run, if (preview) QUICK_RAMP else SoundMixer.DEFAULT_RAMP)
        publish()
    }

    /** Atualiza camadas e volumes sem reiniciar. */
    @Synchronized
    fun update(layers: List<SoundLayer>, master: Int) {
        val run = current?.takeIf { !it.stopping } ?: return
        run.plan = run.plan.copy(layers = layers, master = master)
        if (layers.isEmpty()) { stop(appCtx ?: return); return }
        enqueueApply(run, QUICK_RAMP)
    }

    /** Baixa o som em ~1,5 s e encerra tudo (linha, áudio, serviço). Pode ser chamado a qualquer hora. */
    @Synchronized
    fun stop(ctx: Context) {
        val app = ctx.applicationContext
        appCtx = app
        val run = current
        if (run == null || run.thread?.isAlive != true) { runCatching { app.stopService(Intent(app, AmbienceService::class.java)) }; return }
        run.stopping = true
        run.mixer.fadeTo(0f, FADE_OUT)
        run.wake()
        publish()
    }

    /** Tira o som por um tempo (outro app pediu o áudio), sem encerrar. */
    private fun hold(run: Run, on: Boolean) {
        run.held = on
        run.mixer.fadeTo(if (on) 0f else 1f, if (on) 0.6f else FADE_IN)
        if (!on) run.wake()
    }

    private fun loop(app: Context, run: Run) {
        val m = run.mixer
        val am = app.getSystemService(AudioManager::class.java)
        val attrs = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
        val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).setAudioAttributes(attrs)
            .setOnAudioFocusChangeListener { change ->
                when (change) {
                    AudioManager.AUDIOFOCUS_LOSS -> stopRun(app, run)
                    AudioManager.AUDIOFOCUS_LOSS_TRANSIENT, AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> hold(run, true)
                    AudioManager.AUDIOFOCUS_GAIN -> hold(run, false)
                }
            }.build()
        val sr = Synth.SAMPLE_RATE
        val chunk = sr / 20 // 50 ms: a troca de som e o volume chegam ao ouvido rápido
        val minBuf = AudioTrack.getMinBufferSize(sr, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val track = runCatching {
            AudioTrack.Builder().setAudioAttributes(attrs)
                .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(sr).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setBufferSizeInBytes(maxOf(minBuf, chunk * 2 * 3)).setTransferMode(AudioTrack.MODE_STREAM).build()
        }.getOrNull()
        if (track == null) { finish(app, run); return }
        runCatching { am.requestAudioFocus(focus) }
        val noisy = object : BroadcastReceiver() { override fun onReceive(c: Context, i: Intent) { stopRun(app, run) } }
        runCatching { ContextCompat.registerReceiver(app, noisy, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY), ContextCompat.RECEIVER_NOT_EXPORTED) }
        val f = FloatArray(chunk); val s = ShortArray(chunk)
        try {
            track.play()
            while (true) {
                val limit = run.plan.stopAt
                if (limit != null && System.currentTimeMillis() > limit + 2_000 && !run.stopping) stopRun(app, run)
                if (run.stopping && m.silent) break
                if (run.held && m.silent) {
                    track.pause()
                    synchronized(run.lock) { while (run.held && !run.stopping) run.lock.wait(1000) }
                    if (run.stopping) { if (m.silent) break }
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
            finish(app, run)
        }
    }

    /** Pede o fim de uma execução específica (foco de áudio perdido, fones desligados, tempo esgotado). */
    @Synchronized
    private fun stopRun(app: Context, run: Run) {
        if (run === current) stop(app) else { run.stopping = true; run.mixer.fadeTo(0f, FADE_OUT); run.wake() }
    }

    /** Fim de uma execução: só limpa o estado e o serviço se ela ainda é a atual. */
    @Synchronized
    private fun finish(app: Context, run: Run) {
        if (current !== run) return
        current = null
        publish()
        runCatching { app.stopService(Intent(app, AmbienceService::class.java)) }
    }

    fun soundName(s: Sound): Int = when (s) {
        Sound.Rain -> R.string.sound_rain
        Sound.HeavyRain -> R.string.sound_heavy_rain
        Sound.RainRoof -> R.string.sound_rain_roof
        Sound.RainWindow -> R.string.sound_rain_window
        Sound.RainTent -> R.string.sound_rain_tent
        Sound.RainUmbrella -> R.string.sound_rain_umbrella
        Sound.RainPuddle -> R.string.sound_rain_puddle
        Sound.Thunder -> R.string.sound_thunder
        Sound.Sea -> R.string.sound_sea
        Sound.Ocean -> R.string.sound_ocean
        Sound.Waterfall -> R.string.sound_waterfall
        Sound.Stream -> R.string.sound_stream
        Sound.Drips -> R.string.sound_drips
        Sound.Underwater -> R.string.sound_underwater
        Sound.Wind -> R.string.sound_wind
        Sound.Leaves -> R.string.sound_leaves
        Sound.Chimes -> R.string.sound_chimes
        Sound.Snow -> R.string.sound_snow
        Sound.Forest -> R.string.sound_forest
        Sound.Grassland -> R.string.sound_grassland
        Sound.Farm -> R.string.sound_farm
        Sound.Firewood -> R.string.sound_firewood
        Sound.Birds -> R.string.sound_birds
        Sound.Birds2 -> R.string.sound_birds_2
        Sound.Birds3 -> R.string.sound_birds_3
        Sound.Owl -> R.string.sound_owl
        Sound.Crickets -> R.string.sound_crickets
        Sound.Frogs -> R.string.sound_frogs
        Sound.Cicadas -> R.string.sound_cicadas
        Sound.Loon -> R.string.sound_loon
        Sound.Seagulls -> R.string.sound_seagulls
        Sound.Whale -> R.string.sound_whale
        Sound.Wolves -> R.string.sound_wolves
        Sound.Purring -> R.string.sound_purring
        Sound.WhiteNoise -> R.string.sound_white_noise
        Sound.PinkNoise -> R.string.sound_pink_noise
        Sound.BrownNoise -> R.string.sound_brown_noise
        Sound.Heartbeat -> R.string.sound_heartbeat
        Sound.Cafe -> R.string.sound_cafe
        Sound.Crowd -> R.string.sound_crowd
        Sound.Traffic -> R.string.sound_traffic
        Sound.Construction -> R.string.sound_construction
        Sound.Train -> R.string.sound_train
        Sound.Airplane -> R.string.sound_airplane
        Sound.Car -> R.string.sound_car
        Sound.Wipers -> R.string.sound_wipers
        Sound.Clock -> R.string.sound_clock
        Sound.Fan -> R.string.sound_fan
        Sound.Typing -> R.string.sound_typing
        Sound.Dryer -> R.string.sound_dryer
        Sound.HairDryer -> R.string.sound_hair_dryer
        Sound.Vacuum -> R.string.sound_vacuum
        Sound.Guzheng -> R.string.sound_guzheng
        Sound.Harp -> R.string.sound_harp
        Sound.Violin -> R.string.sound_violin
        Sound.Harmony -> R.string.sound_harmony
        Sound.Hope -> R.string.sound_hope
        Sound.Within -> R.string.sound_within
        Sound.SleepTight -> R.string.sound_sleep_tight
        Sound.Bell -> R.string.sound_bell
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
