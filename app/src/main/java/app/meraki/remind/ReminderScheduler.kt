package app.meraki.remind

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import app.meraki.MainActivity
import app.meraki.MerakiApplication
import app.meraki.R
import app.meraki.core.model.LogicalDay
import app.meraki.core.model.Mark
import app.meraki.core.model.MerakiData
import app.meraki.core.model.Records
import app.meraki.core.model.Reminder
import app.meraki.core.model.Reminders
import app.meraki.data.MerakiRepository
import app.meraki.ui.rows.hhmm
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Lembretes no aparelho (D-063). Só existe um alarme por vez, o do próximo lembrete, refeito a cada mudança nos dados, ao
 * tocar, ao ligar o aparelho, ao atualizar o app e ao mudar a hora ou o fuso. A lógica está em [Reminders].
 */
object ReminderScheduler {
    private const val PREFS = "lembretes"
    private const val PENDING = "proximo"
    private const val CHECKED = "conferido"
    private const val CHANNEL = "lembretes"
    private const val NOTIF_ID = 21
    private const val REFUSED = "recusado"

    /** Com o aparelho desligado na hora marcada, o lembrete ainda serve se for ligado pouco depois. */
    private const val LATE_MILLIS = 60 * 60 * 1000L

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private fun Long.local(zone: ZoneId): LocalDateTime = Instant.ofEpochMilli(this).atZone(zone).toLocalDateTime()

