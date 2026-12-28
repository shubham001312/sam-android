package `in`.imutechz.sam.music

import `in`.imutechz.sam.play.face
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.Mutex
import `in`.imutechz.sam.App
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.channels.Channel
import androidx.compose.runtime.snapshotFlow
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import `in`.imutechz.sam.BuildConfig
import `in`.imutechz.sam.core.Item
import `in`.imutechz.sam.core.J
import `in`.imutechz.sam.core.Me
import `in`.imutechz.sam.core.Net
import `in`.imutechz.sam.core.SITE
import `in`.imutechz.sam.core.main
import `in`.imutechz.sam.core.same
import `in`.imutechz.sam.play.Player
import `in`.imutechz.sam.play.Smooth
import `in`.imutechz.sam.ui.Toast
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.TimeUnit
import kotlin.math.abs

/** What the host's phone plays: the song, the second [t] it was at when the server's clock said [at], how fast ([v]), and what comes next. [wait]: it is still loading. */
@Serializable internal data class Beat(val song: Item, val next: List<Item> = emptyList(), val on: Boolean = false, val t: Double = 0.0, val at: Long = 0, val wait: Boolean = false, val v: Float = 1f) {
    /** Where the song is now. */
    fun spot(clock: Long) = if (on && !wait) t + (clock - at) / 1000.0 * v else t
}
/** Somebody in the room, or in front of its door. [uid]: their SAM ID when they are signed in. [step]: their phone plays together with the host's. [friend]: a friend of the host. */
@Serializable internal data class Friendly(val id: String, val name: String, val host: Boolean = false, val uid: String = "", @kotlinx.serialization.SerialName("in") val step: Boolean = false, val friend: Boolean = false, val n: Int = 0)

/**
 * Friends listen together (server: cloud/rooms). The host plays as always; the phones of the friends follow. Only a note goes through the
 * server: which song, which second, playing or not. Every phone plays the song by itself.
 */
internal object Room {
    var code by mutableStateOf<String?>(null); private set
    var host by mutableStateOf(false); private set
    var who by mutableStateOf<List<Friendly>>(emptyList()); private set
    /** The line to the server is open. */
    var open by mutableStateOf(false); private set
    /** The host's phone lost its line. The room waits two minutes for it. */
    var away by mutableStateOf(false); private set
    var beat by mutableStateOf<Beat?>(null); private set
    /** Who may come in: "open" everybody with the link, "friends", "ask" the host decides for each one. */
    var door by mutableStateOf("open"); private set
    /** People in front of my door. */
    var knocks by mutableStateOf<List<Friendly>>(emptyList()); private set
    /** I stand at the door of this person's room. */
    var waits by mutableStateOf<String?>(null); private set
    /** This phone still looks for the place the others are at. It is silent until then. */
    var syncing by mutableStateOf(false); private set
    /** When the one on the other end of the wire came. */
    var cameAt by mutableStateOf(0L); private set
    /** A friend paused only their own phone. */
    var still by mutableStateOf(false); private set
    /** The room's song won't play on this phone. */
    var missing by mutableStateOf(false); private set
    /** Fingers on the heart, here and on the other phones. */
    val touch = Touch(); private val touches = ArrayDeque<Long>(); private var me = ""
    /** Everybody, the host first. */
    val crowd get() = who.sortedByDescending { it.host }
    val mine get() = who.firstOrNull { it.id == me }
    /** The one on the other end of the wire: the host, or for the host the friend who came first. */
    val partner get() = crowd.firstOrNull { it.id != me && (host || it.host) }
    val on get() = code != null
    /** In somebody else's room: my songs go into its queue. Not yet while I wait at the door. */
    val guest get() = on && !host && waits == null
    val hostName get() = who.firstOrNull { it.host }?.name ?: "the host"
    fun linkOf(code: String) = "$SITE/s/j/$code"
    /** The code in what somebody typed or pasted, or null. */
    fun codeIn(t: String): String? { val c = (Regex("/s/j/([A-Za-z0-9]{6})(?![A-Za-z0-9])").find(t)?.groupValues?.get(1) ?: t.filter { !it.isWhitespace() && it != '-' }).uppercase(); return c.takeIf { Regex("[A-HJ-NP-Z2-9]{6}").matches(it) } }

