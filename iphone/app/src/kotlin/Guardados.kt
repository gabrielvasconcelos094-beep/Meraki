package app.meraki.ui.art

/** Como o LinkedHashMap do Java em ordem de uso, com o corte do mais antigo; o do Kotlin/JS não tem essas duas coisas. */
abstract class LinkedHashMap<K, V>(n: Int, f: Float, usado: Boolean, private val m: MutableMap<K, V> = mutableMapOf()) : MutableMap<K, V> by m {
    protected open fun removeEldestEntry(eldest: MutableMap.MutableEntry<K, V>?): Boolean = false
    override fun get(key: K): V? = m[key]?.also { m.remove(key); m[key] = it }
    override fun put(key: K, value: V): V? { val v = m.remove(key); m[key] = value; if (removeEldestEntry(null)) m.remove(m.keys.first()); return v }
}
