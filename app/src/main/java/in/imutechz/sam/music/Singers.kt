package `in`.imutechz.sam.music

import `in`.imutechz.sam.core.Item
import `in`.imutechz.sam.core.J
import `in`.imutechz.sam.ui.Art
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

/**
 * The singers a person can tap, by language and kind (assets/singers.json, made by tools/singers.mjs). They are inside the app, so the faces stand
 * at once and the similar ones come without a question. No Android in the picking, so it is checked by SingersTest.
 * [rows]: name, number in the catalogue, picture; one with only a name is looked for when it is needed. [langs]: the kinds of each language, each begins with how many are there from the start.
 */
@Serializable internal class Singers(private val langs: Map<String, List<List<Int>>> = emptyMap(), private val rows: List<List<String>> = emptyList()) {
    private fun at(k: Int): Item? = rows.getOrNull(k)?.let { r -> val id = r.getOrNull(1).orEmpty(); star(id, r[0], r.getOrNull(2)?.let { "$it=w544-h544-p-l90-rj" }.orEmpty()) }
    /** The first page of faces: the kinds and the languages take turns, so on top stands one of everything. */
    fun first(mine: List<String>): List<Item> { val l = mine.mapNotNull { langs[it] }; val most = l.maxOfOrNull { it.size } ?: 0
        return (0 until 4).flatMap { n -> (0 until most).flatMap { kind -> l.mapNotNull { it.getOrNull(kind)?.takeIf { g -> n < g[0] }?.get(n + 1) } } }.mapNotNull(::at).distinctBy { it.id } }
    /** Who is like [x]: the others of the same kind, in the person's languages first. Those without a number still have to be looked for. */
    fun beside(x: Item, mine: List<String>): List<Item> { val name = Rank.singers(x.title)
        val home = mine.mapNotNull { langs[it] }.flatten() + langs.filterKeys { it !in mine }.values.flatten(); fun has(g: List<Int>) = g.drop(1).any { k -> rows[k].getOrNull(1) == x.id || Rank.singers(rows[k][0]) == name }
        return home.filter(::has).flatMap { it.drop(1) }.distinct().mapNotNull(::at).filter { it.id != x.id && Rank.singers(it.title) != name } }

    companion object {
        /** An artist as the library keeps one, see OpenPage. */
        fun star(id: String, name: String, art: String) = Item(t = "artist", id = id, title = name, by = "Artist", art = art)
        private var had: Singers? = null
        suspend fun get(): Singers = had ?: withContext(Dispatchers.IO) { runCatching { J.decodeFromString(serializer(), Art.asset("singers.json")) }.getOrDefault(Singers()) }.also { had = it }
        /** [new] ones directly after [x], without who is [shown] already. */
        fun put(shown: List<Item>, x: Item, new: List<Item>): List<Item> { val on = shown.mapTo(HashSet()) { it.id }; val k = shown.indexOfFirst { it.id == x.id }; val l = new.filter { on.add(it.id) }; return shown.take(k + 1) + l + shown.drop(k + 1) }
        /** The library after the page: who was chosen is in it, newest first, who was taken back is not, everything else stays. */
        fun joined(kept: List<Item>, before: List<Item>, chosen: List<Item>): List<Item> { val on = chosen.map { it.id }.toSet(); val gone = before.map { it.id }.toSet() - on; val had = kept.map { it.id }.toSet(); return chosen.filter { it.id !in had }.asReversed() + kept.filter { it.id !in gone } }
    }
}
