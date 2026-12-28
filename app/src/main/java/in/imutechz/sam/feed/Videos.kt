package `in`.imutechz.sam.feed

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import `in`.imutechz.sam.core.J
import `in`.imutechz.sam.core.Me
import `in`.imutechz.sam.core.Net
import `in`.imutechz.sam.core.Store
import `in`.imutechz.sam.core.main
import `in`.imutechz.sam.learn.Jobs
import `in`.imutechz.sam.ui.Art
import `in`.imutechz.sam.ui.Nav
import `in`.imutechz.sam.ui.Toast
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit
import androidx.compose.runtime.derivedStateOf
import `in`.imutechz.sam.learn.Notices
import `in`.imutechz.sam.music.list
import `in`.imutechz.sam.music.str
import kotlin.random.Random

/** One video of the feed, a lesson or something saved. Same names as on the web (videos.js). [date] is "2026-12-24". */
@Serializable data class Clip(val id: String, val title: String = "", val channel: String = "", val short: Boolean = false, val role: Int? = null, val field: String? = null, val topic: String? = null, @SerialName("published") val date: String? = null, val d: Double? = null, val t: Double? = null, val revision: Boolean = false)

/** Where videos come from: the channels of the person's fields, and the ones they follow. Main thread only, like [Store]. */
object Videos {
    /** Chosen by hand, inside the app. */
    val picks: List<Clip> by lazy { J.decodeFromString(Art.asset("picks.json")) }
    var saved: List<Clip> get() = Store.json("savedVideos", emptyList()); set(v) = Store.put("savedVideos", v)
    fun isSaved(id: String) = saved.any { it.id == id }
    /** Saves a video or takes it out again, and says so. */
    fun save(v: Clip) { val on = isSaved(v.id); if (!on) Likes.learn(v, 2f); saved = if (on) saved.filter { it.id != v.id } else listOf(v.copy(revision = false)) + saved; Toast.say(if (on) "Removed from Saved" else "Saved") }

    /** What was watched, newest first. */
    val seen: List<String> get() = ids().toList().asReversed()
    fun saw(id: String) { val s = ids(); s.remove(id); s.add(id); seenLate = true; note() }
    // The ids stay in memory, the newest at the end, and are written after a while: writing the whole list at every swipe made it stutter.
    private var seenText: String? = null; private var seenIds = LinkedHashSet<String>(); private var seenLate = false; private var later: Job? = null
    private fun ids(): LinkedHashSet<String> { val t = Store["videoSeen"]; if (t !== seenText) { seenText = t; seenLate = false; seenIds = LinkedHashSet(Store.json("videoSeen", emptyList<String>()).asReversed()) }; return seenIds }
    /** Something was learned or watched: it is written within a minute. Leaving the feed or SAM writes it at once. */
    internal fun note() { if (later?.isActive != true) later = main.launch { delay(60_000); keep() } }
    /** Writes it now, before SAM may be closed. */
    internal fun keep() { later?.cancel(); later = null; ids(); if (seenLate) { seenLate = false; Store.put("videoSeen", seen.take(3000)); seenText = Store["videoSeen"] }; Likes.keep(); Past.keep() }
    /** What SAM knows about a video: its name and channel. */
    internal fun known(id: String): Clip? = (feeds.values.asSequence().flatten() + picks + saved + listOfNotNull(last)).firstOrNull { it.id == id && it.title.isNotEmpty() }
    /** The long video that was not finished; [Clip.t] is the place in seconds. */
    val last: Clip? get() = Store.json<Clip?>("lastVideo", null)
    private var placeAt = 0L
    /** Remembers the place in a long video. Give it everything VideoBox's onTime says; it writes every few seconds. */
    fun place(v: Clip, t: Double, d: Double) {
        if (t <= 1 || System.currentTimeMillis() - placeAt < 3000) return; placeAt = System.currentTimeMillis()
        if (d > 0 && t > d - 20) { if (last?.id == v.id) { Store["lastVideo"] = null; Likes.learn(v, 1f) } } else Store.put("lastVideo", Clip(v.id, v.title, v.channel, t = kotlin.math.floor(t)))
    }

