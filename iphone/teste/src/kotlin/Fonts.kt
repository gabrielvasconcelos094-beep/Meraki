package androidx.compose.ui.text.font
class FontRes(val name: String) { var bytes: ByteArray? = null }
fun Font(r: FontRes, weight: FontWeight): Font = androidx.compose.ui.text.platform.Font(r.name + weight.weight, r.bytes!!, weight)
