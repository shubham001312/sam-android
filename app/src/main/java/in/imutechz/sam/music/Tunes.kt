package `in`.imutechz.sam.music

import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import `in`.imutechz.sam.core.Item
import `in`.imutechz.sam.core.J
import `in`.imutechz.sam.core.Net
import `in`.imutechz.sam.core.Page
import `in`.imutechz.sam.core.SITE
import `in`.imutechz.sam.core.Section
import `in`.imutechz.sam.core.Store
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull

internal fun JsonElement?.obj(k: String): JsonElement? = (this as? JsonObject)?.get(k)
internal fun JsonElement?.str(k: String): String = (obj(k) as? JsonPrimitive)?.contentOrNull ?: ""
internal fun JsonElement?.num(k: String): Double = (obj(k) as? JsonPrimitive)?.doubleOrNull ?: 0.0
internal fun JsonElement?.yes(k: String): Boolean = (obj(k) as? JsonPrimitive)?.booleanOrNull ?: false
internal fun JsonElement?.list(k: String): List<JsonElement> = (obj(k) as? JsonArray) ?: emptyList()

/** One language a person can listen in: name, Audius genre word, picture. */
data class Tongue(val name: String, val radio: String)
val tongues = linkedMapOf("hindi" to Tongue("Hindi", "hindi"), "bangla" to Tongue("Bangla", "bengali"), "english" to Tongue("English", "english"), "punjabi" to Tongue("Punjabi", "punjabi"), "tamil" to Tongue("Tamil", "tamil"), "telugu" to Tongue("Telugu", "telugu"), "kpop" to Tongue("K-pop", "korean"), "devotional" to Tongue("Devotional", "devotional"))
fun myTongues(): List<String> = Store.json<List<String>?>("tongues", null) ?: listOf("hindi", "english")

/** Where songs come from: YouTube Music's public lists and the open catalogues, all asked by the phone itself. A port of music.js and sources.js. */
object Tunes {
    private const val AUDIUS = "https://api.audius.co/v1"
    private val ownName = Regex("^(?:playlist\\s*[•·]\\s*)?youtube music$", RegexOption.IGNORE_CASE)

    /** Songs YouTube refuses to play outside its own app, and artists the person blocked. Both are left out of every list. */
    fun fine(x: Item) = found(x) && !hides(x) && (!x.isSong || x.id !in silent.now())
    /** What a search may show: also a song they hid, for it was asked for by name, and one whose owner blocks it: a tap finds an open copy. */
    fun found(x: Item) = !x.isSong || (x.byId == null || x.byId !in blocked.now())
    fun hides(x: Item) = x.isSong && x in hidden()
    private var hiddenFrom: Set<String>? = null; private var hiddenNow = Hidden.Set(emptyList())
    @Synchronized private fun hidden(): Hidden.Set { val l = blocked.now(); if (l !== hiddenFrom) { hiddenNow = Hidden.Set(l); hiddenFrom = l }; return hiddenNow }
    /** A saved list of names, read once after each change: every song of every list is checked against it. */
    private class Names(val key: String) { private var from: String? = null; private var set = emptySet<String>(); @Synchronized fun now(): Set<String> { val t = Store[key]; if (t !== from) { set = Store.json(key, emptyList<String>()).toSet(); from = t }; return set } }
    private val silent = Names(`in`.imutechz.sam.play.Copies.SILENT); private val blocked = Names("blockedArtists")
    private fun song(x: Item) = if (x.isSong && x.art.isEmpty()) x.copy(art = "https://i.ytimg.com/vi/${x.id}/mqdefault.jpg") else x
    private fun clean(l: List<Item>) = l.map { if (it.isSong) song(it) else if (ownName.matches(it.by)) it.copy(by = "") else it }.filter(::fine)