    private var key = ""; private var line: WebSocket? = null; private var turn = 0; private var work: Job? = null; private var heardAt = 0L
    /** The server's clock minus this phone's running time, from the quickest answer. */
    private var skew = 0L; private var trip = Long.MAX_VALUE; private var answers = 0; private var openedAt = 0L
    /** Brings me back in when my line broke, whatever the door says then. */
    private var pass = ""
    /** The first answers about the clock are here, or they take too long. Before that no place in a song can be compared. */
    private val timed get() = answers >= 7 || SystemClock.elapsedRealtime() - openedAt > 3000
    private fun clock() = SystemClock.elapsedRealtime() + skew
    private fun name() = Me.now?.name?.trim()?.split(Regex("\\s+"))?.firstOrNull().orEmpty().take(24)

    /** Makes a room and opens it. False when the server couldn't. */
    suspend fun make(): Boolean = making.withLock { busy = true; try {
        if (on) return true   // a second tap while the first room was on its way
        val r = runCatching { Net.read(Net.post("/room", "{}", BuildConfig.ROOMS)) }.getOrNull() ?: return false; val c = r.str("code"); if (c.length != 6) return false
        begin(c, r.str("key")); return true
    } finally { busy = false } }
    /** A room is being made. */
    var busy by mutableStateOf(false); private set
    private val making = Mutex()
    fun join(c: String) { if (c == code) return; leave(); begin(c, "") }
    private fun begin(c: String, k: String) {
        close(); code = c; key = k; host = k.isNotEmpty(); heardAt = SystemClock.elapsedRealtime()
        work = main.launch { call(); launch { var tick = 0; while (true) { delay(1000); watch(++tick) } }; if (host) lead() else follow() }; Player.plain()
    }
    /** The person goes, or closes the room when it is theirs. */
    fun leave(words: String? = null) { if (!on) return; if (host) send("{\"do\":\"end\"}"); close(); if (words != null) Toast.say(words) }
    private fun close() {
        syncing = false; Smooth.veil(false); waits = null; knocks = emptyList(); door = "open"; pass = ""; cameAt = 0L
        if (code != null && !host && pace > 0f) gait(pace); pace = 0f; wishes.clear(); turn++; work?.cancel(); work = null; line?.close(1000, null); line = null; code = null; key = ""; host = false; who = emptyList(); open = false; away = false; beat = null; still = false; missing = false
        skew = 0; trip = Long.MAX_VALUE; set = ""; told = null; me = ""; touch.clear(); touches.clear()
    }

