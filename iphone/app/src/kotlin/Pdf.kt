package app.meraki.web

import android.graphics.Bitmap

/** Um PDF de uma página com a imagem ocupando a folha toda ([w] × [h] em pontos). */
fun pdfDeImagem(b: Bitmap, w: Float, h: Float): ByteArray {
    val jpg = b.jpeg(92)
    val desenho = "q $w 0 0 $h 0 0 cm /F Do Q"
    val partes = ArrayList<ByteArray>(); var tamanho = 0; val onde = IntArray(6)
    fun por(x: ByteArray) { partes += x; tamanho += x.size }
    fun por(s: String) = por(s.encodeToByteArray())
    fun obj(n: Int, s: String) { onde[n] = tamanho; por("$n 0 obj\n$s\nendobj\n") }
    por("%PDF-1.4\n")
    obj(1, "<</Type/Catalog/Pages 2 0 R>>")
    obj(2, "<</Type/Pages/Kids[3 0 R]/Count 1>>")
    obj(3, "<</Type/Page/Parent 2 0 R/MediaBox[0 0 $w $h]/Resources<</XObject<</F 4 0 R>>>>/Contents 5 0 R>>")
    onde[4] = tamanho
    por("4 0 obj\n<</Type/XObject/Subtype/Image/Width ${b.width}/Height ${b.height}/ColorSpace/DeviceRGB/BitsPerComponent 8/Filter/DCTDecode/Length ${jpg.size}>>\nstream\n")
    por(jpg); por("\nendstream\nendobj\n")
    obj(5, "<</Length ${desenho.length}>>\nstream\n$desenho\nendstream")
    val tabela = tamanho
    por("xref\n0 6\n0000000000 65535 f \n" + (1..5).joinToString("") { onde[it].toString().padStart(10, '0') + " 00000 n \n" })
    por("trailer\n<</Size 6/Root 1 0 R>>\nstartxref\n$tabela\n%%EOF\n")
    val r = ByteArray(tamanho); var i = 0
    partes.forEach { it.copyInto(r, i); i += it.size }
    return r
}