    /** Videos whose owner allows them only on YouTube. */
    private val refusedText by derivedStateOf { Store["refusedVideos"] }
    private val refused: Set<String> by derivedStateOf { refusedText?.let { runCatching { J.decodeFromString<Set<String>>(it) }.getOrNull() } ?: emptySet() }
    private val badNow = HashSet<String>()
    fun isBad(id: String) = id in badNow || id in refused
    internal val badOnes: Set<String> get() = refused + badNow
    /** True for a Short that SAM knows: those are upright. */
    internal fun isShort(id: String) = feeds.values.any { l -> l.any { it.short && it.id == id } } || (picks.asSequence() + saved).any { it.short && it.id == id }
    /** [code] is YouTube's: 100, 101 and 150 stay true, others may only be a bad moment. */
    fun bad(id: String, code: Int = 0) {
        if (!Net.online) return
        badNow += id; if (code in listOf(100, 101, 150)) Store.put("refusedVideos", (refused + id).toList().takeLast(400))
        if (last?.id == id) Store["lastVideo"] = null
        version++
    }

    // ---- Channels
    internal class Source(val id: String, val name: String, val field: String?, val role: Int?, val strict: Boolean, val n: Int)
    private val table: List<Source> by lazy { (J.parseToJsonElement(Art.asset("channels.json")) as JsonArray).mapIndexed { i, x ->
        fun p(k: Int) = (x as JsonArray).getOrNull(k) as? JsonPrimitive
        Source(p(0)?.contentOrNull ?: "", p(1)?.contentOrNull ?: "", p(2)?.contentOrNull, p(3)?.intOrNull, p(4)?.booleanOrNull ?: false, i)
    } }
    /** Fields take turns, so many picks still load quickly. The channels a person follows come first. */
    private fun channels(): List<Source> {
        val k = whom + "|" + System.currentTimeMillis() / 86_400_000L; if (k != chosenFor) { chosen = choose(); chosenFor = k }; return chosen
    }
    private var chosen = emptyList<Source>(); private var chosenFor = ""
    private fun choose(): List<Source> {
        val mine = Taste.channels(); val lists = Me.fields.map { Me.allFields[it]?.channels.orEmpty() }; val all = LinkedHashSet<Int>()
        for (k in 0 until 6) for (l in lists) l.getOrNull(k)?.let { if (it in table.indices && all.size < (if (mine.isEmpty()) 24 else 12)) all += it }
        return (mine.map { Source(it, "", "you", null, false, -1) } + all.map { table[it] }).distinctBy { it.id }
    }

    private val feeds = HashMap<String, List<Clip>>()
    /** Goes up when there is something new to show. [pool] and [lessons] read it, so a composable that calls them stays fresh. */
    var version by mutableIntStateOf(0); private set
    /** Every channel has answered, or could not. */
    var loaded by mutableStateOf(false); private set
    var loading by mutableStateOf(false); private set
    /** No channel could be read and nothing was kept from before. */
    val nothing: Boolean get() { version; return loaded && channels().none { !feeds[it.id].isNullOrEmpty() } }
    internal val anyShort: Boolean get() { version; return channels().any { s -> feeds[s.id].orEmpty().any { it.short } } }
    /** The lists are so old that asking again makes sense. */
    internal val stale: Boolean get() = !loaded || forWhom != whom || System.currentTimeMillis() - last_ > 10 * 60_000L
    /** Enough has arrived to start showing. */
    val some: Boolean get() { version; return loaded || channels().let { l -> l.count { !feeds[it.id].isNullOrEmpty() } >= minOf(3, l.size) } }