    // ---- The line
    private val phone by lazy { Net.http.newBuilder().cache(null).readTimeout(0, TimeUnit.SECONDS).build() }
    private fun call() {
        val c = code ?: return; val mine = ++turn; line?.cancel(); open = false; dialAt = SystemClock.elapsedRealtime()
        line = phone.newWebSocket(Request.Builder().url("${BuildConfig.ROOMS}/room?code=$c").build(), object : WebSocketListener() {
            private fun here(then: () -> Unit) { main.launch { if (mine == turn) then() } }
            override fun onOpen(w: WebSocket, r: Response) { w.send("{\"do\":\"hi\",\"v\":2,\"name\":${JsonPrimitive(name())}${if (key.isNotEmpty()) ",\"key\":${JsonPrimitive(key)}" else ""}${if (pass.isNotEmpty()) ",\"pass\":${JsonPrimitive(pass)}" else ""}}") }
            override fun onMessage(w: WebSocket, text: String) { val at = SystemClock.elapsedRealtime(); here { heardAt = at; if (text != ".") runCatching { heard(J.parseToJsonElement(text), at) } } }
            override fun onClosing(w: WebSocket, n: Int, why: String) { w.close(1000, null); here { lost(n) } }
            override fun onFailure(w: WebSocket, t: Throwable, r: Response?) { val n = r?.code ?: 0; here { lost(n) } }
        })
    }
    private fun lost(n: Int) {
        open = false; line = null; dialNext = SystemClock.elapsedRealtime() + again(fails++)
        if (n == 429 && (host || pass.isNotEmpty())) { dialNext += 15_000; return }
        when (n) { 4000, 404 -> { host = false; leave("The room is closed.") }; 4004 -> leave("This room is gone. Ask for a new link."); 4009, 409 -> leave("This room is full."); 4010 -> leave("This room is only for the host’s friends."); 4011 -> leave("${waits?.ifEmpty { null } ?: "The host"} can’t let you in just now."); 4012 -> { if (Player.playing) Player.pause(); leave("You are out of the room.") }; 429 -> leave("Too many tries. Wait a minute."); 4001 -> leave() }   // anything else: the line broke, see watch()
    }
    private fun send(t: String) = line?.send(t) == true
    private var dialAt = 0L; private var dialNext = 0L; private var fails = 0; private var net = true
    /** How long to wait before the next try, in ms: at once, then a little longer each time. */
    internal fun again(fails: Int) = when (fails) { 0 -> 0L; 1 -> 1000L; 2, 3 -> 2000L; in 4..6 -> 3000L; in 7..12 -> 5000L; else -> 10_000L }
    /** Every second: is the line alive? If not, it is made again. A try that is under way is left alone: over a very slow network it needs its time. */
    private fun watch(tick: Int) {
        if ((open || waits != null) && tick % 10 == 0) send("."); if (open && (tick % 60 == 5 || tick < 60 && tick % 10 == 0)) ask()
        val now = SystemClock.elapsedRealtime(); val quiet = now - heardAt; touch.tidy(now, who.map { it.id }); if (touch.mine && tick % 4 == 0) feel("hold")
        // The phone is back in a network: no more waiting.
        if (Net.online && !net) { fails = 0; dialNext = 0 }; net = Net.online
        if ((open || waits != null && line != null) && quiet < 26_000) { if (open) fails = 0; return }
        if (quiet > 180_000) { host = false; return leave("The room lost its line.") }
        if (net && now >= dialNext && (line == null || now - dialAt > 20_000)) call()
    }
    private var looking: Job? = null
    /** Said in SAM, or as a note on the phone while SAM is not in sight. */
    private fun tell(what: String, more: String) { val c = App.now; if (Player.seen || c == null) Toast.say(what) else Pals.show(c, what, more, "music/duet", 600_000) }
    private fun ask() = send("{\"do\":\"time\",\"c\":${SystemClock.elapsedRealtime()}}")
    private fun heard(m: JsonElement, at: Long) {
        when (m.str("e")) {
            "hi" -> { open = true; waits = null; answers = 0; openedAt = SystemClock.elapsedRealtime(); m.str("pass").let { if (it.isNotEmpty()) pass = it }; door = m.str("door").ifEmpty { "open" }; me = m.str("id"); touch.theirs.clear(); away = m.yes("away"); skew = m.num("s").toLong() - at; trip = Long.MAX_VALUE; m.obj("now")?.let { beat = J.decodeFromJsonElement(Beat.serializer(), it) }; told = null; if (!host && set.isNotEmpty() && !syncing && Player.playing) send("{\"do\":\"step\",\"v\":true}"); stir(); main.launch { repeat(9) { ask(); delay(110) } } }
            "time" -> { val c = m.num("c").toLong(); val t = at - c; if (t in 0..trip) { trip = t; skew = m.num("s").toLong() - (c + at) / 2 } else if (trip < Long.MAX_VALUE) trip += 2; answers++; if (answers == 7) stir() }   // clocks drift: an old best answer slowly loses its weight
            "wait" -> { waits = m.str("host").ifEmpty { "The host" } }
            "door" -> door = m.str("v").ifEmpty { "open" }
            "knock" -> { val was = knocks; knocks = J.decodeFromJsonElement(ListSerializer(Friendly.serializer()), m.obj("who")!!); knocks.firstOrNull { p -> was.none { it.id == p.id && it.n == p.n } }?.let { tell(if (it.n > 0) "${it.name} knocks again" else "${it.name} is at the door", "Tap to let them in.") } }
            "pals" -> if (looking?.isActive != true) looking = main.launch { delay(500); Pals.refresh() }
            "who" -> { val was = who; val mate = partner?.id; who = J.decodeFromJsonElement(ListSerializer(Friendly.serializer()), m.obj("who")!!); if (was.isNotEmpty()) who.firstOrNull { p -> p.id != me && was.none { it.id == p.id || it.name == p.name } }?.let { tell("${it.name} is here", "Listening with you now.") }; if (partner?.id != mate) cameAt = SystemClock.elapsedRealtime() }
            "now" -> { val new = J.decodeFromJsonElement(Beat.serializer(), m.obj("now")!!); val old = beat; if (old != null && old.song.same(new.song) && abs(old.spot(new.at) - new.t) > .6) leap = true; beat = new; stir() }
            "touch" -> touch.heard(m.str("id"), m.str("k"), at)
            "away" -> away = true
            "back" -> away = false
            "add" -> { val l = J.decodeFromJsonElement(ListSerializer(Item.serializer()), m.obj("songs")!!); val by = m.str("by"); val list = m.str("list")
                if (list.isNotEmpty()) { inList = SystemClock.elapsedRealtime(); tell("$by added “${list.take(30)}”", songCount(m.str("n").toIntOrNull() ?: l.size)) } else if (l.size == 1 && SystemClock.elapsedRealtime() - inList > 3000) tell("$by added “${l[0].title.take(30)}”", "It plays next in your room."); welcome(l) }
            "added" -> { val n = m.str("n").toIntOrNull() ?: 1; if (n == 1 && SystemClock.elapsedRealtime() - inList > 3000) Toast.say("“${m.str("title").take(30)}” is in the room’s queue") else if (n > 1 && SystemClock.elapsedRealtime() - inList > 3000) { inList = SystemClock.elapsedRealtime(); Toast.say("${songCount(n)} are in the room’s queue") } }
            "end" -> { host = false; leave("The room is closed.") }
        }
    }
    /** The host decides who may come in. */
    fun door(v: String) { if (host && send("{\"do\":\"door\",\"v\":\"$v\"}")) door = v else Toast.say("No line to the room. Try again in a moment.") }
    fun answer(p: Friendly, yes: Boolean) { if (send("{\"do\":\"${if (yes) "let" else "no"}\",\"id\":\"${p.id}\"}")) knocks = knocks - p else Toast.say("No line to the room. Try again in a moment.") }
    fun takeOut(p: Friendly) { if (send("{\"do\":\"out\",\"id\":\"${p.id}\"}")) Toast.say("${p.name} is out. New people have to ask now.") }
    fun knock() { send("{\"do\":\"knock\"}") }
    /** That phone looks at its friends again: I just asked them. */
    fun nudge(p: Friendly) { send("{\"do\":\"pals\",\"id\":\"${p.id}\"}") }
    /** The finger lies on the heart, or leaves it. */
    fun hold(v: Boolean) { if (touch.mine == v) return; touch.mine = v; feel(if (v) "hold" else "off") }
    /** One small heart for the others. */
    fun heart() { if (feel("tap")) touch.sent++ }
    /** Not more than 24 in ten seconds: the room puts out who talks too much. Letting go is always told. */
    private fun feel(what: String): Boolean { val now = SystemClock.elapsedRealtime(); while (touches.isNotEmpty() && now - touches.first() > 10_000) touches.removeFirst(); if (touches.size >= 24 && what != "off") return false; touches += now; return send("{\"do\":\"touch\",\"k\":\"$what\"}") }
    /** A friend asks for a song. */
    fun wish(s: Item) = wish(listOf(s), "")
    /** Asks the host's phone for songs, or for a whole playlist called [list]: it goes in pieces, forty songs at most. */
    fun wish(songs: List<Item>, list: String) { val l = songs.filter { sendable(it) && !it.live }.distinctBy { it.key }.take(40)
        if (l.isEmpty()) return Toast.say("Only songs everybody can open work in a room.")
        l.chunked(10).forEachIndexed { k, part -> val name = if (k == 0 && l.size > 1) ",\"list\":${J.encodeToString(String.serializer(), list.ifBlank { "Some songs" }.take(60))},\"n\":${l.size}" else ""
            if (!send("{\"do\":\"add\",\"songs\":${J.encodeToString(ListSerializer(Item.serializer()), part.map(::slim))}$name}")) return Toast.say("No line to the room. Try again in a moment.") } }
    /** With an open copy the friends get that one: the same recording, the same length. */
    private fun slim(s: Item) = Item(src = s.src, id = if (s.isYt) `in`.imutechz.sam.play.Copies.of(s.id) else s.id, title = s.title.take(120), by = s.by.take(120), art = if (s.art.startsWith("https://")) s.art else "", d = s.d, live = s.live, byId = s.byId)
    /** Songs from somebody's own files are only on their phone. */
    private fun sendable(s: Item) = s.src != "file" && !s.id.startsWith("apple-")

