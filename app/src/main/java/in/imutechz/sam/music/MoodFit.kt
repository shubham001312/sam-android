package `in`.imutechz.sam.music

import `in`.imutechz.sam.core.Item
import `in`.imutechz.sam.core.Section
import kotlinx.serialization.Serializable
import kotlin.math.pow
import kotlin.random.Random

/** How often a tile was opened, faded to [day]. */
@Serializable internal data class Visits(val n: Double = 0.0, val day: Int = 0)

/**
 * What of a category fits a person: which lists, which pictures, in which order. YouTube's moods name no singers, so a list there is judged by its title;
 * genres name theirs. Only names and numbers, no Android and no internet, so it is checked by MoodFitTest.
 */
internal object MoodFit {
    private fun any(words: String) = Regex("(?:$words)", RegexOption.IGNORE_CASE)
    // ---- Languages, as lists name them. The special ones first: "Desi" and "Indian" stand for everything from Bombay.
    private val names = linkedMapOf(
        "bangla" to any("\\b(?:bengali|bangla)\\b|বাংলা"), "punjabi" to any("\\b(?:punjabi|panjabi|bhangra)\\b|ਪੰਜਾਬੀ"), "tamil" to any("\\b(?:tamil|kollywood)\\b|தமிழ்"), "telugu" to any("\\b(?:telugu|tollywood)\\b|తెలుగు"),
        "kpop" to any("\\bk-?(?:pop|drama|r&b|hip-?hop|ballads?|hitlist)\\b|\\bkorean?\\b|\\bnugaze\\b"), "devotional" to any("\\b(?:devotional|bhakti|bhajans?|mantras?|aarti|kirtan)\\b"),
        "other" to any("\\b(?:malayalam|mollywood|kannada|sandalwood|marathi|gujarati|bhojpuri|haryanvi|odia|assamese|rajasthani|carnatic|turk\\w*|türk\\w*|arab\\w*|khaleeji|iraqi|egyptian|persian|african|afro\\w*|latin\\w*|música|musica|spanish|español|mexican\\w*|bachata|salsa|sertanejo|pagode|cumbias?|boleros?|reggaeton|rom[aá]nticas?|brazil\\w*|brasil\\w*|funk carioca|italian|french|german|russian|ukrainian|polish|japan\\w*|j-?(?:pop|lofi|rock|rap)|mandopop|cantopop|dandiya|garba|el|los|las|ellas|perre\\w*|cafecito|néctar|solas|heisei|anime|chinese|mandarin|canto\\w*|thai|opm|indonesia\\w*|galau|dangdut|merengue|banda|zouk|oud|oriental|vietnam\\w*)\\b"),
        "hindi" to any("\\b(?:hindi|bollywood|desi|indian?|i-pop|filmi|hindustani|ghazals?|sufi)\\b|हिन्दी|हिंदी"),
    )
    /** The language a title names. "" when it names none, "other" for one SAM does not offer. */
    fun tongue(title: String): String = tongues[title] ?: (names.entries.firstOrNull { it.value.containsMatchIn(title) }?.key ?: "").also { if (tongues.size > 3000) tongues.clear(); tongues[title] = it }
    private val tongues = java.util.concurrent.ConcurrentHashMap<String, String>()
    /** The languages that count in a category called [tile]: its own before the person's. Pop is the name of the English page. */
    fun speaks(tile: String, langs: List<String>): List<String> = own(tile).let { if (it.isEmpty()) langs else listOf(it) + (langs - it) }
    private fun own(tile: String) = if (tile == genreWord["english"]) "english" else tongue(tile)
    /** What a list on the page of [tile] is sung in. One that says nothing is in the page's language, and on a page without one in English. */
    private fun sung(x: Item, tile: String, row: String = "") = tongue(x.title).ifEmpty { tongue(row) }.ifEmpty { own(tile).ifEmpty { "english" } }
    /** The row that says the language of a list which does not: "DJ Tod Party" stands under "Indian party". */
    private fun places(sections: List<Section>): Map<String, String> = HashMap<String, String>().apply { sections.filter { tongue(it.title).isNotEmpty() }.forEach { s -> s.items.forEach { putIfAbsent(it.id, s.title) } } }

