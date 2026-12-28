package `in`.imutechz.sam.feed

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import `in`.imutechz.sam.core.Me
import `in`.imutechz.sam.core.Net
import `in`.imutechz.sam.core.Store
import `in`.imutechz.sam.ui.Toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import kotlin.random.Random

/** The Shorts laid out in the Feed. It stays while SAM is open, so coming back continues at the same one. */
internal object Deck {
    /** [n] is different for every place in the list, also when a video comes again. */
    class Card(val clip: Clip, val n: Int)
    val list = mutableStateListOf<Card>()
    var at = 0
    /** Shorts begin with sound. Music that plays goes first: then they are silent ([hushed]) until it stops. */
    var hushed = false
    var sound by mutableStateOf(true)
    /** New videos were asked for with the button, a pull or the Feed tab. */
    var busy by mutableStateOf(false); private set
    /** The Feed tab was tapped while the Feed was open. */
    var wish by mutableStateOf(false)
    /** Searching for more, so "You're caught up" would be too early. */
    var looking by mutableStateOf(false); private set
    private var n = 0; private var again = false; private var turn = 0; private val one = Mutex()

    private fun add(l: List<Clip>) { list.addAll(l.map { Card(it, ++n) }) }
    fun clear() { turn++; list.clear(); at = 0; again = false }
    fun start(v: Clip) { clear(); add(listOf(v.copy(short = true))) }

    /** The best ones that are not in [skip]. Chosen away from the main thread, because there can be thousands. */
    private suspend fun choose(many: Int, skip: Set<String>, before: List<String> = list.takeLast(12).map { it.clip.channel }): List<Clip> {
        val from = Videos.bunches(); val likes = Likes.now; val no = skip + Videos.badOnes; val place = n
        val tongues = Store.json<List<String>?>("tongues", null)?.toSet(); val job = Me.now?.goals?.contains("job") == true
        return withContext(Dispatchers.Default) { Mix.next(from, likes, no, before, place, many, tongues, job, LocalDate.now().toEpochDay(), Random.Default) }
    }
    private fun used() = list.mapTo(HashSet()) { it.clip.id }

    /** Lays the next ones on the end. False when there is nothing left. */
    suspend fun more(): Boolean = one.withLock {
        val t = turn; val many = if (Videos.loaded) 10 else 4
        var next = choose(many, if (again) used() else used() + Videos.seen)
        // Channels next to the person's fields: something new now and then, and there before the own ones run out.
        val wider = if (Videos.loaded) Videos.widen() else null
        if (Videos.loaded && next.size < many) {
            if (next.isEmpty() && wider != null) { looking = true; try { withTimeoutOrNull(6000) { wider.join() } } finally { looking = false }; next = choose(many, if (again) used() else used() + Videos.seen) }
            if (next.isEmpty() && t == turn && Store["reviewFeed"] != "off") next = review(many)
        }
        if (t != turn) return@withLock false
        add(next); next.isNotEmpty()
    }
    /** Nothing new is left: the ones watched longest ago come again. */
    private suspend fun review(many: Int): List<Clip> {
        fun last(k: Int) = list.takeLast(k).mapTo(HashSet()) { it.clip.id }
        val seen = Videos.seen
        for (no in listOf(last(30) + seen.take(seen.size / 2), last(30), last(6))) { val l = choose(many, no); if (l.isNotEmpty()) return l.map { it.copy(revision = true) } }
        return emptyList()
    }

    private fun swap(l: List<Clip>, go: () -> Unit) { clear(); add(l); go() }
    /** Puts new videos in place of these. [go] brings the page to the first one. */
    suspend fun refresh(go: () -> Unit) {
        if (busy) return; busy = true; val from = System.currentTimeMillis()
        try {
            // The ring needs a moment to be seen, also when there is nothing to do.
            if (!Net.online) { delay(500); return Toast.say("No internet. Try again when you’re online.") }
            val old = used()
            suspend fun fresh(no: Set<String>) = choose(10, no + Videos.seen, emptyList())
            var next = if (Videos.stale) emptyList() else fresh(old)
            if (next.size < 6) { withTimeoutOrNull(4500) { Videos.load(true) }; next = fresh(old) }
            if (next.size < 6) { withTimeoutOrNull(4000) { Videos.widen()?.join() }; next = fresh(old) }
            // The ones that were still to come are new to the person as well.
            if (next.isEmpty()) next = fresh(emptySet())
            delay((600 - (System.currentTimeMillis() - from)).coerceAtLeast(0))
            if (next.isNotEmpty()) swap(next, go) else if (!Videos.nothing) Toast.say("Nothing new yet")
        } finally { busy = false }
    }
    /** From the beginning, also what was seen. */
    suspend fun replay(go: () -> Unit) { val l = choose(10, emptySet(), emptyList()); if (l.isNotEmpty()) { swap(l, go); again = true } }
    /** The owner doesn't allow this one here: the next takes its place. */
    fun refuse(c: Card) { val k = list.indexOf(c); if (k >= 0) list.removeAt(k) }
}