    // ---- The host's phone tells
    private var told: Beat? = null; private var toldAt = 0L
    /** Rings when something changed, so nobody waits for the next look. */
    private val wake = Channel<Unit>(Channel.CONFLATED); fun stir() { wake.trySend(Unit) }
    /** Songs friends asked for: they play one after the other before the rest of the queue. */
    private val wishes = HashSet<String>()
    private fun welcome(l: List<Item>) { if (l.isEmpty()) return; wishes += l.map { it.key }; if (Player.current == null) return Player.play(l, 0, false); var k = Player.at + 1; while (k < Player.queue.size && Player.queue[k].key in wishes) k++; Player.queue.addAll(k, l); Player.onChange() }
    /** When the last whole playlist came: its other pieces say nothing. */
    private var inList = -9999L
    private suspend fun lead() = coroutineScope {
        launch { snapshotFlow { listOf(Player.current?.key, Player.playing, Player.tuning, Player.held, Player.speed, Player.queue.size) }.collect { stir() } }
        var warned = ""; var stalled = 0L; var apart = 0
        while (true) {
            withTimeoutOrNull(if (timed) 500 else 120) { wake.receive() }; val s = Player.current; if (!open || !timed) continue
            if (s == null) { hush(); continue }
            if (!sendable(s)) { hush(); if (s.src == "file" && warned != s.key) { warned = s.key; Toast.say("Your friends can’t hear songs from your own files.") }; continue }
            val clock = SystemClock.elapsedRealtime(); val now = Beat(slim(s), Player.queue.drop(Player.at + 1).filter(::sendable).take(8).map(::slim), Player.playing && !Player.held, Player.now(), clock(), Player.playing && (Player.tuning || !Player.rolling), Player.speed)
            // A short gap on this phone: the friends go on, and this one is back with them in a moment.
            if (now.on && now.wait && Player.rolling && told?.song.same(s) && told?.wait == false) { if (stalled == 0L) stalled = clock; if (clock - stalled < 1500) continue } else stalled = 0
            val far = told?.takeIf { it.on && now.on && !it.wait && !now.wait }?.let { abs(it.spot(now.at) - now.t) } ?: 0.0; apart = if (far > .1) apart + 1 else 0
            if (news(told, now) || apart > 3 && clock - toldAt > 4000) { apart = 0; toldAt = clock; if (say(now)) told = now }
        }
    }
    private fun say(b: Beat) = send("{\"do\":\"now\",\"song\":${J.encodeToString(Item.serializer(), b.song)},\"next\":${J.encodeToString(ListSerializer(Item.serializer()), b.next)},\"on\":${b.on},\"wait\":${b.wait},\"v\":${b.v},\"t\":${b.t},\"c\":${b.at}}")
    /** The music stopped here, or it is something the friends can't play: it stops for them too. */
    private fun hush() { val last = (told ?: beat)?.takeIf { it.on } ?: return; val c = clock(); val at = last.spot(c); val off = last.copy(on = false, wait = false, t = if (last.song.d > 0) at.coerceAtMost(last.song.d) else at, at = c); if (say(off)) told = off }
    /** Something the friends can't work out by themselves: another song, a pause, a jump, another queue. */
    internal fun news(old: Beat?, now: Beat) = old == null || !old.song.same(now.song) || old.on != now.on || old.wait != now.wait || old.v != now.v || abs(old.spot(now.at) - now.t) > .8 || old.next.map { it.key } != now.next.map { it.key }

