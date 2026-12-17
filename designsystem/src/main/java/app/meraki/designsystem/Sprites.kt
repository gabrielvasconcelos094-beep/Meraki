package app.meraki.designsystem

/** Pequenos personagens do jardim, em pixel art. */
object Sprites {
    private val pal = mapOf(
        'k' to px(0x1F2A2A), // contorno
        'g' to px(0x2F9E6A), 'G' to px(0x5FD39A), 'h' to px(0x1E7A55), // verde-esmeralda do beija-flor
        'r' to px(0xE0405A), 'R' to px(0xF57A8C), // garganta
        'w' to px(0xFFFFFF), 'W' to px(0xE6EEF2), 'b' to px(0x9FB6C8), // asas, fantasma
        'y' to px(0xF6C51E), 'Y' to px(0xFFE36A), 'o' to px(0xE08A1E), // flor amarela
        'n' to px(0x6B4A2E), 'N' to px(0x8A6440), 'p' to px(0xF4E2B8), 'P' to px(0xE8CF96), // madeira, placa
        'B' to px(0xC99A2E), 'L' to px(0xF2CF5C), 'D' to px(0x8A6420), // sino
    )

    /** Beija-flor de perfil, asas para cima (quadro 0) ou para baixo (quadro 1). 16×12. */
    fun hummingbird(frame: Int): PixelCanvas = PixelCanvas(16, 12).apply {
        val up = listOf(
            "....kk..........",
            "...kWWk.........",
            "...kWWWk........",
            "....kWWWk.......",
            ".....kWWk.kkk...",
            "......kkkkGgk...",
            "kkkkk.kGgggGkk..",
            ".....kgggrRggk..",
            "......kggRgggkk.",
            ".......khhhhkk..",
            "........kh.hk...",
            ".........k..k...",
        )
        val down = listOf(
            "................",
            "................",
            "................",
            "..........kkk...",
            "......kkkkGgk...",
            "kkkkk.kGgggGkk..",
            ".....kgggrRggk..",
            "....kWWkRgggkk..",
            "...kWWWkgggkk...",
            "...kWWk.khhkk...",
            "....kk..kh.hk...",
            ".........k..k...",
        )
        sprite(0, 0, if (frame % 2 == 0) up else down, pal)
    }

    /**
     * Fantasma de braço estendido, segurando a estaca da plaquinha (que vai atrás dele, com o texto por
     * cima: o rosto fica livre). 30×28; a mão fecha em torno do pé da placa, em x = 26..29.
     */
    fun ghost(): PixelCanvas = PixelCanvas(30, 28).apply {
        val k = px(0x2B3340); val white = px(0xFFFFFF); val shade = px(0xDCE5EE); val deep = px(0xB4C6D8)
        val cx = 11
        fun halfWidth(y: Int) = when (y) { 1 -> 4; 2 -> 6; 3 -> 8; 4 -> 9; else -> 10 }
        // a barra do manto: quatro ondas arredondadas, separadas por um recorte estreito
        fun bottom(x: Int) = when ((x - (cx - 10)) % 5) { 0, 3 -> 24; 1, 2 -> 25; else -> 22 }
        fun body(x: Int, y: Int) = y in 1..25 && x in cx - halfWidth(y)..cx + halfWidth(y) - 1 && y <= bottom(x)
        for (y in 0 until 28) for (x in 0 until 30) if (body(x, y)) this[x, y] = white
        // sombra no lado de baixo e à direita
        for (y in 0 until 28) for (x in 0 until 30) if (body(x, y) && (!body(x + 2, y) || !body(x, y + 2) || !body(x + 1, y + 1))) this[x, y] = shade
        for (y in 0 until 28) for (x in 0 until 30) if (body(x, y) && (!body(x + 1, y) || !body(x, y + 1))) this[x, y] = deep
        // braço e mão
        rect(21, 15, 4, 3, white); hline(21, 24, 17, shade)
        rect(25, 14, 4, 5, white); vline(28, 14, 18, shade)
        // contorno
        val out = ArrayList<Pair<Int, Int>>()
        for (y in 0 until 28) for (x in 0 until 30) if (this[x, y] == 0 && listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1).any { (dx, dy) -> this[x + dx, y + dy] != 0 && this[x + dx, y + dy] != k }) out += x to y
        out.forEach { (x, y) -> this[x, y] = k }
        // olhos grandes, olhando para a placa, com sobrancelhas de reprovação
        rect(7, 8, 3, 4, k); rect(13, 8, 3, 4, k)
        this[9, 8] = white; this[15, 8] = white
        hline(6, 7, 6, k); hline(8, 9, 7, k); hline(15, 16, 6, k); hline(13, 14, 7, k)
        // boquinha de "tsc tsc" e bochechas
        hline(10, 13, 15, k); this[9, 16] = k; this[14, 16] = k
        val blush = px(0xF4B8C8)
        rect(4, 13, 2, 2, blush); rect(17, 13, 2, 2, blush)
    }

    /** Placa de madeira com estaca (a mão do fantasma fica em x = 4..6), [width]×20; a fala vai em texto por cima. */
    fun sign(width: Int = 36): PixelCanvas = PixelCanvas(width, 20).apply {
        val edge = px(0x5E3E24); val wood = px(0x8A6440); val woodHi = px(0xA98056)
        // estaca
        rect(4, 12, 3, 8, wood); vline(4, 12, 19, edge); vline(6, 12, 19, edge); vline(5, 12, 19, woodHi)
        // tábua
        rect(1, 1, width - 2, 11, px(0xF4E2B8))
        hline(1, width - 2, 1, px(0xFFF2D2)); hline(1, width - 2, 2, px(0xFBEBC8))
        hline(1, width - 2, 10, px(0xE8CF96)); hline(1, width - 2, 11, px(0xD9BC80))
        rect(0, 0, width, 1, edge); rect(0, 12, width, 1, edge)
        vline(0, 0, 12, edge); vline(width - 1, 0, 12, edge)
        // pregos nos quatro cantos
        for (x in intArrayOf(2, width - 3)) for (y in intArrayOf(2, 10)) this[x, y] = px(0x8A7A66)
    }

    /** Flor amarela da chuva de flores, 7×7. */
    fun yellowFlower(): PixelCanvas = PixelCanvas(7, 7).apply {
        sprite(0, 0, listOf(
            "..kkk..",
            ".kYyYk.",
            "kYykyYk",
            "kykokyk",
            "kYykyYk",
            ".kYyYk.",
            "..kkk..",
        ), pal)
    }

    /** Sino da vergonha, 18×20. */
    fun bell(): PixelCanvas = PixelCanvas(18, 20).apply {
        sprite(0, 0, listOf(
            "........kk........",
            ".......kNNk.......",
            ".......kkkk.......",
            "......kLLBBk......",
            ".....kLLLBBBk.....",
            ".....kLLBBBBk.....",
            "....kLLLBBBBBk....",
            "....kLLBBBBBBk....",
            "....kLLBBBBBBk....",
            "...kLLLBBBBBBBk...",
            "...kLLBBBBBBBDk...",
            "..kLLLBBBBBBBBDk..",
            "..kLLBBBBBBBBBDk..",
            ".kLLBBBBBBBBBBBDk.",
            ".kkkkkkkkkkkkkkkk.",
            "kDDDDDDDDDDDDDDDDk",
            ".kkkkkkkkkkkkkkkk.",
            ".......kDDk.......",
            "........kk........",
            "..................",
        ), pal)
    }
}
