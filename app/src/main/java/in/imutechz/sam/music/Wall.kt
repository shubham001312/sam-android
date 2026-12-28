package `in`.imutechz.sam.music

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import `in`.imutechz.sam.core.Item
import `in`.imutechz.sam.core.Net
import `in`.imutechz.sam.core.main
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** The wall of singers while it is open: who stands on it, who is chosen, and what a search found. Main thread only. */
internal class Wall(val langs: List<String> = knownTongues()) {
    private val before = Lists.follows; private var book: Singers? = null; private val asked = HashSet<String>()
    /** Null for the moment the app reads its singers. One with t = "wait" is a place where somebody is about to come. */
    var shown by mutableStateOf<List<Item>?>(null); private set
    val chosen = mutableStateListOf<Item>().apply { addAll(before) }
    fun has(x: Item) = chosen.any { it.id == x.id }

    /** [tapped]: a face that was touched on the way here is chosen already. */
    suspend fun open(tapped: Item? = null) {
        if (shown != null) return; val b = Singers.get(); book = b; val no = Lists.blocked.toSet(); val mine = chosen.toList()
        shown = withContext(Dispatchers.Default) { (listOfNotNull(tapped) + mine + b.first(langs)).filter { it.id !in no }.distinctBy { it.id } }
        if (tapped != null && !has(tapped)) flip(tapped)
    }
    /** A tap. Whoever is chosen brings others like them, right beside. One [found] by a search goes to the front, where the person sees them. */
    fun flip(x: Item, found: Boolean = false) {
        if (chosen.removeAll { it.id == x.id }) return
        chosen += x; if (found || shown?.none { it.id == x.id } == true) shown = listOf(x) + shown.orEmpty().filter { it.id != x.id }
        if (asked.add(x.id)) main.launch { bring(x) }
    }
    private suspend fun bring(x: Item) {
        val like = withContext(Dispatchers.Default) { book?.beside(x, langs).orEmpty() }; val on = shown.orEmpty().map { it.id }.toSet(); val no = Lists.blocked.toSet()
        val here = like.filter { it.id.isNotEmpty() && it.id !in on && it.id !in no }.take(BESIDE); shown = Singers.put(shown.orEmpty(), x, here)
        val need = BESIDE - here.size; if (need == 0 || !Net.online) return
        // Not enough of them in the app: grey faces hold the place while the catalogue is asked.
        val last = here.lastOrNull() ?: x; val wait = List(need) { Item(t = "wait", id = "wait-${x.id}-$it") }; shown = Singers.put(shown.orEmpty(), last, wait)
        val names = like.filter { it.id.isEmpty() && asked.add(it.title) }.take(need)
        val found = withTimeoutOrNull(8_000) { if (names.isNotEmpty()) named(names) else Tunes.browse(x.id).sections.flatMap { it.items }.filter { it.t == "artist" } }.orEmpty()
        // The grey ones leave and the real ones come in one step.
        shown = Singers.put(shown.orEmpty().filter { it !in wait }, last, found.filter { it.id !in no && shown.orEmpty().none { s -> s.id == it.id } }.take(need))
    }
    private suspend fun named(l: List<Item>): List<Item> = coroutineScope { l.map { n -> async { find(n.title)?.firstOrNull { Rank.singers(it.title) == Rank.singers(n.title) } } }.awaitAll().filterNotNull() }
    /** Singers with these words in their name, none when there are none. Null when it could not be asked: refused, or no answer in time. */
    suspend fun find(q: String): List<Item>? = withTimeoutOrNull(12_000) { Tunes.look("artists", q, blank = true) }?.let { f -> withContext(Dispatchers.Default) { Rank.artists(f.hits) }.distinctBy { it.id }.map { Singers.star(it.id, it.title, it.art) } }

    /** Keeps the chosen ones as followed artists. Songs made for the taste before this are made anew. False when nothing changed. */
    fun keep(): Boolean {
        val new = Singers.joined(Lists.kept, before, chosen.toList()); if (new == Lists.kept) return false
        Lists.kept = new; tasteChanged(); return true
    }
    companion object {
        /** So many come beside a tapped one: a row of the wall. */
        private const val BESIDE = 3
        /** Touched on the card on the music home, on the way to the page. */
        var tapped: Item? = null
    }
}