    // ---- The friends' phones follow
    private var set = ""; private var pace = 0f
    /** What a jump costs on this phone, in seconds: learned from where the last one landed. */
    private var cost = .15
    /** How long a song needs until it sounds here, in seconds. On a slow line more: it starts that much further on. */
    private var boot = 1.2
    /** The host went to another place in the song: we go there at once. */
    private var leap = false
    internal fun learn(cost: Double, apart: Double) = (cost - .8 * apart).coerceIn(0.0, 4.0)
    /** The room's song plays here, perhaps as another copy because that one is blocked for this phone. */
    private fun ours(b: Beat) = Player.current?.let { it.key == b.song.key || it.face == b.song.face } == true
    /** The host's phone decides what plays here. Not while the line is broken, nothing was played yet, or this phone plays its own music. */
    val leads get() = on && !host && open && !still && set.isNotEmpty() && beat?.let(::ours) == true
    private fun gait(v: Float) { if (abs(Player.speed - v) > .004f) Player.changeSpeed(v) }
    /** First the place, then the sound: nobody hears this phone searching. */
    private fun trace(t: String) { if (BuildConfig.DEBUG) android.util.Log.d("SAMroom", t) }
    private fun search() { if (!syncing) { trace("silent"); syncing = true; Smooth.veil(true); send("{\"do\":\"step\",\"v\":false}") } }
    private fun found() { if (syncing) { trace("SOUND"); syncing = false; Smooth.veil(false) }; send("{\"do\":\"step\",\"v\":true}") }
    private suspend fun follow() {
        var jumped = 0L; var by = Player.started; var wanted = false; var tries = 0; var sounds = 0L; var since = 0L; var lined: Beat? = null; var fresh = false; val last = ArrayDeque<Double>(); pace = Player.speed; var veiled = 0L
        fun jump(to: Double, now: Long) { tries++; jumped = now; sounds = 0; last.clear(); trace("jump $tries"); Player.put(to) }
        while (true) {
            withTimeoutOrNull(if (syncing || abs(Player.speed - (beat?.v ?: 1f)) > .004f) 100 else 400) { wake.receive() }
            val now = SystemClock.elapsedRealtime()
            // Whatever happens to the search: music that really plays is heard after nine seconds at the latest, and after three when the line broke. Better a little apart than silent.
            if (syncing && Player.playing && !Player.tuning && !Player.held) { if (veiled == 0L) veiled = now; if (now - veiled > (if (open) 9000 else 3000)) { gait(beat?.v ?: 1f); found() } } else veiled = 0L
            val b = beat ?: continue; if (!open) { if (!syncing && set.isNotEmpty()) gait(b.v); continue }; if (!timed) continue; val spot = b.spot(clock())
            // The person started something else on their own: that is a goodbye.
            if (Player.started != by && set.isNotEmpty() && !ours(b)) return leave("You left the room.")
            by = Player.started
            // This song doesn't play on this phone. That is no pause: the next one brings the two together again.
            val lacks = Player.unfit == b.song.key; if (missing != lacks) missing = lacks; if (lacks) { wanted = false; if (syncing) found(); continue }
            if (set.isNotEmpty() && wanted && !Player.playing && !Player.held && !Player.dry && (Player.current?.key == set || ours(b))) { still = true; wanted = false }
            if (still) { if (!Player.playing) continue; still = false; wanted = true; search(); jumped = 0; since = 0; tries = 0 }
            val end = if (b.song.d > 0) b.song.d else 0.0
            if (!ours(b)) {
                // The song is over and this phone went on by itself. The host's phone will say what comes, also when its line is broken for a while.
                if (set == b.song.key && b.on && !b.wait && end > 0 && spot > end - 1.5) continue
                if (!b.on) { if (Player.playing && set.isNotEmpty()) { wanted = false; Player.pause() }; continue }
                // Once for each note: a song that can't play on this phone is not started again and again.
                if (lined === b) { if (syncing && Player.playing && !Player.tuning && now - jumped > 3000) { gait(b.v); found() }; continue }; lined = b
                // It loads here while it still loads on the host's phone. It begins as much further on as loading takes: waiting for the others is easy, catching up means loading again.
                search(); set = b.song.key; wanted = true; jumped = now; since = 0; tries = 0; sounds = 0; fresh = !b.wait; last.clear(); Player.lineUp(listOf(b.song) + b.next, if (b.wait) b.t else spot + boot); gait(b.v); by = Player.started; continue
            }
            set = b.song.key; Player.tail(b.next); if (!b.on || b.wait) leap = false
            if (!b.on) { since = 0; if (Player.playing) { wanted = false; Player.pause() } else if (abs(Player.now() - b.t) > .3) Player.put(b.t); continue }
            // The last song of the list ended here: it waits for what the host plays next.
            if (Player.dry) { val d = if (end > 0) end else Player.length; if (d <= 0 || spot > d - 2) continue }
            if (!Player.playing) { if (b.wait) continue; search(); wanted = true; since = 0; tries = 0; if (abs(Player.now() - spot) > .25) jump(spot + cost, now); Player.resume(); jumped = now; sounds = 0; continue }
            wanted = true; if (Player.tuning || Player.held) { sounds = 0; last.clear(); continue }; val stalled = sounds == 0L && jumped > 0 && !syncing; if (sounds == 0L) sounds = now; if (syncing && since == 0L) since = now
            // The host's phone is loading: a short time we go on, then we wait for it at the same place.
            if (b.wait) { if (Player.now() - b.t > (if (syncing) .3 else 1.2) && now - jumped > 1200) { wanted = false; Player.pause(); Player.put(b.t) }; continue }
            // Live radio has no place to look for: everybody hears what is on the air.
            if (b.song.live) { gait(1f); leap = false; if (syncing) found(); continue }
            if (leap) { leap = false; if (abs(Player.now() - spot) > .4) { search(); since = 0; tries = 0; gait(b.v); jump(spot + cost, now); continue } }
            val apart = Player.now() - spot
            if (now - maxOf(jumped, sounds) < (if (syncing) 450 else 650)) continue   // the clock is exact only after the first words from the player
            // This phone had to load in the middle of a song. There was a gap anyway: the place is found again before the sound comes back.
            if (stalled && abs(apart) > .4) { search(); since = now; tries = 0 }
            if (syncing) {
                if (fresh) { fresh = false; if (abs(apart) < 12) boot = (boot - .7 * apart).coerceIn(.3, 7.0) } else if (tries > 0 && last.isEmpty() && abs(apart) < 4) cost = learn(cost, apart)
                last += apart; val time = now - since; trace("apart %.2f after %d ms, speed %.2f, start cost %.1f".format(apart, time, Player.speed, boot))
                // Too far behind to catch up, or far ahead: a jump. Everything else goes without loading anything again.
                if ((apart < -1.4 || apart > 5 || apart < -.15 && b.v > 1.5f) && tries < 4) { gait(b.v); jump(spot + cost, now); continue }
                if (abs(apart) <= near(time)) { gait(b.v); last.clear(); found() } else gait((b.v * chase(apart)).coerceIn(.25f, 2f))
                continue
            }
            // The player's own clock trembles. Three words that agree are worth more than one.
            last += apart; while (last.size > 3) last.removeFirst(); val far = last.sorted()[last.size / 2]
            if (last.size == 3 && off(far, now - jumped)) { search(); since = now; tries = 0; gait(b.v); jump(spot + cost, now); continue }
            if (last.size == 3) gait(b.v * glide(far, abs(Player.speed - b.v) > .004f))
        }
    }
    /** While nobody hears it: how fast the song runs to meet the others. */
    internal fun chase(apart: Double) = when { apart > 1.5 -> .25f; apart > .14 -> .5f; apart > 0 -> .75f; apart < -.35 -> 2f; apart < -.14 -> 1.5f; else -> 1.25f }
    /** How close is close enough, the longer it takes the less it asks for: after seven seconds the music comes in any case and the rest is made up unheard. */
    internal fun near(ms: Long) = if (ms < 2600) .05 else if (ms < 4200) .1 else if (ms < 7000) .22 else 99.0
    /** So far apart that only a jump helps. Not more often than every five seconds: a jump needs a moment itself. */
    internal fun off(seconds: Double, since: Long) = abs(seconds) > 1.5 && since > 5000
    /** How fast to play to come together again without a jump: a twentieth faster or slower, a tenth when it is more. Nobody hears that. [now]: it is gliding already, and goes on until the two are really together. */
    internal fun glide(apart: Double, now: Boolean): Float { val far = abs(apart); if (far < if (now) .03 else .1) return 1f; val much = if (far > .5) .1f else .05f; return if (apart > 0) 1 - much else 1 + much }
}
