package `in`.imutechz.sam.music

import android.content.Context
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import `in`.imutechz.sam.core.Item
import `in`.imutechz.sam.ui.Toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.drop
import kotlin.random.Random

/** Opens the card designer for a song or a playlist. From there the person shares the picture with its link, only the link, or keeps the picture. */
internal fun shareCard(c: Context, song: Item) = Desk.open(What(song.title.trim().ifEmpty { "A song" }, listOf(song), false, song.art))
internal fun shareCard(c: Context, name: String, songs: List<Item>, cover: String? = null) { if (songs.isEmpty()) Toast.say("There is nothing in here to share yet.") else Desk.open(What(name.trim().ifEmpty { "Playlist" }, songs, true, cover)) }

internal class What(val title: String, val songs: List<Item>, val list: Boolean, val cover: String?)
/** What is on the desk now. A class of its own for each opening, so nothing of the last card stays. */
internal class Work(val what: What) {
    var card by mutableStateOf(Card()); var stuff by mutableStateOf<Stuff?>(null)
    /** The whole link. A song has it at once; a playlist gets one when it is really shared. */
    var link by mutableStateOf(if (what.list) null else linkOf(what.songs[0]))
    var chosen by mutableStateOf<Int?>(null); var busy by mutableStateOf<String?>(null); private var n = 0
    val short get() = link?.removePrefix("https://")?.substringBefore('?')?.takeIf { it.length <= 42 && "/apple-" !in it } ?: "sam.example.com"
    fun change(id: Int, f: (Stick) -> Stick) { card = card.copy(sticks = card.sticks.map { if (it.id == id) f(it) else it }) }
    /** A sticker that SAM put there becomes the person's own when it is touched: Surprise leaves it alone. */
    fun own(id: Int): Int { if (id > 0) return id; val new = ++n; change(id) { it.copy(id = new) }; return new }
    fun add(kind: Int) { if (card.sticks.size >= 12) return Toast.say("Twelve stickers is the most."); val r = Random(kind * 31 + n); val s = Stick(++n, kind, .3f + .4f * r.nextFloat(), .3f + .3f * r.nextFloat(), .26f, r.nextInt(-14, 15).toFloat()); card = card.copy(sticks = card.sticks + s); chosen = s.id }
    fun drop(id: Int) { card = card.copy(sticks = card.sticks.filter { it.id != id }); chosen = null }
    /** Without the stickers that SAM chose for another design. */
    fun tidy() { if (card.sticks.any { it.id < 0 }) card = card.copy(sticks = card.sticks.filter { it.id > 0 }) }
    fun surprise(from: Int): Int {
        val to = (0 until designs.size - 1).random().let { if (it >= from) it + 1 else it }; val d = designs[to]; val mood = if (Random.nextInt(100) < 48) Random.nextInt(3) else Random.nextInt(3, moodNames.size); chosen = null
        val mine = card.sticks.filter { it.id > 0 }; val spots = if (card.form == Form.Story) d.spots else d.spots.take(1); val kinds = stickers.indices.shuffled(); val many = if (mine.isEmpty()) Random.nextInt(spots.size + 1) else 0
        card = card.copy(mood = mood, back = d.backs.random(), sticks = mine + spots.shuffled().take(many).mapIndexed { k, s -> Stick(-1 - k, kinds[k], s[0], s[1], .22f, s[2]) }); return to
    }
}
internal object Desk { var work by mutableStateOf<Work?>(null); internal set; fun open(w: What) { work = Work(w) }; fun close() { work = null } }

/** Cards are drawn one after the other, so there is never more than one big picture in the making. */
internal val brush = Dispatchers.Default.limitedParallelism(1)
