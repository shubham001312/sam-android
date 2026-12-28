package `in`.imutechz.sam.learn

import `in`.imutechz.sam.core.J
import `in`.imutechz.sam.core.JobNews
import `in`.imutechz.sam.core.Net
import `in`.imutechz.sam.core.SITE
import `in`.imutechz.sam.core.Store
import `in`.imutechz.sam.ui.Art
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.LocalDate

/** One government job, exactly as in the web version's list. Pay is in thousands of rupees a month, 0 when unverified. [pic] is a drawable. */
data class Job(val i: Int, val name: String, val org: String, val when_: Int, val low: Int, val high: Int, val time: String, val stages: String, val about: String, val video: String, val notice: String, val seats: Int?, val marks: Int?, val pic: String) {
    val pay get() = if (low > 0) "₹$low–${high}k" else "Unverified"
    val steps get() = stages.split('→').size
}
/**
 * An official update (web: feed.json). Dates are "2026-12-23". [role] is a job's number.
 * What SAM's server found by itself (/jobnews) has an [id], a short [head] and the exams it is [on]; [at] and [tell] say when and to whom it was announced.
 */
@Serializable data class Notice(val title: String = "", val date: String = "", val event: String? = null, val eventName: String? = null, val tentative: Boolean = false, val body: String = "", val url: String = "", val role: Int? = null, val eligibility: Int? = null, val video: String? = null,
    val id: String = "", val head: String = "", val on: List<String> = emptyList(), val at: Long = 0, val tell: List<String> = emptyList()) {
    /** The exams this is about, named as in [JobNews]. */
    val about: List<String> get() = on.ifEmpty { JobNews.of(role) }.ifEmpty { if ("CGL" in title) listOf("ssc-cgl") else if ("GATE" in title) listOf("gate") else emptyList() }
}
object Jobs {
    val all: List<Job> by lazy { (J.parseToJsonElement(Art.asset("jobs.json")) as JsonArray).mapIndexed { i, x ->
        val o = x.jsonObject; val r = o["r"] as JsonArray
        fun s(k: Int) = (r.getOrNull(k) as? JsonPrimitive)?.contentOrNull ?: ""
        fun n(k: Int) = (r.getOrNull(k) as? JsonPrimitive)?.doubleOrNull?.toInt()
        Job(i, s(0), s(1), n(2) ?: 0, n(3) ?: 0, n(4) ?: 0, s(5), s(6), s(7), s(8), s(9), n(10), n(11), o["pic"]!!.jsonPrimitive.content)
    } }
    /** Bookmarked jobs, "examFav". */
    var saved: List<Int> get() = Store.json("examFav", emptyList()); set(v) = Store.put("examFav", v)
    fun star(i: Int) { saved = if (i in saved) saved - i else saved + i }
    private const val FEED = "$SITE/screens/feed.json.bin"; private const val NEWS = "$SITE/jobnews"
    /** A list from the site, or null when it can't be reached. The last copy stays on the phone. Read away from the screen's thread. */
    private suspend fun ask(url: String, age: Long, load: suspend () -> String = { Net.text(url) }): List<Notice>? = try {
        val t = Net.kept(url, age, { it.trimStart().startsWith("[") }, load); withContext(Dispatchers.Default) { J.decodeFromString<List<Notice>>(t) }
    } catch (e: CancellationException) { throw e } catch (e: Exception) { null }
    /** What SAM's server found on the official pages, newest first. The same list for everybody. */
    suspend fun news(age: Long = 30 * 60_000L): List<Notice>? = ask(NEWS, age)
    private suspend fun had(url: String) = ask(url, Long.MAX_VALUE) { throw IOException("not kept") }
    private suspend fun written(): List<Notice> = had(FEED) ?: withContext(Dispatchers.IO) { J.decodeFromString(Art.asset("notices.json")) }
    /** Both lists as one: what fits this person and is not old comes first, then the newest. The same thing from both is shown once, with the longer text. */
    private fun join(written: List<Notice>, found: List<Notice>): List<Notice> =
        order(written + found.filter { n -> written.none { it.date == n.date && it.about.any(n.on::contains) } }, JobNews.mine())
    fun order(l: List<Notice>, mine: Set<String>): List<Notice> { val old = LocalDate.now().minusDays(60).toString()
        return l.sortedWith(compareByDescending<Notice> { it.date > old && it.about.any(mine::contains) }.thenByDescending { it.date }) }
    /** The newest notices, or null when nothing can be reached. */
    suspend fun fresh(): List<Notice>? { val a = ask(FEED, 6 * 3600_000L); val b = news(); return if (a == null && b == null) null else join(a ?: written(), b.orEmpty()) }
    /** What is on the phone already, without asking the internet: the last copies from the site, or the ones inside the app. */
    suspend fun kept(): List<Notice> = join(written(), had(NEWS).orEmpty())
    /** For the chat, which reads only a few: those with a day still to come first, then the newest. What is on the phone; the caller may ask for newer ones meanwhile. */
    suspend fun notices(): List<Notice> { val today = LocalDate.now().toString(); return kept().sortedByDescending { (it.event ?: "") >= today } }
}
