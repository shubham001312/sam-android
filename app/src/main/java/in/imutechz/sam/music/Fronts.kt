package `in`.imutechz.sam.music

import `in`.imutechz.sam.core.J
import `in`.imutechz.sam.core.Item
import `in`.imutechz.sam.core.main
import `in`.imutechz.sam.ui.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import `in`.imutechz.sam.core.Net
import `in`.imutechz.sam.core.Store
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable

/** The moods the logo goes through, and how SAM says them. */
private val feels = mapOf("Chill" to "Chill songs", "Party" to "Party songs", "Romance" to "Romantic songs", "Workout" to "Workout songs", "Feel good" to "Feel-good songs", "Energize" to "Songs full of energy", "Sad" to "Sad songs", "Focus" to "Songs to focus")
/** [n] songs of one mood, in the person's languages when there are lists for them, and by their taste. */
private suspend fun moodFor(mood: String, n: Int, langs: List<String>, shown: Set<String>, not: List<Item>): List<Item> = coroutineScope {
    val page = Tunes.browse(MOODS).sections.flatMap { it.items }.firstOrNull { it.title == mood } ?: return@coroutineScope emptyList()
    val lists = Tunes.browse(page.id, page.params).sections.flatMap { it.items }.filter { it.t == "list" }.distinctBy { it.id }
    val words = langs.flatMap { listOfNotNull(tongues[it]?.name, genreWord[it]) } + if ("hindi" in langs) listOf("Bollywood", "Desi", "Indian") else emptyList()
    val (own, rest) = lists.partition { l -> words.any { l.title.contains(it, true) || l.by.contains(it, true) } }
    val hits = (own.shuffled() + rest.shuffled()).take(4).map { async { withTimeoutOrNull(12_000) { runCatching { Tunes.browse(it.id).songs }.getOrNull() } ?: emptyList() } }.awaitAll()
    val likes = likesNow(); withContext(Dispatchers.Default) { likes.pick(n, emptyList(), hits, langs, shown, not) }.filter(Tunes::fine)
}

/** The songs on Music's front page. They are kept, so the next visit starts with them at once. [shown] is what was offered lately, newest first. */
@Serializable internal data class Front(val at: Long = 0, val langs: List<String> = emptyList(), val picks: List<Item> = emptyList(), val quick: List<Item> = emptyList(), val shown: List<String> = emptyList(), val day: Int = 0, val why: List<String> = emptyList())
internal object Fronts {
    /** The person asked for new songs and they are on their way. */
    var busy by mutableStateOf(false); private set
    /** What the last whirl of the logo brought, for example "Party songs". */
    var brought: String? = null; private set
    private val bag = ArrayDeque<String>()
    /** Asked, and nothing came. */
    var failed by mutableStateOf(false); private set
    /** The finger was on the page: from then on nothing changes by itself. New songs wait for the next visit. */
    var touched = false
    private var came = 0L
    private var next: Front? = null; private var nextOf: String? = null; private var job: Job? = null
    private var had: Pair<String, Front>? = null
    val now: Front? get() { val t = Store["musicHome"] ?: return null; had?.let { if (it.first === t) return it.second }; return Store.json<Front?>("musicHome", null)?.also { had = t to it } }
    /** Made into text beside the screen, and not read back. */
    private var nextText: String? = null
    private fun keep(f: Front, t: String) { had = t to f; Store["musicHome"] = t }

    /** The page opens: songs that waited for this moment take their place. */
    fun arrive() { touched = false; came = System.currentTimeMillis(); next?.let { if (Store["musicHome"] != null && (nextOf == null || Store["whose"] == nextOf)) keep(it, nextText ?: J.encodeToString(Front.serializer(), it)) }; next = null; nextText = null }
    /** Looks for new songs when the ones here are old or for other languages. */
    fun open(langs: List<String>) {
        val f = now; val old = f == null || f.picks.isEmpty() || f.langs != langs || f.day != today()
        if (old || System.currentTimeMillis() - (f?.at ?: 0) > 3 * 3600_000L) make(langs, old)
    }
    /** New songs now, and everything else on the page is asked again too. With [mood] they are of another kind than last time. */
    fun refresh(langs: List<String>, mood: Boolean = false) {
        if (busy) return; if (!Net.online) return Toast.say("No internet. New songs come when you are online.")
        busy = true; Tunes.renew(); Ready.renew(); job?.cancel()
        if (mood && bag.isEmpty()) bag += feels.keys.shuffled(); make(langs, true, if (mood) bag.removeFirst() else null)
    }
    private fun make(langs: List<String>, show: Boolean, mood: String? = null) {
        if (job?.isActive == true && !busy) return; failed = false
        job = main.launch {
            val was = now; val whose = Store["whose"]; val asked = busy
            val shown = was?.shown.orEmpty().toSet(); val just = Lists.played.take(3)
            // A mood without enough songs is no reason to come back with nothing.
            val felt = if (mood == null) emptyList() else try { moodFor(mood, 27, langs, shown, just) } catch (e: CancellationException) { throw e } catch (e: Exception) { emptyList() }
            val feel = if (felt.size < 12) null else feels[mood]; brought = feel
            val l = try { if (feel != null) felt else madeFor(27, langs, 5, shown, just) } catch (e: CancellationException) { throw e } catch (e: Exception) { emptyList() }
            if (whose != null && Store["whose"] != whose) { busy = false; job = null; return@launch make(knownTongues(), true) }   // somebody else signed in meanwhile: these are not their songs
            if (l.size < 6) { failed = true; if (busy) Toast.say("Couldn’t get new songs. Try again in a moment.") }
            else {
                // Today's picks stay today's picks. Only the person's own wish brings others before tomorrow.
                val stay = was?.takeIf { !asked && it.day == today() && it.langs == langs && it.picks.isNotEmpty() && it.why.size == it.picks.size }
                val six = stay?.picks ?: l.take(6); val on = six.map { it.key }.toSet(); val likes = likesNow()
                val why = stay?.why ?: withContext(Dispatchers.Default) { six.map { x -> feel ?: likes.mine(x) ?: likes.because(x)?.let { "Because you like $it" } ?: if (likes.empty) "Popular now" else "New for you" } }
                val f = Front(System.currentTimeMillis(), langs, six, l.filter { it.key !in on }.take(21), (Likes.seenOf(l) + was?.shown.orEmpty()).distinct().take(800), today(), why)
                val text = withContext(Dispatchers.Default) { J.encodeToString(Front.serializer(), f) }
                if (whose == Store["whose"] || whose == null) { if (show || !touched && System.currentTimeMillis() - came < 6000) keep(f, text) else { next = f; nextText = text; nextOf = whose } }
            }
            busy = false
        }
    }
}
