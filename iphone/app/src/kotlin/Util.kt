package java.util
/** O mesmo gerador do Java, bit a bit: as plantas precisam sair iguais. */
class Random(seed: Long) {
    private var s = (seed xor 0x5DEECE66DL) and ((1L shl 48) - 1)
    private var g = Double.NaN
    private fun next(bits: Int): Int { s = (s * 0x5DEECE66DL + 0xBL) and ((1L shl 48) - 1); return (s ushr (48 - bits)).toInt() }
    fun nextInt() = next(32)
    fun nextInt(b: Int): Int { require(b > 0); var r = next(31); val m = b - 1
        if (b and m == 0) return ((b.toLong() * r) shr 31).toInt()
        var u = r; while (true) { r = u % b; if (u - r + m >= 0) return r; u = next(31) } }
    fun nextLong() = (next(32).toLong() shl 32) + next(32)
    fun nextFloat() = next(24) / (1 shl 24).toFloat()
    fun nextDouble() = ((next(26).toLong() shl 27) + next(27)) * (1.0 / (1L shl 53))
    fun nextBoolean() = next(1) != 0
}
class Locale private constructor(val tag: String) { companion object { fun forLanguageTag(t: String) = Locale(t); val ROOT = Locale("") } }
class UUID private constructor(private val s: String) { override fun toString() = s
    companion object { @OptIn(kotlin.uuid.ExperimentalUuidApi::class) fun randomUUID() = UUID(kotlin.uuid.Uuid.random().toString()) } }
