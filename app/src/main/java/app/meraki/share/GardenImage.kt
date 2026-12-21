package app.meraki.share

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import app.meraki.R
import app.meraki.core.model.Garden
import app.meraki.designsystem.*
import app.meraki.ui.art.look
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * A imagem do jardim para compartilhar: a cena inteira, sem botões nem barras, numa moldura de
 * papel com o nome de cada planta e a data. Funciona com qualquer jardim (vazio, doente, florido)
 * e nos dois estilos. Fica só no cache do app e sai pela folha de compartilhamento do Android.
 */
object GardenImage {
    private const val WIDTH = 1440
    private const val UNITS = 180

    fun render(ctx: Context, garden: Garden, today: LocalDate, pixel: Boolean, night: Boolean): Bitmap {
        val items = garden.plants.map { SceneItem.Tree(it.areaId, it.look()) }
        val (hUnits, slots) = GardenScene.layout(UNITS, items)
        val care = when {
            garden.plants.isEmpty() -> 1
            garden.plants.any { it.health == app.meraki.core.model.Health.Dead } -> 0
            garden.mood == app.meraki.core.model.Mood.FlowerRain || garden.mood == app.meraki.core.model.Mood.Hummingbird -> 3
            garden.plants.any { it.health >= app.meraki.core.model.Health.Sick } -> 1
            else -> 2
        }
        val spec = GardenSpec(items, garden.wildflowers, care, night, illustrated = app.meraki.designsystem.ProjectPalette.style == app.meraki.designsystem.UiStyle.Illustrated)
        val k = WIDTH / UNITS.toFloat()
        val margin = 64f
        val sceneW = WIDTH.toFloat()
        val sceneH = hUnits * k
        val footer = 190f
        val out = Bitmap.createBitmap((sceneW + margin * 2).toInt(), (sceneH + margin * 2 + footer).toInt(), Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val paper = if (spec.illustrated) (if (night) app.meraki.designsystem.IllustratedDarkColors else app.meraki.designsystem.IllustratedLightColors) else if (night) OrganicDarkColors else OrganicLightColors
        val nightLabels = night && !pixel
        c.drawColor(paper.ground.toArgb())

        // a cena
        val scene = Bitmap.createBitmap(sceneW.toInt(), sceneH.toInt(), Bitmap.Config.ARGB_8888)
        if (pixel) {
            val px = PixelCanvas(UNITS, hUnits).apply { GardenScene.draw(this, spec, slots) }
            val small = Bitmap.createBitmap(px.pixels, UNITS, hUnits, Bitmap.Config.ARGB_8888)
            Canvas(scene).drawBitmap(Bitmap.createScaledBitmap(small, scene.width, scene.height, false), 0f, 0f, null)
        } else {
            CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(Canvas(scene)), Size(sceneW, sceneH)) {
                OrganicScenes.garden(this, UNITS, hUnits, k, 0f, spec, slots)
            }
        }
        val radius = if (pixel) 12f else 56f
        val clip = android.graphics.Path().apply { addRoundRect(margin, margin, margin + sceneW, margin + sceneH, radius, radius, android.graphics.Path.Direction.CW) }
        val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = paper.shadow.toArgb(); alpha = 40 }
        c.drawRoundRect(margin, margin + 10f, margin + sceneW, margin + sceneH + 10f, radius, radius, shadow)
        c.save(); c.clipPath(clip)
        c.drawBitmap(scene, margin, margin, Paint(Paint.FILTER_BITMAP_FLAG))
        c.restore()

        // nomes das plantas, em etiquetas discretas
        val font = { id: Int, fallback: Typeface -> runCatching { ResourcesCompat.getFont(ctx, id) }.getOrNull() ?: fallback }
        val serif = if (pixel) font(app.meraki.designsystem.R.font.jersey15, Typeface.DEFAULT_BOLD) else font(app.meraki.designsystem.R.font.fraunces_600, Typeface.SERIF)
        val sans = if (pixel) font(app.meraki.designsystem.R.font.jersey15, Typeface.DEFAULT) else font(app.meraki.designsystem.R.font.figtree_500, Typeface.SANS_SERIF)
        val names = garden.plants.associate { it.areaId to it.name }
        val label = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = sans; textSize = if (pixel) 42f else 34f; color = if (nightLabels) android.graphics.Color.rgb(0xF3, 0xE9, 0xD6) else OrganicLightColors.ink.toArgb(); textAlign = Paint.Align.CENTER }
        val pill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (nightLabels) android.graphics.Color.argb(194, 26, 22, 34) else android.graphics.Color.argb(225, 255, 252, 246) }
        slots.forEach { s ->
            val name = names[s.item.id] ?: return@forEach
            val cx = margin + (s.x + s.w / 2f) * k
            val y = margin + (s.y + s.h) * k + 18f
            val w = label.measureText(name) + 44f
            c.drawRoundRect(cx - w / 2, y - 34f, cx + w / 2, y + 16f, 25f, 25f, pill)
            c.drawText(name, cx, y + 2f, label)
        }

        // rodapé: título e data
        val title = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = serif; textSize = if (pixel) 88f else 72f; color = paper.ink.toArgb() }
        val sub = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = sans; textSize = if (pixel) 44f else 36f; color = paper.ink2.toArgb() }
        val base = margin + sceneH + 112f
        c.drawText(ctx.getString(R.string.share_garden_title), margin + 8f, base, title)
        val date = today.format(DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", Locale.forLanguageTag("pt-BR")))
        c.drawText(ctx.getString(R.string.share_garden_sub, date), margin + 8f, base + 58f, sub)
        val brand = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = serif; textSize = 44f; color = paper.brand.toArgb(); textAlign = Paint.Align.RIGHT }
        c.drawText("Meraki", margin + sceneW - 8f, base, brand)
        return out
    }

    /** Grava a imagem no cache e abre a folha de compartilhamento do sistema. */
    fun share(ctx: Context, garden: Garden, today: LocalDate, pixel: Boolean, night: Boolean) {
        val bmp = render(ctx, garden, today, pixel, night)
        val dir = File(ctx.cacheDir, "shared").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val file = File(dir, "meraki-jardim-$today.png")
        file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".shared", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = android.content.ClipData.newRawUri(null, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        ctx.startActivity(Intent.createChooser(send, ctx.getString(R.string.share_garden)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