    /** After "refresh" every kept answer from before that moment is asked again, once. If that fails the old one is still shown. */
    private var renewedAt = 0L
    fun renew() { renewedAt = System.currentTimeMillis() }
    private fun left(fresh: Long) = if (renewedAt == 0L) fresh else minOf(fresh, maxOf(0L, System.currentTimeMillis() - renewedAt))

    /**
     * ask = suggest | radio | browse | podcasts | episodes. The phone reads the catalogue itself and keeps the answers;
     * SAM's server is only asked when that fails. Never throws; an empty Page means it did not work.
     */
    suspend fun ask(ask: String, vararg args: Pair<String, String?>): Page {
        val a = args.toMap(); val u = Net.url("$SITE/tunes", "do" to ask, *args); val read = { t: String -> J.decodeFromString(Page.serializer(), t) }
        // SAM can stay open for days while music plays, so the answers in memory get old too.
        val fresh = left(if (ask == "episodes") 2 * 3600_000L else if (ask == "browse") 6 * 3600_000L else 86400_000L)
        val p = Net.once<Page>(u, { it.good }, fresh) { withContext(Dispatchers.Default) { read(Net.kept(u, fresh, { t -> runCatching { read(t).good }.getOrDefault(false) }) {
            runCatching { Catalog.load(ask, a["q"] ?: "", a["id"] ?: "", a["params"]) }.getOrNull()?.takeIf { it.good }?.let { J.encodeToString(Page.serializer(), it) } ?: Net.text(u)
        }) } } ?: return Page(failed = true)
        return withContext(Dispatchers.Default) { p.copy(sub = if (ownName.matches(p.sub)) "" else p.sub, items = clean(p.items), sections = p.sections.map { it.copy(items = clean(it.items)) }) }
    }
    suspend fun browse(id: String, params: String? = null) = ask("browse", "id" to id, "params" to params)
    suspend fun match(q: String): List<Item> = ask("suggest", "q" to q.take(100)).items

