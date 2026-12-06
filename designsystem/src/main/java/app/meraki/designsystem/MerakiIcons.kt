package app.meraki.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Ícones de traço do Meraki (mesmos desenhos dos protótipos). Cor aplicada pelo `Icon` via tint. */
object MerakiIcons {

    private fun stroke(name: String, width: Float = 2f, vararg paths: String): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            paths.forEach { d ->
                addPath(
                    pathData = addPathNodes(d),
                    stroke = SolidColor(Color.Black),
                    strokeLineWidth = width,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                )
            }
        }.build()

    val Today: ImageVector = stroke(
        "Today", 2.2f,
        "M16 12a4 4 0 1 1-8 0a4 4 0 1 1 8 0z",
        "M12 2.5v2M12 19.5v2M2.5 12h2M19.5 12h2M5.3 5.3l1.4 1.4M17.3 17.3l1.4 1.4M5.3 18.7l1.4-1.4M17.3 6.7l1.4-1.4",
    )

    val Projects: ImageVector = stroke(
        "Projects", 2f,
        "M7 4.5c3.2-1.4 7.6-.6 9 2.6 1.3 3-1 5.4-4.3 5.7-3.4.3-6.6-.4-7.2-3.3-.4-2 .6-4.1 2.5-5z",
        "M9.5 13.8c3.3-.7 8.6.2 9.6 3.3.9 2.8-2.4 4.4-6 4.3-3.5-.1-6.7-1.3-6.7-3.9 0-1.6 1.3-3.2 3.1-3.7z",
    )

    val Journal: ImageVector = stroke(
        "Journal", 2f,
        "M5 4.5h10.5a3 3 0 0 1 3 3v12H8a3 3 0 0 1-3-3z",
        "M5 16.5a3 3 0 0 1 3-3h10.5M9 8.5h6",
    )

    val Add: ImageVector = stroke("Add", 2.4f, "M12 5v14M5 12h14")

    val Check: ImageVector = stroke("Check", 3.2f, "M5 12.5l4.5 4.5L19 7.5")
}