    // ---- Lists
    /** How well a list fits: above 1 it is in one of their languages, below 0 in a foreign one. Singers they like lift it. */
    fun list(x: Item, tile: String, langs: List<String>, likes: Likes, row: String = ""): Double {
        val k = speaks(tile, langs).indexOf(sung(x, tile, row))
        return (if (k >= 0) 2 - .2 * k else if (tongue(x.title + " " + row).isEmpty()) .5 else -2.0) + 1.5 * likes.of(x.by).coerceAtLeast(-.5)
    }
    private fun lists(sections: List<Section>) = sections.flatMap { it.items }.filter { it.t == "list" }.distinctBy { it.id }
    /** People's own lists stand last on a genre's page, and most of them have a hundred listeners. */
    private fun Section.crowd() = title.startsWith("Community")
    /** Moods in which the words count. In the others, and in a kind of music like Jazz, a list without a language is for everybody. */
    private val inWords = setOf("Chill", "Party", "Romance", "Sad", "Feel good", "Energize", "Commute", "Workout")
    /**
     * The [n] lists of a page the songs are taken from: two in the first language, one in each other, others every day.
     * Lists in none of their languages only when nothing [more] was found.
     */
    fun sources(sections: List<Section>, tile: String, langs: List<String>, likes: Likes, day: Int, n: Int = 5, more: Boolean = false): List<Item> {
        val all = lists(sections.filterNot { it.crowd() }).ifEmpty { lists(sections) }; val speak = speaks(tile, langs); val row = places(sections); val any = all.groupBy { sung(it, tile, row[it.id].orEmpty()) }
        val fit = any.filterKeys { it in speak || it != "other" && tile !in inWords && it == own(tile).ifEmpty { "english" } }
        val groups = fit.ifEmpty { if (more) emptyMap() else any.filterKeys { it == "english" } }.toList().sortedBy { (t, _) -> speak.indexOf(t).let { if (it < 0) 99 else it } }
            .map { (_, l) -> val best = l.sortedByDescending { list(it, tile, langs, likes, row[it.id].orEmpty()) }.take(8); val from = Math.floorMod(day, best.size); (best.drop(from) + best.take(from)).toMutableList() }
        val out = ArrayList<Item>(); var round = 0
        while (out.size < n && groups.any { it.isNotEmpty() }) { groups.forEachIndexed { k, g -> repeat(if (k == 0 && round == 0) 2 else 1) { g.removeFirstOrNull()?.let(out::add) } }; round++ }
        return out.take(n)
    }
    /** The person's first two languages in which a mood has no list at all. English has some everywhere. */
    fun missing(sections: List<Section>, langs: List<String>): List<String> { val row = places(sections); val there = lists(sections).map { sung(it, "", row[it.id].orEmpty()) }.toSet(); return langs.take(2).filter { it != "english" && it !in there } }

    /** Words that stand for each mood: what to look for, and what a list's title must say. */
    private val moodWords = mapOf(
        "Chill" to ("chill" to "chill|relax|lo-?fi|soft|calm|unplugged|acoustic|sooth|mellow"), "Focus" to ("lofi" to "lo-?fi|focus|study|instrumental|relax|calm|piano|flute"), "Party" to ("party" to "party|dance|\\bdj\\b"),
        "Romance" to ("romantic" to "roman|love|prem|ishq|pyaa?r"), "Workout" to ("workout" to "work ?out|gym|energ|motivat|beats"), "Sleep" to ("relaxing" to "sleep|night|relax|sooth|calm|soft|lo-?fi"), "Sad" to ("sad" to "\\bsad|heart|break ?up|broken|dard|judaa?i"),
        "Feel good" to ("happy" to "happy|feel|cheer|dance|upbeat|mood"), "Energize" to ("dance" to "energ|dance|upbeat|party|power|motivat"), "Commute" to ("travel" to "travel|road ?trip|driv|journey|safar"), "Gaming" to ("rap" to "gam|energ|rap|hip-? ?hop|phonk"))
    /** What to look for when a mood has no list in [lang]: "Bengali sad songs". */
    fun ask(mood: String, lang: String): String = "${genreWord[lang] ?: lang} ${moodWords[mood]?.first ?: mood.lowercase()} songs"
    /** People's lists that say both the language and the mood and have listeners, the most played ones in turn. */
    fun named(found: List<Item>, mood: String, lang: String, day: Int): List<Item> {
        val says = any(moodWords[mood]?.second ?: Regex.escape(mood)); val l = found.filter { it.t == "list" && tongue(it.title) == lang && says.containsMatchIn(it.title) && Rank.count(it.count) >= 5000 }.distinctBy { it.id }.sortedByDescending { Rank.count(it.count) }.take(4)
        val from = if (l.isEmpty()) 0 else Math.floorMod(day, l.size); return l.drop(from) + l.take(from)
    }

