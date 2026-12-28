package `in`.imutechz.sam.feed

import `in`.imutechz.sam.core.Store
import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.pow

/** One Short while it is on screen: how long it really played. */
internal class Watch(val clip: Clip) {
    private var at = -1.0; private var secs = 0.0; private var length = 0.0; private var rounds = 0
    /** The person swiped to another one. Leaving the page is no opinion. */
    var left = false
    fun hear(t: Double?, d: Double?) { if (d != null) length = d; if (t != null) { if (at >= 0 && t - at in 0.0..3.0) secs += t - at; at = t } }
    fun round() { rounds++; at = 0.0 }
    /** It was really watched, not only swiped past. */
    val real get() = secs >= 2 || rounds > 0
    /** How much it was liked, or null when it never really played. */
    fun worth(): Float? {
        if (secs < .3 && rounds == 0) return null; val part = if (length > 1) secs / length else 0.0
        return when { rounds >= 2 -> 1.5f; rounds == 1 || part >= .9 -> 1f; part >= .5 -> .4f; left && secs < 3 && part < .3 -> -1f; left && length > 1 && part < .25 -> -.4f; else -> .1f }
    }
}

/** What the person watches to the end and what they skip. It goes only to the person's own account copy, and fades slowly, so new tastes win. */
internal object Likes {
    @Serializable private class Raw(val day: Long = 0, val who: Map<String, Float> = emptyMap(), val what: Map<String, Float> = emptyMap())
    private const val KEY = "feedTaste"
    private var text: String? = null; private var day = 0L; private var changed = false
    private val who = HashMap<String, Float>(); private val what = HashMap<String, Float>()

    private fun today() = System.currentTimeMillis() / 86_400_000L
    private fun read() {
        val t = Store[KEY]
        // Another account, or everything was erased.
        if (t !== text) { text = t; val r = Store.json(KEY, Raw()); who.clear(); what.clear(); who += r.who; what += r.what; day = r.day; changed = false }
        val days = today() - day; if (days <= 0) return; day = today(); if (who.isEmpty() && what.isEmpty()) return
        val k = .97.pow(days.toDouble().coerceAtMost(365.0)).toFloat()
        for (m in listOf(who, what)) { m.entries.forEach { it.setValue(it.value * k) }; m.values.removeAll { abs(it) < .05f } }
    }
    val now: Liking get() { read(); return Liking(HashMap(who), HashMap(what)) }

    fun learn(w: Watch) { if (w.real) Past.saw(w.clip); learn(w.clip, w.worth() ?: return) }
    fun learn(v: Clip, x: Float) {
        read(); if (v.channel.isNotEmpty()) who[v.channel] = ((who[v.channel] ?: 0f) + x).coerceIn(-8f, 12f)
        if (abs(x) > .2f) { Mix.words(v).forEach { what[it] = ((what[it] ?: 0f) + x * .3f).coerceIn(-3f, 4f) }; v.field?.let { what["@$it"] = ((what["@$it"] ?: 0f) + x * .15f).coerceIn(-2f, 3f) } }
        changed = true; Videos.note()
    }
    private fun few(m: Map<String, Float>, n: Int) = if (m.size <= n) m else m.entries.sortedByDescending { abs(it.value) }.take(n).associate { it.key to it.value }
    fun keep() { read(); if (!changed) return; changed = false; Store.put(KEY, Raw(day, few(who, 150), few(what, 200))); text = Store[KEY] }
}
