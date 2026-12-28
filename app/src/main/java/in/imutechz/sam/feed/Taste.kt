package `in`.imutechz.sam.feed

import android.content.Context
import android.net.Uri
import android.text.Html
import android.util.JsonReader
import android.util.JsonToken
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import `in`.imutechz.sam.core.Account
import `in`.imutechz.sam.core.Item
import `in`.imutechz.sam.core.J
import `in`.imutechz.sam.core.Net
import `in`.imutechz.sam.core.Store
import `in`.imutechz.sam.music.list
import `in`.imutechz.sam.music.obj
import `in`.imutechz.sam.music.str
import `in`.imutechz.sam.ui.Toast
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import okhttp3.Request
import java.io.BufferedInputStream
import java.io.IOException
import java.io.InputStream
import java.io.InputStreamReader
import java.text.NumberFormat
import java.util.Locale
import java.util.zip.ZipInputStream

/**
 * What the person likes on YouTube, read on this phone. The file is never sent to SAM; the list made from it goes to the account copy only after a yes ("tubeKept", core/Keep.kt).
 * Google gives apps no watch history, so that part comes from the file people can download at takeout.google.com.
 */
object Taste {
    /** channels: [id, name, weight], songs: [id, title, by, weight], as on the web. */
    @Serializable private data class Raw(val at: Double = 0.0, val channels: List<JsonArray> = emptyList(), val songs: List<JsonArray> = emptyList())
    data class Channel(val id: String, val name: String, val n: Int)
    private data class Song(val id: String, val title: String, val by: String, val n: Int)
    private data class Kept(val at: Long, val channels: List<Channel>, val songs: List<Song>)
    private fun JsonArray.s(k: Int) = (getOrNull(k) as? JsonPrimitive)?.contentOrNull ?: ""
    private fun JsonArray.n(k: Int) = (getOrNull(k) as? JsonPrimitive)?.doubleOrNull?.toInt() ?: 1

    internal lateinit var app: Context; private set
    private var readText: String? = null; private var readKept: Kept? = null
    private val kept: Kept? get() {
        val t = Store["ytTaste"]
        if (t !== readText) { readText = t; readKept = t?.let { runCatching { J.decodeFromString<Raw?>(it) }.getOrNull() }?.let { r -> Kept(r.at.toLong(), r.channels.map { Channel(it.s(0), it.s(1), it.n(2)) }, r.songs.map { Song(it.s(0), it.s(1), it.s(2), it.n(3)) }) } }
        return readKept
    }
    internal val at: Long get() = kept?.at ?: 0

    /** Once, when SAM starts: what Google hands back goes here. */
    fun start(c: Context) { app = c.applicationContext; Account.onTube = { read(it) } }

    /** YouTube or a history file is being read. */
    var busy by mutableStateOf(false); private set
    val connected: Boolean get() = kept != null
    /** Every channel in the feed, most watched first. */
    val all: List<Channel> get() = kept?.channels.orEmpty()
    /** "24 channels · 60 songs" */
    val line: String get() = kept?.let { k -> listOf(k.channels.size to "channel", k.songs.size to "song").joinToString(" · ") { (n, w) -> "$n $w" + if (n == 1) "" else "s" } } ?: "Shorts and music from what you like"
    fun songs(): List<Item> = kept?.songs.orEmpty().map { Item(id = it.id, title = it.title, by = it.by, art = "https://i.ytimg.com/vi/${it.id}/mqdefault.jpg") }
    /** Twelve channels at a time: the most watched first, and the rest take turns by day. */
    fun channels(): List<String> {
        val ids = all.map { it.id }; if (ids.size <= 12) return ids
        val rest = ids.drop(6); val from = ((System.currentTimeMillis() / 86_400_000L * 6) % rest.size).toInt()
        return ids.take(6) + (rest + rest).subList(from, from + minOf(6, rest.size))
    }

    private val channelId = Regex("UC[\\w-]{22}"); private val videoId = Regex("[\\w-]{11}")
    private fun plainBy(s: String) = s.removeSuffix(" - Topic").removeSuffix("VEVO")
    private fun keep(channels: List<Channel>, songs: List<Song>) {
        val c = LinkedHashMap<String, Channel>(); for (x in all + channels) if (channelId.matches(x.id)) c[x.id] = Channel(x.id, x.name.take(80), maxOf(x.n, c[x.id]?.n ?: 0))
        val s = LinkedHashMap<String, Song>(); for (x in kept?.songs.orEmpty() + songs) if (videoId.matches(x.id) && x.title.isNotEmpty()) s[x.id] = Song(x.id, x.title.take(140), plainBy(x.by).take(80), maxOf(x.n, s[x.id]?.n ?: 0))
        write(Kept(System.currentTimeMillis(), c.values.sortedByDescending { it.n }.take(300), s.values.sortedByDescending { it.n }.take(200)))
    }
    private fun write(k: Kept) {
        fun row(vararg a: Any) = JsonArray(a.map { if (it is Number) JsonPrimitive(it) else JsonPrimitive(it.toString()) })
        Store["ytTaste"] = J.encodeToString(Raw(k.at.toDouble(), k.channels.map { row(it.id, it.name, it.n) }, k.songs.map { row(it.id, it.title, it.by, it.n) }))
        Videos.fresh()
    }
    /** Takes one channel out of the feed. */
    fun drop(id: String) { val k = kept ?: return; write(k.copy(at = System.currentTimeMillis(), channels = k.channels.filter { it.id != id })) }
    fun forget() { Store["ytTaste"] = null; Videos.fresh(); Toast.say("YouTube removed from SAM") }

