package app.meraki.designsystem

import kotlin.math.*
object Math { const val PI = kotlin.math.PI
 fun floorMod(a: Int, b: Int) = a.mod(b); fun floorMod(a: Long, b: Long) = a.mod(b); fun floorMod(a: Long, b: Int) = a.mod(b.toLong()).toInt()
 fun floorDiv(a: Int, b: Int) = a.floorDiv(b)
 fun toRadians(d: Double) = d / 180.0 * kotlin.math.PI; fun toDegrees(d: Double) = d * 180.0 / kotlin.math.PI
 fun sin(d: Double) = kotlin.math.sin(d); fun cos(d: Double) = kotlin.math.cos(d); fun sqrt(d: Double) = kotlin.math.sqrt(d); fun abs(d: Double) = kotlin.math.abs(d); fun abs(d: Int) = kotlin.math.abs(d); fun max(a: Int, b: Int) = maxOf(a, b); fun min(a: Int, b: Int) = minOf(a, b)
 fun round(f: Float): Int = floor(f + 0.5f).toInt(); fun round(d: Double): Long = floor(d + 0.5).toLong(); fun ceil(d: Double) = kotlin.math.ceil(d); fun floor(d: Double) = kotlin.math.floor(d); fun floor(f: Float) = kotlin.math.floor(f); fun hypot(a: Double, b: Double) = kotlin.math.hypot(a, b); fun atan2(a: Double, b: Double) = kotlin.math.atan2(a, b) }
@Target(AnnotationTarget.PROPERTY, AnnotationTarget.FIELD) annotation class Volatile
fun <K, V> MutableMap<K, V>.putIfAbsent(k: K, v: V): V? = this[k] ?: run { this[k] = v; null }
fun <T> Iterable<T>.shuffled(r: java.util.Random): List<T> { val l = toMutableList(); for (i in l.size downTo 2) { val j = r.nextInt(i); val t = l[i - 1]; l[i - 1] = l[j]; l[j] = t }; return l }
fun <T> MutableList<T>.shuffle(r: java.util.Random) { for (i in size downTo 2) { val j = r.nextInt(i); val t = this[i - 1]; this[i - 1] = this[j]; this[j] = t } }