    /**
     * Toca o que venceu e marca o alarme do próximo. O que já devia ter tocado só é procurado quando havia um alarme
     * marcado: um lembrete criado agora para uma hora que já passou não toca.
     */
    @Synchronized
    fun refresh(ctx: Context, data: MerakiData, now: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault()) {
        val prefs = prefs(ctx)
        val pending = prefs.getLong(PENDING, 0)
        if (pending in 1..now) {
            // o relógio pode ter andado para trás desde a última conferência
            val from = maxOf(prefs.getLong(CHECKED, 0).coerceAtMost(pending - 1), now - LATE_MILLIS)
            Reminders.due(data, from.local(zone), now.local(zone)).forEach { show(ctx, it) }
        }
        dropStale(ctx, data, LogicalDay.of(Instant.ofEpochMilli(now), zone, LogicalDay.startAt(data.settings.dayStartHour)))
        val next = Reminders.next(data, now.local(zone))?.at?.atZone(zone)?.toInstant()?.toEpochMilli()
        prefs.edit().putLong(CHECKED, now).putLong(PENDING, next ?: 0).apply()
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        when {
            next == null -> am.cancel(alarm(ctx))
            // sem a permissão de alarme exato, o Android pode atrasar alguns minutos
            am.canScheduleExactAlarms() -> am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, alarm(ctx))
            else -> am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, alarm(ctx))
        }
    }

    private fun alarm(ctx: Context) = PendingIntent.getBroadcast(
        ctx, 31, Intent(ctx, ReminderReceiver::class.java).setAction(ReminderReceiver.ACTION_FIRE), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    fun canNotify(ctx: Context): Boolean {
        channel(ctx)
        return NotificationManagerCompat.from(ctx).areNotificationsEnabled() &&
            ctx.getSystemService(NotificationManager::class.java).getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE
    }

    private fun channel(ctx: Context) = ctx.getSystemService(NotificationManager::class.java)
        .createNotificationChannel(NotificationChannel(CHANNEL, ctx.getString(R.string.remind_channel), NotificationManager.IMPORTANCE_DEFAULT))

    @SuppressLint("MissingPermission") // conferida em canNotify
    private fun show(ctx: Context, r: Reminder) {
        if (canNotify(ctx)) runCatching { NotificationManagerCompat.from(ctx).notify(r.key, NOTIF_ID, build(ctx, r)) }
    }

    private fun build(ctx: Context, r: Reminder): Notification {
        // o endereço distingue os pedidos de itens diferentes: sem ele, o último trocaria o "Feito" de todos
        val done = Intent(ctx, ReminderReceiver::class.java).setAction(ReminderReceiver.ACTION_DONE).setData(Uri.parse("meraki:" + Uri.encode(r.key)))
            .putExtra(ReminderReceiver.KEY, r.key).putExtra(ReminderReceiver.PRACTICE, r.practiceId).putExtra(ReminderReceiver.TASK, r.taskId).putExtra(ReminderReceiver.DAY, r.day.toString())
        val open = Intent(ctx, MainActivity::class.java).putExtra(MainActivity.EXTRA_OPEN, "today").addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK)
        return NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_meraki)
            .setContentTitle(r.title)
            .setContentText(r.start?.let { ctx.getString(R.string.remind_at_time, it.hhmm()) } ?: ctx.getString(R.string.remind_today))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(PendingIntent.getActivity(ctx, 32, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
            .apply {
                // avisado ainda na véspera (item logo depois da meia-noite), não há o que marcar como feito
                if (!r.day.isAfter(r.at.toLocalDate())) addAction(0, ctx.getString(R.string.remind_done), PendingIntent.getBroadcast(ctx, 33, done, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
            }
            .build()
    }

    /** Some com o aviso do que já foi marcado, pausado ou apagado. */
    private fun dropStale(ctx: Context, data: MerakiData, today: LocalDate) {
        ctx.getSystemService(NotificationManager::class.java).activeNotifications
            .filter { it.id == NOTIF_ID && it.tag != null && !Reminders.isOpen(data, it.tag, today) && it.notification.extras.getBoolean(REFUSED).not() }.forEach { dismiss(ctx, it.tag) }
    }

    /** O toque em "Feito" não pôde ser registrado: dizer isso no lugar do aviso, em vez de sumir com ele. */
    @SuppressLint("MissingPermission")
    fun refuse(ctx: Context, key: String, title: String) {
        if (!canNotify(ctx)) return
        val open = Intent(ctx, MainActivity::class.java).putExtra(MainActivity.EXTRA_OPEN, "today").addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK)
        val text = ctx.getString(R.string.remind_refused)
        val n = NotificationCompat.Builder(ctx, CHANNEL).setSmallIcon(R.drawable.ic_stat_meraki).setContentTitle(title).setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text)).setAutoCancel(true).setOnlyAlertOnce(true)
            .addExtras(android.os.Bundle().apply { putBoolean(REFUSED, true) })
            .setContentIntent(PendingIntent.getActivity(ctx, 32, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)).build()
        runCatching { NotificationManagerCompat.from(ctx).notify(key, NOTIF_ID, n) }
    }

    fun canBeExact(ctx: Context): Boolean = ctx.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() != false

    fun dismiss(ctx: Context, key: String) = NotificationManagerCompat.from(ctx).cancel(key, NOTIF_ID)
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val repo = (ctx.applicationContext as MerakiApplication).repository
        // com o app fechado, os dias que terminaram ainda não viraram falta
        if (intent.action == ACTION_DONE) done(ctx, repo, intent) else repo.closeDays()
        // o alarme e a gravação ficam fora da linha principal; o Android pode encerrar o app logo depois deste aviso, e por
        // isso ele só termina com tudo gravado
        val pending: PendingResult? = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                ReminderScheduler.refresh(ctx.applicationContext, repo.data.value)
                repo.awaitSaved()
            } finally {
                pending?.finish()
            }
        }
    }

    /** "Feito" na notificação: o mesmo registro do app, no dia do lembrete, sem passar por cima do que a pessoa já marcou. */
    internal fun done(ctx: Context, repo: MerakiRepository, intent: Intent) {
        val key = intent.getStringExtra(KEY) ?: return
        val day = intent.getStringExtra(DAY)?.let(LocalDate::parse) ?: return
        val practiceId = intent.getStringExtra(PRACTICE)
        val taskId = intent.getStringExtra(TASK)
        if (Reminders.isOpen(repo.data.value, key, repo.today())) {
            practiceId?.let { repo.markPractice(it, day, Mark.Done) }
            taskId?.let { repo.markTask(it, day, Mark.Done) }
        }
        val data = repo.data.value
        val practice = data.practice(practiceId)
        // a semana virou antes do toque: ela não se remarca (D-032), e a pessoa precisa saber que não ficou registrado
        if (practice != null && day.isBefore(data.weekStart(repo.today())) && Records.practice(data, practice.id, day).let { it == null || it == Mark.Missed })
            ReminderScheduler.refuse(ctx, key, practice.title)
        else ReminderScheduler.dismiss(ctx, key)
    }

    companion object {
        const val ACTION_FIRE = "app.meraki.remind.FIRE"
        const val ACTION_DONE = "app.meraki.remind.DONE"
        const val KEY = "key"
        const val PRACTICE = "practice"
        const val TASK = "task"
        const val DAY = "day"
    }
}
