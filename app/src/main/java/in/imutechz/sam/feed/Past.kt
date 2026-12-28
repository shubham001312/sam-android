package `in`.imutechz.sam.feed

import `in`.imutechz.sam.core.Store
import kotlinx.serialization.Serializable

/** One watched video. [at]: when, in milliseconds. [t] and [d]: the place in a long one that isn't finished, and its length, in seconds. */
@Serializable data class Seen(val id: String, val title: String = "", val channel: String = "", val short: Boolean = false, val at: Long = 0, val t: Double? = null, val d: Double? = null)

/**
 * What was watched, newest first ("watched" in [Store]). It remembers itself what was taken out ([gone], when) and when everything was cleared,
 * so the lists of two phones can be joined in any order and as often as wanted.
 */
@Serializable data class WatchLog(val list: List<Seen> = emptyList(), val gone: Map<String, Long> = emptyMap(), val cleared: Long = 0) {
    private fun over(id: String) = maxOf(cleared, gone[id] ?: 0)
    private fun best(l: List<Seen>) = l.sortedByDescending { it.at }.take(300)
    /** A video watched again moves to the top and keeps its place. After a phone with a wrong clock cleared the list, new ones still stay. */
    fun saw(v: Seen): WatchLog {
        val old = list.firstOrNull { it.id == v.id }
        return copy(list = best(listOf(v.copy(title = v.title.ifEmpty { old?.title.orEmpty() }, channel = v.channel.ifEmpty { old?.channel.orEmpty() }, at = maxOf(v.at, over(v.id) + 1), t = v.t ?: old?.t, d = v.d ?: old?.d)) + list.filter { it.id != v.id }))
    }
    fun without(id: String, now: Long) = copy(list = list.filter { it.id != id }, gone = few(gone + (id to maxOf(now, list.firstOrNull { it.id == id }?.at ?: 0))))
    fun clear(now: Long) = WatchLog(cleared = maxOf(now, cleared, list.maxOfOrNull { it.at } ?: 0))
    fun with(o: WatchLog): WatchLog {
        val c = maxOf(cleared, o.cleared); val g = few((gone.keys + o.gone.keys).associateWith { maxOf(gone[it] ?: 0, o.gone[it] ?: 0) }.filterValues { it > c })
        val l = (list + o.list).filter { it.id.isNotEmpty() }.groupBy { it.id }.map { (_, two) -> val a = two.maxWith(compareBy({ it.at }, { it.t ?: 0.0 })); a.copy(title = a.title.ifEmpty { two.maxOf { it.title } }, channel = a.channel.ifEmpty { two.maxOf { it.channel } }) }
        return WatchLog(best(l.filter { it.at > maxOf(c, g[it.id] ?: 0) }), g, c)
    }
    private fun few(m: Map<String, Long>) = if (m.size <= 100) m else m.entries.sortedByDescending { it.value }.take(100).associate { it.toPair() }
}

/** The watch history of this phone. It stays in memory and is written now and then, not at every swipe. Main thread only, like [Store]. */
internal object Past {
    private const val KEY = "watched"
    private var text: String? = "?"; private var log = WatchLog(); private var late = false; private var wrote = 0L
    private fun read() { val t = Store[KEY]; if (t !== text) { text = t; log = Store.json(KEY, WatchLog()); late = false } }
    private fun set(l: WatchLog) { log = l; late = true }
    val saved: List<Seen> get() = Store.json(KEY, WatchLog()).list

    fun saw(v: Clip) { read(); set(log.saw(Seen(v.id, v.title.take(120), v.channel.take(60), v.short, System.currentTimeMillis()))); Videos.note() }
    /** The place in a long video, about once a second. One that was just taken out of the list doesn't come back. */
    fun place(id: String, t: Double, d: Double) {
        if (t <= 1) return; read(); val x = log.list.firstOrNull { it.id == id } ?: return; val now = System.currentTimeMillis()
        set(log.saw(x.copy(at = now)).let { l -> l.copy(list = l.list.map { if (it.id != id) it else it.copy(t = if (d > 0 && t > d - 20) null else kotlin.math.floor(t), d = d.takeIf { it > 0 }?.let { s -> kotlin.math.floor(s) }) }) })
        if (now - wrote > 30_000) keep()
    }
    /** Where a video was left. */
    fun placeOf(id: String): Double? { read(); return log.list.firstOrNull { it.id == id }?.t }
    // Home doesn't go on offering a video that was taken out.
    fun remove(id: String) { read(); set(log.without(id, System.currentTimeMillis())); keep(); if (Videos.last?.id == id) Store["lastVideo"] = null }
    fun clear() { read(); set(log.clear(System.currentTimeMillis())); keep(); Store["lastVideo"] = null }
    fun keep() { read(); if (!late) return; late = false; wrote = System.currentTimeMillis(); Store.put(KEY, log); text = Store[KEY] }
}