    // ---- Songs
    private val quiet = any("\\blo-?\\s?fi\\b|chill|instrumental|piano|flute|guitar|violin|sitar|cello|slowed|reverb|theme|orchestral|acoustic"); private val loud = any("re-?mix|mash-?up|\\bdj\\b|\\bmix\\b|\\bedit\\b|phonk|workout|bass"); private val never = any("kara?oke|jukebox|non-?stop|\\bhours?\\b|ringtone|status|podcast|full album")
    /** Versions that are odd elsewhere belong here: lofi to focus, a remix at a party. */
    fun belongs(tile: String, x: Item): Boolean = !Rank.odd(x) || !never.containsMatchIn(x.title) && when (tile) { "Focus", "Sleep", "Chill", "Classical", "Jazz" -> quiet.containsMatchIn(x.title); "Party", "Workout", "Energize", "Gaming", "Dance & electronic" -> loud.containsMatchIn(x.title); else -> false }
    /** [n] songs of a category for one person: singers they like first, new ones from the same lists between them. The same all day, for chance goes by [day]. [shown] is what stood there on the days before. */
    fun songs(n: Int, from: List<List<Item>>, tile: String, langs: List<String>, likes: Likes, day: Int, shown: Set<String> = emptySet()): List<Item> {
        val speak = speaks(tile, langs); val foreign = own(tile) == "other"   // who opens Kannada wants to see Kannada
        return likes.pick(n, from, emptyList(), speak, shown, by = Random(day * 31 + tile.hashCode())) { belongs(tile, it) && (foreign || likes.reads(it.title, speak)) }
    }
    /** Songs whose covers may stand on a tile, the best first: by a singer they like, others each day. [worn] says how many tiles show each singer already. */
    fun covers(songs: List<Item>, tile: String, likes: Likes, day: Int, worn: Map<String, Int> = emptyMap()): List<Item> {
        val chance = Random(day * 37 + tile.hashCode())
        return songs.filter { it.isSong && it.art.startsWith("https:") && belongs(tile, it) }.distinctBy { face(it.art) }.map { it to likes.of(it.by) }.filter { it.second > .2 }
            // A cover is square. A video's picture is cut off at both sides.
            .map { (x, love) -> x to love + .5 * chance.nextDouble() - .35 * (worn[who(x)] ?: 0) + if ("ytimg.com" in x.art) 0.0 else .3 }.sortedByDescending { it.second }.map { it.first }
    }
    fun who(x: Item) = Rank.singers(x.by).firstOrNull() ?: ""
    /** The same picture in any size. */
    fun face(url: String) = url.substringBefore("=w")
    /** The first of [covers] no other tile shows. */
    fun free(covers: List<Item>, shown: Collection<String>): Item? { val used = shown.mapTo(HashSet(), ::face); return covers.firstOrNull { face(it.art) !in used } }

    // ---- Order
    /** Tiles they open often, then their languages, then the rest as YouTube has it. */
    fun order(tiles: List<Item>, opens: Map<String, Visits>, langs: List<String>, day: Int): List<Item> = tiles.map { x ->
        val often = opens[x.title]?.let { fade(it, day) } ?: 0.0; val k = langs.indexOf(own(x.title))
        x to (if (often > .6) often else 0.0) + if (k < 0) 0.0 else if (x.title == genreWord[langs[k]]) 1.5 - .1 * k else .8 - .05 * k
    }.sortedByDescending { it.second }.map { it.first }
    private fun fade(o: Visits, day: Int) = o.n * .5.pow((day - o.day).coerceAtLeast(0) / 14.0)
    fun opened(opens: Map<String, Visits>, tile: String, day: Int): Map<String, Visits> = (opens + (tile to Visits(fade(opens[tile] ?: Visits(), day) + 1, day))).entries.sortedByDescending { fade(it.value, day) }.take(40).associate { it.toPair() }
    /** Any list of artists, albums or playlists with the singers they like first, then their languages. What says nothing about either keeps its place. */
    fun first(l: List<Item>, langs: List<String>, likes: Likes): List<Item> = l.sortedByDescending { x -> val k = if (x.t == "artist") -1 else langs.indexOf(tongue(x.title)); maxOf(0.0, likes.of(if (x.t == "artist") x.title else x.by)) + if (k < 0) 0.0 else .4 - .05 * k }
    /** What stands below the songs: the lists that fit on top, then YouTube's rows, those with more fitting ones first and people's own lists last. */
    fun rows(sections: List<Section>, tile: String, langs: List<String>, likes: Likes): List<Section> {
        val row = places(sections); val fit = lists(sections.filterNot { it.crowd() }).map { it to list(it, tile, langs, likes, row[it.id].orEmpty()) }.filter { it.second > 1 }.sortedByDescending { it.second }.map { it.first }.take(12).takeIf { it.size > 2 && sections.size > 1 }.orEmpty(); val up = fit.map { it.id }.toSet()
        return listOf(Section("Playlists for you", fit)).filter { it.items.isNotEmpty() } + sections.mapNotNull { s ->
            val rest = s.items.filter { it.id !in up }.map { it to if (it.t == "list") list(it, tile, langs, likes, row[it.id].orEmpty()) else maxOf(0.0, likes.of(it.by)) }.sortedByDescending { it.second }; if (rest.isEmpty()) return@mapNotNull null
            s.copy(items = rest.map { it.first }) to if (s.crowd()) -9.0 else if (rest[0].first.t == "list") rest.take(5).map { it.second }.average() else 1.0
        }.sortedByDescending { it.second }.map { it.first }
    }
}