    // ---- Search. The catalogue's own search finds everything; see Rank.kt for the order.
    /** One page of search answers. [kind] = all | songs | videos | albums | artists | editors | people | tube (all of YouTube); [next] is the ticket for the page after. Null when it did not work or nothing was found; with [blank] only when it did not work, and nothing found is an empty answer. */
    internal suspend fun look(kind: String, q: String, next: String? = null, blank: Boolean = false): Found? {
        val fresh = left(12 * 3600_000L); val key = "look/$kind/" + (next ?: q.trim().lowercase()); val good = { f: Found -> f.top != null || f.hits.isNotEmpty() }
        val read = { t: String -> J.decodeFromString(Found.serializer(), t) }
        val f = Net.once<Found>(if (blank) "$key/blank" else key, { blank || good(it) }, fresh) { withContext(Dispatchers.Default) { read(Net.kept(key, fresh, { t -> runCatching { good(read(t)) }.getOrDefault(false) }) { J.encodeToString(Found.serializer(), Catalog.search(kind, q, next)) }) } } ?: return null
        return Found(f.top?.takeIf { found(it.x) }, next = f.next, fixed = f.fixed, hits = f.hits.map { h -> if (h.x.isSong) h.copy(x = song(h.x)) else if (ownName.matches(h.x.by)) h.copy(x = h.x.copy(by = "")) else h }.filter { found(it.x) })
    }
    private val bracket = Regex("\\s*[(\\[].*$"); private val single = Regex("\\s+-\\s+(?:single|ep)$")
    fun plainName(s: Item) = s.title.lowercase().replace(bracket, "").replace(single, "").trim().ifEmpty { s.title.trim().lowercase() }
    private suspend fun apple(path: String, vararg args: Pair<String, String>): List<JsonElement> { val u = Net.url("https://itunes.apple.com/$path", "country" to "IN", *args); return Net.once<List<JsonElement>>(u, { it.isNotEmpty() }) { Net.read(Net.kept(u, 86400_000L)).list("results") } ?: emptyList() }
    fun appleSong(x: JsonElement) = Item(id = "apple-" + x.num("trackId").toLong(), title = x.str("trackName"), by = x.str("artistName"), album = x.str("collectionName"), albumId = "apple-" + x.num("collectionId").toLong(), art = x.str("artworkUrl100").replace("100x100bb", "600x600bb"), d = Math.round(x.num("trackTimeMillis") / 1000).toDouble())
    private fun appleAlbumItem(x: JsonElement) = Item(t = "album", id = "apple-" + x.num("collectionId").toLong(), title = x.str("collectionName"), by = x.str("artistName"), art = x.str("artworkUrl100").replace("100x100bb", "600x600bb"))
    /** Without the catalogue's search: its suggestions, filled up from Apple's open catalogue. kind = songs | albums | artists | lists */
    suspend fun spare(kind: String, q: String): List<Item> = coroutineScope {
        when (kind) {
            "songs" -> { val a = async { kotlinx.coroutines.withTimeoutOrNull(1800) { match(q) } ?: emptyList() }; val b = async { apple("search", "term" to q, "entity" to "song", "limit" to "40") }; val out = a.await().filter { it.isSong }.toMutableList(); val has = out.map(::plainName).toMutableSet()
                b.await().filter { it.str("trackName").isNotEmpty() && it.str("artworkUrl100").isNotEmpty() }.map(::appleSong).forEach { if (has.add(plainName(it))) out += it }; out }
            "albums" -> { val a = async { match(q) }; val b = async { apple("search", "term" to q, "entity" to "album", "limit" to "25") }; (a.await().filter { it.t == "album" } + b.await().filter { it.num("trackCount") > 1 }.map(::appleAlbumItem)).distinctBy(::plainName) }
            else -> { val t = if (kind == "artists") "artist" else "list"; (if (t == "artist") listOf(q) else listOf(q, "$q playlist", "$q songs playlist", "$q hits")).map { async { match(it) } }.awaitAll().flatten().filter { it.t == t }.distinctBy { it.id } }
        }
    }
    suspend fun appleAlbum(id: String): Page { val all = apple("lookup", "id" to id, "entity" to "song"); val h = all.firstOrNull { it.str("wrapperType") == "collection" } ?: return Page(failed = true); return Page(h.str("collectionName"), h.str("artistName"), null, h.str("artworkUrl100").replace("100x100bb", "600x600bb"), listOf(Section("Songs", all.filter { it.str("wrapperType") == "track" }.map(::appleSong)))) }

    /** Gives a catalogue song its YouTube version. Null when there is none. */
    suspend fun settle(s: Item): Item? {
        if (!s.id.startsWith("apple-")) return s
        val by = s.by.split(Regex(", | & "))[0]; val bare = plainName(s); val ok = { x: Item -> x.v == 0 && x.title.lowercase().contains(bare) }
        val all = match("$bare $by").filter { it.isSong }.toMutableList(); if (all.none(ok)) all += match(s.title).filter { it.isSong }
        val x = all.firstOrNull(ok) ?: all.firstOrNull { it.title.lowercase().contains(bare) } ?: match(bare).firstOrNull { it.isSong && it.title.lowercase().contains(bare) && it.by.lowercase().contains(by.lowercase()) } ?: return null
        return s.copy(id = x.id, v = x.v, byId = x.byId, albumId = x.albumId ?: s.albumId)
    }
    /** Songs like this one, the song itself first. */
    suspend fun radioOf(s: Item): List<Item> = settle(s)?.let { ask("radio", "id" to it.id).songs } ?: emptyList()

