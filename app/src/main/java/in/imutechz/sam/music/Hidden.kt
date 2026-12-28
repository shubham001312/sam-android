package `in`.imutechz.sam.music

import `in`.imutechz.sam.core.Item

/**
 * Songs the person never wants to be given again. They stand in the list of blocked artists ("blockedArtists") as "song|key|title|singers", so they travel
 * with the account like those, and every page that looks at that list follows. The title with one of its singers catches the same song in another video.
 */
internal object Hidden {
    private const val MARK = "song|"
    private const val MOST = 150
    private val general = setOf("mashup", "jukebox", "nonstop", "medley", "theme", "intro", "remix", "lofi").mapTo(HashSet(), Rank::bare)
    /** Empty when it does not tell one song from another: "Sunday Suspense | Feluda" is a series, "Mashup (Sad)" is one of many. Then only the key counts. */
    private fun title(s: Item) = if (s.title.any { it == '|' || it == '｜' }) "" else Rank.bare(s.title).take(80).let { if (it in general) "" else it }
    /** [lines] with [s] hidden too, the newest first and at most [MOST] songs: the account copies the beginning of the list. */
    fun with(lines: List<String>, s: Item): List<String> { var n = 0; return (listOf(line(s)) + lines).distinct().filter { !it.startsWith(MARK) || ++n <= MOST } }
    fun line(s: Item) = MARK + s.key + "|" + title(s) + "|" + Rank.singers(s.by).sorted().take(6).joinToString(",").take(120)
    fun isSong(line: String) = line.startsWith(MARK)
    /** The songs in the saved [lines]. */
    class Set(lines: Collection<String>) {
        private val keys = HashSet<String>(); private val names = HashMap<String, HashSet<String>>()
        init { for (l in lines) if (l.startsWith(MARK)) { val p = l.removePrefix(MARK).split("|"); keys += p[0]; if (p.size > 2 && p[1].isNotEmpty()) names.getOrPut(p[1]) { HashSet() } += p[2].split(",").filter { it.isNotEmpty() } } }
        operator fun contains(s: Item) = keys.isNotEmpty() && (s.key in keys || title(s).let { if (it.isEmpty()) null else names[it] }?.let { by -> Rank.singers(s.by).any { it in by } } == true)
    }
    /** [lines] without everything that hides [s]. */
    fun without(lines: List<String>, s: Item) = lines.filterNot { it.startsWith(MARK) && s in Set(listOf(it)) }
}
