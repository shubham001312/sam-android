package `in`.imutechz.sam.music

import `in`.imutechz.sam.core.Account
import android.net.Uri
import android.util.Base64
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import `in`.imutechz.sam.core.Item
import `in`.imutechz.sam.core.J
import `in`.imutechz.sam.core.Me
import `in`.imutechz.sam.core.Net
import `in`.imutechz.sam.core.SITE
import `in`.imutechz.sam.core.Store
import `in`.imutechz.sam.core.main
import `in`.imutechz.sam.me.Allow
import `in`.imutechz.sam.play.Player
import `in`.imutechz.sam.ui.Nav
import `in`.imutechz.sam.ui.Orbit
import `in`.imutechz.sam.ui.Sheet
import `in`.imutechz.sam.ui.Toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import java.net.URLEncoder

// Links to songs and playlists that open in SAM. The server's side is app/cloud/links.js.

/** As many songs as one playlist link holds, and as much text as the server takes. */
private const val MOST = 300; private const val ROOM = 110_000
/** A shared playlist as the server keeps it. */
@Serializable internal data class SharedList(val name: String = "", val songs: List<Item> = emptyList())
/** Only what a link needs: no plays, no licences, nothing about the person. */
private fun light(s: Item) = Item(src = s.src, id = s.id, title = s.title.trim().take(120), by = s.by.trim().take(120), art = if (s.art.startsWith("https://")) s.art else "", d = s.d, live = s.live, byId = s.byId)

/** The link of one song. Its name and artist are in it, so nothing is saved anywhere and it works without internet. */
internal fun linkOf(s: Item): String {
    // A song from the person's own files is only on this phone.
    if (s.src == "file") return SITE
    val id = if (s.src == "air") Base64.encodeToString(s.id.toByteArray(), Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING) else s.id
    // The other covers follow from the id.
    val art = s.art.takeIf { it.startsWith("https://") && (s.src == "au" || s.src == "air" || s.id.startsWith("apple-")) }
    return "$SITE/s/${s.src}/$id" + listOf("t" to s.title.trim().take(100), "a" to s.by.trim().take(80), "p" to art, "l" to if (s.live) "1" else null).filter { !it.second.isNullOrEmpty() }.mapIndexed { n, (k, v) -> (if (n == 0) "?" else "&") + k + "=" + URLEncoder.encode(v, "UTF-8") }.joinToString("")
}

/** The link of a playlist, saved on SAM's server for as long as people open it. Null when it could not be made. The same list gives the same link. */
internal suspend fun linkOf(name: String, songs: List<Item>): String? {
    val can = songs.filter { it.isSong && it.src != "file" && it.title.isNotBlank() }.distinctBy { it.key }; if (can.isEmpty()) return null
    val (body, n) = withContext(Dispatchers.Default) { var size = 0; val l = can.take(MOST).map(::light).takeWhile { size += J.encodeToString(Item.serializer(), it).length + 1; size < ROOM }; J.encodeToString(SharedList.serializer(), SharedList(name.trim().take(80), l)) to l.size }
    return withContext(Dispatchers.Main.immediate) {
        val id = Net.once<String>("link|" + body.hashCode() + "|" + body.length + "|" + name, { it.length == 12 }) { Net.read(Net.post("/list", body)).str("id") }
        if (id != null && n < can.size) Toast.say("The link holds the first $n songs.")
        id?.let { "$SITE/s/$it" }
    }
}

/** Where links to SAM come in: from other apps, or pasted into the search. */
internal object SamLinks {
    /** One link waits here, also while Android closes SAM, until the first pages are done. */
    private const val WAITS = "openLink"
    private val ours = Regex("https?://sam\\.example\\.com/(?:s/[^\\s\"<>#]+|#/shared/[\\w-]{12})", RegexOption.IGNORE_CASE); private val code = Regex("[\\w-]{12}")
    private val shape = mapOf("yt" to Regex("[\\w-]{11}|apple-\\d{1,15}"), "au" to Regex("[A-Za-z0-9]{3,20}"), "ia" to Regex("[\\w.-]{1,120}/[\\w.%~!*'()/-]{1,900}"), "air" to Regex("https://[^\\s/@:?#%\\\\]+\\.[A-Za-z]{2,}(:\\d{1,5})?(/\\S{0,590})?"))
    private val tube = Regex("https://([^/]+\\.)?(youtube(-nocookie)?\\.com|youtu\\.be|googlevideo\\.com)(:\\d+)?(/.*)?", RegexOption.IGNORE_CASE)

    fun findIn(t: String): String? = ours.find(t)?.value
    /** True when [t] is a link of SAM's. It opens as soon as there is a page to open it on. */
    fun came(t: String): Boolean { val l = findIn(t) ?: return false; Store[WAITS] = l; return true }

