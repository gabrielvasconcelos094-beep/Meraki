@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
package kotlin

import kotlin.js.js

// O que no Android vem de java.lang, já importado em todo arquivo. Compila com -Xallow-kotlin-package.
private fun relogio(): Double = js("performance.now()")
object System { fun currentTimeMillis(): Long = java.time.Instant.now().toEpochMilli(); fun nanoTime(): Long = (relogio() * 1_000_000).toLong() }
class OutOfMemoryError : Error()
annotation class Synchronized
annotation class Volatile
object Math {
    const val PI = kotlin.math.PI
    fun floorMod(a: Int, b: Int) = a.mod(b); fun floorMod(a: Long, b: Long) = a.mod(b); fun floorMod(a: Long, b: Int) = a.mod(b.toLong()).toInt()
    fun floorDiv(a: Int, b: Int) = a.floorDiv(b); fun floorDiv(a: Long, b: Long) = a.floorDiv(b)
    fun toRadians(d: Double) = d / 180.0 * PI; fun toDegrees(d: Double) = d * 180.0 / PI
    fun sin(d: Double) = kotlin.math.sin(d); fun cos(d: Double) = kotlin.math.cos(d); fun sqrt(d: Double) = kotlin.math.sqrt(d); fun atan2(a: Double, b: Double) = kotlin.math.atan2(a, b); fun hypot(a: Double, b: Double) = kotlin.math.hypot(a, b)
    fun abs(d: Double) = kotlin.math.abs(d); fun abs(d: Int) = kotlin.math.abs(d); fun max(a: Int, b: Int) = maxOf(a, b); fun min(a: Int, b: Int) = minOf(a, b)
    fun round(f: Float): Int = kotlin.math.floor(f + 0.5f).toInt(); fun round(d: Double): Long = kotlin.math.floor(d + 0.5).toLong()
    fun ceil(d: Double) = kotlin.math.ceil(d); fun floor(d: Double) = kotlin.math.floor(d); fun floor(f: Float) = kotlin.math.floor(f)
}
