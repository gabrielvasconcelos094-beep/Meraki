package app.meraki.focus

import android.app.AlarmManager
import android.app.AutomaticZenRule
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.service.notification.Condition
import android.service.notification.ZenPolicy
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.edit
import app.meraki.MainActivity
import app.meraki.R

/** Estado de uma sessão de foco, guardado para sobreviver ao app fechado. */
data class FocusState(
    val endsAt: Long,
    val totalMinutes: Int,
    val practiceId: String?,
    val projectId: String?,
    val label: String,
    /** Restante em ms quando pausado; nulo se correndo. */
    val pausedLeft: Long?,
    val silenced: Boolean,
    /** Pausa entre focos: não vira registro no diário. */
    val isBreak: Boolean = false,
)

/**
 * Pomodoro com silêncio. O silêncio é um modo "Não perturbe" próprio do Meraki ("Meraki · Foco"):
 * o Android deixa o usuário escolher, nas configurações desse modo, quais apps ainda podem avisar.
 */
object Focus {
    private const val PREFS = "focus"
    internal const val CHANNEL_RUNNING = "focus_running"
    private const val CHANNEL_DONE = "focus_done"
    internal const val NOTIF_ID = 4201
    private const val NOTIF_DONE_ID = 4202
    private const val POLICY_VERSION = 2
    private val conditionId: Uri = Uri.parse("meraki://focus")

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private fun nm(ctx: Context) = ctx.getSystemService(NotificationManager::class.java)

    fun state(ctx: Context): FocusState? {
        val p = prefs(ctx)
        if (!p.contains("endsAt")) return null
        return FocusState(
            endsAt = p.getLong("endsAt", 0),
            totalMinutes = p.getInt("total", 25),
            practiceId = p.getString("practice", null),
            projectId = p.getString("project", null),
            label = p.getString("label", "") ?: "",
            pausedLeft = p.getLong("paused", -1).takeIf { it >= 0 },
            silenced = p.getBoolean("silenced", false),
            isBreak = p.getBoolean("break", false),
        )
    }

    fun canSilence(ctx: Context): Boolean = nm(ctx).isNotificationPolicyAccessGranted

