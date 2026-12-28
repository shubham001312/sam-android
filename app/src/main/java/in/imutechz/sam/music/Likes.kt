package `in`.imutechz.sam.music

import `in`.imutechz.sam.core.Item
import kotlin.math.ln
import kotlin.math.pow
import kotlin.random.Random

/**
 * What the person likes, in numbers, worked out on the phone from what they play, finish, like and skip.
 * Newer things count more: half as much after three weeks. No Android here, so it is checked by LikesTest.
 * [heard] also holds songs that were only skipped. [liked] and [played] start with the newest, [tube] with the most watched.
 */
internal class Likes(heard: Collection<Heard>, liked: List<Item>, played: List<Item>, tube: List<Item> = emptyList(), kept: List<Item> = emptyList(), private val now: Long = System.currentTimeMillis()) {
    private val worth = LinkedHashMap<String, Double>(); private val singers = HashMap<String, Double>(); private val items = LinkedHashMap<String, Item>()
    /** Songs left early again and again, never finished and not liked: they don't come back. */
    private val left = HashSet<String>()
    /** Heard a moment ago. */
    private val lately = played.take(12).map { it.key }.toSet()
    /** Heard since the day before yesterday: they rest, so the page is not the same songs again. */
    private val resting = HashSet<String>()
    /** Songs they liked, or play again and again. */
    private val loves = HashSet<String>(); private val hearts = HashSet<String>(); private val often = HashSet<String>()
    /** Heard in the last half day. A song they love rests only this long. */
    private val today = HashSet<String>()
    /** Writing systems of the person's own songs. */
    val scripts = HashSet<String>()

