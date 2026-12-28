package `in`.imutechz.sam.music

import android.content.Context
import androidx.compose.runtime.mutableStateMapOf
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import `in`.imutechz.sam.core.Item
import `in`.imutechz.sam.core.J
import `in`.imutechz.sam.core.Net
import `in`.imutechz.sam.core.Store
import `in`.imutechz.sam.core.main
import `in`.imutechz.sam.core.sized
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable

/** The cover of a song people play in each mood (web: moodFace): for new people, and until their own picture is there. */
private val moodFace = mapOf(
    "Chill" to "https://i.ytimg.com/vi/gPpQNzQP6gE/mqdefault.jpg", "Commute" to "https://i.ytimg.com/vi/PT2_F-1esPk/mqdefault.jpg", "Energize" to "https://i.ytimg.com/vi/JRfuAukYTKg/mqdefault.jpg", "Feel good" to "https://i.ytimg.com/vi/IyVPyKrx0Xo/mqdefault.jpg",
    "Focus" to "https://yt3.googleusercontent.com/FTqfzCFHkvu5RbBDa8uTD0mn3-QccZdHtZQFuyEjdheymVthTxZiYpERqitBzTW47b60LcKfnsiIIkMixg=w300-h300-l90-rj", "Gaming" to "https://i.ytimg.com/vi/QGsevnbItdU/mqdefault.jpg", "Party" to "https://i.ytimg.com/vi/ekr2nIex040/mqdefault.jpg",
    "Romance" to "https://i.ytimg.com/vi/rNXmANj72ps/mqdefault.jpg", "Sad" to "https://i.ytimg.com/vi/ilNt2bikxDI/mqdefault.jpg", "Sleep" to "https://yt3.googleusercontent.com/aETdO0eW2QCIpjSeZA30y-lXQuDrKCpaIGZqYxryAmD0WRQjD1iC_47RZWAfLzg_iuC6o7KdiT05Ta8=w300-h300-l90-rj", "Workout" to "https://i.ytimg.com/vi/sY45iA7PFS8/mqdefault.jpg",
)

/**
 * The picture on each tile: the cover of a song from that category by a singer the person likes, another one each day and never the same on two tiles.
 * For a new person a genre shows the cover of a song people play there, for two weeks. The pictures are kept, so the page stands at once; a new one
 * is asked for only by a tile that stays on screen, three at a time, and takes its place when it is on the phone. Main thread only.
 */
internal object TileArt {
    /** [day] it was chosen, and for which [turn] of their taste. [who] sings: so not every tile shows the same singer. */
    @Serializable data class Face(val url: String = "", val day: Int = 0, val who: String = "", val turn: String = "0")
    @Serializable private data class Before(val at: Long = 0, val of: Map<String, String> = emptyMap())
    private const val STAY = 14
    private val of = mutableStateMapOf<String, Face>(); private var up = false; private var from: String? = null
    private val three = Semaphore(3); private var later: Job? = null
    /** Looked for today, with or without luck: at most two questions for each tile and day. */
    private val tried = HashMap<String, String>()
    /** The catalogue said no: every further question would make it worse. */
    private var rest = 0L

    /** Reads the kept pictures, at once: the tiles stand with them from the first moment. Again only when somebody else signed in. */
    fun start() {
        val t = Store["tileArt"]; if (up && t === from) return; up = true; from = t; of.clear()
        if (t != null) of.putAll(Store.json("tileArt", emptyMap<String, Face>())) else Store.json("genreArt", Before()).let { b -> of.putAll(b.of.mapValues { Face(it.value, (b.at / 86400_000L).toInt()) }) }
    }
    /** Somebody else listens now. A write that was still waiting would give them these pictures. */
    fun clear() { later?.cancel(); of.clear(); tried.clear(); up = false; from = null }
    /** Read it in a derivedStateOf: every picture that comes rings here. */
    fun url(tile: String): String? = of[tile]?.url ?: moodFace[tile]
    private fun shown(but: String): List<String> = (of.filterKeys { it != but }.values.map { it.url }) + moodFace.filterKeys { it != but && it !in of }.values

    /** A new picture for [x], when today's is not there yet. Can be stopped at any moment. */
    suspend fun find(c: Context, x: Item) {
        val day = today(); val turn = "$day/$tasteTurn/${Store["whose"]}"; fun due() = Net.online && tried[x.title] != turn && System.currentTimeMillis() > rest
        if (!due() || of[x.title]?.let { it.day == day && it.turn == tasteTurn } == true) return
        three.withPermit {
            if (!due()) return; val likes = tasted(); val had = of[x.title]
            if (likes.empty && (x.title in moodFace || had != null && day - had.day < STAY)) return   // a new person: the pictures everybody has
            tried[x.title] = turn
            // Scrolled away before the answer came: next time it goes on from there, for what was asked is remembered.
            try { look(c, x, likes, had, day) } catch (e: CancellationException) { tried.remove(x.title); throw e }
        }
    }
    private suspend fun look(c: Context, x: Item, likes: Likes, had: Face?, day: Int) {
        val page = Tunes.browse(x.id, x.params); if (page.sections.isEmpty()) { if (Net.online) rest = System.currentTimeMillis() + 600_000L; tried.remove(x.title); return }
        if (likes.empty) { put(c, x.title, page.sections.flatMap { it.items }.filter { it.art.startsWith("https:") }, day); return }
        val worn = of.filterKeys { it != x.title }.values.groupingBy { it.who }.eachCount(); suspend fun best(l: List<Item>) = withContext(Dispatchers.Default) { MoodFit.covers(l, x.title, likes, day, worn) }
        if (put(c, x.title, best(page.songs), day)) return
        // The page names no singer they like, as every mood: one question more, for a list in their language, or for songs with the mood's name.
        val langs = knownTongues(); val lists = withContext(Dispatchers.Default) { MoodFit.sources(page.sections, x.title, langs, likes, day, 1, true) }; val lack = x.title in moods && lists.none { MoodFit.tongue(it.title) == langs[0] } && langs[0] != "english"
        val songs = if (lack || lists.isEmpty()) Tunes.look("songs", MoodFit.ask(x.title, langs[0]))?.hits.orEmpty().map { it.x } else Tunes.browse(lists[0].id).songs
        if (!put(c, x.title, best(songs), day) && had == null && x.title !in moodFace) put(c, x.title, page.songs, day)   // better any cover of this genre than none
    }
    /** Shows the first of [covers] no other tile has. It is fetched first: the old picture stays until the new one is on the phone. */
    private suspend fun put(c: Context, tile: String, covers: List<Item>, day: Int): Boolean {
        val left = covers.toMutableList(); val whose = Store["whose"]
        repeat(2) {
            val x = MoodFit.free(left, shown(tile)) ?: return false; left -= x
            val here = withTimeoutOrNull(10_000) { SingletonImageLoader.get(c).execute(ImageRequest.Builder(c).data(sized(x.art, 300)).build()) is SuccessResult } ?: false
            if (whose != Store["whose"]) return true
            // Another tile may have taken it while it was on its way.
            if (here && MoodFit.free(listOf(x), shown(tile)) != null) { of[tile] = Face(x.art, day, MoodFit.who(x), tasteTurn); save(); return true }
        }
        return false
    }
    /** Many tiles find their picture in the same second: one write for all of them. */
    private fun save() { later?.cancel(); val whose = Store["whose"]; later = main.launch { delay(2500); if (Store["whose"] != whose) return@launch; val m = of.toMap(); val t = withContext(Dispatchers.Default) { J.encodeToString(m) }; from = t; Store["tileArt"] = t; Store["genreArt"] = null } }
}