    private var job: Job? = null; private var last_ = 0L; private var forWhom = ""
    private val told = LinkedHashSet<String>(); private val ears = ArrayList<(String) -> Unit>(); private val serverAsked = HashSet<Int>()
    /** Changes when the person's fields or their YouTube change. */
    internal val whom: String get() { val t = Store["me"]; if (t !== meText) { meText = t; myFields = Me.fields.joinToString(",") }; return myFields + "|" + Taste.at }
    private var meText: String? = "?"; private var myFields = ""
    /** Up to 24 channels answer one after the other. The pages hear of it four times a second at most. */
    private var telling: Job? = null
    private fun soon() { if (telling?.isActive != true) telling = main.launch { delay(250); version++ } }

    /** Loads the person's channels. [onField] is told each field whose videos have all arrived. */
    suspend fun load(force: Boolean = false, onField: (String) -> Unit = {}) {
        if (forWhom != whom) fresh()
        Cinema.ready()
        if (job == null && loaded && !force && System.currentTimeMillis() - last_ < 30 * 60_000L) return Me.fields.forEach(onField)
        val running = job
        if (running != null) told.toList().forEach(onField)
        ears += onField
        try { (running ?: begin(force)).join() } finally { ears -= onField }
    }
    private fun begin(force: Boolean): Job {
        val all = channels(); val fields = Me.fields; val here = HashSet<String>(); told.clear()
        fun tell(f: String) { if (told.add(f)) ears.toList().forEach { it(f) } }
        fun look() = fields.forEach { f -> val need = Me.allFields[f]?.channels.orEmpty().mapNotNull { table.getOrNull(it)?.id }.filter { id -> all.any { it.id == id } }; if (need.isNotEmpty() && here.containsAll(need)) tell(f) }
        val j = main.launch(start = CoroutineStart.LAZY) {
            // What was kept from last time is there at once. Then the lists are asked again when they are old.
            all.map { s -> async { s to runCatching { read(Net.kept(keyOf(s), Long.MAX_VALUE) { throw IOException() }) }.getOrNull() } }.awaitAll().forEach { (s, l) -> if (l != null) feeds.putIfAbsent(s.id, l) }
            ensureActive(); version++
            val gate = Semaphore(4); var good = false
            coroutineScope { all.forEach { s -> launch {
                val l = runCatching { read(Net.kept(keyOf(s), if (force) 10 * 60_000L else 3 * 3600_000L) { ask(s, gate, feeds[s.id].orEmpty()) }) }.getOrNull(); ensureActive()
                if (l != null) { good = true; if (feeds.put(s.id, l) != l) soon() }
                here += s.id; look()
            } } }
            // After a failure it is asked again in a minute, not at every swipe.
            last_ = if (!Net.online) 0 else System.currentTimeMillis() - (if (good) 0 else 29 * 60_000L); loaded = true; loading = false; job = null; version++; fields.forEach(::tell)
        }
        job = j; loading = true; j.start(); return j
    }
    private fun keyOf(s: Source) = "videos:" + (if (s.n < 0) "you:" else "") + s.id
    private suspend fun read(t: String): List<Clip> = withContext(Dispatchers.Default) { J.decodeFromString(t) }

    // ---- YouTube's own public lists, read by the phone (web: worker/index.js "/videos")
    private val quick by lazy { Net.http.newBuilder().callTimeout(7, TimeUnit.SECONDS).build() }
    private val dull = Regex("""(?:constable|bsf|crpf|delhi police|accountant|ssc gd|\d ?% ?off|\boff\b.*(?:course|gift)|discount|\bsale\b|offer|coupon|admission|enroll|join now|giveaway|assured|\bgifts?\b|christmas|\bbatch\b|congratulations|cracked|our (?:first|new) (?:student|office)|slot booking|free live|live class|#ad\b|merch|podcast|festive|biggest reveal|recruitment)""", RegexOption.IGNORE_CASE)
    private val useful = Regex("""math|quant|reasoning|aptitude|\bcgl\b|gate\b|computer|algorithm|network|data structure|programming|digital logic|\bsql\b|database|dbms|operating system|physics|grammar|vocab|english|geography|polity|history|current affairs|econom|science|constitution|\bgk\b|awareness|mcq|\bwhy\b|\bwhat\b|\bhow\b|index|ranking|ভারত|গণিত|বাংলা|সাধারণ জ্ঞান|ইতিহাস|ভূগোল""", RegexOption.IGNORE_CASE)
    private val tag = Regex("#\\S+")
    private val eId = Regex("<yt:videoId>([\\w-]{11})</yt:videoId>"); private val eTitle = Regex("<title>([\\s\\S]*?)</title>"); private val eDate = Regex("<published>(\\d{4}-\\d{2}-\\d{2})"); private val eName = Regex("<name>([^<]*)</name>")
    private fun clean(t: String) = t.replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&apos;", "'").replace("&#39;", "'").replace("&amp;", "&").trim().take(145)