    init {
        liked.mapTo(hearts) { it.key }; loves += hearts; tube.take(40).mapTo(loves) { it.key }
        fun add(s: Item, w: Double) {
            items.putIfAbsent(s.key, s); worth.merge(s.key, w, Double::plus); if (w > .2) scripts += scriptOf(s.title)
            // The first name is the main singer. The others count half.
            Rank.singers(s.by).forEachIndexed { k, n -> singers.merge(n, if (k == 0) w else w / 2, Double::plus) }
        }
        for (h in heard) {
            val days = ((now - h.last).coerceAtLeast(0) / 86400_000.0); val fresh = maxOf(.08, .5.pow(days / 21))
            add(h.s, ((ln(1.0 + h.n) + .6 * minOf(h.full, 5)) - .9 * minOf(h.skip, 4)) * fresh)
            if (h.n > 1 && h.full >= h.skip) loves += h.s.key; if (h.n > 4) often += h.s.key
            if (h.n > 0 && days < 2) { resting += h.s.key; resting += nameOf(h.s) }; if (h.n > 0 && days < .5) { today += h.s.key; today += nameOf(h.s) }
            if (h.skip > 1 && h.skip > h.full * 2 && h.s.key !in hearts) left += h.s.key
        }
        liked.forEachIndexed { k, s -> add(s, 1 + .5.pow(k / 40.0)) }
        played.forEachIndexed { k, s -> add(s, .3 * .5.pow(k / 25.0)) }
        tube.forEachIndexed { k, s -> add(s, .8 * .5.pow(k / 40.0)) }
        for (x in kept) if (x.t == "artist") Rank.singers(x.title).forEach { singers.merge(it, 2.0, Double::plus) }
    }
    /** 0 for a singer they don't know, near 1 for one they love, below 0 for one they skip. */
    fun of(by: String): Double = Rank.singers(by).maxOfOrNull { singers[it] ?: 0.0 }?.let { if (it > 0) it / (it + 2.5) else it.coerceAtLeast(-1.0) } ?: 0.0
    /** The singer because of whom [x] was chosen, as the song writes the name. Null when they don't know one of them. */
    fun because(x: Item): String? = x.by.split(comma).map { it.trim() }.filter { it.isNotEmpty() }.map { it to (Rank.singers(it).maxOfOrNull { n -> singers[n] ?: 0.0 } ?: 0.0) }.maxByOrNull { it.second }?.takeIf { it.second > .3 }?.first
    /** Songs of the last weeks they like most: the first ones to take others from. */
    fun loved(n: Int): List<Item> = items.values.filter { it.isYt && it.key !in left && (worth[it.key] ?: 0.0) > .6 }.sortedByDescending { worth[it.key] ?: 0.0 }.distinctBy { Rank.singers(it.by).firstOrNull() ?: it.key }.take(n)
    /** The songs that say most about them, no more than three by one singer: what a friend gets for a duet. */
    fun best(n: Int): List<Item> { val by = HashMap<String, Int>(); return items.values.filter { it.isSong && !it.live && it.src != "file" && it.key !in left && (worth[it.key] ?: 0.0) > .3 }.sortedByDescending { worth[it.key] ?: 0.0 }.distinctBy(::nameOf).filter { s -> by.merge(Rank.singers(s.by).firstOrNull() ?: s.key, 1, Int::plus)!! <= 3 }.take(n) }
    /**
     * Up to [n] of their own songs: liked, or played again and again. The better liked, the more often, but not the same ones each time:
     * what was [shown] a moment ago waits a few rounds, and never more than half of them at once. Nothing they heard in the last half day, and one singer at most twice.
     */
    fun favourites(n: Int, shown: Collection<String> = emptySet(), not: Collection<Item> = emptyList(), by: Random = Random): List<Item> {
        val seen = HashMap<String, Int>(); shown.forEachIndexed { k, x -> seen.putIfAbsent(x, k) }; val gone = seenOf(not.toList()).toHashSet(); val times = HashMap<String, Int>()
        return items.values.filter { s -> s.isSong && !s.live && s.src != "file" && s.key in loves && s.key !in left && s.key !in lately && s.key !in today && nameOf(s) !in today && s.key !in gone && nameOf(s) !in gone && (worth[s.key] ?: 0.0) > .1 && of(s.by) > -.4 }
            .map { s -> val w = worth[s.key] ?: 0.0; val ago = listOfNotNull(seen[s.key], seen[nameOf(s)]).minOrNull(); s to w / (w + 1.5) + .7 * by.nextDouble() - (if (ago != null && ago < WAIT) 3.0 * (1 - ago / WAIT.toDouble()) else 0.0) }
            .sortedByDescending { it.second }.map { it.first }.distinctBy(::nameOf).let { l -> l.filter { s -> times.merge(Rank.singers(s.by).firstOrNull() ?: s.key, 1, Int::plus)!! <= 2 }.take(minOf(n, maxOf(2, (l.size + 1) / 2))) }
    }
    /** Every third place of [new] goes to one of their [own] songs, never beside the same singer when there is a choice. */
    fun blend(new: List<Item>, own: List<Item>): List<Item> {
        if (own.isEmpty()) return new; val rest = own.toMutableList(); val out = ArrayList<Item>(); fun who(x: Item?) = x?.let { Rank.singers(it.by).firstOrNull() }
        new.forEachIndexed { k, x -> if (k % 2 == 1 && rest.isNotEmpty()) out += rest.removeAt(rest.indexOfFirst { who(it) != who(out.lastOrNull()) && who(it) != who(x) }.coerceAtLeast(0)); out += x }
        return out + rest
    }
    /** Why one of their own songs is there. Null for a song that is new to them. */
    fun mine(x: Item): String? = if (x.key in hearts) "You liked this" else if (x.key in often) "You play this a lot" else if (x.key in loves) "One of your songs" else null
    private val comma = Regex(",\\s*|\\s+&\\s+")
    /** Whether they can read a title: in Latin letters, in the writing of their own songs, or in that of one of [langs]. */
    fun reads(t: String, langs: List<String>) = scriptOf(t).let { it.isEmpty() || it in scripts || langs.any { l -> scriptFor[l] == it } }
    fun knows(x: Item) = Rank.singers(x.by).any { (singers[it] ?: 0.0) > 0 }
    /** Nothing to go by yet. Who told SAM their singers is known from the first minute, also before a song was played. */
    val empty = worth.values.count { it > 0 } < 2 && kept.none { it.t == "artist" }