    /** Tela do sistema onde o usuário autoriza o Meraki a silenciar notificações. */
    fun permissionIntent(): Intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)

    /** O modo "Meraki · Foco" com a política desejada: sem avisos, mas **com mídia** (D-045), para não calar o ambiente sonoro. */
    private fun buildRule(ctx: Context): AutomaticZenRule {
        val policy = ZenPolicy.Builder()
            .allowAlarms(true)
            .allowMedia(true)
            .allowCalls(ZenPolicy.PEOPLE_TYPE_STARRED)
            .allowRepeatCallers(true)
            .allowMessages(ZenPolicy.PEOPLE_TYPE_NONE)
            .allowEvents(false)
            .allowReminders(false)
            .apply { if (Build.VERSION.SDK_INT >= 35) allowPriorityChannels(true) }
            .build()
        val name = ctx.getString(R.string.focus_rule_name)
        val config = ComponentName(ctx, MainActivity::class.java)
        return if (Build.VERSION.SDK_INT >= 35) {
            AutomaticZenRule.Builder(name, conditionId)
                .setType(AutomaticZenRule.TYPE_OTHER)
                .setTriggerDescription(ctx.getString(R.string.focus_rule_trigger))
                .setConfigurationActivity(config)
                .setZenPolicy(policy)
                .setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
                .setManualInvocationAllowed(true)
                .build()
        } else {
            @Suppress("DEPRECATION")
            AutomaticZenRule(name, null, config, conditionId, policy, NotificationManager.INTERRUPTION_FILTER_PRIORITY, true)
        }
    }

    /** Cria (uma vez) o modo "Meraki · Foco" e devolve seu id; regras antigas ganham a permissão de mídia. */
    fun ensureRule(ctx: Context): String? {
        val nm = nm(ctx)
        if (!nm.isNotificationPolicyAccessGranted) return null
        prefs(ctx).getString("ruleId", null)?.let { id ->
            if (nm.getAutomaticZenRule(id) != null) {
                if (prefs(ctx).getInt("policyVersion", 1) < POLICY_VERSION) {
                    runCatching { nm.updateAutomaticZenRule(id, buildRule(ctx)) }.onSuccess { prefs(ctx).edit { putInt("policyVersion", POLICY_VERSION) } }
                }
                return id
            }
        }
        val id = runCatching { nm.addAutomaticZenRule(buildRule(ctx)) }.getOrNull() ?: return null
        prefs(ctx).edit { putString("ruleId", id); putInt("policyVersion", POLICY_VERSION) }
        return id
    }

    /**
     * Abre as configurações do modo de foco, onde se escolhem os apps que podem avisar. Tenta da
     * tela mais específica para a mais geral (cada fabricante tem as suas).
     */
    fun openAppsSettings(ctx: Context) {
        val id = ensureRule(ctx)
        val candidates = buildList {
            if (id != null) add(Intent("android.settings.AUTOMATIC_ZEN_RULE_SETTINGS").putExtra("android.provider.extra.AUTOMATIC_ZEN_RULE_ID", id))
            add(Intent(Settings.ACTION_ZEN_MODE_PRIORITY_SETTINGS))
            add(Intent("android.settings.ZEN_MODE_SETTINGS"))
            add(Intent(Settings.ACTION_SETTINGS))
        }
        for (intent in candidates) {
            if (runCatching { ctx.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess) return
        }
    }

    private fun setSilence(ctx: Context, on: Boolean) {
        val nm = nm(ctx)
        if (!nm.isNotificationPolicyAccessGranted) return
        val id = ensureRule(ctx) ?: return
        val state = if (on) Condition.STATE_TRUE else Condition.STATE_FALSE
        runCatching { nm.setAutomaticZenRuleState(id, Condition(conditionId, ctx.getString(R.string.focus_rule_name), state)) }
    }

    fun start(ctx: Context, minutes: Int, practiceId: String?, projectId: String?, label: String, silence: Boolean, isBreak: Boolean = false) {
        val endsAt = System.currentTimeMillis() + minutes * 60_000L
        val silenced = silence && canSilence(ctx)
        prefs(ctx).edit {
            putLong("endsAt", endsAt); putInt("total", minutes); putString("practice", practiceId); putString("project", projectId)
            putString("label", label); putLong("paused", -1); putBoolean("silenced", silenced); putBoolean("break", isBreak)
        }
        if (silenced) setSilence(ctx, true)
        schedule(ctx, endsAt)
        showRunning(ctx, endsAt, label)
    }

    fun pause(ctx: Context) {
        val s = state(ctx) ?: return
        if (s.pausedLeft != null) return
        prefs(ctx).edit { putLong("paused", (s.endsAt - System.currentTimeMillis()).coerceAtLeast(0)) }
        cancelAlarm(ctx)
        if (s.silenced) setSilence(ctx, false)
        Ambience.stop(ctx)
        NotificationManagerCompat.from(ctx).cancel(NOTIF_ID)
    }

    fun resume(ctx: Context) {
        val s = state(ctx) ?: return
        val left = s.pausedLeft ?: return
        val endsAt = System.currentTimeMillis() + left
        prefs(ctx).edit { putLong("endsAt", endsAt); putLong("paused", -1) }
        if (s.silenced) setSilence(ctx, true)
        schedule(ctx, endsAt)
        showRunning(ctx, endsAt, s.label)
    }

    /** Conclui a sessão que chegou ao fim, uma vez só (alarme e tela podem chegar juntos). */
    @Synchronized
    fun complete(ctx: Context): FocusState? {
        val s = state(ctx) ?: return null
        if (s.pausedLeft != null || System.currentTimeMillis() < s.endsAt - 1500) return null
        stop(ctx)
        if (!s.isBreak) prefs(ctx).edit { putString("lastDone", s.label); putInt("lastDoneMinutes", s.totalMinutes) }
        return s
    }

    /** Última sessão concluída (para a tela mostrar), consumida ao ler. */
    fun takeLastDone(ctx: Context): Pair<String, Int>? {
        val p = prefs(ctx)
        val label = p.getString("lastDone", null) ?: return null
        val m = p.getInt("lastDoneMinutes", 0)
        p.edit { remove("lastDone"); remove("lastDoneMinutes") }
        return label to m
    }

    /** Encerra a sessão (no fim ou antes) e devolve o silêncio ao normal. */
    fun stop(ctx: Context) {
        val s = state(ctx)
        prefs(ctx).edit { remove("endsAt"); remove("paused") }
        cancelAlarm(ctx)
        if (s?.silenced == true) setSilence(ctx, false)
        Ambience.stop(ctx)
        NotificationManagerCompat.from(ctx).cancel(NOTIF_ID)
    }

    private fun alarmIntent(ctx: Context) = PendingIntent.getBroadcast(
        ctx, 0, Intent(ctx, FocusEndReceiver::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun schedule(ctx: Context, at: Long) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        if (am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, alarmIntent(ctx))
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, alarmIntent(ctx))
    }

    private fun cancelAlarm(ctx: Context) = ctx.getSystemService(AlarmManager::class.java).cancel(alarmIntent(ctx))

    internal fun ensureChannels(ctx: Context) = channels(ctx)

    private fun channels(ctx: Context) {
        val nm = nm(ctx)
        nm.createNotificationChannel(NotificationChannel(CHANNEL_RUNNING, ctx.getString(R.string.focus_channel_running), NotificationManager.IMPORTANCE_LOW))
        nm.createNotificationChannel(NotificationChannel(CHANNEL_DONE, ctx.getString(R.string.focus_channel_done), NotificationManager.IMPORTANCE_HIGH))
    }

    internal fun openAppIntent(ctx: Context) = openApp(ctx)

    internal fun stopSoundIntent(ctx: Context): PendingIntent = PendingIntent.getBroadcast(
        ctx, 2, Intent(ctx, StopSoundReceiver::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun openApp(ctx: Context) = PendingIntent.getActivity(
        ctx, 1, Intent(ctx, MainActivity::class.java).putExtra(MainActivity.EXTRA_OPEN, "focus").addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    /**
     * A notificação da sessão em curso (a mesma que o serviço de som usa em primeiro plano, para não
     * haver duas). Nula se não há sessão correndo.
     */
    internal fun runningNotification(ctx: Context, withStopSound: Boolean = Ambience.active): Notification? {
        val s = state(ctx)?.takeIf { it.pausedLeft == null } ?: return null
        channels(ctx)
        return buildRunning(ctx, s.endsAt, s.label, withStopSound)
    }

    private fun buildRunning(ctx: Context, endsAt: Long, label: String, withStopSound: Boolean): Notification =
        NotificationCompat.Builder(ctx, CHANNEL_RUNNING)
            .setSmallIcon(R.drawable.ic_stat_meraki)
            .setContentTitle(ctx.getString(R.string.focus_running_title))
            .setContentText(label)
            .setWhen(endsAt).setUsesChronometer(true).setChronometerCountDown(true).setShowWhen(true)
            .setOngoing(true).setSilent(true)
            .setContentIntent(openApp(ctx))
            .apply { if (withStopSound) addAction(0, ctx.getString(R.string.sound_stop_action), stopSoundIntent(ctx)) }
            .build()

    @android.annotation.SuppressLint("MissingPermission")
    private fun showRunning(ctx: Context, endsAt: Long, label: String) {
        channels(ctx)
        if (!NotificationManagerCompat.from(ctx).areNotificationsEnabled()) return
        runCatching { NotificationManagerCompat.from(ctx).notify(NOTIF_ID, buildRunning(ctx, endsAt, label, Ambience.active)) }
    }

    /** Depois de ligar ou desligar o som no meio da sessão, a notificação ganha ou perde o "Parar som". */
    fun refreshNotification(ctx: Context) {
        val s = state(ctx)?.takeIf { it.pausedLeft == null } ?: return
        showRunning(ctx, s.endsAt, s.label)
    }

    @android.annotation.SuppressLint("MissingPermission")
    fun notifyDone(ctx: Context, label: String, isBreak: Boolean = false) {
        channels(ctx)
        val n = NotificationCompat.Builder(ctx, CHANNEL_DONE)
            .setSmallIcon(R.drawable.ic_stat_meraki)
            .setContentTitle(ctx.getString(if (isBreak) R.string.focus_break_done_title else R.string.focus_done_title))
            .setContentText(label)
            .setAutoCancel(true)
            .setContentIntent(openApp(ctx))
            .build()
        // id próprio: o do foco em andamento pertence ao serviço de som, que some quando o som acaba
        runCatching { NotificationManagerCompat.from(ctx).notify(NOTIF_DONE_ID, n) }
    }
}

/** Fim do tempo com o app fechado: devolve o som, registra o foco e avisa. */
class FocusEndReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val s = Focus.complete(context) ?: return
        val app = context.applicationContext as app.meraki.MerakiApplication
        if (!s.isBreak) app.repository.logFocus(s.practiceId, s.projectId, s.totalMinutes, s.label)
        Focus.notifyDone(context, s.label, s.isBreak)
    }
}
