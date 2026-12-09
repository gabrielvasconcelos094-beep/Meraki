package app.meraki.export

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.res.ResourcesCompat
import androidx.compose.ui.graphics.toArgb
import app.meraki.R
import app.meraki.core.model.MerakiData
import app.meraki.core.model.Abbr
import app.meraki.core.model.Schedule
import app.meraki.core.model.ScheduleBlock
import app.meraki.designsystem.NeutralColor
import app.meraki.designsystem.PixelCanvas
import app.meraki.designsystem.ProjectColor
import app.meraki.designsystem.ProjectPalette
import app.meraki.designsystem.SpeciesArt
import app.meraki.designsystem.TodayBanner
import app.meraki.designsystem.OrganicScenes
import app.meraki.designsystem.PlantPainter
import app.meraki.designsystem.UiStyle
import app.meraki.ui.art.areaPlants
import app.meraki.ui.art.look
import app.meraki.ui.common.PtBr
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import kotlin.math.ceil

/**
 * O cronograma semanal para imprimir e colar na parede: uma grade de horários como a do papel,
 * com blocos coloridos e abreviações, uma legenda por área e o jardim no cabeçalho.
 */
object WeekPdf {
    const val W = 842f // A4 deitado, em pontos
    const val H = 595f

    /** Desenha tudo antes e só então grava: um erro no meio não deixa um arquivo pela metade. */
    fun write(ctx: Context, uri: Uri, data: MerakiData, today: LocalDate) {
        val bytes = java.io.ByteArrayOutputStream()
        val doc = PdfDocument()
        try {
            val page = doc.startPage(PdfDocument.PageInfo.Builder(W.toInt(), H.toInt(), 1).create())
            draw(ctx, page.canvas, data, today)
            doc.finishPage(page)
            doc.writeTo(bytes)
        } finally {
            doc.close()
        }
        val out = ctx.contentResolver.openOutputStream(uri) ?: error("sem acesso ao arquivo")
        out.use { it.write(bytes.toByteArray()) }
    }

