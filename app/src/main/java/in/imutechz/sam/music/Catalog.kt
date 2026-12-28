package `in`.imutechz.sam.music

import `in`.imutechz.sam.core.Item
import `in`.imutechz.sam.core.J
import `in`.imutechz.sam.core.More
import `in`.imutechz.sam.core.Net
import `in`.imutechz.sam.core.Page
import `in`.imutechz.sam.core.Section
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * Search, charts, moods, artists, albums and playlists, read by the phone itself so SAM's server has nothing to do.
 * Only names, pictures and video ids. The songs play in YouTube's own player. A port of /tunes in app/worker/index.js.
 */
internal object Catalog {
    suspend fun load(ask: String, q: String, id: String, params: String?): Page = withContext(Dispatchers.IO) {
        when (ask) {
            "podcasts" -> Page(items = J.parseToJsonElement(Net.text(Net.url("https://itunes.apple.com/search", "media" to "podcast", "country" to "IN", "limit" to "30", "term" to q))).list("results").filter { it.str("feedUrl").isNotEmpty() }.map { Item(t = "show", id = "" + it.num("collectionId").toLong(), title = it.str("collectionName"), by = it.str("artistName"), art = it.str("artworkUrl600")) })
            "episodes" -> episodes(id)
            "suggest" -> suggest(call("music/get_search_suggestions") { put("input", q) })
            "radio" -> page(call("next") { put("videoId", id); put("playlistId", "RDAMVM$id"); put("isAudioOnly", true) })
            // The whole of a long playlist, only for the page that shows it: mixes and moods need the first hundred at most.
            "playlist" -> call("browse") { put("browseId", id) }.let { rest(it, page(it)) }
            else -> page(call("browse") { put("browseId", id); if (!params.isNullOrEmpty()) put("params", if ('%' in params) java.net.URLDecoder.decode(params, "UTF-8") else params) })
        }
    }
    /** The catalogue's own search, one page of it. [kind] is a key of [filters]; [next] is the ticket the last page gave. */
    suspend fun search(kind: String, q: String, next: String? = null): Found = withContext(Dispatchers.IO) {
        if (kind == "tube") tube(call("search", WEB) { if (next != null) put("continuation", next) else { put("query", q); put("params", "EgIQAQ==") } })
        else found(call("search") { if (next != null) put("continuation", next) else { put("query", q); filters[kind]?.let { put("params", it) } } })
    }
    private val filters = mapOf("songs" to "EgWKAQIIAWoKEAkQBRAKEAMQBA==", "videos" to "EgWKAQIQAWoKEAkQChAFEAMQBA==", "albums" to "EgWKAQIYAWoKEAkQChAFEAMQBA==", "artists" to "EgWKAQIgAWoKEAkQChAFEAMQBA==", "editors" to "EgeKAQQoADgBagwQDhAKEAMQBRAJEAQ=", "people" to "EgeKAQQoAEABagwQDhAKEAMQBRAJEAQ=")
    /** The two sites that answer: YouTube Music, and the whole of YouTube. */
    private class Site(val host: String, val name: String, val version: String)
    private val MUSIC = Site("https://music.youtube.com", "WEB_REMIX", "1."); private val WEB = Site("https://www.youtube.com", "WEB", "2.")
    private fun call(path: String, site: Site = MUSIC, body: kotlinx.serialization.json.JsonObjectBuilder.() -> Unit): JsonElement {
        val day = LocalDate.now(ZoneOffset.UTC).minusDays(3).toString().replace("-", "")
        val b = buildJsonObject { body(); putJsonObject("context") { putJsonObject("client") { put("clientName", site.name); put("clientVersion", "${site.version}$day.01.00"); put("hl", "en"); put("gl", "IN") } } }.toString()
        Net.http.newCall(Request.Builder().url("${site.host}/youtubei/v1/$path?prettyPrint=false").header("Origin", site.host).post(b.toByteArray().toRequestBody("application/json".toMediaType())).build()).execute().use { r -> if (!r.isSuccessful) throw IOException("${r.code}"); return J.parseToJsonElement(r.body!!.string()) }
    }
    // ---- Reading the answer
    private fun JsonElement?.at(vararg k: Any): JsonElement? { var x = this; for (p in k) x = if (p is Int) (x as? JsonArray)?.getOrNull(p) else (x as? JsonObject)?.get(p as String); return x }
    private fun say(x: JsonElement?): String = x.list("runs").joinToString("") { it.str("text") }.ifEmpty { x.str("simpleText") }
    private fun find(o: JsonElement?, k: String): JsonElement? { when (o) { is JsonObject -> { o[k]?.let { return it }; for (v in o.values) find(v, k)?.let { return it } }; is JsonArray -> for (v in o) find(v, k)?.let { return it }; else -> {} }; return null }
    private val size = Regex("=w\\d+-h\\d+")
    private fun art(o: JsonElement?): String { val u = (find(o, "thumbnails") as? JsonArray)?.lastOrNull().str("url"); return if (u.startsWith("//")) "https:$u" else u.replace(size, "=w544-h544") }
    private fun type(i: String) = when { i.startsWith("UC") || i.startsWith("MPLAUC") -> "artist"; i.startsWith("MPRE") -> "album"; Regex("^(VL|RD|PL)").containsMatchIn(i) -> "list"; else -> "" }
    private val words = Regex("^(?:song|video|artist|album|single|ep|playlist|episode|profile|podcast)$", RegexOption.IGNORE_CASE)
    private val length = Regex("^(?:\\d+:)?\\d+:\\d\\d$"); private val counted = Regex("\\b(?:views|plays|likes)$")
    private val day = Regex("^[A-Z][a-z]{2} \\d{1,2}(?:, \\d{4})?$|\\bago$")
    private fun to(x: JsonElement?) = x.at("navigationEndpoint", "browseEndpoint").str("browseId")
    /** "Song • Arijit Singh & Pritam • Aashiqui 2 • 4:22" */
    private fun people(s: Item, vararg runs: List<JsonElement>): Item {
        val parts = mutableListOf(mutableListOf<JsonElement>())
        runs.forEachIndexed { k, l -> if (k > 0) parts += mutableListOf<JsonElement>(); for (x in l) if (x.str("text").trim() == "•") parts += mutableListOf<JsonElement>() else parts.last() += x }
        var o = s
        for (x in parts) {
            val t = x.joinToString("") { it.str("text") }.trim(); if (x.isEmpty() || words.matches(t) || day.containsMatchIn(t)) continue; val id = x.map(::to).firstOrNull { it.isNotEmpty() } ?: ""
            if (length.matches(t)) { o = o.copy(d = t.split(":").fold(0.0) { a, b -> a * 60 + b.toDouble() }); continue }
            if (type(id) == "album") { o = o.copy(album = t, albumId = id); continue }
            if (counted.containsMatchIn(t)) { o = o.copy(count = t); continue }
            if (o.by.isEmpty()) o = o.copy(by = t, byId = id.takeIf { type(it) == "artist" })
        }
        return o
    }
    /** 0 a song as it was released, 1 a video, 2 somebody's own upload. */
    private fun clip(o: JsonElement?) = word(find(o, "musicVideoType")).let { if (it.endsWith("_UGC")) 2 else if (Regex("_(?:OMV|OFFICIAL_SOURCE_MUSIC|PODCAST_EPISODE)$").containsMatchIn(it)) 1 else 0 }
    private fun word(e: JsonElement?) = (e as? kotlinx.serialization.json.JsonPrimitive)?.content ?: ""
    private fun item(x: JsonElement?): Item? {
        x.obj("musicNavigationButtonRenderer")?.let { b -> val e = b.at("clickCommand", "browseEndpoint") ?: return null; return Item(t = "mood", id = e.str("browseId"), params = e.str("params").ifEmpty { null }, title = say(b.obj("buttonText")), color = "#%06x".format(b.at("solid").num("leftStripeColor").toLong() and 0xffffff)) }
        (x.obj("playlistPanelVideoRenderer") ?: x.at("playlistPanelVideoWrapperRenderer", "primaryRenderer", "playlistPanelVideoRenderer"))?.let { w -> val v = w.str("videoId"); return if (v.isEmpty()) null else people(Item(id = v, title = say(w.obj("title")), art = art(w.obj("thumbnail")), v = clip(w.obj("navigationEndpoint"))), w.at("longBylineText").list("runs"), w.at("lengthText").list("runs")) }
        x.obj("musicResponsiveListItemRenderer")?.let { l ->
            fun col(n: Int) = l.at("flexColumns", n, "musicResponsiveListItemFlexColumnRenderer", "text")
            val v = l.at("playlistItemData").str("videoId").ifEmpty { word(find(l.obj("overlay"), "videoId")) }.ifEmpty { l.at("navigationEndpoint", "watchEndpoint").str("videoId") }
            val rest = arrayOf(col(1).list("runs"), col(2).list("runs"), col(3).list("runs"), (find(l.obj("fixedColumns"), "runs") as? JsonArray) ?: emptyList())
            if (v.isNotEmpty()) return people(Item(id = v, title = say(col(0)), art = art(l.obj("thumbnail")), v = clip(l.obj("overlay") ?: l)), *rest)
            val id = to(l); return if (type(id).isEmpty()) null else Item(t = type(id), id = id, title = say(col(0)).trim(), art = art(l.obj("thumbnail"))).let { x -> val p = people(Item(), *rest); x.copy(by = p.by, count = p.count) }
        }
        x.obj("musicTwoRowItemRenderer")?.let { c ->
            val v = c.at("navigationEndpoint", "watchEndpoint").str("videoId"); val s = c.at("subtitle").list("runs")
            if (v.isNotEmpty()) return people(Item(id = v, title = say(c.obj("title")), art = art(c.obj("thumbnailRenderer")), v = clip(c.obj("navigationEndpoint"))), s)
            val id = to(c); return if (type(id).isEmpty()) null else Item(t = type(id), id = id, title = say(c.obj("title")), art = art(c.obj("thumbnailRenderer")), by = people(Item(), s).by)
        }
        return null
    }
    /** What a line is: YouTube Music says it in its video's type, or in the first word of the small text. */
    private fun kind(o: JsonElement?, small: String, x: Item): String = when (word(find(o, "musicVideoType")).removePrefix("MUSIC_VIDEO_TYPE_")) {
        "ATV" -> "song"; "OMV", "OFFICIAL_SOURCE_MUSIC" -> "clip"; "UGC" -> "upload"; "PODCAST_EPISODE" -> "episode"
        else -> if (x.isSong) when (small.substringBefore(" •")) { "Video" -> "upload"; "Episode" -> "episode"; else -> "song" } else if (x.t == "album" && Regex("^(?:Single|EP)\\b").containsMatchIn(small)) "single" else x.t
    }
    /** YouTube's own search: every public video, and the words as they should be spelled. */
    internal fun tube(d: JsonElement): Found {
        val hits = mutableListOf<Hit>(); var next = ""; var fixed = ""
        fun walk(o: JsonElement) { when (o) {
            is JsonArray -> o.forEach(::walk)
            is JsonObject -> {
                o["videoRenderer"]?.let { v ->
                    val id = v.str("videoId"); val time = say(v.obj("lengthText")); val by = v.at("ownerText", "runs", 0)
                    // Without a length it is live or still to come.
                    if (id.isNotEmpty() && length.matches(time)) hits += Hit(Item(id = id, title = say(v.obj("title")).trim(), by = by.str("text").removeSuffix(" - Topic"), byId = to(by).ifEmpty { null }, art = "https://i.ytimg.com/vi/$id/mqdefault.jpg", d = time.split(":").fold(0.0) { a, b -> a * 60 + b.toDouble() }, v = 1, count = views(say(v.obj("viewCountText")))), "tube"); return }
                o["showingResultsForRenderer"]?.let { fixed = say(it.obj("correctedQuery")) }
                o["continuationCommand"]?.let { next = it.str("token") }
                // Shorts and "people also watched" are no answers.
                for ((k, v) in o) if (k != "reelShelfRenderer" && k != "shelfRenderer") walk(v) }
            else -> {} } }
        (d.obj("contents") ?: d.obj("onResponseReceivedCommands"))?.let(::walk)
        return Found(hits = hits, next = next.ifEmpty { null }, fixed = fixed.ifEmpty { null })
    }
    /** "517,116,937 views" as everywhere else: "517M views". */
    private fun views(t: String): String? { val n = t.filter { it.isDigit() }.toDoubleOrNull() ?: return null; val (x, s) = when { n >= 1e9 -> n / 1e9 to "B"; n >= 1e6 -> n / 1e6 to "M"; n >= 1e3 -> n / 1e3 to "K"; else -> n to "" }; return (if (x < 10 && s.isNotEmpty()) "%.1f".format(java.util.Locale.ENGLISH, x).removeSuffix(".0") else "${x.toInt()}") + s + " views" }
    internal fun found(d: JsonElement): Found {
        val hits = mutableListOf<Hit>(); var top: Hit? = null
        fun walk(o: JsonElement) { when (o) {
            is JsonArray -> o.forEach(::walk)
            is JsonObject -> {
                o["musicCardShelfRenderer"]?.let { c ->
                    val go = c.at("title", "runs", 0, "navigationEndpoint"); val v = go.at("watchEndpoint").str("videoId"); val id = go.at("browseEndpoint").str("browseId"); val small = say(c.obj("subtitle"))
                    val x = Item(t = if (v.isNotEmpty() || id.startsWith("MPED")) "song" else type(id), id = v.ifEmpty { id.removePrefix("MPED") }, title = say(c.obj("title")).trim(), art = art(c.obj("thumbnail")), v = clip(go))
                    if (x.t.isNotEmpty() && x.title.isNotEmpty()) top = Hit(people(x, c.at("subtitle").list("runs")), kind(go, small, x))
                    c.list("contents").forEach(::walk); return
                }
                o["musicResponsiveListItemRenderer"]?.let { l -> item(o)?.takeIf { it.title.isNotEmpty() }?.let { x -> hits += Hit(x, kind(l, say(l.at("flexColumns", 1, "musicResponsiveListItemFlexColumnRenderer", "text")), x)) }; return }
                o.values.forEach(::walk) }
            else -> {} } }
        (d.obj("contents") ?: d.obj("continuationContents"))?.let(::walk)
        return Found(top, hits, word(find(find(d, "continuations"), "continuation")).ifEmpty { null })
    }
    private fun suggest(d: JsonElement): Page {
        val out = mutableListOf<String>(); val items = mutableListOf<Item>()
        fun walk(o: JsonElement) { when (o) {
            is JsonArray -> o.forEach(::walk)
            is JsonObject -> { o["searchSuggestionRenderer"]?.let { out += say(it.obj("suggestion")); return }
                o["musicResponsiveListItemRenderer"]?.let { l -> item(o)?.takeIf { it.title.isNotEmpty() }?.let { y -> items += if (y.isSong && say(l.at("flexColumns", 1, "musicResponsiveListItemFlexColumnRenderer", "text")).startsWith("Video")) y.copy(v = 1) else y }; return }
                o.values.forEach(::walk) }
            else -> {} } }
        walk(d); return Page(words = out.take(8), items = items)
    }
    /** Where the songs of a long playlist go on. Not the ticket of the page around it: that one brings suggestions. */
    private fun ticket(shelf: JsonElement?): String = shelf.list("contents").lastOrNull().at("continuationItemRenderer", "continuationEndpoint", "continuationCommand").str("token").ifEmpty { word(find(shelf.obj("continuations"), "continuation")) }
    /** Up to four more parts of a playlist. When one does not come, what is there stays. */
    private suspend fun rest(d: JsonElement, p: Page): Page {
        val first = p.sections.firstOrNull() ?: return p; var next = ticket(find(d, "musicPlaylistShelfRenderer")); val all = first.items.toMutableList(); var n = 0
        while (next.isNotEmpty() && n++ < 4) {
            val more = runCatching { call("browse") { put("continuation", next) } }.getOrNull() ?: break
            val rows = (find(more, "continuationItems") as? JsonArray)?.toList() ?: find(more, "musicPlaylistShelfContinuation").list("contents")
            val new = rows.mapNotNull(::item).filter { it.title.isNotEmpty() }; if (new.isEmpty()) break; all += new
            next = rows.lastOrNull().at("continuationItemRenderer", "continuationEndpoint", "continuationCommand").str("token").ifEmpty { word(find(find(more, "musicPlaylistShelfContinuation").obj("continuations"), "continuation")) }
        }
        return p.copy(sections = listOf(first.copy(items = all.distinctBy { it.id })) + p.sections.drop(1))
    }
    private fun page(d: JsonElement): Page {
        val out = mutableListOf<Section>()
        fun add(title: String, l: List<JsonElement>, more: JsonElement? = null) { val i = l.mapNotNull(::item).filter { it.title.isNotEmpty() }.distinctBy { it.id + (it.params ?: "") }; if (i.isNotEmpty()) out += Section(title, i, more?.let { m -> m.str("browseId").takeIf { Regex("[\\w-]+").matches(it) }?.let { More(it, m.str("params").ifEmpty { null }) } }) }
        fun walk(o: JsonElement) { when (o) {
            is JsonArray -> o.forEach(::walk)
            is JsonObject -> {
                o["musicCarouselShelfRenderer"]?.let { s -> val h = s.at("header", "musicCarouselShelfBasicHeaderRenderer"); return add(say(h.obj("title")), s.list("contents"), h.at("title", "runs", 0, "navigationEndpoint", "browseEndpoint")) }
                o["musicPlaylistShelfRenderer"]?.let { return add("Songs", it.list("contents")) }
                o["musicShelfRenderer"]?.let { return add(say(it.obj("title")).ifEmpty { "Songs" }, it.list("contents"), it.at("title", "runs", 0, "navigationEndpoint", "browseEndpoint")) }
                o["gridRenderer"]?.let { return add(say(it.at("header", "gridHeaderRenderer", "title")), it.list("items")) }
                o["playlistPanelRenderer"]?.let { return add("Songs", it.list("contents")) }
                o["itemSectionRenderer"]?.let { s -> if (s.list("contents").any { item(it) != null }) return add("Songs", s.list("contents")) }
                o.values.forEach(::walk) }
            else -> {} } }
        d.obj("contents")?.let(::walk)
        val h = find(d, "musicResponsiveHeaderRenderer") ?: listOf("musicImmersiveHeaderRenderer", "musicVisualHeaderRenderer", "musicDetailHeaderRenderer", "musicHeaderRenderer").firstNotNullOfOrNull { find(d.obj("header"), it) }
        return Page(say(h.obj("title")), say(h.obj("straplineTextOne")).ifEmpty { say(h.obj("subtitle")) }, to(h.at("straplineTextOne", "runs", 0)).ifEmpty { null }, art(h.obj("thumbnail") ?: h), out)
    }
    /** The show's own feed lists its episodes. */
    private suspend fun episodes(id: String): Page {
        val s = J.parseToJsonElement(Net.text("https://itunes.apple.com/lookup?id=$id")).list("results").first(); val feed = s.str("feedUrl"); if (!feed.startsWith("https://")) throw IOException("feed")
        val name = s.str("collectionName"); val art = s.str("artworkUrl600"); val out = mutableListOf<Item>()
        Net.http.newCall(Request.Builder().url(feed).header("User-Agent", "SAM").build()).execute().use { r ->
            if (!r.isSuccessful) throw IOException("${r.code}")
            val x = android.util.Xml.newPullParser(); x.setFeature(org.xmlpull.v1.XmlPullParser.FEATURE_PROCESS_NAMESPACES, false); x.setInput(r.body!!.byteStream(), null)
            var title = ""; var file = ""; var long = 0.0; var inside = false
            while (out.size < 100) { when (x.next()) {
                org.xmlpull.v1.XmlPullParser.END_DOCUMENT -> break
                org.xmlpull.v1.XmlPullParser.START_TAG -> when (x.name) { "item" -> { inside = true; title = ""; file = ""; long = 0.0 }; "title" -> if (inside) title = x.nextText().trim(); "enclosure" -> if (inside) file = x.getAttributeValue(null, "url") ?: ""; "itunes:duration" -> if (inside) long = x.nextText().trim().split(":").fold(0.0) { a, b -> a * 60 + (b.toDoubleOrNull() ?: 0.0) } }
                org.xmlpull.v1.XmlPullParser.END_TAG -> if (x.name == "item") { inside = false; if (file.startsWith("https:")) out += Item(src = "air", id = file, title = title.take(180), by = name, art = art, d = long) } } }
        }
        return Page(name, s.str("artistName"), null, art, listOf(Section("Episodes", out)))
    }
}