    /** Opens the waiting link once the person has a profile and the first questions are over. */
    @Composable fun Land() {
        val link = Store[WAITS] ?: return; val known = Me.now != null; val path = Nav.here.path; val c = LocalContext.current
        LaunchedEffect(link, known, path) { if (!known || path == "welcome" || path == "allow" || path == "music" && Allow.due(c)) return@LaunchedEffect; Store[WAITS] = null; open(link) }
    }
    private fun open(link: String) {
        val u = Uri.parse(link); val p = u.encodedPath.orEmpty().removePrefix("/s/").trim('/')
        val to = if (link.contains("/#/shared/", true)) "shared/" + u.fragment.orEmpty().substringAfterLast('/') else if (code.matches(p)) "music/shared/$p" else null
        if (to != null) { Orbit.close(); Sheet.close(); Player.open = false; Nav.go(to); return }
        // A room where friends listen together.
        if (p.startsWith("j/")) { val c = Room.codeIn("/s/$p") ?: return Toast.say("This link is not complete. Ask for it again."); if (!Net.online) return Toast.say("No internet. Tap the link again when you are online."); Orbit.close(); Sheet.close(); Player.open = false; Room.join(c); Nav.go("music/duet"); return }
        // Somebody's own link: they want to be friends.
        if (p.startsWith("f/")) { val id = p.substring(2).uppercase(); if (!Regex("SAM[0-9A-F]{8}").matches(id)) return Toast.say("This link is not complete. Ask for it again."); val n = u.getQueryParameter("n")?.trim().orEmpty().take(24); val k = u.getQueryParameter("k")?.takeIf { Regex("[a-z0-9]{10}").matches(it) }.orEmpty(); Orbit.close(); Sheet.close(); Player.open = false; Linked.open(id, k, n); Nav.go("music/duet"); return }
        val s = songIn(u, p) ?: return Toast.say("This link is not complete. Ask for it again.")
        if (!Net.online && !Saved.onPhone(s)) return Toast.say("No internet. Tap the link again when you are online.")
        Orbit.close(); Sheet.close(); Player.radio(s); fill(s)
    }
    /** The picture of a song whose link brings none. */
    fun spare(src: String, id: String, live: Boolean) = when (src) { "yt" -> if (id.length == 11) "https://i.ytimg.com/vi/$id/mqdefault.jpg" else ""; "ia" -> "https://archive.org/services/img/" + id.substringBefore('/'); else -> if (live) "/art-radio.jpg" else if (src == "air") "/art-podcast.jpg" else "/art-lofi.jpg" }
    /** The song a link names, or null. A link can come from anyone, so its parts are checked as on the server. */
    private fun songIn(u: Uri, p: String): Item? {
        val src = p.substringBefore('/'); val raw = p.substringAfter('/', "")
        val id = if (src != "air") raw else runCatching { String(Base64.decode(raw, Base64.URL_SAFE)) }.getOrDefault("")
        if (shape[src]?.matches(id) != true || "/../" in "/$id/" || tube.matches(id)) return null
        fun q(k: String) = u.getQueryParameter(k)?.trim().orEmpty()
        val live = src == "air" && q("l") == "1"; val title = q("t").take(120)
        if (title.isEmpty() && id.startsWith("apple-")) return null
        val art = q("p").takeIf { it.startsWith("https://") } ?: spare(src, id, live)
        return Item(src = src, id = id, title = title.ifEmpty { if (live) "Live radio" else if (src == "air") "Podcast" else "Shared song" }, by = q("a").take(120), art = art, live = live)
    }
    /** The song plays at once with the link's own words. Its real name, cover and artist follow from the catalogue. */
    private fun fill(s: Item) = main.launch {
        val x = whole(listOf(s)).first(); if (x === s) return@launch
        Player.named(x)
    }
    private fun Item.same(o: Item) = src == o.src && id == o.id
    /** Songs from links say nothing about licences. The free catalogues are asked, so only what may really be kept can be downloaded. */
    suspend fun whole(l: List<Item>): List<Item> {
        val free = l.filter { it.src == "au" }.map { it.id }.distinct().chunked(50).flatMap { Tunes.tracks(it) }
        val open = l.filter { it.src == "ia" }.map { it.id.substringBefore('/') }.distinct().take(8).flatMap { Tunes.openAlbum(it).songs }
        val tube = l.singleOrNull()?.takeIf { it.isYt && it.id.length == 11 }?.let { Tunes.radioOf(it) }.orEmpty()
        val known = (free + open + tube).associateBy { it.key }; return if (known.isEmpty()) l else l.map { known[it.key] ?: it }
    }
}
