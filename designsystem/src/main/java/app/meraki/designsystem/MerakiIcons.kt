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

    val Garden: ImageVector = stroke(
        "Garden", 2f,
        "M12 21v-8",
        "M12 13c-3.5 0-5.5-2.2-5.5-5 2.8 0 5.5 1.8 5.5 5z",
        "M12 11c0-3.6 2-6.5 5.5-6.5 0 3.3-2.2 6.5-5.5 6.5z",
        "M5 21h14",
    )

    val Settings: ImageVector = stroke(
        "Settings", 2f,
        "M4 7h9M17 7h3M4 17h3M11 17h9",
        "M17 7a2 2 0 1 1-4 0a2 2 0 1 1 4 0z",
        "M11 17a2 2 0 1 1-4 0a2 2 0 1 1 4 0z",
    )

    val Back: ImageVector = stroke("Back", 2.2f, "M15 5l-7 7 7 7")

    val Edit: ImageVector = stroke("Edit", 2f, "M4 20h4L19 9l-4-4L4 16z", "M13.5 6.5l4 4")

    val Delete: ImageVector = stroke("Delete", 2f, "M5 7h14M10 7V5h4v2M7 7l1 13h8l1-13")

    val Calendar: ImageVector = stroke("Calendar", 2f, "M5 6h14v14H5z", "M5 10h14M9 4v4M15 4v4")

    val Close: ImageVector = stroke("Close", 2.2f, "M6 6l12 12M18 6L6 18")

    val ChevronRight: ImageVector = stroke("ChevronRight", 2.2f, "M9 5l7 7-7 7")

    val Note: ImageVector = stroke("Note", 2f, "M6 4h9l3 3v13H6z", "M9 11h6M9 15h4")

    val Inbox: ImageVector = stroke("Inbox", 2f, "M4 13l2.5-8h11l2.5 8v6H4z", "M4 13h5l1 2h4l1-2h5")
}
