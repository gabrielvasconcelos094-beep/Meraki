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

    /** Fantasma segurando uma plaquinha (o texto vai por cima, na interface). 30×28. */
    fun ghost(): PixelCanvas = PixelCanvas(30, 28).apply {
        sprite(0, 0, listOf(
            "..........kkkkkk..............",
            "........kkWWwwwwkk............",
            ".......kWwwwwwwwwwk...........",
            "......kWwwwwwwwwwwwk..........",
            "......kwwkkwwwkkwwwk..........",
            ".....kWwwkkwwwkkwwwwk.........",
            ".....kWwwwwwwwwwwwwwk.........",
            ".....kWwwwwkkkkwwwwwk.........",
            ".....kWwwwkwwwwkwwwwk.........",
            ".....kWwwwwwwwwwwwwwk.........",
            ".....kWwwwwwwwwwwwwwkk........",
            "....kWWwwwwwwwwwwwwwwwk.......",
            "...kWWwwwwwwwwwwwwwwwwwk......",
            "...kWWWwwwwwwwwwwwwwwwwk......",
            "....kWWkWwwkWwwkWwwkwwk.......",
            ".....kk.kWk.kWk.kWk.kk........",
            "..........k...k...k...........",
        ), pal)
    }

    /** Placa de madeira com estaca, 40×16 (a fala vai em texto por cima). */
    fun sign(width: Int = 44): PixelCanvas = PixelCanvas(width, 18).apply {
        rect(1, 1, width - 2, 11, px(0xF4E2B8))
        hline(1, width - 2, 11, px(0xE8CF96)); hline(1, width - 2, 1, px(0xFFF2D2))
        rect(0, 0, width, 1, px(0x6B4A2E)); rect(0, 12, width, 1, px(0x6B4A2E))
        vline(0, 0, 12, px(0x6B4A2E)); vline(width - 1, 0, 12, px(0x6B4A2E))
        rect(width / 2 - 1, 13, 3, 5, px(0x8A6440)); vline(width / 2 - 1, 13, 17, px(0x6B4A2E))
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