    /** Songs to start from: the better liked, the more likely, and each by another singer. New at every call. */
    fun seeds(n: Int, by: Random): List<Item> = items.values.filter { it.isYt && it.key !in left && (worth[it.key] ?: 0.0) > .15 }
        .map { it to by.nextDouble().pow(1 / (worth[it.key] ?: .1)) }.sortedByDescending { it.second }.map { it.first }.distinctBy { Rank.singers(it.by).firstOrNull() ?: it.key }.take(n)

    /**
     * [n] songs: eight of ten by singers they like, two by new ones that stand beside those in YouTube's lists.
     * [near] are lists of songs like the [seeds]. [hits], what people play now in their languages, only fills up with strangers when nothing closer is left; for somebody new it is all there is.
     * [shown] is what they saw before, the newest first, see [seenOf]: it comes back only when nothing else is left, the oldest first.
     * [fits] decides in place of the usual rule which songs belong here: a list to focus is full of lofi, which nobody wants elsewhere.
     */
    fun pick(n: Int, near: List<List<Item>>, hits: List<List<Item>>, langs: List<String>, shown: Set<String> = emptySet(), not: Collection<Item> = emptyList(), by: Random = Random, fits: (Item) -> Boolean = { !Rank.odd(it) && reads(it.title, langs) }): List<Item> {
        class One(val x: Item, val name: String, val singer: String, val kind: Int, val score: Double)
        val times = HashMap<String, Int>(); near.forEach { l -> l.map { it.key }.toSet().forEach { times.merge(it, 1, Int::plus) } }
        val gone = not.map { it.key }.toSet(); val goneNames = not.map { nameOf(it) }.toSet(); val met = HashSet<String>(); val all = ArrayList<One>()
        val seen = HashMap<String, Int>(); shown.forEachIndexed { k, x -> seen[x] = k }
        fun take(l: List<Item>, beside: Boolean) { val weak = weak(l); l.forEachIndexed { k, x ->
            if (!x.isSong || x.key in left || x.key in lately || x.key in gone || x.d > 0 && (x.d < 60 || x.d > 900) || !fits(x)) return@forEachIndexed
            val name = nameOf(x); if (name in goneNames || !met.add(x.key) || !met.add(name)) return@forEachIndexed
            val love = of(x.by); if (love < -.4) return@forEachIndexed
            val close = !empty && knows(x)
            val s = (if (close) .9 * love + .25 * (worth[x.key] ?: 0.0).coerceIn(-2.0, 1.0) else .3 / (1 + k * .06)) + .4 * minOf(times[x.key] ?: 0, 3) / 3 + .15 / (1 + k * .1) + .35 * by.nextDouble() - (listOfNotNull(seen[x.key], seen[name]).minOrNull()?.let { 6 - 2.0 * it / shown.size } ?: 0.0) - if (x.key in resting || name in resting) 5 else 0
            all += One(x, name, Rank.singers(x.by).firstOrNull() ?: "", if (close) 0 else if ((beside || empty) && x.v != UPLOAD && x.key !in weak) 1 else 2, s)
        } }
        near.forEach { take(it, true) }
        // The languages take turns.
        take((0 until (hits.maxOfOrNull { it.size } ?: 0)).flatMap { k -> hits.mapNotNull { it.getOrNull(k) } }, false)
        val (close, new, far) = List(3) { kind -> all.filter { it.kind == kind }.sortedByDescending { it.score }.toMutableList() }
        // Somebody with five favourite singers gets more of each than somebody with twenty, so strangers don't have to fill the page.
        val out = ArrayList<One>(); val most = minOf(maxOf(3, n / 4), maxOf(2, n * 4 / 5 / maxOf(1, close.distinctBy { it.singer }.size) + 2))
        // [ease] 0: fresh, not too much of one singer, never the same singer twice in a row. 1: seen or heard before. 2: whatever is left, but never three in a row.
        fun next(from: MutableList<One>, ease: Int): One? {
            val last = out.lastOrNull()?.singer; val twice = out.size > 1 && out[out.lastIndex - 1].singer == last
            val k = from.indexOfFirst { o -> if (ease == 2) !(twice && o.singer == last) else (ease == 1 || o.score > -3) && o.singer != last && out.count { it.singer == o.singer } < most }
            return if (k < 0) null else from.removeAt(k)
        }
        while (out.size < n) {
            val fresh = out.size % 5 == 4; val a = if (fresh) new else close; val b = if (fresh) close else new
            out += next(a, 0) ?: next(b, 0) ?: next(a, 1) ?: next(b, 1) ?: next(far, 0) ?: next(a, 2) ?: next(b, 2) ?: next(far, 2) ?: break
        }
        return out.map { it.x }
    }

