package `in`.imutechz.sam.music

import `in`.imutechz.sam.core.Item
import `in`.imutechz.sam.core.Me
import `in`.imutechz.sam.core.Store
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

/** A friend as SAM knows them: the first name and the songs that came with their invite. [id] is the code of its link. */
@Serializable data class Friend(val id: String, val name: String, val songs: List<Item> = emptyList(), val at: Long = 0)

/**
 * Two friends, one mix. Each sends the other a link with their favourite songs, and both phones work out the same mix from the two lists,
 * another one every day. SAM's server only keeps the two lists like every shared playlist; it doesn't know who belongs to whom.
 */
internal object Duet {
    /** An invite is an ordinary shared playlist with this at the end of its name, so it also opens in a browser and in an older SAM. */
    private const val MARK = " · SAM duet"
    /** Whoever made the playlist called [list], when it is an invite. */
    fun hostOf(list: String): String? = if (list.endsWith(MARK)) list.removeSuffix(MARK).trim().ifEmpty { "Your friend" } else null

    private val known = Known("friends") { Store.json("friends", emptyList<Friend>()) }
    val friends: List<Friend> get() = known.get()
    fun friend(id: String) = friends.firstOrNull { it.id == id }
    /** The same friend with a newer invite takes the place of the old one. */
    fun meet(id: String, name: String, songs: List<Item>) { Store.put("friends", (listOf(Friend(id, name, songs, System.currentTimeMillis())) + friends.filter { it.id != id && it.name != name }).take(20)) }
    fun leave(f: Friend) = Store.put("friends", friends.filter { it.id != f.id })

    /** What this phone sent last: the mix is made from it, so both phones have the same two lists. */
    @Serializable private data class Sent(val link: String = "", val name: String = "", val songs: List<Item> = emptyList(), val at: Long = 0)
    private val sent get() = Store.json("duetSent", Sent())
    val invited get() = sent.link.isNotEmpty()
    fun isMine(id: String) = sent.link.endsWith("/$id")
    private fun nameNow() = Me.now?.name?.trim()?.split(Regex("\\s+"))?.firstOrNull().orEmpty().take(30).ifEmpty { "A friend" }
    suspend fun mine(): List<Item> = sent.songs.ifEmpty { best() }
    /** Never songs that came from somebody's YouTube: an invite can be opened by anyone who has the link. */
    private suspend fun best(): List<Item> { return withContext(Dispatchers.Default) { Likes(Lists.heard.values, Lists.liked, Lists.played, emptyList(), Lists.kept).best(50) }.filterNot(Tunes::hides) }
    /** The link to send. The same one for a month, so every friend mixes with the same songs. Null when it could not be made, empty when SAM knows too little of them yet. */
    suspend fun invite(): String? {
        val had = sent; val name = nameNow(); if (had.link.isNotEmpty() && had.name == name && System.currentTimeMillis() - had.at < 30 * 86400_000L) return had.link
        val songs = best(); if (songs.size < 8) return ""
        val link = linkOf(name + MARK, songs) ?: return null; Store.put("duetSent", Sent(link, name, songs, System.currentTimeMillis())); return link
    }

    /** Forty songs of both. The same on both phones: it doesn't matter who is [a] and who is [b], and chance has no part in it. */
    fun mix(a: List<Item>, b: List<Item>, day: Int, n: Int = 40): List<Item> {
        // Every song has another place every day, the same one on every phone.
        fun place(s: Item) = ((s.key.hashCode() xor (day * 7919)) * -1640531527).let { it xor (it ushr 15) }
        val inA = a.distinctBy(Likes::nameOf); val inB = b.distinctBy(Likes::nameOf); val na = inA.associateBy(Likes::nameOf); val nb = inB.associateBy(Likes::nameOf)
        val both = na.keys.filter { it in nb }.map { k -> minOf(na.getValue(k), nb.getValue(k), compareBy { it.key }) }.sortedBy(::place).take(n / 3)
        val one = inA.filter { Likes.nameOf(it) !in nb }.sortedBy(::place); val two = inB.filter { Likes.nameOf(it) !in na }.sortedBy(::place)
        // Who begins is decided by the songs, not by whose phone it is.
        val (x, y) = if ((one.minOfOrNull { it.key } ?: "") <= (two.minOfOrNull { it.key } ?: "")) one to two else two to one
        val out = ArrayList<Item>(); val turns = (0 until maxOf(x.size, y.size)).flatMap { k -> listOfNotNull(x.getOrNull(k), y.getOrNull(k)) }
        // A song both like after every two others.
        val shared = both.iterator(); turns.forEachIndexed { k, s -> if (k % 2 == 0 && shared.hasNext()) out += shared.next(); out += s }; while (shared.hasNext()) out += shared.next()
        return out.take(n)
    }
    /** Singers both listen to, the ones with the most songs first, written as the songs write them. */
    fun common(a: List<Item>, b: List<Item>): List<String> {
        fun count(l: List<Item>) = HashMap<String, Pair<String, Int>>().also { m -> l.forEach { s -> s.by.split(comma).map { it.trim() }.filter { it.isNotEmpty() }.forEach { n -> Rank.singers(n).firstOrNull()?.let { k -> m[k] = n to (m[k]?.second ?: 0) + 1 } } } }
        val x = count(a); val y = count(b); return x.keys.filter { it in y }.sortedWith(compareByDescending<String> { x.getValue(it).second + y.getValue(it).second }.thenBy { it }).map { x.getValue(it).first }
    }
    private val comma = Regex(",\\s*|\\s+&\\s+")
    /** "You both like Asha, Rafi and Lata" */
    fun words(l: List<String>) = when (l.size) { 0 -> "Different tastes, one mix"; 1 -> "You both like ${l[0]}"; else -> l.take(3).let { "You both like " + it.dropLast(1).joinToString() + " and " + it.last() } }
}
