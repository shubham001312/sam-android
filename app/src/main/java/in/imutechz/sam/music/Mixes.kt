package `in`.imutechz.sam.music

import `in`.imutechz.sam.R
import `in`.imutechz.sam.core.Item
import `in`.imutechz.sam.core.main
import `in`.imutechz.sam.feed.Taste
import `in`.imutechz.sam.ui.Nav
import `in`.imutechz.sam.ui.Toast
import `in`.imutechz.sam.ui.openItem
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import `in`.imutechz.sam.core.Store
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import java.time.LocalDate
import kotlin.random.Random

/** Lists SAM makes itself: from what the person plays, and from the pages YouTube Music keeps for each language and mood. */

/** The page with every mood, genre and language. */
internal const val MOODS = "FEmusic_moods_and_genres"
/** The name of each language on that page. */
internal val genreWord = mapOf("hindi" to "Hindi", "bangla" to "Bengali", "english" to "Pop", "punjabi" to "Punjabi", "tamil" to "Tamil", "telugu" to "Telugu", "kpop" to "K-Pop", "devotional" to "Devotional")
/** SAM's own pictures for the moods, in the order Music shows them. */
internal val moods = linkedMapOf(
    "Chill" to R.drawable.art_chill, "Focus" to R.drawable.art_focus, "Party" to R.drawable.art_party, "Romance" to R.drawable.art_romance, "Workout" to R.drawable.art_workout, "Sleep" to R.drawable.art_sleep,
    "Sad" to R.drawable.art_sad, "Feel good" to R.drawable.art_feelgood, "Energize" to R.drawable.art_energize, "Commute" to R.drawable.art_commute, "Gaming" to R.drawable.art_gaming,
)
private val also = Regex(", | & ")
internal fun today(): Int = LocalDate.now().toEpochDay().toInt()

/** What the person plays most, by artist. The [Item] is the artist, ready to open; [Heard] holds the sums of all their songs. */
internal fun topArtists(seen: List<Heard> = Lists.seen()): List<Pair<Item, Heard>> {
    val m = LinkedHashMap<String, Pair<Item, Heard>>()
    for (h in seen) {
        val id = h.s.byId ?: continue; val was = m[id]
        m[id] = if (was == null) Item(t = "artist", id = id, title = h.s.by.split(also)[0], art = h.s.art) to h
        else was.first to was.second.copy(n = was.second.n + h.n, sec = was.second.sec + h.sec, last = maxOf(was.second.last, h.last))
    }
    return m.values.sortedByDescending { it.second.n }
}
/** Played more than once, but not in the last two weeks. */
internal fun forgotten(seen: List<Heard> = Lists.seen()): List<Item> = (System.currentTimeMillis() - 14 * 86400_000L).let { old -> seen.filter { it.n > 1 && it.last < old && it.skip <= it.full }.map { it.s }.take(30) }

/** One card of "Made for you". [go] is the end of its path: "music/mine/[go]". */
internal data class Mix(val title: String, val by: String, val art: String, val go: String)
/** [likes] puts the singers of the last weeks first; without it the most played ones. */
internal fun mixes(seen: List<Heard> = Lists.seen(), liked: List<Item> = Lists.liked, played: List<Item> = Lists.played, tube: List<Item> = Taste.songs(), likes: Likes? = null): List<Mix> = buildList {
    add(Mix("Daily mix", "New every day", (seen.getOrNull(1) ?: seen.getOrNull(0))?.s?.art ?: played.firstOrNull()?.art ?: "/art-mix.jpg", "mix"))
    topArtists(seen).let { l -> if (likes == null) l else l.sortedByDescending { likes.of(it.first.title) }.filter { likes.of(it.first.title) > 0 } }.take(4).forEach { (a, _) -> add(Mix("${a.title} mix", "Songs like ${a.title}", a.art, "artist-${a.id}")) }
    if (liked.isNotEmpty()) add(Mix("Liked songs", "${liked.size} ${if (liked.size == 1) "song" else "songs"}", liked[0].art.ifEmpty { "/art-liked.jpg" }, "liked"))
    if (tube.isNotEmpty()) add(Mix("From your YouTube", "${tube.size} ${if (tube.size == 1) "song" else "songs"}", tube[0].art, "youtube"))
    if (seen.size > 4) add(Mix("Your top songs", "Most played", seen[0].s.art.ifEmpty { "/art-top.jpg" }, "top"))
}

