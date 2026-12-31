package app.meraki.designsystem

object R { object font {
    const val jersey15 = 1; const val figtree_400 = 2; const val figtree_500 = 3; const val figtree_600 = 4; const val figtree_700 = 5; const val fraunces_500 = 6; const val fraunces_600 = 7
} }

/** As letras do app, carregadas antes de a tela abrir. */
object Letras {
    val nomes = listOf("jersey15", "figtree_400", "figtree_500", "figtree_600", "figtree_700", "fraunces_500", "fraunces_600")
    val bytes = HashMap<Int, ByteArray>()
}