    // ---- Straight from Google
    /** Off until Google has checked SAM: before that everybody sees "Google hasn’t verified this app" (design/GOOGLE-VERIFY.md). The person’s own file needs no permission. */
    const val DIRECT = false
    private class Refused(val why: String) : IOException(why)
    private suspend fun get(path: String, token: String): JsonElement = withContext(Dispatchers.IO) {
        // no-store: these answers are the person's own and must not stay in the web cache.
        Net.http.newCall(Request.Builder().url("https://www.googleapis.com/youtube/v3/$path").header("Authorization", "Bearer $token").header("Cache-Control", "no-store").build()).execute().use { r ->
            val j = runCatching { J.parseToJsonElement(r.body!!.string()) }.getOrNull()
            if (!r.isSuccessful) throw Refused(j.obj("error").list("errors").firstOrNull().str("reason").ifEmpty { "${r.code}" }); j ?: throw IOException("empty")
        }
    }
    private suspend fun pages(path: String, token: String): List<JsonElement> {
        val out = ArrayList<JsonElement>(); var next = ""
        for (k in 0 until 4) { val r = get(path + if (next.isEmpty()) "" else "&pageToken=$next", token); out += r.list("items"); next = r.str("nextPageToken"); if (next.isEmpty()) break }
        return out
    }
    /** Reads follows and likes with a Google token, and says how it went. The token is not kept. */
    suspend fun read(token: String) {
        busy = true
        try {
            val (follows, likes) = coroutineScope { val a = async { pages("subscriptions?part=snippet&mine=true&order=relevance&maxResults=50", token) }; val b = async { pages("videos?part=snippet&myRating=like&maxResults=50", token) }; a.await() to b.await() }
            val (songs, other) = likes.partition { it.obj("snippet").str("categoryId") == "10" }
            keep(follows.mapIndexed { k, s -> val n = s.obj("snippet"); Channel(n.obj("resourceId").str("channelId"), n.str("title"), if (k < 10) 3 else 2) } + other.map { val n = it.obj("snippet"); Channel(n.str("channelId"), n.str("channelTitle"), 1) },
                songs.map { val n = it.obj("snippet"); Song(it.str("id"), n.str("title"), n.str("channelTitle"), 1) })
            Toast.say("YouTube connected")
        } catch (e: CancellationException) { throw e } catch (e: Exception) {
            val why = (e as? Refused)?.why ?: ""
            Toast.say(when { "quota" in why.lowercase() -> "Too many people today. Try again tomorrow."; "channelNotFound" in why || "subscriberNotFound" in why -> "This Google account has no YouTube channel."; !Net.online -> "No internet. Try again when you’re online."; else -> "Couldn’t read it. Try again." })
        } finally { busy = false }
    }