/** Every language has its own page on YouTube Music, with playlists kept by its editors. */
internal suspend fun hitLists(lang: String): List<Item> {
    val word = genreWord[lang] ?: return emptyList()
    val page = Tunes.browse(MOODS).sections.flatMap { it.items }.firstOrNull { it.title == word } ?: return emptyList()
    return Tunes.browse(page.id, page.params).sections.flatMap { it.items }.filter { it.t == "list" }.distinctBy { it.id }.take(24)
}
/** The songs of one of those playlists, another one each day. [turn] picks a different one on the same day, [deep] one further down the page. */
internal suspend fun hitsOf(lang: String, turn: Int = 0, deep: Int = 0): List<Item> {
    val found = hitLists(lang); if (found.isEmpty()) return emptyList()
    return Tunes.browse(found[if (deep > 0) (deep + 3) % found.size else (today() + turn) % minOf(6, found.size)].id).songs
}
/** The person's own lists, read on the screen's thread, and what they say about their taste, worked out beside it. */
internal suspend fun likesNow(): Likes { val tube = Taste.songs(); return withContext(Dispatchers.Default) { Likes(Lists.heard.values, Lists.liked, Lists.played, tube, Lists.kept) } }
/** The songs that may follow by themselves in the queue. */
internal suspend fun suited(l: List<Item>, after: Item, mine: Boolean = false): List<Item> {
    if (l.isEmpty()) return l; val just = Lists.played.take(40); val langs = knownTongues(); val likes = likesNow()
    return withContext(Dispatchers.Default) {
        val got = likes.follow(l, just, langs, after); if (!mine) return@withContext got
        // Their own songs in between, one after four others, but only by singers who belong to this list, so the mood stays.
        val fit = (l + after).flatMapTo(HashSet()) { Rank.singers(it.by) }; val own = likes.favourites(60, not = got + just + after).filter { s -> Rank.singers(s.by).any { it in fit } }.take(got.size / 5).toMutableList()
        got.flatMapIndexed { k, x -> if (k % 4 == 3 && own.isNotEmpty()) listOf(x, own.removeAt(0)) else listOf(x) }
    }.filter(Tunes::fine)
}
/** [n] songs made for the person: from what they like and what is played now in their languages. New at every call, and [shown] songs only when nothing else is left. */
internal suspend fun madeFor(n: Int, langs: List<String>, from: Int, shown: Set<String> = emptySet(), not: List<Item> = emptyList()): List<Item> = coroutineScope {
    val likes = likesNow()
    // Somebody new starts with one of the first lists, the hits everybody plays; which one is by chance, so two new people don't see the same songs.
    val turn = if (likes.empty) Random.nextInt(3) - today() % 6 + 6 else Random.nextInt(4)
    // Without a taste to go by, who asks again and again has soon seen those: every further round takes the next list.
    val deep = if (likes.empty) (shown.size / 54 - 1).coerceAtLeast(0) else 0
    val seeds = likes.seeds(from, Random); val near = seeds.map { async { withTimeoutOrNull(15_000) { Tunes.radioOf(it) } ?: emptyList() } }
    // Who played little yet but chose singers starts from those.
    val sung = Likes.startsWith(Lists.follows, seeds, from).map { a -> async { withTimeoutOrNull(15_000) { songsBy(a) } ?: emptyList() } }
    // The first language always, the others take turns.
    val hits = (langs.take(1) + langs.drop(1).shuffled().take(2)).map { async { withTimeoutOrNull(15_000) { hitsOf(it, turn, deep) } ?: emptyList() } }
    val a = near.awaitAll() + sung.awaitAll(); val b = hits.awaitAll()
    // A third are songs they love already, the rest is new. Without favourites everything is new.
    withContext(Dispatchers.Default) { val own = likes.favourites(n / 3, shown, not).filter(Tunes::fine); val new = likes.pick(n - own.size, a, b, langs, shown, not + own)
        // YouTube didn't answer: their favourites alone would look like a finished list and stay all day.
        if (new.size < n / 3) new else likes.blend(new, own) }.filter(Tunes::fine)
}
/** What an artist is known for, and songs like one of those: another one at every call. */
internal suspend fun songsBy(a: Item): List<Item> { val own = Tunes.browse(a.id).sections.firstOrNull { it.items.firstOrNull()?.isSong == true }?.items.orEmpty().filter { it.isSong }; return own + (own.randomOrNull()?.let { Tunes.radioOf(it) } ?: emptyList()) }
internal fun knownTongues() = myTongues().distinct().filter { it in tongues }.ifEmpty { listOf("hindi") }
/** "Daily mix": fifty songs, the same all day, also after SAM was closed. [again] makes a new one. */
internal suspend fun tasteMix(again: Boolean = false): List<Item> {
    val langs = knownTongues(); val had = Store.json<Daily?>("dailyMix", null)
    if (!again && had != null && had.day == today() && had.langs == langs && had.list.isNotEmpty()) return had.list
    val whose = Store["whose"]; val l = madeFor(50, langs, 6, Likes.seenOf(had?.list.orEmpty()).toSet())
    if (l.size > 9 && Store["whose"] == whose) Store.put("dailyMix", Daily(today(), langs, l)); return l
}
@Serializable private data class Daily(val day: Int = 0, val langs: List<String> = emptyList(), val list: List<Item> = emptyList())
/** The two songs Home builds "Because you played" and "More like" on: of the six they like most, each by another singer, others each day. */
internal fun reasons(likes: Likes, day: Int = today()): List<Item> = likes.loved(6).let { l -> if (l.isEmpty()) l else listOf(l[day % l.size], l[(day + 1 + day / l.size % maxOf(1, l.size - 1)) % l.size]).distinct() }
/** The newest singles and albums of the artists they follow, of this year and the last. Eight artists a day, so the page stays quick; the others take their turn. */
internal suspend fun newsOf(follows: List<Item>): List<Item> = coroutineScope {
    val year = LocalDate.now().year; val turn = if (follows.size > 8) today() * 8 % follows.size else 0
    val pages = (follows.drop(turn) + follows.take(turn)).take(8).map { a -> async { a to (withTimeoutOrNull(12_000) { runCatching { Tunes.browse(a.id) }.getOrNull() }?.sections.orEmpty()) } }.awaitAll()
    // On an artist's page the small text of an album is its year.
    Tunes.weave(pages.map { (a, l) -> l.flatMap { s -> s.items }.filter { it.t == "album" }.mapNotNull { x -> x.by.trim().toIntOrNull()?.takeIf { it >= year - 1 }?.let { y -> y to x } }.sortedByDescending { it.first }.take(4).map { (y, x) -> x.copy(by = "${a.title} · $y") } }).distinctBy { it.id }.take(20)
}

