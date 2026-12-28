package `in`.imutechz.sam.core

import android.content.Context
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.google.firebase.messaging.FirebaseMessaging
import `in`.imutechz.sam.learn.Courses
import `in`.imutechz.sam.learn.Jobs
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Job news for the right people. SAM's server sends each notice to the topic of its exam (app/cloud/jobs.js), and the phone
 * joins the topics that fit what the person saved, so the server never learns who saved what.
 * Kept in "news": jobWant is what this phone wants and since when, jobAsked what Google was told (+ joined, ? asked, - leaving).
 */
object JobNews {
    /** Topics by job number (assets/jobs.json). AAI (7) has none: its site can't be read by a program. */
    private val exams = mapOf(0 to listOf("ssc-cgl"), 1 to listOf("rrb-sc"), 2 to listOf("ssc-cgl"), 3 to listOf("ssc-cgl"), 4 to listOf("csir-case"), 5 to listOf("rpf-si"), 6 to listOf("ssc-cgl"), 8 to listOf("cris", "gate"), 9 to listOf("wbp-si"))
    private val byField = listOf("cs", "ai").associateWith { listOf("gate", "cris") } + listOf("electric", "mech", "civil").associateWith { listOf("gate") } +
        listOf("society", "history", "law").associateWith { listOf("wbpsc") } + mapOf("commerce" to listOf("ibps"), "army" to listOf("rpf-si", "wbp-si"))
    fun of(job: Int?): List<String> = exams[job].orEmpty()
    /** A saved job brings its own exam. Who wants a government job also hears of new recruitments, and of the exams of their fields. Everybody else: nothing. */
    fun topics(jobs: Collection<Int>, goals: List<String>, fields: List<String>): Set<String> =
        jobs.flatMapTo(sortedSetOf()) { of(it) }.apply { if ("job" in goals || "jobs" in fields) { add("new"); fields.forEach { addAll(byField[it].orEmpty()) } } }
    /** What this person cares about, also when notices are off. */
    fun mine(): Set<String> { val me = Me.now ?: return emptySet(); return topics(Jobs.saved + Courses.plans.keys, me.goals, me.fields) }

    private val names = setOf("examFav", "coursesV1", "me", "jobNotes"); private var soon: Job? = null; private var begun = false
    fun start(c: Context) {
        if (begun) return; begun = true; val app = c.applicationContext
        Store.watchers += { k -> if (k in names) { soon?.cancel(); soon = main.launch { delay(1500); follow(app) } } }
        // Notifications may have been switched meanwhile, in the phone's settings or in Android's own question over SAM.
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver { override fun onResume(owner: LifecycleOwner) { main.launch { follow(app) } } })
    }
    private fun read(c: Context, key: String) = c.getSharedPreferences("news", 0).getString(key, "").orEmpty().split(" ").filter { ":" in it }.associate { it.substringBefore(":") to it.substringAfter(":") }
    private fun write(c: Context, key: String, m: Map<String, String>) = c.getSharedPreferences("news", 0).edit().putString(key, m.entries.joinToString(" ") { "${it.key}:${it.value}" }).apply()
    /** The topics this phone wants, and since when. */
    fun since(c: Context): Map<String, Long> = read(c, "jobWant").mapValues { it.value.toLongOrNull() ?: 0L }
    /** Main thread only. Google is asked only for what is different from before. */
    private fun follow(c: Context) {
        val want = if (Store["jobNotes"] == "off" || !NotificationManagerCompat.from(c).areNotificationsEnabled()) emptySet() else mine()
        val had = since(c); if (had.keys != want) write(c, "jobWant", want.associateWith { "${had[it] ?: System.currentTimeMillis()}" })
        if (!Push.on) return
        val asked = read(c, "jobAsked"); val join = want.filter { asked[it] != "+" }; val leave = asked.keys.filter { it !in want }; if (join.isEmpty() && leave.isEmpty()) return
        write(c, "jobAsked", asked + join.associateWith { "?" } + leave.associateWith { "-" })
        fun done(t: String, was: String, now: String?) { val m = read(c, "jobAsked"); if (m[t] == was) write(c, "jobAsked", if (now == null) m - t else m + (t to now)) }
        runCatching { val g = FirebaseMessaging.getInstance()
            join.forEach { t -> g.subscribeToTopic("job-$t").addOnSuccessListener { done(t, "?", "+") } }; leave.forEach { t -> g.unsubscribeFromTopic("job-$t").addOnSuccessListener { done(t, "-", null) } } }
    }
    /** Google gave this phone a new address: it knows no topics yet. */
    internal fun again(c: Context) { write(c, "jobAsked", emptyMap()); follow(c) }

    /** The same news without push: one public list for everybody, and the phone itself picks what fits. */
    internal suspend fun look(c: Context) {
        val want = since(c); if (want.isEmpty()) return; val now = System.currentTimeMillis(); val seen = c.getSharedPreferences("news", 0).getString("seen", "")!!.split(" ")
        Jobs.news()?.filter { n -> n.id !in seen && n.at > now - 4 * 86400_000L && n.tell.any { t -> (want[t] ?: Long.MAX_VALUE) < n.at } }?.sortedByDescending { it.at }?.take(3)?.reversed()?.forEach { News.show(c, it.id, it.head, it.title, it.url) }
    }
}