    private suspend fun ask(s: Source, gate: Semaphore, old: List<Clip>, onlyShort: Boolean = false): String = withContext(Dispatchers.IO) {
        // Every channel has a Shorts-only list: its id with UC replaced by UUSH. UUPS is the same with the most watched ones; it hardly changes, so it is asked while there are few.
        val want = listOfNotNull("playlist_id=UUSH" + s.id.drop(2) to true, ("channel_id=" + s.id to false).takeIf { !onlyShort }, ("playlist_id=UUPS" + s.id.drop(2) to true).takeIf { old.count { it.short } < 25 })
        val lists = coroutineScope { want.map { (q, short) -> async { runCatching { gate.withPermit { list(s, q, short) } }.getOrNull() } }.awaitAll() }
        ensureActive()
        val got = if (lists.any { it != null }) lists.filterNotNull().flatten().sortedWith(compareByDescending<Clip> { it.short }.thenByDescending { it.date ?: "" }) else server(s)
        J.encodeToString((got + old).distinctBy { it.id }.take(160))
    }
    private fun list(s: Source, query: String, short: Boolean): List<Clip> {
        val xml = quick.newCall(Request.Builder().url("https://www.youtube.com/feeds/videos.xml?$query").build()).execute().use { if (!it.isSuccessful) throw IOException("${it.code}"); it.body!!.string() }
        if ("<feed" !in xml) throw IOException("empty")
        val name = s.name.ifEmpty { clean(eName.find(xml)?.groupValues?.get(1) ?: "") }
        return xml.split("<entry>").drop(1).mapNotNull { e ->
            val id = eId.find(e)?.groupValues?.get(1) ?: return@mapNotNull null; val title = clean(eTitle.find(e)?.groupValues?.get(1) ?: "")
            if (title.isEmpty() || s.n >= 0 && dull.containsMatchIn(title) || s.strict && !useful.containsMatchIn(title.replace(tag, ""))) return@mapNotNull null
            Clip(id, title, name, short || "/shorts/$id" in e, s.role, s.field, date = eDate.find(e)?.groupValues?.get(1))
        }
    }
    @Serializable private class Answer(val videos: List<Clip> = emptyList())
    /** SAM's server is asked once, and never about a channel the person follows. */
    private suspend fun server(s: Source): List<Clip> {
        if (s.n < 0 || !Net.online || !synchronized(serverAsked) { serverAsked.add(s.n) }) throw IOException("no list")
        return J.decodeFromString<Answer>(Net.get("/videos?channel=${s.n}")).videos
    }

