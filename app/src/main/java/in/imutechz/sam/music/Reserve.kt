package `in`.imutechz.sam.music

import androidx.compose.runtime.snapshotFlow
import `in`.imutechz.sam.core.Item
import `in`.imutechz.sam.core.Net
import `in`.imutechz.sam.core.Store
import `in`.imutechz.sam.core.main
import `in`.imutechz.sam.me.Calm
import `in`.imutechz.sam.play.Player
import `in`.imutechz.sam.play.Stream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.random.Random

/**
 * About forty minutes of music for the moment the internet goes. Only songs whose artists let everybody keep them ([Tunes.maySave]):
 * YouTube's songs are never here. It fills itself on Wi-Fi while SAM is in use, and [Player] turns to it when nothing else can play.
 */
object Reserve {
    const val MINUTES = 40
    var on: Boolean get() = Store["reserveOn"] != "off"; set(v) { Store["reserveOn"] = if (v) "on" else "off"; if (v) main.launch { fill() } }
    private val now = Known("reserve") { Store.json("reserve", emptyList<Item>()) }
    /** What is really here. Android may empty this store when the phone is full. */
    val songs: List<Item> get() = if (on) now.get().filter { Tunes.maySave(it) && !Tunes.hides(it) && Stream.whole(it) } else emptyList()

    fun start() { main.launch { snapshotFlow { Net.online && !Net.metered }.collectLatest { if (it) { delay(45_000); fill() } } } }

    private var busy = false
    private suspend fun fill() {
        if (busy || !on || Calm.on || !Net.online || Net.metered || !(Player.seen || Player.playing)) return; busy = true
        try {
            // Whoever keeps enough songs of their own needs no others.
            if (Saved.everything().sumOf { it.d } >= MINUTES * 60 || !Stream.roomy()) return
            val heard = Lists.seen().filter { it.full > 0 && !it.s.isYt && Tunes.maySave(it.s) }.sortedByDescending { it.last }.map { it.s }
            // A song of the reserve that was played makes room for another one.
            val used = Lists.played.mapTo(HashSet()) { it.key }; val still = now.get().filter { it.key !in used }
            val free = coroutineScope { (myTongues().map { l -> async { Tunes.free(l) } } + async { Tunes.keepers() }).awaitAll() }.map { l -> l.filter(Tunes::maySave) }
            val want = withContext(Dispatchers.Default) { choose(listOf(heard.take(6), still) + free.map { it.shuffled(Random(today())) }) }.filterNot(Tunes::hides)
            val got = ArrayList<Item>()
            for (s in want) { if (withContext(Dispatchers.IO) { Stream.whole(s) } || Stream.keep(s)) got += s; if (!on) return; if (got.isNotEmpty()) Store.put("reserve", got + now.get().filter { h -> got.none { it.key == h.key } && want.any { it.key == h.key } }) }
        } catch (e: CancellationException) { throw e } catch (_: Exception) { } finally { busy = false }
    }
    /** The first groups go first. No singer more than twice, no song twice, nothing very short or long. */
    internal fun choose(groups: List<List<Item>>, minutes: Int = MINUTES): List<Item> {
        val out = ArrayList<Item>(); val names = HashSet<String>(); val by = HashMap<String, Int>(); var sec = 0.0
        for (s in groups.flatten()) {
            if (sec >= minutes * 60) break
            val who = s.by.trim().lowercase(); if (s.live || s.d !in 60.0..900.0 || (by[who] ?: 0) >= 2 || !names.add(Likes.nameOf(s))) continue
            by[who] = (by[who] ?: 0) + 1; out += s; sec += s.d
        }
        return out
    }
}
