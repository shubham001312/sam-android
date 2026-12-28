package `in`.imutechz.sam.feed

import java.time.LocalDate
import kotlin.math.abs
import kotlin.random.Random

/** The Shorts of one channel. [watched]: how much it is watched on the person's YouTube, 0 when they don't follow it. [far]: a channel next to their fields. */
internal class Bunch(val clips: List<Clip>, val watched: Int = 0, val far: Boolean = false)
/** What SAM learned: channels and words with a number, above 0 for liked. Never changed after it was made, so any thread can read it. */
internal class Liking(val who: Map<String, Float> = emptyMap(), val what: Map<String, Float> = emptyMap())

/**
 * Chooses the next Shorts. The best ones for this person come first, no channel comes twice in a short time,
 * and about every sixth is from a channel they don't know yet. Slow enough to stay away from the main thread.
 */
internal object Mix {
    private class One(val clip: Clip, val who: String, val score: Float, val far: Boolean)

    /** [skip]: ids that must not come. [before]: the channels just shown, the last one at the end. [place]: how many Shorts came before. [tongues]: null when the person never chose languages. */
    fun next(from: List<Bunch>, likes: Liking, skip: Set<String>, before: List<String>, place: Int, many: Int, tongues: Set<String>?, job: Boolean, today: Long, dice: Random): List<Clip> {
        fun all(anyTongue: Boolean): List<One> {
            val ids = HashSet<String>(); val names = HashSet<String>(); val out = ArrayList<One>()
            for (b in from) for (v in b.clips) {
                if (!v.short || v.id in skip || !okId.matches(v.id) || !anyTongue && b.watched == 0 && !speaks(v, tongues)) continue
                // The same video, or one that was put up again under the same name.
                if (!ids.add(v.id) || !names.add(v.channel + bare(v))) continue
                out += One(v, v.channel, score(v, b, likes, job, today) + dice.nextFloat() * .9f, b.far)
            }
            return out
        }
        val rows = all(false).ifEmpty { all(true) }.groupBy { it.who }.mapValues { (_, l) -> ArrayDeque(l.sortedByDescending { it.score }) }
        val past = ArrayList(before.takeLast(12)); val out = ArrayList<Clip>()
        while (out.size < many) {
            val open = rows.filterValues { it.isNotEmpty() }; if (open.isEmpty()) break
            val new = (place + out.size) % 6 == 5
            // A channel that is skipped again and again gets one chance in twelve.
            val fair = open.filterKeys { (likes.who[it] ?: 0f) > -2.5f || it !in past.takeLast(12) }.ifEmpty { open }
            val wanted = fair.filter { (who, l) -> if (new) l.first().far || who !in likes.who else !l.first().far }.ifEmpty { fair }
            // Two or three others between two Shorts of one channel, as long as there are enough channels.
            var pick: String? = null; var gap = minOf(if (wanted.size > 6) 3 else 2, wanted.size - 1)
            while (pick == null) { val near = past.takeLast(gap); pick = wanted.keys.filter { it !in near }.maxByOrNull { who -> wanted.getValue(who).first().score - .8f * past.takeLast(12).count { it == who } }; gap-- }
            out += rows.getValue(pick).removeFirst().clip; past += pick
        }
        return out
    }

    private fun score(v: Clip, b: Bunch, likes: Liking, job: Boolean, today: Long): Float {
        val w = likes.who[v.channel] ?: 0f; var s = 3 * w / (abs(w) + 3)
        if (likes.what.isNotEmpty()) { var n = 0f; for (x in words(v)) n += likes.what[x] ?: 0f; s += n.coerceIn(-1.5f, 1.5f); v.field?.let { s += (likes.what["@$it"] ?: 0f).coerceIn(-1f, 1f) } }
        s += when { b.watched >= 10 -> 1.5f; b.watched >= 3 -> 1f; b.watched > 0 -> .6f; else -> 0f }
        if (job && v.field == "jobs") s += .4f
        val age = v.date?.let { runCatching { today - LocalDate.parse(it).toEpochDay() }.getOrNull() }
        s += when { age == null || age > 365 -> 0f; age <= 2 -> 1.2f; age <= 7 -> .9f; age <= 30 -> .5f; else -> .2f }
        return if (b.far) s - .5f else s
    }

    private val okId = Regex("[\\w-]{11}"); private val tag = Regex("#\\S+"); private val word = Regex("[\\p{L}\\p{M}]{4,}")
    private val common = setOf("this", "that", "with", "from", "your", "what", "when", "have", "about", "will", "does", "just", "every", "into", "they", "these", "their", "there", "more", "most", "best", "video", "videos", "short", "shorts", "ytshorts", "youtube", "youtubeshorts", "viral", "trending", "trendingshorts", "shortvideo", "shortsfeed", "part", "live", "like", "subscribe", "india", "indian", "explained", "learn", "know", "facts", "tips", "class", "important", "question", "questions", "exam", "exams")
    /** The words of a title that say what it is about. */
    fun words(v: Clip): List<String> = word.findAll(v.title.lowercase()).map { it.value }.filter { it !in common }.distinct().take(8).toList()
    private fun bare(v: Clip): String = v.title.replace(tag, "").lowercase().filter { it.isLetterOrDigit() }.let { if (it.length < 12) v.id else it }

    // ---- Languages. English is fine for everybody; the others only for people who chose them.
    private val called = mapOf("bengali" to "bangla", "bangla" to "bangla", "hindi" to "hindi", "punjabi" to "punjabi", "tamil" to "tamil", "telugu" to "telugu")
    private const val NAMES = "bengali|bangla|hindi|punjabi|tamil|telugu|malayalam|kannada|marathi|gujarati|urdu|odia|nepali|assamese|sinhala|arabic|spanish|indonesia"
    private val inName = Regex("\\b($NAMES)\\b", RegexOption.IGNORE_CASE); private val inTitle = Regex("(?:#|\\bin )($NAMES)\\b", RegexOption.IGNORE_CASE)
    private fun letters(t: String): String? {
        var all = 0; val n = HashMap<String, Int>()
        for (c in t) if (c.isLetter()) { all++; val x = when (c.code) { in 0..0x36F -> continue; in 0x1E00..0x1EFF -> continue; in 0x900..0x97F -> "hindi"; in 0x980..0x9FF -> "bangla"; in 0xA00..0xA7F -> "punjabi"; in 0xB80..0xBFF -> "tamil"; in 0xC00..0xC7F -> "telugu"; else -> "other" }; n[x] = (n[x] ?: 0) + 1 }
        return n.maxByOrNull { it.value }?.takeIf { it.value >= 3 && it.value * 4 >= all }?.key
    }
    fun speaks(v: Clip, tongues: Set<String>?): Boolean {
        fun ok(x: String?) = x == null || if (tongues == null) x != "other" else x in tongues
        val said = inTitle.find(v.title) ?: inName.find(v.channel)
        return ok(letters(v.title.replace(tag, ""))) && ok(said?.let { called[it.groupValues[1].lowercase()] ?: "other" })
    }
}