    // ---- Free songs and live radio
    private fun track(t: JsonElement) = Item(src = "au", id = t.str("id"), keep = t.yes("is_downloadable") && !t.yes("is_download_gated"), title = t.str("title").trim(), by = t.obj("user").str("name"), art = t.obj("artwork").str("480x480").ifEmpty { "/art-lofi.jpg" }, d = t.num("duration"))
    private suspend fun audius(path: String) = Net.json("$AUDIUS$path" + (if ('?' in path) "&" else "?") + "app_name=SAM").list("data").filter { it.obj("is_streamable") == null || it.yes("is_streamable") }.filter { !it.yes("is_stream_gated") }.map(::track)
    suspend fun free(words: String = ""): List<Item> = Net.once<List<Item>>("au$words", { it.isNotEmpty() }, left(Long.MAX_VALUE)) { audius(if (words.isNotEmpty()) "/tracks/search?query=" + java.net.URLEncoder.encode(words, "UTF-8") else "/tracks/trending?time=week").filter { it.d > 40 } } ?: emptyList()
    /** Audius songs by their numbers, for example from a shared link. */
    suspend fun tracks(ids: List<String>): List<Item> = Net.once<List<Item>>("auIds$ids", { it.isNotEmpty() }) { audius("/tracks?" + ids.take(50).joinToString("&") { "id=$it" }) } ?: emptyList()
    /** Free songs whose artist lets you keep them. */
    suspend fun keepers(): List<Item> = Net.once<List<Item>>("keepers", { it.isNotEmpty() }, left(Long.MAX_VALUE)) { coroutineScope { listOf("trending?time=allTime&limit=100", "trending?time=month&limit=100", "trending?time=allTime&limit=100&genre=Lo-Fi", "trending?time=allTime&limit=100&genre=World", "search?query=lofi&limit=60").map { async { runCatching { audius("/tracks/$it") }.getOrDefault(emptyList()) } }.awaitAll().flatten().filter { it.keep && it.d < 900 }.distinctBy { it.id }.take(30) } } ?: emptyList()
    /** by = language | tag | name | country */
    suspend fun stations(by: String, word: String): List<Item> = Net.once<List<Item>>("fm$by$word", { it.isNotEmpty() }, left(Long.MAX_VALUE)) {
        (Net.json(Net.url("https://de1.api.radio-browser.info/json/stations/search", by to word, "hidebroken" to "true", "is_https" to "true", "order" to "clickcount", "reverse" to "true", "limit" to "60")) as JsonArray)
            .filter { it.str("url_resolved").startsWith("https:") && Regex("mp3|aac|ogg|unknown", RegexOption.IGNORE_CASE).containsMatchIn(it.str("codec")) }
            .map { Item(src = "air", live = true, id = it.str("url_resolved"), title = it.str("name").trim(), by = "Live radio" + it.str("country").removePrefix("The ").let { c -> if (c.isEmpty()) "" else " · $c" }, art = it.str("favicon").takeIf { f -> f.startsWith("https:") } ?: "/art-radio.jpg") }.distinctBy { it.title.lowercase() }.take(40)
    } ?: emptyList()

