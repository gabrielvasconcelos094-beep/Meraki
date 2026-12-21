package app.meraki.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import app.meraki.MainActivity
import app.meraki.MerakiApplication
import app.meraki.R
import app.meraki.core.model.MerakiData
import app.meraki.core.model.Timetable
import app.meraki.designsystem.NeutralColor
import app.meraki.designsystem.ProjectPalette
import app.meraki.ui.common.PtBr
import java.time.LocalDate
import java.time.format.TextStyle

/** Widget "Hoje": tudo o que é do dia, nos seus horários, com a abreviação de cada coisa. */
class TodayWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val app = context.applicationContext as MerakiApplication
        // Também quando o app está fechado: encerra os dias que terminaram antes de mostrar o de hoje.
        app.repository.closeDays()
        update(context, manager, ids, app.repository.data.value, app.repository.today())
        scheduleNextDay(context, app.repository.nextDayStart())
    }

    override fun onReceive(context: Context, intent: Intent) {
        // Virada do dia, mudança de horário ou de fuso: redesenha com o dia certo.
        if (intent.action in setOf(ACTION_NEXT_DAY, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_DATE_CHANGED)) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, TodayWidget::class.java))
            if (ids.isNotEmpty()) onUpdate(context, manager, ids)
            return
        }
        super.onReceive(context, intent)
    }

    companion object {
        private const val ACTION_NEXT_DAY = "app.meraki.widget.NEXT_DAY"

        fun updateAll(context: Context, data: MerakiData, today: LocalDate) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, TodayWidget::class.java))
            if (ids.isNotEmpty()) update(context, manager, ids, data, today)
        }

        /** Acorda o widget logo depois da virada do dia (alarme comum, sem permissão especial). */
        private fun scheduleNextDay(context: Context, at: java.time.Instant) {
            val alarms = context.getSystemService(android.app.AlarmManager::class.java) ?: return
            val pi = PendingIntent.getBroadcast(
                context, 7, Intent(context, TodayWidget::class.java).setAction(ACTION_NEXT_DAY),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            runCatching { alarms.set(android.app.AlarmManager.RTC, at.toEpochMilli() + 30_000, pi) }
        }

        private fun RemoteViews.setSize(id: Int, baseSp: Float, scale: Float) = setTextViewTextSize(id, android.util.TypedValue.COMPLEX_UNIT_SP, baseSp * scale)

        /** O widget acompanha o estilo visual escolhido nos ajustes. */
        private val pixelStyle get() = ProjectPalette.style == app.meraki.designsystem.UiStyle.Pixel

        private fun color(key: String) = if (key == NeutralColor.key) NeutralColor else ProjectPalette.byKey(key)

        private fun update(context: Context, manager: AppWidgetManager, ids: IntArray, data: MerakiData, today: LocalDate) {
            for (id in ids) manager.updateAppWidget(id, build(context, data, today))
        }

        /** As linhas do dia: com hora primeiro, depois as de qualquer hora e as reposições. */
        internal fun rows(context: Context, data: MerakiData, today: LocalDate): List<RemoteViews> {
            val timed = Timetable.day(data, today)
            val untimed = Timetable.untimed(data, today, flexible = true)
            val k = data.settings.widgetTextPercent.coerceIn(70, 200) / 100f
            fun row(time: String, abbr: String, title: String, sub: String, colorKey: String, done: Boolean): RemoteViews =
                RemoteViews(context.packageName, if (pixelStyle) R.layout.widget_row_pixel else R.layout.widget_row).apply {
                    // os tamanhos de base são os do layout; o ajuste do usuário multiplica todos
                    setSize(R.id.row_time, if (pixelStyle) 15f else 12f, k); setSize(R.id.row_abbr, if (pixelStyle) 15f else 12f, k)
                    setViewLayoutWidth(R.id.row_time, 44f * k, android.util.TypedValue.COMPLEX_UNIT_DIP); setSize(R.id.row_title, 13f, k); setSize(R.id.row_sub, 11f, k); setSize(R.id.row_done, if (pixelStyle) 20f else 16f, k)
                    val pc = color(colorKey)
                    setTextViewText(R.id.row_time, time)
                    setTextViewText(R.id.row_abbr, abbr)
                    setTextColor(R.id.row_abbr, pc.deep.toArgb())
                    setColorStateList(R.id.row_abbr, "setBackgroundTintList", android.content.res.ColorStateList.valueOf(pc.tint.toArgb()))
                    setInt(R.id.row_bar, "setBackgroundColor", pc.accent.toArgb())
                    setTextViewText(R.id.row_title, title)
                    setTextViewText(R.id.row_sub, sub)
                    setViewVisibility(R.id.row_sub, if (sub.isBlank()) View.GONE else View.VISIBLE)
                    setViewVisibility(R.id.row_done, if (done) View.VISIBLE else View.GONE)
                    setTextColor(R.id.row_title, if (pixelStyle) (if (done) 0xFFA89584.toInt() else 0xFF3B2A20.toInt()) else if (done) 0xFF9C9684.toInt() else 0xFF2E3226.toInt())
                    setOnClickFillInIntent(R.id.row_root, Intent().putExtra(MainActivity.EXTRA_OPEN, "today"))
                }
            return timed.map { b ->
                val time = "%02d:%02d".format(b.start / 60, b.start % 60)
                val area = data.area(b.areaId)?.name.orEmpty()
                val end = "%02d:%02d".format((b.end / 60) % 24, b.end % 60)
                row(time, b.abbr, b.title, listOf(area, context.getString(R.string.widget_until, end)).let { if (b.optional) it + context.getString(R.string.widget_optional) else it }.filter { it.isNotBlank() }.joinToString(" · "), b.colorKey, b.done)
            } + untimed.map { i ->
                val area = data.area(i.areaId)?.name.orEmpty()
                val time = if (i.makeUp) context.getString(R.string.widget_make_up) else context.getString(R.string.widget_any_time)
                row(time, i.abbr, i.title, listOf(area, if (i.optional) context.getString(R.string.widget_optional) else "").filter { it.isNotBlank() }.joinToString(" · "), i.colorKey, i.done)
            }
        }

        /** O widget inteiro para o dia [today]. */
        internal fun build(context: Context, data: MerakiData, today: LocalDate): RemoteViews {
            val open = PendingIntent.getActivity(
                context, 2, Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_OPEN, "today")
                    .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            val template = PendingIntent.getActivity(
                context, 3, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            val rows = rows(context, data, today)
            val items = RemoteViews.RemoteCollectionItems.Builder().setHasStableIds(false).setViewTypeCount(1)
            rows.forEachIndexed { n, r -> items.addItem(n.toLong(), r) }
            val timed = Timetable.day(data, today)
            val untimed = Timetable.untimed(data, today, flexible = true)
            // o que é opcional (em pousio) só entra na conta quando foi feito
            val total = timed.count { !it.optional || it.done } + untimed.count { !it.optional || it.done }
            val done = timed.count { it.done } + untimed.count { it.done }
            val day = today.dayOfWeek.getDisplayName(TextStyle.FULL, PtBr).removeSuffix("-feira").replaceFirstChar { it.uppercase() }
            return RemoteViews(context.packageName, if (pixelStyle) R.layout.widget_today_pixel else R.layout.widget_today).apply {
                setTextViewText(R.id.widget_title, context.getString(R.string.widget_title, day, today.dayOfMonth))
                setTextViewText(R.id.widget_count, if (total == 0) "" else "$done/$total")
                val k = data.settings.widgetTextPercent.coerceIn(70, 200) / 100f
                setSize(R.id.widget_title, if (pixelStyle) 20f else 16f, k); setSize(R.id.widget_count, if (pixelStyle) 17f else 14f, k); setSize(R.id.widget_empty, 13f, k)
                setRemoteAdapter(R.id.widget_list, items.build())
                setEmptyView(R.id.widget_list, R.id.widget_empty)
                setPendingIntentTemplate(R.id.widget_list, template)
                setOnClickPendingIntent(R.id.widget_header, open)
                setOnClickPendingIntent(R.id.widget_empty, open)
            }
        }
    }
}