    // ---- Channels next to the person's fields. Only their Shorts, for something new now and then, and when the person's own run out.
    private var near = emptyList<Bunch>(); private var nearJob: Job? = null; private var nearFor = ""
    private val groups: List<List<String>> by lazy { (J.parseToJsonElement(Art.asset("groups.json")) as JsonArray).map { g -> g.list("fields").map { it.str("key") } } }
    private fun neighbours(day: Long): List<Source> {
        val mine = Me.fields; val own = channels().mapTo(HashSet()) { it.id }; val dice = Random(day)
        // The exam channels are only for people who chose them. TED-Ed, TED, WIRED, Kurzgesagt and Science ABC are for everybody.
        fun of(l: List<Int>) = l.distinct().mapNotNull { table.getOrNull(it) }.filter { !it.strict && it.id !in own }.shuffled(dice)
        return (of(groups.filter { g -> g.any { it in mine } }.flatten().filter { it !in mine && it != "jobs" }.flatMap { Me.allFields[it]?.channels.orEmpty() }).take(5) + of(listOf(66, 85, 86, 10, 12))).distinctBy { it.id }.take(8)
    }
    /** Reads them once a day. Null when there is nothing to wait for. */
    internal fun widen(): Job? {
        val day = System.currentTimeMillis() / 86_400_000L; val k = "$whom|$day"; if (k == nearFor) return nearJob?.takeIf { it.isActive }; if (!Net.online) return null
        nearFor = k; nearJob?.cancel()
        return main.launch {
            val gate = Semaphore(3)
            val l = neighbours(day).map { s -> async { val key = "shorts:" + s.id
                val old = runCatching { read(Net.kept(key, Long.MAX_VALUE) { throw IOException() }) }.getOrNull().orEmpty()
                runCatching { read(Net.kept(key, 12 * 3600_000L) { ask(s, gate, old, true) }) }.getOrNull() ?: old } }.awaitAll().filter { it.isNotEmpty() }
            ensureActive(); if (l.isEmpty()) nearFor = "" else { near = l.map { Bunch(it, far = true) }; version++ }
        }.also { nearJob = it }
    }

    // ---- What to show
    /** Everything the Feed can choose from, not sorted and not checked. */
    internal fun bunches(): List<Bunch> {
        val n = Taste.all.associate { it.id to it.n }
        return channels().mapNotNull { s -> feeds[s.id]?.takeIf { it.isNotEmpty() }?.let { Bunch(it, if (s.n < 0) maxOf(1, n[s.id] ?: 1) else 0) } } + Bunch(ownPicks(true)) + near
    }
    private fun ownPicks(short: Boolean): List<Clip> { val mine = Me.fields; return picks.filter { it.short == short && (it.field ?: if (it.role == 8 && "cs" in mine) "cs" else "jobs") in mine } }
    private val okId = Regex("[\\w-]{11}")
    private var made = HashMap<Boolean, Pair<String, List<Clip>>>()
    /** What can be shown now, newest first, channels taking turns. */
    fun pool(short: Boolean): List<Clip> {
        val key = "$version|$whom|${Notices.all != null}"; made[short]?.let { if (it.first == key) return it.second }
        val live = channels().map { c -> feeds[c.id].orEmpty().filter { it.short == short } }.filter { it.isNotEmpty() }; val mix = ArrayList<Clip>()
        for (k in 0 until (live.maxOfOrNull { it.size } ?: 0)) for (l in live) l.getOrNull(k)?.let { mix += it }
        val own = ownPicks(short); val guides = if (short || "jobs" !in Me.fields) emptyList() else Jobs.all.map { Clip(Notices.guide(it), it.name, it.org + " · Role guide", role = it.i) }
        return (mix + own + guides).filter { okId.matches(it.id) && !isBad(it.id) }.distinctBy { it.id }.also { made[short] = key to it }
    }
    /** Recent full lessons of one field, its channels taking turns (Learn). */
    fun lessons(field: String, most: Int = 8): List<Clip> {
        version; val lists = Me.allFields[field]?.channels.orEmpty().mapNotNull { table.getOrNull(it) }.map { feeds[it.id].orEmpty().asSequence().filter { v -> !v.short && !isBad(v.id) }.take(most).toList() }; val out = ArrayList<Clip>()
        for (k in 0 until most) for (l in lists) l.getOrNull(k)?.let { if (out.size < most) out += it }
        return out.distinctBy { it.id }
    }
    /** After the person changed fields or connected YouTube. */
    fun fresh() { job?.cancel(); job = null; loading = false; loaded = false; last_ = 0; forWhom = whom; told.clear(); near = emptyList(); nearFor = ""; nearJob?.cancel(); Deck.clear(); version++ }
    /** Opens the Feed with this Short first, for example a saved one. */
    fun show(v: Clip) { if (forWhom != whom) fresh(); Deck.start(v); Nav.go("feed") }
}