    // ---- Internet Archive: records from open labels, only with a Creative Commons licence
    private fun one(x: JsonElement?): String = when (x) { is JsonArray -> one(x.firstOrNull()); is JsonPrimitive -> x.contentOrNull ?: ""; else -> "" }
    fun ccLicence(u: String?) = Regex("^https?://creativecommons\\.org/(licenses/|publicdomain/zero)").containsMatchIn(u ?: "")
    fun licenceName(u: String): String = if ("publicdomain/zero" in u) "CC0" else Regex("licenses/([\\w-]+)/?([\\d.]*)").find(u)?.let { "CC ${it.groupValues[1]} ${it.groupValues[2]}".uppercase().trim() } ?: "CC"
    suspend fun openAlbums(q: String = "", n: Int = 18): List<Item> = Net.once<List<Item>>("ia$q$n", { it.isNotEmpty() }, left(Long.MAX_VALUE)) {
        val w = q.replace(Regex("[^\\p{L}\\p{M}\\p{N} ]"), " ").trim(); val find = if (w.isEmpty()) "" else " AND (title:($w) OR creator:($w) OR subject:($w))"
        var u = Net.url("https://archive.org/advancedsearch.php", "q" to "mediatype:audio AND collection:netlabels AND licenseurl:*creativecommons.org*$find", "sort[]" to "downloads desc", "rows" to "${n * 2}", "output" to "json")
        for (f in listOf("identifier", "title", "creator", "licenseurl")) u += "&fl%5B%5D=$f"
        Net.json(u).obj("response").list("docs").filter { ccLicence(one(it.obj("licenseurl"))) }.take(n).map { Item(t = "album", id = "ia-" + it.str("identifier"), title = one(it.obj("title")), by = one(it.obj("creator")), art = "https://archive.org/services/img/" + it.str("identifier")) }
    } ?: emptyList()
    suspend fun openAlbum(id: String): Page = Net.once<Page>("iaAlbum$id", { it.sections.isNotEmpty() }) {
        val r = Net.read(Net.kept("https://archive.org/metadata/$id", 7 * 86400_000L, { "\"metadata\"" in it })); val m = r.obj("metadata"); val lic = one(m.obj("licenseurl"))
        if (!ccLicence(lic)) return@once Page()   // taken away, or not free any more: the page says that there is nothing
        val by = one(m.obj("creator")).ifEmpty { "Unknown artist" }; val art = "https://archive.org/services/img/$id"
        val songs = r.list("files").filter { Regex("mp3", RegexOption.IGNORE_CASE).containsMatchIn(it.str("format")) && !it.str("format").startsWith("64") && it.str("private") != "true" }
            // The same song can be there in several qualities: the best one counts.
            .groupBy { it.str("original").ifEmpty { it.str("name") }.substringBeforeLast('.') }.values.map { l -> l.maxBy { it.str("bitrate").toDoubleOrNull() ?: 0.0 } }
            .sortedWith(compareBy({ Regex("^\\d+").find(it.str("track"))?.value?.toIntOrNull() ?: 999 }, { it.str("name") }))
            .map { f -> Item(src = "ia", id = id + "/" + f.str("name").split("/").joinToString("/") { android.net.Uri.encode(it) }, title = one(f.obj("title")).ifEmpty { f.str("name").substringAfterLast('/').substringBeforeLast('.').replace('_', ' ') }, by = one(f.obj("creator") ?: f.obj("artist")).ifEmpty { by }, art = art, d = f.str("length").split(":").fold(0.0) { a, b -> a * 60 + (b.toDoubleOrNull() ?: 0.0) }, lic = lic) }.distinctBy { it.title }
        Page(one(m.obj("title")), by + " · " + licenceName(lic), null, art, if (songs.isEmpty()) emptyList() else listOf(Section("Songs", songs)))
    } ?: Page(failed = true)

    /** The address of a song's sound, for everything except YouTube and own files. */
    fun url(s: Item): String = when (s.src) { "au" -> "$AUDIUS/tracks/${s.id}/stream?app_name=SAM"; "ia" -> "https://archive.org/download/${s.id}"; else -> s.id }
    /** True only when the owner allows keeping a copy. YouTube never does. */
    fun maySave(s: Item) = !s.live && when (s.src) { "air" -> true; "au" -> s.keep; "ia" -> ccLicence(s.lic); else -> false }
    /** The song's own page, for sharing. */
    fun pageOf(s: Item): String = when (s.src) { "yt" -> "https://music.youtube.com/watch?v=${s.id}"; "au" -> "https://audius.co/tracks/${s.id}"; "ia" -> "https://archive.org/details/" + s.id.substringBefore('/'); else -> s.id }
    fun weave(l: List<List<Item>>): List<Item> { val out = LinkedHashMap<String, Item>(); for (k in 0 until (l.maxOfOrNull { it.size } ?: 0)) for (a in l) a.getOrNull(k)?.let { out.putIfAbsent(it.key, it) }; return out.values.toList() }
}