/** Live radio for a language of [tongues], or for "tag:news". */
internal suspend fun stationsFor(pick: String): List<Item> = when {
    pick.startsWith("tag:") -> Tunes.stations("tag", pick.drop(4))
    pick == "devotional" -> Tunes.stations("tag", "bhakti")
    else -> Tunes.stations("language", tongues[pick]?.radio ?: pick)
}
/** Songs from the open catalogues only: they play with the screen off. */
internal suspend fun searchOpen(q: String): List<Item> = coroutineScope {
    val a = async { Tunes.free(q) }
    val b = async { Tunes.openAlbums(q, 6).map { async { Tunes.openAlbum(it.id.removePrefix("ia-")).songs.take(4) } }.awaitAll().flatten() }
    Tunes.weave(listOf(a.await(), b.await()))
}

private var opening: Job? = null
/** Opens a mood by its English name, for example "Chill". */
internal fun openMood(name: String) {
    if (opening?.isActive == true) return
    val from = Nav.here.id
    opening = main.launch {
        val x = Tunes.browse(MOODS).sections.flatMap { it.items }.firstOrNull { it.title == name }
        if (Nav.here.id != from) return@launch
        if (x == null) Toast.say("Couldn’t open that. Check your internet and try again.") else openItem(x)
    }
}
