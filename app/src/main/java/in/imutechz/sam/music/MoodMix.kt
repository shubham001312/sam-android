package `in`.imutechz.sam.music

import `in`.imutechz.sam.core.Item
import `in`.imutechz.sam.core.J
import `in`.imutechz.sam.core.Net
import `in`.imutechz.sam.core.Store
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.builtins.ListSerializer
import kotlin.random.Random

/** "Made for you" in a mood, genre or language: the asking and the keeping. What fits whom is decided in [MoodFit]. The phone does all of it, SAM's server nothing. */

private const val MANY = 50
/** Fewer than this is no list for a day: the internet broke off. It is shown, and made again at the next visit. */
private const val ENOUGH = 15
private val kind = ListSerializer(Item.serializer())

private var tasteOf = emptyList<String?>(); private var taste: Likes? = null
/** What the person likes, worked out again only after they played, liked or followed something: the tiles ask for it one after the other. */
internal suspend fun tasted(): Likes {
    val now = listOf(Store["playedSongs"], Store["likedSongs"], Store["keptMusic"], Store["ytTaste"])
    taste?.let { l -> if (now.indices.all { now[it] === tasteOf.getOrNull(it) }) return l }
    return likesNow().also { taste = it; tasteOf = now }
}
/**
 * Stands for one person and what they told SAM about their taste, in the key of everything that is made or sorted for them. A chance number, for two
 * people without an account have nothing else that tells them apart. Another one when they choose singers: what was made before is made anew.
 */
internal val tasteTurn: String get() = Store["tasteTurn"] ?: "0"
private fun turnTaste() { Store["tasteTurn"] = Random.nextLong().toULong().toString(36) }
internal fun tasteChanged() { Store["dailyMix"] = null; turnTaste() }
/** From now on somebody else listens on this phone: signed out, another account, or everything erased. Nothing made for the one before stays in memory. */
internal fun newListener() {
    if (Store["tasteTurn"] == null) turnTaste()   // an account that comes back brings its own
    taste = null; tasteOf = emptyList(); few = null; asked.forEach(Net::forget); asked.clear(); Ready.clear(); Tiles.clear(); TileArt.clear(); Stood.clear()
}

/** What came the last time when it was too little to keep. */
private var few: Pair<String, List<Item>>? = null
/** The keys Net remembers an answer for. */
private val asked = HashSet<String>()
private suspend fun kept(key: String): List<Item> { val t = Net.kept(key, Long.MAX_VALUE, { it.length > 2 }) { "" }; return if (t.length < 3) emptyList() else withContext(Dispatchers.Default) { runCatching { J.decodeFromString(kind, t) }.getOrDefault(emptyList()) } }
private suspend fun keep(key: String, l: List<Item>) { val t = withContext(Dispatchers.Default) { J.encodeToString(kind, l) }; Net.kept(key, 0) { t } }

/** About fifty songs of the category [x] for this person: new every day, the same all day, also after SAM was closed and without internet. */
internal suspend fun madeOf(x: Item): List<Item> {
    val day = today(); val langs = knownTongues(); val turn = tasteTurn; val who = "$turn/${langs.joinToString("-")}"; fun key(d: Int) = "made/$who/$d/${x.title}"
    asked += key(day); return Net.once<List<Item>>(key(day), { it.size >= ENOUGH }) {
        kept(key(day)).ifEmpty {
            // What stood here on the days before comes back only when nothing else is left.
            val shown = (1..3).map { kept(key(day - it)) }.flatten()
            make(x, langs, day, Likes.seenOf(shown).toSet()).also { few = key(day) to it; if (it.size >= ENOUGH && tasteTurn == turn) keep(key(day), it) }
        }
    } ?: few?.takeIf { it.first == key(day) }?.second.orEmpty()
}
private suspend fun make(x: Item, langs: List<String>, day: Int, shown: Set<String>): List<Item> = coroutineScope {
    val page = Tunes.browse(x.id, x.params); if (page.sections.isEmpty()) return@coroutineScope emptyList(); val likes = tasted()
    // YouTube's editors have moods in Hindi, Punjabi and English, and almost none in Bengali: there people's own lists with many listeners step in.
    val without = if (x.title in moods) withContext(Dispatchers.Default) { MoodFit.missing(page.sections, langs) } else emptyList()
    val found = without.map { l -> async { val hits = withTimeoutOrNull(8_000) { Tunes.look("people", MoodFit.ask(x.title, l)) }?.hits.orEmpty().map { it.x }; withContext(Dispatchers.Default) { MoodFit.named(hits, x.title, l, day) } } }.awaitAll()
    val more = found.flatMapIndexed { k, l -> l.take(if (k == 0) 2 else 1) }
    val lists = more + withContext(Dispatchers.Default) { MoodFit.sources(page.sections, x.title, langs, likes, day, 5 - more.size, more.isNotEmpty()) }
    val near = lists.map { async { withTimeoutOrNull(12_000) { Tunes.browse(it.id).songs } ?: emptyList() } }.awaitAll()
    // A genre's own songs only when its lists bring too little: there is much among them nobody asked for.
    val all = if (near.sumOf { it.size } < 120) near + listOf(page.songs) else near
    withContext(Dispatchers.Default) { MoodFit.songs(MANY, all, x.title, langs, likes, day, shown) }.filter(Tunes::fine)
}
/** Any row of artists, albums or playlists, the singers they like first and then their languages. */
internal suspend fun theirsFirst(l: List<Item>): List<Item> { if (l.size < 2) return l; val likes = tasted(); val langs = knownTongues(); return withContext(Dispatchers.Default) { MoodFit.first(l, langs, likes) } }