    // ---- From the Takeout file. It is counted while it is read, because years of history can be a very large file.
    private class Count {
        val channels = LinkedHashMap<String, Channel>(); val songs = LinkedHashMap<String, Song>(); var rows = 0; var follows = 0
        fun add(id: String, title: String, who: String, name: String, music: Boolean) {
            rows++
            if (music || name.endsWith(" - Topic") || name.endsWith("VEVO")) songs[id] = Song(id, title, name, (songs[id]?.n ?: 0) + 1) else channels[who] = Channel(who, name, (channels[who]?.n ?: 0) + 1)
        }
    }
    /** One line of subscriptions.csv: the channel's id, its address, its name. Other tables in the ZIP begin with something else. */
    private val follow = Regex("^\"?(UC[\\w-]{22})\"?,[^,]*,\"?(.*?)\"?\\s*$")
    internal fun followIn(line: String): Pair<String, String>? = follow.find(line)?.destructured?.let { (id, name) -> id to name.replace("\"\"", "\"") }
    private fun table(s: InputStream, n: Count) { InputStreamReader(s, Charsets.UTF_8).buffered().lineSequence().take(5000).forEach { l -> val (id, name) = followIn(l) ?: return@forEach; n.follows++; n.channels[id] = Channel(id, name, (n.channels[id]?.n ?: 0) + 2) } }
    private val wanted = Regex("(?:watch-history|history/[^/]*)\\.(?:json|html)$", RegexOption.IGNORE_CASE)
    /** Reads a Takeout file: ZIP, JSON or HTML. True when it held something. Says the result itself. */
    suspend fun file(u: Uri): Boolean {
        busy = true
        try {
            val n = Count(); val ok = withContext(Dispatchers.IO) { runCatching { app.contentResolver.openInputStream(u)!!.use { open(it, n) } }.isSuccess }
            if (n.rows + n.follows == 0) { Toast.say(if (ok) "No history or subscriptions found in that file." else "That file couldn’t be read. Choose the ZIP from Google."); return false }
            keep(n.channels.values.filter { it.n > 1 }, n.songs.values.toList())
            val f = NumberFormat.getIntegerInstance(Locale("en", "IN")); Toast.say(listOfNotNull(if (n.follows > 0) f.format(n.follows) + " channels" else null, if (n.rows > 0) f.format(n.rows) + " videos" else null).joinToString(" and ") + " read from your file"); return true
        } finally { busy = false }
    }
    private fun open(raw: InputStream, n: Count) {
        val s = BufferedInputStream(raw, 1 shl 16); s.mark(8); val zip = s.read() == 'P'.code && s.read() == 'K'.code; s.reset()
        if (!zip) { s.mark(64); val head = ByteArray(24).also { s.read(it) }.toString(Charsets.UTF_8).trimStart('\uFEFF', ' ', '\n', '\r'); s.reset(); return if (head.startsWith("[") || head.startsWith("<")) history(s, n) else table(s, n) }
        ZipInputStream(s).let { z -> while (true) { val e = z.nextEntry ?: break; if (e.isDirectory) continue; if (wanted.containsMatchIn(e.name)) history(z, n) else if (e.name.endsWith(".csv", true)) table(z, n) } }
    }
    private fun history(s: InputStream, n: Count) {
        val b = BufferedInputStream(s, 1 shl 16); b.mark(256); var c = b.read(); var k = 0
        while (k++ < 200 && (c <= 32 || c > 127) && c >= 0) c = b.read()
        b.reset(); val r = InputStreamReader(b, Charsets.UTF_8); if (c == '['.code) json(JsonReader(r), n) else html(r, n)
    }
    private val inUrl = Regex("[?&]v=([\\w-]{11})"); private val inChannel = Regex("channel/(UC[\\w-]{22})")
    private fun JsonReader.word(): String = if (peek() == JsonToken.STRING) nextString() else { skipValue(); "" }
    private fun json(r: JsonReader, n: Count) {
        r.isLenient = true; r.beginArray()
        while (r.hasNext()) {
            if (r.peek() != JsonToken.BEGIN_OBJECT) { r.skipValue(); continue }
            var title = ""; var url = ""; var header = ""; var name = ""; var by = ""; var first = true
            r.beginObject()
            while (r.hasNext()) when (r.nextName()) {
                "title" -> title = r.word(); "titleUrl" -> url = r.word(); "header" -> header = r.word()
                "subtitles" -> if (r.peek() != JsonToken.BEGIN_ARRAY) r.skipValue() else {
                    r.beginArray()
                    while (r.hasNext()) if (!first || r.peek() != JsonToken.BEGIN_OBJECT) r.skipValue() else { first = false; r.beginObject(); while (r.hasNext()) when (r.nextName()) { "name" -> name = r.word(); "url" -> by = r.word(); else -> r.skipValue() }; r.endObject() }
                    r.endArray()
                }
                else -> r.skipValue()
            }
            r.endObject()
            n.add(inUrl.find(url)?.groupValues?.get(1) ?: continue, title.removePrefix("Watched "), inChannel.find(by)?.groupValues?.get(1) ?: continue, name, header == "YouTube Music")
        }
    }
    private val watched = Regex("""watch\?v=([\w-]{11})[^>]*>([^<]*)</a>\s*<br\s*/?>\s*<a [^>]*channel/(UC[\w-]{22})[^>]*>([^<]*)</a>""")
    private fun bare(t: String) = if ('&' in t) Html.fromHtml(t, Html.FROM_HTML_MODE_LEGACY).toString() else t
    private fun html(r: InputStreamReader, n: Count) {
        // One "outer-cell" for each video watched.
        fun cell(t: String) = watched.findAll(t).forEach { m -> val (id, title, who, name) = m.destructured; n.add(id, bare(title), who, bare(name), t.lastIndexOf("YouTube Music<br", m.range.first) >= 0) }
        val rest = StringBuilder(); val part = CharArray(1 shl 16); val edge = "outer-cell"
        while (true) {
            val got = r.read(part); if (got < 0) break; val from = maxOf(0, rest.length - edge.length); rest.append(part, 0, got)
            var start = 0; var at = rest.indexOf(edge, from)
            while (at >= 0) { cell(rest.substring(start, at)); start = at + edge.length; at = rest.indexOf(edge, start) }
            if (start > 0) rest.delete(0, start)
            // A file that isn't built like that is read in big pieces.
            if (rest.length > 1 shl 20) { cell(rest.toString()); rest.setLength(0) }
        }
        cell(rest.toString())
    }
}