    /** What may follow in the queue: without singers they skip, versions nobody asked for, and what they [just] heard, as long as something is left. [after] was chosen by the person, so its singer and its writing are welcome. */
    fun follow(l: List<Item>, just: List<Item>, langs: List<String> = emptyList(), after: Item? = null): List<Item> {
        val own = after?.let { Rank.singers(it.by) }.orEmpty(); val write = scripts + langs.mapNotNull { scriptFor[it] } + listOfNotNull(after?.let { scriptOf(it.title) })
        val weak = weak(l); val had = just.flatMapTo(HashSet()) { listOf(it.key, nameOf(it)) }
        val ok = l.filter { it.key !in left && (of(it.by) >= -.4 || Rank.singers(it.by).any { n -> n in own }) && !Rank.odd(it) && scriptOf(it.title).let { s -> s.isEmpty() || s in write || empty } }.distinctBy { nameOf(it) }
        // Uploads by people nobody here knows only when there is nothing better, or when the song before was one itself.
        val real = if (after?.v == UPLOAD) ok else ok.filter { it.v != UPLOAD && it.key !in weak || !empty && knows(it) || Rank.singers(it.by).any { n -> n in own } }.takeIf { it.size > 9 } ?: ok
        return real.filter { it.key !in had && nameOf(it) !in had && (if (it.key in loves) it.key !in today && nameOf(it) !in today else it.key !in resting && nameOf(it) !in resting) }.takeIf { it.size > 4 || ok.size < 5 && it.isNotEmpty() } ?: real
    }

    companion object {
        /** What [Item.v] says about somebody's own upload, see Catalog.clip. */
        const val UPLOAD = 2
        /** So long a favourite waits after it was shown, counted in [seenOf]'s entries: about three rounds of the front page. */
        const val WAIT = 170
        /** What to remember about songs that were offered: each song, and its name, for it comes back in another video. */
        fun seenOf(l: List<Item>) = l.flatMap { listOf(it.key, nameOf(it)) }
        /** The followed artists to take songs from when there are fewer than [n] [seeds]: at most four, for each costs two questions. None of them sings one of the seeds. */
        fun startsWith(follows: List<Item>, seeds: List<Item>, n: Int, by: Random = Random): List<Item> { val there = seeds.flatMapTo(HashSet()) { Rank.singers(it.by) }; return follows.filter { a -> Rank.singers(a.title).none { it in there } }.shuffled(by).take(minOf(4, maxOf(0, n - seeds.size))) }
        /** The same song by the same singer, whatever video it is. */
        fun nameOf(x: Item) = Rank.bare(x.title) + "|" + (Rank.singers(x.by).firstOrNull() ?: "")
        /** In a list with view counts: songs hardly anybody watched beside the others. Mostly somebody's copy of a known song, though YouTube calls it official. */
        internal fun weak(l: List<Item>): Set<String> { val n = l.mapNotNull { x -> Rank.count(x.count).takeIf { it > 0 }?.let { x.key to it } }; if (n.size < 10) return emptySet(); val middle = n.map { it.second }.sorted()[n.size / 2]; return n.filter { it.second < middle * .03 }.mapTo(HashSet()) { it.first } }
        private val scriptFor = mapOf("hindi" to "DEVANAGARI", "devotional" to "DEVANAGARI", "bangla" to "BENGALI", "punjabi" to "GURMUKHI", "tamil" to "TAMIL", "telugu" to "TELUGU", "kpop" to "HANGUL")
        /** The writing of a title when it is not Latin: a song in Thai is of no use to somebody who listens in Hindi. */
        fun scriptOf(t: String): String { for (c in t) if (c.isLetter()) { val s = Character.UnicodeScript.of(c.code); if (s != Character.UnicodeScript.LATIN && s != Character.UnicodeScript.COMMON && s != Character.UnicodeScript.INHERITED) return s.name }; return "" }
    }
}
