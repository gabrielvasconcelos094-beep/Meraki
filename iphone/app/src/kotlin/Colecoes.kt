package kotlin.collections

fun <K, V> MutableMap<K, V>.putIfAbsent(k: K, v: V): V? = this[k] ?: run { this[k] = v; null }
fun <T> Iterable<T>.shuffled(r: java.util.Random): List<T> = toMutableList().also { it.shuffle(r) }
fun <T> MutableList<T>.shuffle(r: java.util.Random) { for (i in size downTo 2) { val j = r.nextInt(i); val t = this[i - 1]; this[i - 1] = this[j]; this[j] = t } }
fun <K, V> Map<K, V>.toSortedMap(c: Comparator<in K>): Map<K, V> = entries.sortedWith { a, b -> c.compare(a.key, b.key) }.associate { it.key to it.value }