    /** O cronograma como imagem, para a prévia dentro do app. */
    fun bitmap(ctx: Context, data: MerakiData, today: LocalDate, scale: Float = 1.5f): Bitmap {
        val bmp = Bitmap.createBitmap((W * scale).toInt(), (H * scale).toInt(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.scale(scale, scale)
        draw(ctx, canvas, data, today)
        return bmp
    }

    /** Um item da legenda. */
    private data class Legend(val abbr: String, val title: String, val colorKey: String, val areaId: String?)

    private fun color(key: String): ProjectColor = if (key == NeutralColor.key) NeutralColor else ProjectPalette.byKey(key)

    /**
     * Desenha o cronograma semanal: o que a pessoa costuma fazer em cada dia da semana, nos seus
     * horários. Não é o registro de uma semana (nada de feito/não feito, nem datas): serve para
     * qualquer semana, e basta exportar de novo depois de mudar os horários.
     */
    fun draw(ctx: Context, c: Canvas, data: MerakiData, today: LocalDate) {
        val schedule = Schedule.of(data)
        val blocks = schedule.blocks
        // O que tem dia mas não tem hora vai numa faixa "sem hora"; o que é "N× por semana", na legenda.
        val allDay = (1..7).map { d -> schedule.untimed.filter { it.weekday == d } }
        val flexible = schedule.flexible
        // O PDF segue o estilo visual escolhido: serifa suave e tons naturais no orgânico.
        val organic = ProjectPalette.style != UiStyle.Pixel
        val pixel = runCatching { ResourcesCompat.getFont(ctx, if (organic) app.meraki.designsystem.R.font.figtree_700 else app.meraki.designsystem.R.font.pixelify_700) }.getOrNull() ?: Typeface.DEFAULT_BOLD
        val titleFace = if (organic) runCatching { ResourcesCompat.getFont(ctx, app.meraki.designsystem.R.font.fraunces_600) }.getOrNull() ?: pixel else pixel
        val body = runCatching { ResourcesCompat.getFont(ctx, app.meraki.designsystem.R.font.figtree_500) }.getOrNull() ?: Typeface.DEFAULT
        val bodyBold = runCatching { ResourcesCompat.getFont(ctx, app.meraki.designsystem.R.font.figtree_700) }.getOrNull() ?: Typeface.DEFAULT_BOLD

        val paper = if (organic) 0xFFFBF7EF.toInt() else 0xFFFFF8E7.toInt()
        val ink = if (organic) 0xFF2E3226.toInt() else 0xFF3B2A20.toInt()
        val ink2 = if (organic) 0xFF575A49.toInt() else 0xFF7A6553.toInt()
        val line = if (organic) 0xFFE6DDCB.toInt() else 0xFFE9DAB6.toInt()
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        val text = Paint(Paint.ANTI_ALIAS_FLAG)

        c.drawColor(paper)
        val m = 26f

        // Cabeçalho: título à esquerda, o jardim em pixels à direita.
        val bannerW = 150f * 1.15f; val bannerH = TodayBanner.H * 1.15f
        val plants = data.areaPlants(today).values.map { it.look() }
        val bannerRect = RectF(W - m - bannerW, m - 6f, W - m, m - 6f + bannerH)
        if (organic) {
            drawVector(c, bannerRect, radius = 14f, border = line) { OrganicScenes.banner(this, 10, false, plants) }
        } else {
            val banner = PixelCanvas(150, TodayBanner.H).also { TodayBanner.draw(it, 10, false, plants) }
            drawPixels(c, banner, bannerRect, radius = 10f, border = ink)
        }

        text.typeface = titleFace; text.textSize = 26f; text.color = ink
        c.drawText(ctx.getString(R.string.pdf_heading), m, m + 22f, text)
        text.typeface = body; text.textSize = 11f; text.color = ink2
        val updated = "${today.dayOfMonth} de ${today.month.getDisplayName(TextStyle.FULL, PtBr)} de ${today.year}"
        c.drawText(ctx.getString(R.string.pdf_subtitle, updated), m, m + 42f, text)
        // Sementinha decorativa
        val budLook = app.meraki.designsystem.SpeciesLook("girassol", 4, 0, 7)
        val bud = PixelCanvas(SpeciesArt.W, SpeciesArt.H).also { SpeciesArt.draw(it, 0, SpeciesArt.H, budLook) }

        // Grade
        val top = m + 82f
        val legend = buildList {
            blocks.forEach { b -> add(Legend(b.abbr, b.title, b.colorKey, b.areaId)) }
            allDay.flatten().forEach { i -> add(Legend(i.abbr, i.title, i.colorKey, i.areaId)) }
            flexible.forEach { p -> add(Legend(Abbr.of(data, p), ctx.getString(R.string.pdf_flexible, p.title, p.rhythm.timesPerWeek), data.colorKeyOf(p), data.areaIdOf(p))) }
        }.distinctBy { it.abbr to it.title }
        val legendH = legendHeight(legend.size)
        val bottom = H - m - legendH - 10f
        val hoursW = 34f
        val left = m + hoursW
        val right = W - m
        val colW = (right - left) / 7f
        val firstHour = (blocks.minOfOrNull { it.start / 60 } ?: 7).coerceAtMost(7).coerceAtLeast(0)
        val lastHour = (blocks.maxOfOrNull { ceil(it.end / 60f).toInt() } ?: 22).coerceAtLeast(22).coerceAtMost(24)
        val headH = 30f
        val bandRows = allDay.maxOf { it.size }.coerceAtMost(4)
        val bandH = if (bandRows == 0) 0f else bandRows * 14f + 10f
        val gridTop = top + headH + bandH
        val hourH = (bottom - gridTop) / (lastHour - firstHour)
        fun y(minute: Int) = gridTop + (minute - firstHour * 60) / 60f * hourH

        // fundo da grade
        fill.color = if (organic) 0xFFFFFCF6.toInt() else 0xFFFFFDF5.toInt()
        c.drawRoundRect(RectF(left, top, right, bottom), 12f, 12f, fill)
        // coluna d mostra o dia da semana wd(d), a partir do primeiro dia escolhido em Ajustes
        val firstDay = data.settings.weekStartsOn
        fun wd(d: Int) = (firstDay - 1 + d) % 7 + 1
        fun weekend(d: Int) = wd(d) >= 6
        for (d in 0..6) {
            val x = left + d * colW
            if (weekend(d)) { fill.color = if (organic) 0xFFF4EFE3.toInt() else 0xFFF7EED6.toInt(); c.drawRect(x, gridTop, x + colW, bottom - 1f, fill) }
            // cabeçalho do dia: só o dia da semana, sem data, porque vale para qualquer semana
            fill.color = if (organic) (if (weekend(d)) 0xFFE2E6D2.toInt() else 0xFFEFEBDD.toInt()) else if (weekend(d)) 0xFFE8D6AC.toInt() else 0xFFF1E3C2.toInt()
            c.drawRoundRect(RectF(x + 3f, top + 3f, x + colW - 3f, top + headH - 3f), 7f, 7f, fill)
            text.typeface = titleFace; text.textSize = 12f; text.color = ink
            val label = DayOfWeek.of(wd(d)).getDisplayName(TextStyle.SHORT, PtBr).removeSuffix(".").uppercase(PtBr)
            c.drawText(label, x + (colW - text.measureText(label)) / 2f, top + headH / 2f + 4f, text)
        }
        // faixa "sem hora"
        if (bandH > 0f) {
            text.typeface = body; text.textSize = 7f; text.color = ink2
            c.drawText(ctx.getString(R.string.pdf_no_time), m, top + headH + 12f, text)
            stroke.color = line; stroke.strokeWidth = 0.6f
            c.drawLine(left, gridTop, right, gridTop, stroke)
            for (d in 0..6) {
                val x = left + d * colW
                allDay[wd(d) - 1].take(bandRows).forEachIndexed { i, item ->
                    val pc = color(item.colorKey)
                    val r = RectF(x + 4f, top + headH + 4f + i * 14f, x + colW - 4f, top + headH + 4f + i * 14f + 11f)
                    fill.color = pc.tint.toArgb(); c.drawRoundRect(r, 4f, 4f, fill)
                    stroke.color = pc.accent.toArgb(); stroke.strokeWidth = 0.8f; c.drawRoundRect(r, 4f, 4f, stroke)
                    text.typeface = pixel; text.textSize = 8f; text.color = pc.deep.toArgb()
                    val label = ellipsize(text, item.abbr, r.width() - 6f)
                    c.drawText(label, r.centerX() - text.measureText(label) / 2f, r.bottom - 3f, text)
                }
            }
            stroke.strokeWidth = 0.6f
        }

        // linhas das horas
        stroke.strokeWidth = 0.6f
        for (h in firstHour..lastHour) {
            val yy = y(h * 60)
            stroke.color = line; c.drawLine(left, yy, right, yy, stroke)
            if (h < lastHour) {
                text.typeface = pixel; text.textSize = 10f; text.color = ink2
                val s = "${h}h"
                c.drawText(s, left - 6f - text.measureText(s), yy + 10f, text)
            }
        }
        for (d in 1..6) { stroke.color = line; c.drawLine(left + d * colW, gridTop, left + d * colW, bottom, stroke) }
        stroke.color = if (organic) 0xFFD8CFBB.toInt() else 0xFFD9C597.toInt(); stroke.strokeWidth = if (organic) 0.8f else 1.2f
        c.drawRoundRect(RectF(left, top, right, bottom), 12f, 12f, stroke)

        // blocos
        for (d in 0..6) {
            val x0 = left + d * colW
            lanes(blocks.filter { it.weekday == wd(d) }).forEach { (b, lane, lanesCount) ->
                val w = (colW - 6f) / lanesCount
                val r = RectF(x0 + 3f + lane * w, y(b.start) + 1.5f, x0 + 3f + (lane + 1) * w - 2f, y(b.end) - 1.5f)
                if (r.height() < 9f) r.bottom = r.top + 9f
                val pc = color(b.colorKey)
                fill.color = pc.deep.toArgb(); fill.alpha = 70
                c.drawRoundRect(RectF(r.left + 1.5f, r.top + 2f, r.right + 1.5f, r.bottom + 2f), 6f, 6f, fill)
                fill.alpha = 255
                fill.color = pc.tint.toArgb(); c.drawRoundRect(r, 6f, 6f, fill)
                fill.color = pc.accent.toArgb(); c.drawRoundRect(RectF(r.left, r.top, r.left + 4f, r.bottom), 2f, 2f, fill)
                stroke.color = pc.accent.toArgb(); stroke.strokeWidth = 1.1f; c.drawRoundRect(r, 6f, 6f, stroke)
                text.typeface = pixel; text.color = pc.deep.toArgb()
                text.textSize = fit(text, b.abbr, r.width() - 9f, if (r.height() > 22f) 13f else 10f, 6f)
                val abbr = ellipsize(text, b.abbr, r.width() - 9f)
                val cy = if (r.height() > 30f) r.top + 14f else r.centerY() + text.textSize / 3f
                c.drawText(abbr, r.left + 6f + (r.width() - 8f - text.measureText(abbr)) / 2f, cy, text)
                if (r.height() > 30f) {
                    text.typeface = body; text.textSize = 7.5f; text.color = pc.deep.toArgb()
                    val t = ellipsize(text, "%02d:%02d–%02d:%02d".format(b.start / 60, b.start % 60, (b.end / 60) % 24, b.end % 60), r.width() - 9f)
                    c.drawText(t, r.left + 6f + (r.width() - 8f - text.measureText(t)) / 2f, cy + 11f, text)
                }
            }
        }
        if (schedule.isEmpty) {
            text.typeface = body; text.textSize = 13f; text.color = ink2
            val s = ctx.getString(R.string.pdf_empty)
            c.drawText(s, left + (right - left - text.measureText(s)) / 2f, (gridTop + bottom) / 2f, text)
        }

        // Legenda, agrupada por área
        var lx = m; var ly = bottom + 24f
        val groups = legend.groupBy { it.areaId }
        val areaOrder = data.liveAreas.map { it.id as String? } + listOf(null)
        for (areaId in areaOrder) {
            val items = groups[areaId] ?: continue
            val areaName = data.area(areaId)?.name ?: ctx.getString(R.string.pdf_no_area)
            text.typeface = pixel; text.textSize = 10f; text.color = ink
            val head = areaName.uppercase(PtBr)
            if (lx + text.measureText(head) + 40f > W - m) { lx = m; ly += 18f }
            c.drawText(head, lx, ly, text); lx += text.measureText(head) + 8f
            for (b in items) {
                val pc = color(b.colorKey)
                text.typeface = pixel; text.textSize = 9.5f
                val aw = text.measureText(b.abbr) + 10f
                text.typeface = body; text.textSize = 9.5f
                val tw = text.measureText(b.title)
                if (lx + aw + tw + 14f > W - m) { lx = m + 12f; ly += 18f }
                val chip = RectF(lx, ly - 10f, lx + aw, ly + 3.5f)
                fill.color = pc.tint.toArgb(); c.drawRoundRect(chip, 4f, 4f, fill)
                stroke.color = pc.accent.toArgb(); stroke.strokeWidth = 1f; c.drawRoundRect(chip, 4f, 4f, stroke)
                text.typeface = pixel; text.color = pc.deep.toArgb(); c.drawText(b.abbr, lx + 5f, ly, text)
                text.typeface = body; text.color = ink2; c.drawText(b.title, lx + aw + 4f, ly, text)
                lx += aw + tw + 14f
            }
            lx += 10f
        }
        // assinatura
        val budRect = RectF(W - m - 20f, H - m - 14f, W - m - 2f, H - m + 7f)
        if (organic) drawVector(c, budRect, radius = 0f, border = null) { PlantPainter.draw(this, budLook, soil = false) }
        else drawPixels(c, bud, budRect, radius = 0f, border = null)
        text.typeface = bodyBold; text.textSize = 8f; text.color = ink2
        val sig = ctx.getString(R.string.pdf_footer)
        c.drawText(sig, W - m - 24f - text.measureText(sig), H - m + 4f, text)
    }

    private fun legendHeight(n: Int): Float = when { n == 0 -> 12f; n <= 5 -> 24f; n <= 10 -> 42f; n <= 15 -> 60f; else -> 78f }

    /** Distribui blocos sobrepostos em colunas lado a lado. */
    private fun lanes(day: List<ScheduleBlock>): List<Triple<ScheduleBlock, Int, Int>> {
        val out = mutableListOf<Triple<ScheduleBlock, Int, Int>>()
        var cluster = mutableListOf<Pair<ScheduleBlock, Int>>()
        var clusterEnd = -1
        fun flush() {
            val n = (cluster.maxOfOrNull { it.second } ?: -1) + 1
            cluster.forEach { (b, l) -> out += Triple(b, l, n) }
            cluster = mutableListOf()
        }
        for (b in day.sortedBy { it.start }) {
            if (b.start >= clusterEnd) { flush(); clusterEnd = b.end }
            val used = cluster.filter { it.first.end > b.start }.map { it.second }.toSet()
            val lane = generateSequence(0) { it + 1 }.first { it !in used }
            cluster += b to lane
            clusterEnd = maxOf(clusterEnd, b.end)
        }
        flush()
        return out
    }

    private fun fit(p: Paint, s: String, width: Float, max: Float, min: Float): Float {
        var size = max
        p.textSize = size
        while (size > min && p.measureText(s) > width) { size -= 0.5f; p.textSize = size }
        return size
    }

    private fun ellipsize(p: Paint, s: String, width: Float): String {
        if (p.measureText(s) <= width) return s
        var t = s
        while (t.isNotEmpty() && p.measureText("$t…") > width) t = t.dropLast(1)
        return if (t.isEmpty()) "" else "$t…"
    }

    /** Ilustração vetorial (estilo orgânico): desenhada em alta resolução e posta no retângulo. */
    private fun drawVector(c: Canvas, dst: RectF, radius: Float, border: Int?, draw: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit) {
        val k = 4f
        val bmp = Bitmap.createBitmap((dst.width() * k).toInt().coerceAtLeast(1), (dst.height() * k).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        val scope = androidx.compose.ui.graphics.drawscope.CanvasDrawScope()
        scope.draw(
            androidx.compose.ui.unit.Density(1f), androidx.compose.ui.unit.LayoutDirection.Ltr,
            androidx.compose.ui.graphics.Canvas(Canvas(bmp)), androidx.compose.ui.geometry.Size(bmp.width.toFloat(), bmp.height.toFloat()),
        ) { draw() }
        val save = c.save()
        if (radius > 0f) c.clipPath(android.graphics.Path().apply { addRoundRect(dst, radius, radius, android.graphics.Path.Direction.CW) })
        c.drawBitmap(bmp, null, dst, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        c.restoreToCount(save)
        if (border != null) c.drawRoundRect(dst, radius, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1f; color = border })
    }

    /** Pixel art nítida: amplia sem suavização antes de pôr no PDF. */
    private fun drawPixels(c: Canvas, art: PixelCanvas, dst: RectF, radius: Float, border: Int?) {
        val bmp = Bitmap.createBitmap(art.pixels, art.width, art.height, Bitmap.Config.ARGB_8888)
        val big = Bitmap.createScaledBitmap(bmp, art.width * 8, art.height * 8, false)
        val save = c.save()
        if (radius > 0f) {
            val path = android.graphics.Path().apply { addRoundRect(dst, radius, radius, android.graphics.Path.Direction.CW) }
            c.clipPath(path)
        }
        c.drawBitmap(big, null, dst, Paint().apply { isFilterBitmap = false })
        c.restoreToCount(save)
        if (border != null) {
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2f; color = border }
            c.drawRoundRect(dst, radius, radius, p)
        }
    }

}
