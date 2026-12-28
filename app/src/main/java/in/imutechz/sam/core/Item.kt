@file:OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
package `in`.imutechz.sam.core

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.Serializable

/**
 * One thing in a music list: a song, artist, album, playlist, mood or podcast. Same shape as the server sends and SAM 2 saved.
 * [t]: song | artist | album | list | mood | show. [src] of a song:
 * Both are always written, because SAM 2 reads the account copy too and expects them.
 * yt (YouTube's own player), au (Audius), ia (Internet Archive), air (radio or podcast; [id] is the address), file (from this phone).
 */
@Serializable
data class Item(
    @EncodeDefault val t: String = "song", @EncodeDefault val src: String = "yt", val id: String = "", val title: String = "", val by: String = "", val byId: String? = null,
    val album: String? = null, val albumId: String? = null, val art: String = "", val d: Double = 0.0, val v: Int = 0, val live: Boolean = false,
    val keep: Boolean = false, val lic: String? = null, val params: String? = null, val color: String? = null, val clip: String? = null,
    val own: Boolean = false, val other: Boolean = false, val tries: Int = 0, val count: String? = null,
) {
    val key get() = "$src:$id"
    val isSong get() = t == "song"
    val isYt get() = src == "yt"
}
fun Item?.same(o: Item?) = this != null && o != null && src == o.src && id == o.id

@Serializable data class More(val id: String, val params: String? = null)
@Serializable data class Section(val title: String = "", val items: List<Item> = emptyList(), val more: More? = null)
/** An answer of the server's /tunes. */
@Serializable data class Page(val title: String = "", val sub: String = "", val byId: String? = null, val art: String = "", val sections: List<Section> = emptyList(), val items: List<Item> = emptyList(), val words: List<String> = emptyList(), val failed: Boolean = false, val busy: Boolean = false) {
    val songs get() = sections.flatMap { it.items }.filter { it.isSong }
    val good get() = !failed && !busy && (sections.isNotEmpty() || items.isNotEmpty() || words.isNotEmpty())
}

/** Pictures come in the size that is needed. */
fun sized(u: String, n: Int) = if ("=w" in u) u.replace(googleSize, "=w$n-h$n") else if ("bb." in u) u.replace(appleSize, "/${n}x${n}bb.") else u
private val googleSize = Regex("=w\\d+-h\\d+"); private val appleSize = Regex("/\\d+x\\d+bb\\.")
fun clock(s: Double): String { val n = maxOf(0, s.toLong()); val h = n / 3600; val m = n / 60 % 60; return (if (h > 0) "$h:" + m.toString().padStart(2, '0') else "$m") + ":" + (n % 60).toString().padStart(2, '0') }
