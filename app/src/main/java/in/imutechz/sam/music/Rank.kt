package `in`.imutechz.sam.music

import `in`.imutechz.sam.core.Item
import kotlinx.serialization.Serializable
import java.text.Normalizer
import kotlin.math.abs
import kotlin.math.log10

/** One line of the catalogue's answer. [kind]: song | clip (the label's own video) | upload (somebody's video) | tube (any video, from YouTube's own search) | episode | album | single | artist | list. */
@Serializable internal data class Hit(val x: Item, val kind: String = "")
/** An answer to a search: what the catalogue takes for the best match, the rest, the ticket for the next page, and the words without typing mistakes. */
@Serializable internal data class Found(val top: Hit? = null, val hits: List<Hit> = emptyList(), val next: String? = null, val fixed: String? = null)

/**
 * Puts search answers in order: how well title and artist fit the words, how many people play it, and the catalogue's own order.
 * Only names and numbers, no Android, so it is checked by RankTest.
 */
internal object Rank {
    // ---- Words
    private val accents = Regex("[\\u0300-\\u036f]"); private val quotes = Regex("['’‘`]"); private val split = Regex("[^\\p{L}\\p{M}\\p{N}]+")
    fun words(t: String): List<String> = Normalizer.normalize(t, Normalizer.Form.NFKD).lowercase().replace(accents, "").replace(quotes, "").split(split).filter { it.isNotEmpty() }
    private fun indic(c: Char) = c in '\u0900'..'\u0DFF'
    private val pairs = listOf("aa" to "a", "ee" to "i", "oo" to "u", "ou" to "u", "sh" to "s", "ph" to "f", "kh" to "k", "gh" to "g", "th" to "t", "dh" to "d", "bh" to "b", "jh" to "j", "chh" to "ch", "w" to "v", "z" to "j", "q" to "k")
    /** One spelling for names people write in many ways: "aashiqui" and "ashiqui", "kesariya" and "kesaria". */
    fun fold(w: String): String { if (w.isEmpty() || indic(w[0])) return w; var s = w; for ((a, b) in pairs) s = s.replace(a, b); val o = StringBuilder(); for (c in s) if (o.isEmpty() || o.last() != c) o.append(c); return o.toString() }
    // The scripts of India stand in Unicode in the same order, so one row of sounds fits all of them. A dot is a letter without a sound of its own.
    private const val SOUNDS = "kkkknccccnttttnttttnnppppm.rrlllpsss."
    /** Only the sounds that stay the same in every spelling and script: "আমার", "amar" and "aamaar" are all "mr". */
    fun bones(w: String): String {
        val o = StringBuilder(); fun put(c: Char) { if (c != '.' && (o.isEmpty() || o.last() != c)) o.append(c) }
        var k = 0
        while (k < w.length) { val c = w[k]
            if (indic(c)) { val n = (c.code - 0x900) % 0x80; when { n == 0x02 -> put('n'); n == 0x19 -> { put('n'); if (w.getOrNull(k + 1)?.let { indic(it) && (it.code - 0x900) % 0x80 == 0x4D } == true) k += 2 }; n in 0x15..0x39 -> put(SOUNDS[n - 0x15]); n in 0x58..0x5F -> put("kkkcrrp."[n - 0x58]) } }
            else when (c) { 'c' -> put(if (w.getOrNull(k + 1) == 'h') 'c' else 'k'); 'k', 'q', 'x' -> put('k'); 'g' -> if (w.getOrNull(k - 1) != 'n') put('k'); 'j', 'z' -> put('c'); 't', 'd' -> put('t'); 'n' -> put('n'); 'p', 'b', 'f', 'v', 'w' -> put('p'); 'm' -> put('m'); 'r' -> put('r'); 'l' -> put('l'); 's' -> put('s'); in '0'..'9' -> o.append(c) }
            k++ }
        return o.toString()
    }
    private fun far(a: String, b: String): Int {
        if (abs(a.length - b.length) > 2) return 9
        var was = IntArray(b.length + 1) { it }
        for (i in 1..a.length) { val now = IntArray(b.length + 1); now[0] = i; for (j in 1..b.length) now[j] = minOf(was[j] + 1, now[j - 1] + 1, was[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1); was = now }
        return was[b.length]
    }
    /** A word with the forms it is compared in, worked out once. */
    private class Word(val w: String) { val f = fold(w); val b = bones(w); val local = indic(w[0]) }
    private fun near(a: Word, b: Word): Double {
        if (a.w == b.w) return 1.0
        if (a.local != b.local) return if (a.b.isEmpty() || a.b != b.b) 0.0 else if (a.b.length > 1) .9 else .55
        if (a.f == b.f) return .96
        val n = maxOf(a.f.length, b.f.length); val d = if (n > 3) far(a.f, b.f) else 9
        return when { n > 3 && d == 1 && a.f[0] == b.f[0] -> .85; d <= 2 && a.b.length > 2 && a.b == b.b -> .85; n > 6 && d == 2 -> .72; a.w.length > 2 && b.w.startsWith(a.w) -> .6; else -> 0.0 }
    }
    /** How much of [q] is found in [t], 0..1. Short words count half. */
    private fun cover(q: List<Word>, t: List<Word>): Double { if (q.isEmpty() || t.isEmpty()) return 0.0; var all = 0.0; var got = 0.0; for (a in q) { val w = if (a.w.length < 3) .5 else 1.0; all += w; got += w * t.maxOf { near(a, it) } }; return got / all }

    // ---- What the words ask for
    private val filler = setOf("song", "songs", "lyrics", "lyric", "lyrical", "video", "videos", "audio", "full", "official", "mp3", "hd", "4k", "gana", "gaan", "gaana", "music", "ka", "ki", "ke", "the", "a", "of", "movie", "film", "by", "from", "all", "গান", "गाना", "गाने")
    /** Words that say nothing about which song it is. The catalogue answers better without them. */
    private val noise = setOf("song", "songs", "lyrics", "lyric", "lyrical", "video", "audio", "full", "official", "mp3", "hd", "4k", "gana", "gaan", "gaana", "গান", "गाना", "गाने")
    fun ask(q: String): String { val l = q.trim().split(Regex("\\s+")); return l.filter { it.lowercase() !in noise }.joinToString(" ").ifEmpty { q.trim() }.take(100) }
    /** Other versions of a song, and how far each goes down when nobody asked for it. */
    private enum class Way(val down: Double, val find: Regex, val anywhere: Boolean = true, val inBy: Boolean = false) {
        KARAOKE(.9, Regex("kara?oke|minus one|without vocals?|backing track|sing[- ]?along", RegexOption.IGNORE_CASE), inBy = true),
        SLOWED(.7, Regex("slow(?:ed)?\\b.{0,12}reverb|\\bslowed|\\breverb|\\bsped[- ]?up|\\bspeed[- ]?up|nightcore|\\b8d\\b|bass[- ]?boost|jhankar", RegexOption.IGNORE_CASE), inBy = true),
        LOFI(.5, Regex("\\blo-?\\s?fi\\b|chill[- ]?out", RegexOption.IGNORE_CASE), inBy = true),
        INSTRUMENTAL(.65, Regex("instrumental|\\bbgm\\b|ringtone|music box|orchestral|(?:piano|flute|guitar|violin|sitar|cello|sax(?:ophone)?)\\s+(?:cover|version|special|instrumental)|\\b(?:on|for)\\s+(?:piano|flute|guitar|violin)", RegexOption.IGNORE_CASE)),
        COVER(.55, Regex("\\bcover(?:ed)?\\b|originally performed|made famous|in the style of|tribute|\\bfe?male version|(?-i:\\bAI\\b)|workout", RegexOption.IGNORE_CASE)),
        REMIX(.4, Regex("\\bre-?mix|mash-?up|\\bdj\\b|hardte(?:kk|ch)|\\bmix\\b|\\bmega ?mix|phonk", RegexOption.IGNORE_CASE)),
        LIVE(.25, Regex("\\blive\\b|unplugged|acoustic|concert", RegexOption.IGNORE_CASE), false),
        OTHER(.12, Regex("reprise|\\bversion\\b|\\bedit\\b|encore|\\btheme\\b", RegexOption.IGNORE_CASE), false);
    }
    private val inBrackets = Regex("[(\\[](.*?)(?:[)\\]]|$)"); private val afterLine = Regex("(?:\\s[-–|｜]|\\s?:)\\s(.*)$")
    /** What stands around the name: brackets, and what follows a dash or a line. */
    private fun around(t: String) = inBrackets.findAll(t).joinToString(" ") { it.groupValues[1] } + " " + (afterLine.find(t)?.groupValues?.get(1) ?: "")
    private fun way(x: Item): Way? { val whole = x.title + " · " + x.by; val a = around(x.title); return Way.entries.firstOrNull { it.find.containsMatchIn(if (it.inBy) whole else if (it.anywhere) x.title else a) } ?: Way.KARAOKE.takeIf { it.find.containsMatchIn(x.album ?: "") } }

    /** Karaoke, slowed, covers and the like, which nobody wants to be offered unasked. */
    fun odd(x: Item): Boolean = way(x).let { it != null && it.down > .3 } || never.containsMatchIn(x.title)
    /** True when the words ask for a version that mostly exists as somebody's video. */
    fun wantsVideo(q: String) = Way.entries.any { it.down > .3 && it.find.containsMatchIn(q) }

    private val cut = Regex("\\s*[(\\[].*$|\\s*[|｜].*$"); private val tail = Regex("[\\s\\-–:]+(?:(?:full|official|lyrical?|music|title|original|hd|4k|audio|video|single|ep|the)\\s*)*(?:video|audio|song|songs|lyrics?|lyrical|track|single|ep)\\s*$", RegexOption.IGNORE_CASE)
    /** The name without what stands around it: "Kesariya (From "Brahmastra")" is "kesariya". */
    fun bare(t: String): String = bares[t]
    /** Worked out once for each text: the same titles and singers are asked for at every row that comes on the screen. */
    private class Once<T : Any>(val make: (String) -> T) { private val had = java.util.concurrent.ConcurrentHashMap<String, T>(); operator fun get(t: String): T = had[t] ?: make(t).also { if (had.size > 4000) had.clear(); had[t] = it } }
    private val bares = Once { t -> val s = t.replace(cut, "").replace(tail, "").trim(); words(s.ifEmpty { t }).joinToString("") { fold(it) } }
    /** The name as it is written, without brackets and what follows a line: for headings. */
    fun short(t: String): String = t.replace(cut, "").replace(tail, "").trim().ifEmpty { t }
    private val names = Regex(",\\s*|\\s+&\\s+|\\s+x\\s+|\\s+feat\\.?\\s+", RegexOption.IGNORE_CASE)
    /** Every singer of a song, in one spelling. */
    fun singers(by: String): Set<String> = sung[by]
    private val sung = Once { by -> by.split(names).mapNotNull { n -> words(n).joinToString("") { fold(it) }.ifEmpty { null } }.toSet() }

    private val number = Regex("([\\d.,]+)\\s*([KMB]?)\\b", RegexOption.IGNORE_CASE)
    /** "1.3B plays" as a number. */
    fun count(t: String?): Double { val m = number.find(t ?: return 0.0) ?: return 0.0; return (m.groupValues[1].replace(",", "").toDoubleOrNull() ?: 0.0) * when (m.groupValues[2].uppercase()) { "K" -> 1e3; "M" -> 1e6; "B" -> 1e9; else -> 1.0 } }
    /** 0 for a thousand plays, 1 for ten billion. */
    private fun fame(n: Double) = if (n < 1) 0.0 else ((log10(n) - 3) / 7).coerceIn(0.0, 1.0)

    // ---- What is no song
    private val never = Regex("\\b(?:podcast|interview|jukebox|comment[ae]?ry|dialogues?|non-?stop|full movie|full album|ringtones?|audiobook|whatsapp status|\\d+ ?hours?)\\b", RegexOption.IGNORE_CASE)
    private val noClip = Regex("\\b(?:reactions?|reacts?|reacting|news|trailer|teaser|promo|scenes?|episode|ep\\.? ?\\d+|tutorial|lessons?|how to|explained|meaning|choreograph\\w*|choreo|dance|status|shorts?|making|behind the|review|unboxing|gameplay|comedy|announcement|all songs|top ?\\d+|best of|audition|indian idol|superstar singer|performance|notation|harmonium|wedding|vlog|movie)\\b", RegexOption.IGNORE_CASE)
    /** All of YouTube has everything, so more is left out there. */
    private val noTube = Regex("\\b(?:reactions?|reacts?|reacting|news|trailer|teaser|promo|scenes?|episode|ep\\.? ?\\d+|tutorial|lessons?|how to|explained|meaning|choreograph\\w*|choreo|dance (?:cover|video|performance|class|practice)|status|shorts?|making of|behind the|review|unboxing|gameplay|comedy|announcement|all songs|top ?\\d+|best of|audition|notation|harmonium|vlog|natok|speech|waz|lecture|highlights|interview|full album)\\b", RegexOption.IGNORE_CASE)
    /** Words that say a video is music, in its name or its channel's. */
    private val music = Regex("songs?\\b|lyric|music|audio|\\b(?:official|video|vevo|records?|cover|remix|lofi|lo-fi|live|ft|feat|prod|karaoke|unplugged|album|ost|gaan|gana|geet|gazal|ghazal|bhajan|sangeet|sings?|singer|band|melod\\w*|tunes?|studio)\\b|গান|সঙ্গীত|गाना|गीत|भजन", RegexOption.IGNORE_CASE)
    private fun song(h: Hit, asked: String, wants: Set<Way>): Boolean {
        val x = h.x; if (!x.isSong) return false; val clip = h.kind == "clip" || h.kind == "upload" || h.kind == "tube"
        if (h.kind == "episode" || x.d > 0 && (x.d < 40 || x.d > if (clip) 900 else 1800)) return false
        val odd = never.find(x.title)?.value ?: if (h.kind == "tube") noTube.find(x.title)?.value else if (clip) noClip.find(x.title)?.value else null
        if (odd != null && !asked.contains(odd, true)) return false
        val n = count(x.count)
        return when (h.kind) { "clip" -> n >= 50_000; "upload" -> { val w = way(x); if (w != null && w in wants) n >= 20_000 else w == null && n >= 1_000_000 }; else -> true }
    }

    // ---- Songs
    private class Scored(val tube: Boolean, val x: Item, val name: String, val by: Set<String>, val way: Way?, val fit: Double, val plays: Double, var score: Double)
    private fun same(a: Item, b: Item, an: String, bn: String, aw: Way?, bw: Way?, ab: Set<String>, bb: Set<String>): Boolean {
        if (a.key == b.key) return true; if (an != bn) return false
        val na = count(a.count); val likeTime = a.d == 0.0 || b.d == 0.0 || abs(a.d - b.d) < 4
        // The catalogue adds up the plays of one recording, on whatever album it stands.
        if (na >= 10_000 && a.count == b.count && likeTime) return true
        return aw == bw && ab.any { it in bb }
    }
    /**
     * The songs among [hits] in the best order for [q], without repeats of each other or of [shown] (what already stands above).
     * [wide]: the list goes on with all of YouTube, so other versions are welcome and few plays are no reason to leave a song out.
     * [top] is what the catalogue itself takes for the best match: it also knows songs by a line of their lyrics.
     */
    fun songs(q: String, hits: List<Hit>, top: Hit? = null, shown: List<Item> = emptyList(), wide: Boolean = false): List<Item> {
        val all = words(q); val asked = all.joinToString(" "); val wants = Way.entries.filter { it.find.containsMatchIn(q) }.toSet()
        val left = all.filter { w -> w !in filler && wants.none { it.find.containsMatchIn(w) } }.ifEmpty { all }.map(::Word); val joined = left.joinToString("") { it.f }
        val known = top?.takeIf { it.x.isSong }?.let { bare(it.x.title) }; val phrase = left.size > 3
        val fine = hits.filter { song(it, asked, wants) }; val songs = fine.filter { it.kind != "upload" && it.kind != "tube" }.map { bare(it.x.title) to count(it.x.count) }.filter { it.first.length > 3 }
        // Somebody's video of a song that is here as a song has nothing new, unless many more people know that video.
        fun again(h: Hit): Boolean { val t = words(h.x.title).joinToString("") { fold(it) }; val n = count(h.x.count) / 3; return way(h.x).let { it == null || it !in wants } && songs.any { it.second >= n && it.first in t } }
        var tubes = 0; val l = fine.filterNot { (it.kind == "upload" || it.kind == "tube" && !wide) && again(it) }.mapIndexed { n, h ->
            val k = if (h.kind == "tube") tubes++ else n   // two lists, each with its own order
            val x = h.x; val name = bare(x.title); val t = words(x.title.replace(cut, "").ifEmpty { x.title }).map(::Word); val whole = words(x.title).map(::Word); val by = words(x.by).map(::Word); val album = words(x.album ?: "").map(::Word)
            // "tumhi ho" is "tum hi ho" too.
            val together = if (joined.length > 4 && joined in name) .95 else 0.0
            val inTitle = maxOf(cover(left, t), cover(left, whole) * .95, together); val inBy = cover(left, by); val inBoth = cover(left, whole + by); val inAll = cover(left, whole + by + album)
            val fit = if (name == joined) 1.0 else maxOf(inTitle * (.72 + .28 * cover(t, left)), inBy * .92, cover(left, album) * .9, inBoth * .93, inAll * .85)
            val plays = count(x.count); val w = way(x)
            var s = fit + .35 / (1 + (shown.size + k) * .2) + .75 * fame(plays) - if (plays < 5000) .15 else 0.0
            if (w != null) s += if (w in wants) .5 else -w.down else if (wants.any { it.down > .3 }) s -= .5
            if (known != null && name == known && w == null && wants.isEmpty()) s += if (phrase) .9 else .3
            Scored(h.kind == "tube", x, name, singers(x.by), w, fit, plays, s)
        }
        if (l.isEmpty()) return emptyList()
        // When a title has all the words, one that has hardly any of them can't stand above it, however famous.
        if (l.any { it.fit > .85 }) for (s in l) if (s.fit < .5 && !(phrase && s.name == known)) s.score -= .35
        // The same name by somebody else, with a hundredth of the plays, is a cover also when it does not say so.
        val most = HashMap<String, Double>(); for (s in l) most.merge(s.name, s.plays, ::maxOf); for (x in shown) most.merge(bare(x.title), count(x.count), ::maxOf)
        val inWords = { s: Scored -> cover(s.by.map(::Word), left) > .8 }
        for (s in l) if (s.way == null && s.plays * 100 < (most[s.name] ?: 0.0) && !inWords(s)) s.score -= .45
        // Songs without any of the words stay only when many people play them; the rest of a list like that is noise.
        val head = shown.firstOrNull(); val sure = l.maxOf { it.fit } >= .7 || head != null && cover(left, words(head.title + " " + head.by).map(::Word)) >= .7
        val best = head?.let { count(it.count) } ?: l.maxByOrNull { it.score }?.plays ?: 0.0; val few = if (head == null) 999.0 else 4999.0
        // A video must have the words, and look like music unless it has nearly all of them.
        fun meant(s: Scored) = s.fit >= .8 || s.fit >= .5 && (s.plays >= 1e6 || music.containsMatchIn(s.x.title) || music.containsMatchIn(s.x.by))
        val good = l.sortedByDescending { it.score }.filterIndexed { k, s -> if (s.tube) meant(s) || !sure && k < 5 && !wide else if (sure && best >= 1e6 && s.plays in 1.0..few && !inWords(s)) false else if (sure) s.fit >= .55 || fame(s.plays) >= .6 && s.score > .4 else k < 3 || s.fit >= .3 || fame(s.plays) >= .3 }
        class Had(val x: Item, val name: String, val way: Way?, val by: Set<String>)
        val out = shown.mapTo(ArrayList()) { Had(it, bare(it.title), way(it), singers(it.by)) }; val from = out.size
        for (s in good) {
            if (out.any { same(s.x, it.x, s.name, it.name, s.way, it.way, s.by, it.by) }) continue
            val twins = out.filter { it.name == s.name }
            if (s.way != null && s.way !in wants && twins.count { it.way == s.way } >= if (wide) 3 else 1) continue   // one karaoke, one slowed, one remix is enough
            if (s.way == null && s.score < .9 && twins.count { it.way == null } >= if (wide) 12 else 4) continue   // and four singers
            out += Had(s.x, s.name, s.way, s.by)
        }
        return out.drop(from).map { it.x }
    }

    // ---- The rest
    private fun fit(q: List<Word>, t: String): Double { val l = words(t).map(::Word); return if (q.joinToString("") { it.f } == l.joinToString("") { it.f }) 1.0 else cover(q, l) * (.7 + .3 * cover(l, q)) }
    private fun asked(q: String): List<Word> = words(q).let { l -> l.filter { it !in filler }.ifEmpty { l } }.map(::Word)
    /** The artist or album the words name, or null when they mean a song. */
    fun top(q: String, found: Found?, artists: List<Item>, songs: List<Item> = emptyList()): Item? {
        val w = asked(q); val t = found?.top?.x
        if (t != null && (t.t == "artist" || t.t == "album")) return t.takeIf { it.t == "artist" || fit(w, it.title) > .6 }
        if (t != null && t.isSong && fit(w, t.title) > .75) return null
        val name = w.joinToString("") { it.f }; if (songs.firstOrNull()?.let { bare(it.title) == name } == true) return null
        return artists.firstOrNull { name.length > 3 && words(it.title).joinToString("") { x -> fold(x) } == name }
    }
    /** Whether [x] has the words of [q]. When the catalogue's best song has not, the song is somewhere else on YouTube. */
    fun has(q: String, x: Item): Boolean = cover(asked(q), words(x.title + " " + x.by + " " + (x.album ?: "")).map(::Word)) >= .82
    /** The words for YouTube's own search: one or two alone also mean films and people. */
    fun forTube(q: String): String = q.trim().take(100).let { if (words(it).size < 3 && words(it).none { w -> w in noise }) "$it song" else it }
    /** YouTube's spelling of the words, when it is another one. */
    fun spelled(q: String, fixed: String?): String { val f = fixed?.trim() ?: return q; val s = if (forTube(q) != q.trim().take(100)) f.removeSuffix(" songs").removeSuffix(" song") else f; return s.ifBlank { q } }
    fun artists(hits: List<Hit>): List<Item> = hits.map { it.x }.filter { it.t == "artist" }.distinctBy { words(it.title).joinToString("") }.take(12)
    /** The albums of the best [songs] first: whoever looks for a song wants its film, not singles with the same name. */
    fun albums(q: String, hits: List<Hit>, songs: List<Item> = emptyList()): List<Item> { val w = asked(q)
        val home = songs.take(5).filter { count(it.count) * 20 >= count(songs[0].count) && !it.albumId.isNullOrEmpty() && !it.album.isNullOrEmpty() && bare(it.album) != bare(it.title) }.map { Item(t = "album", id = it.albumId ?: "", title = it.album ?: "", by = it.by, art = it.art) }.distinctBy { it.id }.take(3)
        val named = hits.any { it.x.t == "album" && it.kind != "single" && fit(w, it.x.title) > .9 }
        val rest = hits.filter { it.x.t == "album" }.mapIndexed { k, h -> val by = fit(w, h.x.by) * .9; h to maxOf(fit(w, h.x.title), by) + .5 / (1 + k * .2) + if (h.kind == "single") -.35 else 0.0 }.sortedByDescending { it.second }.map { it.first.x }
        return (if (named) rest + home else home + rest).distinctBy { x -> bare(x.title) + singers(x.by).firstOrNull() }.distinctBy { it.id }
    }
    /** Playlists whose name fits. The editors' lists come back for almost any words, so they must fit too. */
    fun lists(q: String, hits: List<Hit>): List<Item> { val w = asked(q)
        val l = hits.filter { it.x.t == "list" }.map { it.x }.distinctBy { it.id }.mapIndexed { k, x -> Triple(x, cover(w, words(x.title).map(::Word)), .4 / (1 + k * .2) + .5 * fame(count(x.count ?: x.by.takeIf { "views" in it }))) }
        return l.filter { it.second >= .5 }.ifEmpty { l.take(4) }.sortedByDescending { it.second + it.third }.map { it.first }
    }
    /** What is on the phone and fits. */
    fun mine(q: String, songs: List<Item>): List<Item> { val w = asked(q); return songs.distinctBy { it.key }.map { x -> x to maxOf(fit(w, x.title), cover(w, words(x.title + " " + x.by + " " + (x.album ?: "")).map(::Word)) * .9) }.filter { it.second >= .55 }.sortedByDescending { it.second }.map { it.first } }
}
