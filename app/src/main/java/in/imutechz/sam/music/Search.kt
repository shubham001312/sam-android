package `in`.imutechz.sam.music

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import `in`.imutechz.sam.core.Store
import `in`.imutechz.sam.ui.Nav

/** What is being looked for. It stays while SAM is open, so opening an album and coming back shows the same results. */
internal object Search {
    /** What stands in the field. */
    var text by mutableStateOf("")
    /** The words that were really searched. Results show while this equals [text]. */
    var asked by mutableStateOf(""); private set
    var kind by mutableStateOf("all")
    /** The quick actions asked to listen as soon as this page is there. */
    var hear by mutableStateOf(false)
    fun clear() { text = ""; asked = ""; kind = "all" }
    val past: List<String> get() = Store.json("songSearches", emptyList<String>()).distinct()

    private val list = Regex("[?&]list=([\\w-]+)"); private val video = Regex("(?:[?&]v=|youtu\\.be/|shorts/|embed/|live/)([\\w-]{11})"); private val artist = Regex("/channel/(UC[\\w-]{22})")
    private fun tube(q: String) = q.contains("youtube.com/", true) || q.contains("youtu.be/", true)
    /** The video in a pasted YouTube link. */
    fun videoIn(q: String): String? = if (tube(q)) video.find(q)?.groupValues?.get(1) else null
    /** A list or an artist in a pasted link, as a page to open. Endless radio lists have no page. */
    private fun pageIn(q: String): String? = if (!tube(q)) null else list.find(q)?.groupValues?.get(1)?.takeIf { !it.startsWith("RD") || it.startsWith("RDCLAK") }?.let { if (it.startsWith("VL")) it else "VL$it" } ?: artist.find(q)?.groupValues?.get(1)
    /** The search key on Home: the page opens with the keyboard ready. */
    var type by mutableStateOf(false)
    fun open() { clear(); type = true; Nav.root("music/search") }
    fun isLink(q: String) = SamLinks.findIn(q) != null || pageIn(q) != null || videoIn(q) != null

    /** Searches for [words], or opens what a link points to. */
    fun go(words: String = text) {
        val q = words.trim(); if (q.isEmpty()) return clear()
        if (SamLinks.came(q)) return clear()
        pageIn(q)?.let { clear(); Nav.go("music/open/$it"); return }
        text = q; asked = q
        if (videoIn(q) == null) Store.put("songSearches", (listOf(q) + past.filter { !it.equals(q, true) }).take(10))
    }
}
/** Searches from anywhere in SAM. */
internal fun lookUp(words: String) { Search.kind = "all"; if (Nav.here.path != "music/search") Nav.root("music/search"); Search.go(words) }
