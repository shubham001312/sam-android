package `in`.imutechz.sam.play

import `in`.imutechz.sam.music.Room
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import `in`.imutechz.sam.core.Item
import `in`.imutechz.sam.core.Log
import `in`.imutechz.sam.core.Net
import `in`.imutechz.sam.core.Store
import `in`.imutechz.sam.core.main
import `in`.imutechz.sam.core.same
import `in`.imutechz.sam.music.Hidden
import `in`.imutechz.sam.music.Lists
import `in`.imutechz.sam.music.Reserve
import `in`.imutechz.sam.music.Saved
import `in`.imutechz.sam.music.Tunes
import `in`.imutechz.sam.music.suited
import `in`.imutechz.sam.ui.Toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable

/**
 * The one music player. It knows the queue and what plays; two voices make the sound:
 * [Tube] for YouTube songs (YouTube's own player) and ExoPlayer for everything else.
 * Everything here is on the main thread, and every property can be read in a composable. A port of music.js "Playing".
 */
object Player {
    val queue = mutableStateListOf<Item>()
    var at by mutableIntStateOf(-1); private set
    /** Pages that read it are drawn again when the song changes, not whenever something else in the queue does. */
    private val song = derivedStateOf { queue.getOrNull(at) }
    val current: Item? get() = song.value
    /** The person wants sound. */
    var playing by mutableStateOf(false); private set
    /** The song is on its way: show the turning ring. */
    var tuning by mutableStateOf(false); private set
    var shuffle by mutableStateOf(false); private set
    /** off | all | one */
    var repeat by mutableStateOf("off"); private set
    var speed by mutableFloatStateOf(1f); private set
    /** True: YouTube songs show their video. False: only the cover. */
    var video by mutableStateOf(false); private set
    /** Seconds, as last told by the voice at [spotAt]. Use [now] for the running time. */
    var spot by mutableDoubleStateOf(0.0); private set
    var length by mutableDoubleStateOf(0.0); private set
    private var spotAt by mutableLongStateOf(0L)
    /** The big player is open. */
    var open by mutableStateOf(false)
    /** The video fills the phone: [floating] in Android's small window over other apps, [wide] as full screen. */
    var floating by mutableStateOf(false)
    var wide by mutableStateOf(false)
    /** SAM is on the screen now. */
    var seen = false
    /** The big player shows a playing video. */
    val watching get() = open && video && playing && rolling && current?.isYt == true
    /** The video covers the whole window, so nothing under it has to be drawn. */
    internal val filled get() = floating || wide && video && current?.isYt == true
    /** The current YouTube video has really begun. Until then the cover stands in its place. */
    var rolling by mutableStateOf(false); private set
    /** A call or another app needs the sound for a moment. The music goes on by itself after it. */
    var held by mutableStateOf(false); private set
    /** When the song last began to sound (SystemClock.elapsedRealtime). */
    internal var soundFrom = 0L; private set
    /** When the sleep timer ends (System.currentTimeMillis), 0 for off, -1 for "after this song". */
    var sleepAt by mutableLongStateOf(0L); private set

    private lateinit var app: Context
    lateinit var exo: ExoPlayer private set
    private lateinit var awake: PowerManager.WakeLock
    /** The media session looks at the player again. */
    var onChange: () -> Unit = {}
    private var ready = false
    private var misses = 0; private var counted = 0; private var failedKey = ""; private var endedAt = 0L; private var tuneEnd: Job? = null; private var starting: Job? = null; private var growing = false; private var savedBusy = false
    /** A new song waits here until the old one has faded out: the second it starts at. What the old one still says doesn't count any more. */
    private var changing: Double? = null
    /** The video of the song before, when the new one was stopped before it began. */
    private var past = ""
    /** Songs that began and are not in the history yet. */
    private val begun = ArrayList<Item>(); private var books: Job? = null; private var unwritten = 0
    private val kick = Channel<Unit>(Channel.CONFLATED); private val post = Handler(Looper.getMainLooper()); private var posted = false
    private var pausedAt = 0L; private var soughtAt = 0L
    private var lastT = 0.0; private var moved = 0

    @Serializable private data class Last(val queue: List<Item> = emptyList(), val at: Int = -1, val t: Double = 0.0)

    /** What ExoPlayer says is about the current song. */
    private val own get() = changing == null && current?.isYt == false

    fun start(c: Context) {
        if (::app.isInitialized) return
        app = c.applicationContext
        Stream.start(app)
        // Keeps loading far ahead: up to ten minutes, so a tunnel or a lift does not stop the song.
        // When it did run dry it waits for four seconds of sound: one pause is better than many small ones.
        val far = DefaultLoadControl.Builder().setBufferDurationsMs(60_000, 600_000, 800, 4000).setTargetBufferBytes(24 shl 20).setPrioritizeTimeOverSizeThresholds(false).setBackBuffer(120_000, true).build()
        exo = ExoPlayer.Builder(app, Voices(app)).setLoadControl(far).setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(), true).setHandleAudioBecomingNoisy(true).setWakeMode(C.WAKE_MODE_NETWORK).build()
        app.getSystemService(AudioManager::class.java).generateAudioSessionId().let { if (it > 0) exo.setAudioSessionId(it) }
        exo.addListener(object : androidx.media3.common.Player.Listener {
            override fun onPlaybackStateChanged(s: Int) { if (!own) return; when (s) { androidx.media3.common.Player.STATE_BUFFERING -> if (playing && !held) { broke(); tune(true) }; androidx.media3.common.Player.STATE_READY -> if (playing && exo.isPlaying) sounding(); androidx.media3.common.Player.STATE_ENDED -> if (playing) ended(); else -> {} } }
            override fun onPlayWhenReadyChanged(on: Boolean, why: Int) {
                if (on || !playing || why == androidx.media3.common.Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM) return
                if (own) { if (ready) { playing = false; tune(false); tell() } } else if (changing != null && why != androidx.media3.common.Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST) pause()   // the headphones were pulled out just now
            }
            // While it fades out after Pause it may start once more, for example after a short gap. That is not the person pressing Play.
            override fun onIsPlayingChanged(on: Boolean) { if (own && on && playing) sounding() }
            override fun onPlaybackSuppressionReasonChanged(why: Int) { if (!own) return; val on = why == androidx.media3.common.Player.PLAYBACK_SUPPRESSION_REASON_TRANSIENT_AUDIO_FOCUS_LOSS; if (on == held) return; if (on) { spot = exo.currentPosition / 1000.0; spotAt = 0; tune(false) }; held = on; tell() }
            override fun onPlayerError(e: PlaybackException) { if (!own) return; if (e.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) { exo.seekToDefaultPosition(); exo.prepare() }
                // The internet went away while loading: the song keeps its place and waits.
                else if (playing && (e.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED || e.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT)) { broke(); spot = exo.currentPosition / 1000.0; spotAt = 0; tune(true); tell() }
                else { Log.bad("Song stream failed, ${current?.src}: ${e.errorCodeName}"); failed() } }
        })
        awake = app.getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "sam:music").apply { setReferenceCounted(false) }
        shuffle = Store["shuffle"] == "on"; repeat = Store["repeatSong"] ?: "off"; video = Store["songKind"] == "video"
        val last = Store.json("lastQueue", Last()); if (last.at in last.queue.indices) { queue.addAll(last.queue); at = last.at; spot = last.t; length = queue[at].d }
        Focus.start(app); Tone.start(); Store.watchers += { k -> if (k == "likedSongs") shout() }
        main.launch { clockwork() }
        main.launch { snapshotFlow { follower() }.collect { Tube.next(it) } }
        main.launch { snapshotFlow { Net.online }.collect { if (it) online() } }
    }

    /** The running time of the song, in seconds. */
    fun now(): Double = if (playing && !tuning && !held && spotAt > 0) (spot + (SystemClock.elapsedRealtime() - spotAt) / 1000.0 * (if (current?.live == true) 1f else speed)).let { if (length > 0) it.coerceAtMost(length) else it } else spot
    private fun tell() { if (playing) { if (!awake.isHeld) awake.acquire(6 * 3600_000L) } else if (awake.isHeld) awake.release(); Tone.follow(); kick.trySend(Unit); shout() }
    /** Tells the notification once, after everything that belongs together has changed. One tap can change five things. */
    private fun shout() { if (!posted) { posted = true; post.post { posted = false; onChange() } } }
    /** The song is loading. As long as the internet is away or too weak it waits and goes on by itself; saved songs take over when there are any. */
    private fun tune(on: Boolean) {
        if (on && tuning && tuneEnd?.isActive == true) return
        // Android is told too: otherwise the notification and the lock screen count on over silence.
        if (tuning != on) shout()
        tuning = on; tuneEnd?.cancel(); if (!on) return
        tuneEnd = main.launch {
            var waited = 0; var slow = 0; var tries = 0; var told = false; val began = rolling
            while (true) {
                val was = Net.online; val step = Patience.pause(tries++)
                // The moment the internet comes back the song is asked to go on.
                val back = withTimeoutOrNull(step * 1000L) { snapshotFlow { Net.online }.first { it != was }; Net.online } == true
                if (!tuning || !playing) return@launch
                if (back) { delay(400); tries = 0 }
                val good = Net.online && Net.works(); if (!isActive || !tuning || !playing) return@launch
                if (!good) {
                    waited += step; slow = 0; if (waited >= 8 && otherSaved()) { playSaved(); return@launch }
                    if (!told) { told = true; Toast.say("Waiting for the internet. The song goes on by itself.") }
                    if (waited >= 300) { Breaks.over(current?.isYt == true); pause(); ready = false; Toast.say("Still no internet. Press play to try again."); return@launch }
                } else {
                    val before = slow; if (!back) slow += step; told = false
                    when (Patience.decide(before, slow, began)) {
                        Patience.Do.STOP -> { if (!began && current?.isYt == false) { Log.bad("A stream did not answer, ${current?.src}"); failed(); return@launch }   // its own server is away: the next one
                            Log.bad("No sound for a long time, internet fine, ${current?.src}${if (began) ", in the middle" else ""}"); pause(); ready = false; Toast.say(if (began) "This song got stuck. Press play to try again." else "This song won’t start. Try another one."); return@launch }
                        Patience.Do.RELOAD -> nudge(true)
                        Patience.Do.ASK -> nudge(false)
                    }
                }
            }
        }
    }
    /** Asks to go on: after a gap the players do not always do that by themselves. [hard] also asks for the place again, which throws away what was loaded, so not at first. */
    private fun nudge(hard: Boolean) {
        val s = current ?: return
        if (!s.isYt) { if (exo.playbackState == androidx.media3.common.Player.STATE_IDLE) { exo.prepare(); exo.play() } }
        else if (Tube.id.isEmpty()) { if (starting?.isActive != true) go(spot) } else if (hard && !rolling) Tube.play(Tube.id, spot, coming()) else { if (hard) Tube.seek(spot); Tube.resume() }
    }
    private fun otherSaved() = !Saved.onPhone(current) && (queue.indices.any { it > at && Saved.onPhone(queue[it]) } || Saved.everything().any { !it.same(current) && Saved.onPhone(it) } || Reserve.songs.any { !it.same(current) })
    /** The song the internet cut off and where, and the saved songs that came in its place. */
    private var cutOff: Pair<String, Double>? = null; private val guests = HashSet<String>()
    /** The internet is back: the saved song that plays may end, then the song that was cut off goes on. */
    private suspend fun online() {
        if (guests.isEmpty()) return; delay(1500); if (guests.isEmpty() || !Net.online || !Net.works()) return
        val on = current?.key in guests; farewell(); if (on && playing && at + 1 < queue.size) Toast.say("Internet is back. Your song goes on after this one."); nextUp(); shout()
    }
    /** Takes the songs that only filled the gap out of the rest of the queue. */
    private fun farewell() { for (k in queue.indices.reversed()) if (k > at && queue[k].key in guests) queue.removeAt(k); guests.clear() }
    /** The sound stopped by itself in the middle of a song. After a jump a short wait is normal. */
    private fun broke() { if (rolling && !tuning && SystemClock.elapsedRealtime() - soughtAt > 3000) Breaks.began() }
    private fun sounding() {
        // The players say it more than once. When it is known and the sound is up, there is nothing to do.
        if (changing != null || playing && rolling && !tuning && !held && spotAt > 0 && (Smooth.rising || nearSleep && Smooth.busy)) return   // or it is just fading out for the sleep timer
        Breaks.over(current?.isYt == true); tune(false); misses = 0; rolling = true; held = false; moved = 0; Smooth.up(); if (current?.isYt == false) { spot = exo.currentPosition / 1000.0; if (exo.duration > 0 && current?.live != true) length = exo.duration / 1000.0 }
        spotAt = SystemClock.elapsedRealtime(); soundFrom = spotAt; val v = if (current?.live == true) 1f else speed; if (exo.playbackParameters.speed != v) exo.playbackParameters = PlaybackParameters(v); nextUp(); tell()
    }

    // ---- Starting music
    /** Plays [songs] from number [k] and opens the big player. */
    fun play(songs: List<Item>, k: Int = 0, show: Boolean = true, whole: Boolean = false) {
        started++
        val l = songs.filter { it.isSong }; val first = songs.getOrNull(k)?.takeIf { it.isSong } ?: return
        if (plays(first)) {
            // The Play key of a list means the whole list, also when its first song plays already. That song goes on.
            if (whole) { val x = current ?: return; val rest = l.drop(1); queue.clear(); queue.add(x); queue.addAll(if (shuffle && !x.live) rest.shuffled() else rest); at = 0; misses = 0; nextUp(); grow(); later(); tell() }
            if (!playing) resume(); if (show) open = true; return }
        queue.clear(); if (shuffle && !first.live) { queue.add(first); queue.addAll(l.filter { !it.same(first) }.shuffled()); at = 0 } else { queue.addAll(l); at = l.indexOfFirst { it.same(first) } }
        misses = 0; go(); if (show) open = true
    }
    /** True when [s] is the current song, also when it stands in a list under its catalogue number and got its YouTube one since. */
    /** Grows when the person starts or stops something, not when the next song comes by itself. */
    var started = 0; private set
    fun plays(s: Item) = s.same(current) || (s.id.startsWith("apple-") || current?.src == "file") && s.face == current?.face
    /** Plays one song, and songs like it follow. */
    fun radio(s: Item, show: Boolean = true) { started++; if (plays(s)) { if (!playing) resume(); if (show) open = true; return }; queue.clear(); queue.add(s); at = 0; misses = 0; go(); if (show) open = true }
    /** In a room: the host's song, from the second the host is at, and what comes after it. Not counted as something the person started. */
    /** In a friend's room the host's phone leads: then the keys here only say so. */
    private fun led(): Boolean { if (!Room.leads) return false; Toast.say("${Room.hostName.replaceFirstChar { it.uppercase() }} leads here. You can add songs."); return true }
    /** What comes after the song that plays, when the host changed it. */
    internal fun tail(l: List<Item>) { if (at < 0 || queue.drop(at + 1).map { it.key } == l.map { it.key }) return; queue.removeRange(at + 1, queue.size); queue.addAll(l); nextUp(); shout() }
    internal fun lineUp(l: List<Item>, from: Double) { if (l.isEmpty()) return; queue.clear(); queue.addAll(l); at = 0; misses = 0; go(from.coerceAtLeast(0.0)) }
    /** The song that plays goes on, and songs like it take the place of the rest of the queue. */
    fun radioFrom(s: Item) { if (!s.same(current)) return radio(s); val x = current ?: return; queue.clear(); queue.add(x); at = 0; if (!playing) resume(); if (!Net.online) Toast.say("No internet. Similar songs join when you are online."); grow(true); tell() }
    /** Songs like the last one keep joining, or not. */
    fun endless(on: Boolean) { Store["autoRadio"] = if (on) "on" else "off"; if (on) grow() }
    fun playNext(s: Item) { if (Room.guest) return Room.wish(s); if (current == null) return play(listOf(s), 0, false); queue.add(at + 1, s); Toast.say("Plays next"); nextUp(); shout() }
    fun addLast(s: Item) { if (Room.guest) return Room.wish(s); if (current == null) return play(listOf(s), 0, false); queue.add(s); Toast.say("Added to queue"); shout() }
    fun jump(k: Int) { if (k !in queue.indices || led()) return; at = k; misses = 0; go() }
    fun remove(k: Int) { if (k !in queue.indices || k == at || led()) return; queue.removeAt(k); if (k < at) at--; grow(); nextUp(); shout() }
    fun move(from: Int, to: Int) { if (from !in queue.indices || to !in queue.indices || from == to || led()) return; queue.add(to, queue.removeAt(from)); at = when { from == at -> to; from < at && to >= at -> at - 1; from > at && to <= at -> at + 1; else -> at }; shout() }

    private fun go(from: Double = 0.0) {
        Breaks.forget()
        dry = false; changing = from; starting?.cancel(); spot = from; spotAt = 0; rolling = false; length = current?.d ?: 0.0
        Smooth.down(160) { val t = changing ?: from; changing = null; begin(t) }
    }
    /** The song of the list for which a file on this phone plays: the heart, the history and the taste belong to it. */
    private val origin = HashMap<String, Item>()
    fun real(s: Item): Item = if (s.src == "file") origin[s.key] ?: s else s
    private fun begin(from: Double) {
        val s = current ?: return
        // The internet cut this song off: it goes on where it stopped.
        cutOff?.let { (key, t) -> if (from == 0.0 && key == s.key && Net.online) { cutOff = null; return begin(t) } }
        // The person has this song as a file of their own. It keeps the names and the cover it has in the list.
        // In a room, or when the file is gone, the song itself plays.
        if (s.src == "file" && (Room.on || Saved.fileOf(s) == null)) real(s).takeIf { it.isYt }?.let { queue[at] = it; return begin(from) }
        if (s.isYt && !video && !Room.on) Saved.twin(s)?.let { f -> origin[f.key] = s; queue[at] = f.copy(title = s.title, by = s.by, byId = s.byId, art = s.art); return begin(from) }
        // Nothing saved to play instead: the song waits for the internet, see tune().
        val off = !Net.online && !Saved.onPhone(s); if (off && otherSaved()) { playSaved(); return }
        starting?.cancel(); past = ""; Smooth.fresh(); if (!s.isYt) wide = false; spot = from; spotAt = 0; length = s.d; playing = true; ready = true; held = false; rolling = false; counted = 0; failedKey = ""; lastT = from; moved = 0; tuneEnd?.cancel(); tune(true); wake()
        if (!s.isYt) {
            Focus.give(); Smooth.unduck(); Tube.stop(); if (s.src == "file" && Saved.fileOf(s) == null) { failed(); return }
            exo.setMediaSource(Stream.source(s), if (s.live) C.TIME_UNSET else (from * 1000).toLong()); exo.prepare(); exo.playWhenReady = true
            if (exo.playbackSuppressionReason == androidx.media3.common.Player.PLAYBACK_SUPPRESSION_REASON_TRANSIENT_AUDIO_FOCUS_LOSS) { held = true; tune(false) }
        } else {
            exo.stop(); exo.clearMediaItems(); Tube.hush(); if (!mayStart()) return
            if (!off) starting = main.launch {
                val x = Tunes.settle(s); if (!isActive || !current.same(s)) return@launch
                if (x == null) { if (Net.online && Net.works()) { if (isActive && current.same(s)) failed() }; return@launch }   // without internet it waits, see tune()
                if (x != s) queue[at] = x
                val id = versionOf(x); if (!isActive || !current.same(x) || held) return@launch
                Tube.play(id, spot, coming())
                // YouTube is asked beside it whether this one may play here: that is known before its player gives up.
                if (Copies.open(id) == false && isActive && current.same(x) && Tube.id == id && !rolling) tubeFails(id, 150)
            }
        }
        if (!s.live) begun += real(s) else if (sleepAt == -1L) { sleepAt = 0; Toast.say("Radio has no end. Set the sleep timer to a time.") }
        tell(); later(); grow()
    }
    /** Asks Android for the sound. During a call the song waits and starts when the call is over. */
    private fun mayStart(): Boolean = when (Focus.ask()) {
        Focus.Answer.YES -> true
        Focus.Answer.LATER -> { held = true; tune(false); Toast.say("The music starts when the other sound ends."); true }
        Focus.Answer.NO -> { pause(); Toast.say("Another app is using the sound. Try again when it is done."); false }
    }
    private fun wake() {
        if (sleepAt > 0 && System.currentTimeMillis() - sleepAt > 5000) sleepAt = 0   // it ended while the music was off and the phone slept: this is a new start
        runCatching { app.startService(Intent(app, PlayService::class.java)) }
    }

    // ---- Keys
    fun toggle() { if (playing) pause() else resume() }
    fun resume() {
        val s = current ?: return; if (changing != null || playing && !held) return
        if (!ready || s.live || (if (s.isYt) Tube.id.isEmpty() else exo.mediaItemCount == 0)) return go(spot)
        playing = true; held = false; dry = false; wake()
        if (s.isYt) { if (!mayStart()) return; if (!held) { Smooth.start(); Tube.resume(); tune(true) } }
        else { Smooth.start(); if (exo.playbackState == androidx.media3.common.Player.STATE_IDLE) exo.prepare(); if (exo.playbackState == androidx.media3.common.Player.STATE_ENDED) exo.seekTo((spot * 1000).toLong())
            // It was only fading out: it goes on without a gap.
            if (exo.isPlaying) sounding() else { if (exo.playWhenReady) { exo.playWhenReady = false; playing = true }; exo.play(); if (playing && !held && !exo.isPlaying) tune(true) } }
        tell()
    }
    fun pause() {
        if (current == null) return; Breaks.forget(); hold(); playing = false; held = false; tune(false); pausedAt = SystemClock.elapsedRealtime()
        starting?.cancel(); if (current?.isYt == true && Tube.id.isEmpty()) ready = false   // it was still being found
        Smooth.down(then = ::still)
        Focus.give(); unwritten = 60; later(); tell()
    }
    /** Android closed YouTube's player to get memory. A song that was playing goes on where it was; when it happens again within a minute it only stops, and Play brings it back. */
    internal fun tubeGone() { if (current?.isYt != true) return; val n = SystemClock.elapsedRealtime(); if (!playing || held || n - goneAt < 60_000) return pause(); goneAt = n; hold(); go(spot) }
    private var goneAt = -60_000L
    private fun still() { if (!playing || held) { exo.pause(); Tube.pause(); Smooth.quiet() } }
    /** The clock stands still here. A song that had not begun yet begins when Play is pressed. */
    private fun hold() { val c = changing; changing = null; if (c != null) { ready = false; past = Tube.id }; spot = c ?: now(); spotAt = 0 }
    /** Paused at the end: Play starts the song from its beginning. */
    private fun rest() { pause(); spot = 0.0; if (current?.isYt != true) { exo.pause(); exo.seekTo(0) }; later(); shout() }   // stopped first: a jump alone made the ended song play again
    /** Something else needs the sound: for a moment ([short]) or for good. */
    internal fun interrupted(short: Boolean) { if (!playing) return; if (!short) return pause(); Breaks.forget(); hold(); held = true; tune(false); Smooth.down(120) { if (held) { Tube.pause(); Smooth.quiet() } }; tell() }
    /** YouTube's page holds the phone's sound itself, so only the page hears that a call came. SAM waits with it and goes on when the call is over. Any other reason is a pause. */
    private fun afterCall() { waiting?.cancel(); waiting = main.launch {
        delay(900); if (!Focus.calling()) { if (held && playing) { Log.bad("YouTube’s player paused by itself, SAM ${if (seen) "open" else "in the background"}"); pause() }; return@launch }
        while (Focus.calling()) delay(700); delay(900); goOn() } }
    private var waiting: Job? = null
    internal fun goOn() { if (!held || !playing || current?.isYt != true) return; held = false; if (!ready || Tube.id.isEmpty()) return go(spot); Smooth.start(); Tube.resume(); tune(true); tell() }
    fun next() { if (!led()) step(1, false) }
    fun prev() { if (!led()) step(-1, false) }
    private fun step(n: Int, auto: Boolean) {
        if (queue.isEmpty()) return; if (n < 0 && now() > 4 && current?.live != true) { seek(0.0); return }
        if (n > 0 && Net.online && guests.isNotEmpty()) farewell()   // back to the person's own songs
        var k = at + n; if (k < 0) k = if (repeat == "all") queue.lastIndex else 0
        if (k > queue.lastIndex) { if (auto && repeat == "off") { rest(); return }; k = 0 }
        at = k; go()
    }
    fun seek(t: Double) { if (!led()) { put(t); Room.stir() } }
    internal fun put(t: Double) {
        val s = current ?: return; if (s.live) return; Breaks.forget()
        spot = if (length > 0) t.coerceIn(0.0, length) else maxOf(0.0, t); if (changing != null) { changing = spot; return }; soughtAt = SystemClock.elapsedRealtime(); spotAt = if (rolling) soughtAt else 0; lastT = spot; moved = 0
        if (ready) { val to = spot; Smooth.down(90) { if (current.same(s)) { if (!s.isYt) exo.seekTo((to * 1000).toLong()) else if (Tube.id.isNotEmpty()) Tube.seek(to) }; if (playing && !held) Smooth.up(220) else if (!playing || s.isYt) still() } }; tell()
    }
    fun stop() { started++; pause(); sleepAt = 0; rolling = false; wide = false; Smooth.down { if (!playing) { exo.stop(); exo.clearMediaItems(); Tube.stop(); Smooth.quiet() } }; queue.clear(); at = -1; ready = false; open = false; Store["lastQueue"] = null; tell() }
    fun flipShuffle() { if (led()) return; shuffle = !shuffle; Store["shuffle"] = if (shuffle) "on" else "off"; if (shuffle && at >= 0) { val rest = queue.subList(at + 1, queue.size).toList().shuffled(); queue.removeRange(at + 1, queue.size); queue.addAll(rest); nextUp() }; Toast.say(if (shuffle) "Shuffle on" else "Shuffle off"); shout() }
    fun turnRepeat() = repeatAs(when (repeat) { "off" -> "all"; "all" -> "one"; else -> "off" })
    fun repeatAs(way: String) { if (repeat == way) return; repeat = way; Store["repeatSong"] = repeat; Toast.say(when (repeat) { "all" -> "Repeating the list"; "one" -> "Repeating this song"; else -> "Repeat off" }); if (way == "off") grow(); shout() }
    fun changeSpeed(v: Float) { spot = now(); if (spotAt > 0) spotAt = SystemClock.elapsedRealtime(); speed = v; if (current?.isYt == true) Tube.speed(v) else exo.playbackParameters = PlaybackParameters(if (current?.live == true) 1f else v); tell() }
    fun showVideo(on: Boolean) {
        if (video == on) return; video = on; Store["songKind"] = if (on) "video" else "audio"; val s = current ?: return; if (!on) wide = false
        if (!s.isYt || !on || isClip(s) || s.id.startsWith("apple-")) return
        if (s.own) queue[at] = s.copy(own = false)
        if (!ready) return; if (!playing) { if (s.clip == null || s.clip != Tube.id) ready = false; return }
        // The song goes on until its clip is found.
        main.launch { val x = current ?: return@launch; val id = versionOf(x); if (video && playing && ready && Tube.id.isNotEmpty() && id != Tube.id && current?.id == x.id) go(now()) }
    }
    /** minutes > 0: stop then. 0: off. -1: after this song. */
    fun sleepIn(minutes: Int, say: Boolean = true) { sleepTo(when { minutes > 0 -> System.currentTimeMillis() + minutes * 60_000L; minutes < 0 -> -1; else -> 0 }); if (say) Toast.say(when { minutes > 0 -> "Music stops in ${lasting(minutes)}"; minutes < 0 -> "Music stops after this song"; else -> "Sleep timer off" }) }
    /** Some minutes more for a timer that runs. */
    fun sleepMore(minutes: Int) { if (sleepAt > 0) sleepTo(sleepAt + minutes * 60_000L) }
    private fun sleepTo(t: Long) {
        sleepAt = t; if (playing) awake.acquire(6 * 3600_000L)   // counted from now, so the phone stays awake until the timer ends
        if (sounds && !nearSleep && !Smooth.rising) Smooth.up(900)   // it was already fading out for the old time
        kick.trySend(Unit)
    }
    /** The timer ends within ten seconds: the music fades out, and no new song begins. */
    private val nearSleep get() = sleepAt > 0 && sleepAt - System.currentTimeMillis() <= 10_000
    private val sounds get() = playing && rolling && !tuning && !held && changing == null
    fun forgetArtist(id: String) {
        Lists.blocked = (Lists.blocked + id).distinct(); cutOut { it.byId == id }
    }
    /** "Hide this song": it leaves the queue and is not suggested again. */
    fun hide(s: Item) {
        Lists.blocked = Hidden.with(Lists.blocked, s); val h = Hidden.Set(listOf(Hidden.line(s))); cutOut { it in h }
    }
    private fun cutOut(goes: (Item) -> Boolean) {
        val now = current ?: return
        val cut = queue.filterIndexed { k, x -> k == at || !goes(x) }; val k = queue.take(at).count { !goes(it) }; queue.clear(); queue.addAll(cut); at = k
        if (!goes(now)) { grow(); shout(); return }
        if (at >= queue.lastIndex && (repeat != "all" || queue.size < 2)) return pause()   // nothing else to play
        // It leaves the queue as well, so neither Previous nor "repeat all" brings it back.
        val on = playing; hold(); queue.removeAt(at); if (at > queue.lastIndex) at = 0; misses = 0
        // Paused: the next song waits, nothing begins to sound by itself.
        if (on) go() else { spot = 0.0; length = current?.d ?: 0.0; ready = false; rolling = false; shout() }
    }

    // ---- What YouTube's player says
    /** [late]: how long ago it was said, in ms. */
    internal fun tubeSays(id: String, state: Int?, t: Double?, d: Double?, late: Long = 0) {
        if (state == 1 && Tube.id.isEmpty()) return Tube.pause()   // it was stopped before it was ready, and starts now
        if (changing != null || current?.isYt != true || id != Tube.id || id == past) return; val n = SystemClock.elapsedRealtime() - late
        if (d != null && d > 0) length = d
        // Right after a jump the player still tells the old place for a moment.
        if (t != null && n >= soughtAt && !(n - soughtAt < 1200 && kotlin.math.abs(t - spot) > 3)) {
            if (tuning) { moved = if (t - lastT in .02..2.0) moved + 1 else 0; lastT = t; if (rolling || moved > 0) spot = t; if (moved > 2 && state == null) { sounding(); return } }
            else { spot = t; spotAt = if (playing && !held) n else 0 }
        }
        when (state) {
            // A new song without anything loaded, and no internet: waiting brings nothing, the songs on the phone go on at once.
            3 -> if (playing && !held) { if (!Net.online && (t ?: spot) < 1 && otherSaved()) playSaved() else { broke(); tune(true) } }
            // Music starts only when the person starts it. After a call or another app YouTube's player sometimes starts again by itself: it is stopped.
            // The one exception is a tap on the video itself, which only YouTube's player sees.
            1 -> if (Smooth.busy && !playing) Unit else if (held || !playing && (n - pausedAt < 700 || !(open && video && seen && rolling))) Tube.pause() else { if (!playing) { playing = true; Focus.ask() }; if (speed != 1f) Tube.speed(speed); sounding() }
            // It wasn't SAM and nobody tapped the video: most likely the phone rings.
            2 -> if (playing && !held && (!tuning || Focus.calling())) { if (Focus.calling() || !(open && video && seen)) { interrupted(true); afterCall() } else { playing = false; spotAt = 0; tell() } }
            0 -> if (playing) ended()
        }
    }
    /** The songs YouTube's player may go on to without SAM. With the video on SAM looks for each one's video first, and a song that is a file here plays from the phone. */
    private fun coming(): List<String> { if (video || repeat == "one") return emptyList(); val no = Store.json("refusedSongs", emptyList<String>()); return Clips.coming(queue, at) { (it.id !in no || Copies.known(it.id) != null) && Saved.twin(it) == null }.map(Copies::of) }
    /** The one that may follow now. Asked again whenever the queue, the repeat key or the sleep timer change. */
    private fun follower(): String = if (video || repeat == "one" || sleepAt == -1L || nearSleep || current?.isYt != true) "" else queue.getOrNull(at + 1)?.takeIf { it.isYt }?.id?.let(Copies::of).orEmpty()
    /** YouTube's player went on to the next song of the queue by itself, without a gap. */
    internal fun tubeRolls(id: String, late: Long = 0) {
        val n = queue.getOrNull(at + 1)
        // The other song is loaded now: whoever presses play next gets the right one again.
        if (changing != null || !playing) { if (changing == null) ready = false; return Tube.pause() }
        if (n == null || Copies.of(n.id) != id || held || nearSleep || follower() != id) { Tube.pause(); ended(); if (!playing) ready = false; return }
        Breaks.forget(); at++; misses = 0; past = ""; counted = 0; failedKey = ""; lastT = 0.0; moved = 0; soughtAt = 0; tune(false); rolling = true
        spot = 0.0; length = n.d; spotAt = SystemClock.elapsedRealtime() - late; soundFrom = spotAt; endedAt = System.currentTimeMillis(); if (speed != 1f) Tube.speed(speed)
        begun += n; nextUp(); tell(); later(); grow()
    }
    /** A song from a pasted link gets its name from YouTube's player. */
    internal fun tubeNames(id: String, title: String, by: String) { val s = current ?: return; if (s.id == id && s.title == "Song from your link" && title.isNotEmpty()) named(s.copy(title = title, by = by.ifEmpty { "YouTube" })) }
    /** The real name of a song that came with a link: in the queue, and in the history too. */
    internal fun named(x: Item) {
        val k = queue.indexOfFirst { it.same(x) }; if (k >= 0) queue[k] = x.copy(clip = queue[k].clip); begun.replaceAll { if (it.same(x)) x else it }
        if (Lists.played.any { it.same(x) && it.title != x.title }) Lists.played = Lists.played.map { if (it.same(x)) x else it }; shout()
    }
    internal fun tubeFails(id: String, code: Int) { if (changing != null || current?.isYt != true || id != Tube.id) return; if (code in listOf(100, 101, 150)) Store.put("refusedSongs", (Store.json("refusedSongs", emptyList<String>()) + id).distinct().takeLast(500)) else Log.bad("YouTube’s player answered $code"); failed() }

    private fun ended() {
        if (System.currentTimeMillis() - endedAt < 900) return; endedAt = System.currentTimeMillis()
        if (sleepAt == -1L || nearSleep) { sleepAt = 0; rest(); return }
        if (repeat == "one") { spot = 0.0; spotAt = 0; soughtAt = SystemClock.elapsedRealtime(); lastT = 0.0; counted = 0; if (current?.isYt == true) { Tube.seek(0.0); Tube.resume() } else { exo.seekTo(0); exo.play() }; return }
        step(1, true); dry = !playing
    }
    /** The list ran out by itself. Nobody pressed pause. */
    internal var dry = false; private set
    /** A room begins: a song that plays as its video goes on as the song. */
    internal fun plain() {
        val t = now(); queue.indices.forEach { k -> val o = real(queue[k]); if (o !== queue[k] && k != at) queue[k] = o }
        val s = current ?: return; val o = real(s); if (o !== s) { queue[at] = o; if (playing && !held) go(t) else { ready = false; spot = t; spotAt = 0; shout() }; return }
        if (s.isYt && playing && !held && Tube.id.isNotEmpty() && Tube.id != Copies.of(s.id)) go(t)
    }
    /** Copies that can still be tried for the blocked song. */
    private var spares: Pair<String, ArrayDeque<Copies.Copy>>? = null
    /** The song that stands here because nothing of it would play, or empty. */
    internal val unfit get() = if (playing) "" else failedKey
    private fun failed() {
        if (!Net.online && !Saved.onPhone(current)) { if (otherSaved()) playSaved() else if (playing) { Tube.hush(); tune(true) }; return }
        if (!playing) { ready = false; tune(false); return }
        val bad = current ?: return; if (failedKey == bad.key) return; failedKey = bad.key
        // The video behind the song didn't work: then the song without it.
        if (bad.isYt && Tube.id != bad.id && Tube.id != Copies.known(bad.id) && !bad.own && !bad.id.startsWith("apple-")) { queue[at] = bad.copy(own = true); go(); return }
        if (begun.any { it.same(bad) }) begun.removeAll { it.same(bad) } else Lists.played = Lists.played.filter { !it.same(bad) }
        main.launch {
            // The owner blocks this copy. Nearly always another one of the same song is open, and they are tried one after the other.
            if (bad.isYt && !bad.live && !bad.id.startsWith("apple-")) {
                val l = spares?.takeIf { it.first == bad.id }?.second ?: Copies.find(bad)?.let { f -> if (f.isEmpty()) Copies.none(bad.id); ArrayDeque(f).also { spares = bad.id to it } } ?: ArrayDeque()
                if (!current.same(bad)) return@launch; if (!playing) { ready = false; return@launch }
                val x = l.removeFirstOrNull(); if (x != null) { Copies.learn(bad.id, x.x.id); if (x.level > 1) Toast.say("Another recording of this song."); go(); return@launch }
                Copies.forget(bad.id); spares = null
            }
            if (!bad.live) Log.bad("No copy of a song would play, ${bad.src}")
            if (++misses > 12) { misses = 0; pause(); ready = false; Toast.say("Nothing here is answering right now. Try again in a moment."); return@launch }
            Toast.say(if (bad.live) "That station is off air. Next one." else "“${bad.title.take(30)}” isn’t available right now. Next one."); step(1, true)
        }
    }
    /** Without internet the music goes on: first with what is ready in the list, then with everything saved on the phone. */
    private fun playSaved() {
        if (savedBusy) return; savedBusy = true; Breaks.over(current?.isYt == true)
        try {
            val n = queue.indices.firstOrNull { it > at && Saved.onPhone(queue[it]) }
            current?.let { if (it.isYt && rolling && spot > 5) cutOff = it.key to spot }
            if (n != null) { at = n; Toast.say("No internet. Playing what is on your phone."); go(); return }
            val l = Saved.everything().filter { !it.same(current) && Saved.onPhone(it) && !Tunes.hides(it) }.shuffled().ifEmpty { Reserve.songs.filter { !it.same(current) }.shuffled() }.take(20)
            if (l.isEmpty()) { if (playing) pause(); ready = false; Toast.say("No internet. Save some songs and they play here without it."); return }
            // They come before the song that could not load. The person's own list stays and follows them.
            guests += l.map { it.key }; queue.addAll(at, l); Toast.say("No internet. Playing what is on your phone."); go()
        } finally { savedBusy = false }
    }
    /** Never run out: when the list is nearly over, songs like the last one join the end. */
    private fun grow(always: Boolean = false) {
        val last = queue.lastOrNull() ?: return; if (growing || last.live || Room.guest || !always && (Store["autoRadio"] == "off" || repeat == "all" || queue.size - at > 3) || !Net.online) return
        growing = true; main.launch {
            val more = try { val seed = real(last); when (seed.src) { "yt" -> Tunes.radioOf(seed); "au", "ia" -> Tunes.free().filter(Tunes::fine); else -> emptyList() }.let { suited(it, real(last), mine = true) } } finally { growing = false }
            // Another list was started meanwhile: these songs don't belong to it.
            if (current == null) return@launch; if (queue.lastOrNull()?.let { it.same(last) || Tunes.plainName(it) == Tunes.plainName(last) } != true) { if (!always) grow(); return@launch }
            val q = queue.toList(); val new = withContext(Dispatchers.Default) { val has = q.mapTo(HashSet()) { it.key }; val names = q.takeLast(30).mapTo(HashSet(), Tunes::plainName); more.filter { it.key !in has && Tunes.plainName(it) !in names } }
            if (queue.lastOrNull()?.same(q.last()) != true) return@launch; queue.addAll(new)
            if (queue.size > 300) { val cut = maxOf(0, at - 50); queue.removeRange(0, cut); at -= cut }; nextUp(); shout()
        }
    }
    /** While one song plays, the next is found and, when allowed, fetched. */
    private fun nextUp() { val k = at + 1; val n = queue.getOrNull(k) ?: return; main.launch { if (n.isYt) { val x = Tunes.settle(n) ?: return@launch; val j = if (queue.getOrNull(k) == n) k else queue.indexOf(n); if (j < 0) return@launch; if (x != n) queue[j] = x; if (video) versionOf(x) else if (Copies.ahead(x)) shout() } else Stream.ready(n) } }

    // ---- Clip or song
    fun isClip(s: Item) = Clips.isClip(s)
    private val noClip = HashSet<String>()
    private suspend fun versionOf(s: Item): String {
        // In a room everybody plays the same recording: a video has its own beginning and length.
        val self = Copies.of(s.id); if (s.own || !video || Room.on || isClip(s)) return self; s.clip?.let { return if (it in Store.json("refusedSongs", emptyList<String>())) Copies.known(it) ?: self else it }; if (s.id in noClip) return self
        val bare = Clips.bare(s); val singers = s.by.split(Clips.and).map { it.lowercase().trim() }.filter { it.length > 2 }; val whole = (s.title + " " + s.by).lowercase()
        var answered = false
        for (q in listOf("$bare ${singers.firstOrNull() ?: ""} video", "$bare video", bare)) {
            val found = Tunes.match(q); if (found.isNotEmpty()) answered = true; val x = found.firstOrNull { it.isSong && isClip(it) && Clips.alike(it, s, bare) && it.by.lowercase().split(Clips.and).any { n -> n.length > 2 && (n in singers || whole.contains(n)) } } ?: continue
            val k = if (queue.getOrNull(at) == s) at else queue.indexOf(s); val id = Copies.of(x.id); if (k >= 0) queue[k] = s.copy(clip = id); return id
        }
        if (answered) noClip += s.id; return self   // no answer at all is not "there is none"
    }

    /** Writes down what was heard and where the music is, at once. SAM may be closed after this. */
    fun remember() { books?.cancel(); Lists.writeHeard(); unwritten = 0; history(); place() }
    /** The same a moment later and bit by bit, when the screen has finished moving. */
    private fun later() { books?.cancel(); books = main.launch { delay(900); history(); delay(80); place(); if (unwritten >= 60) { delay(80); unwritten = 0; Lists.writeHeard() } } }
    private fun history() { if (begun.isEmpty()) return; val new = begun.asReversed().distinctBy { it.key }; begun.clear(); val keys = new.mapTo(HashSet()) { it.key }; Lists.played = (new + Lists.played.filter { it.key !in keys }).take(100) }
    private fun place() { Store.put("lastQueue", lastNow() ?: return) }
    private fun lastNow(): Last? { val s = current ?: return null; val a = maxOf(0, at - 5); return Last(queue.subList(a, minOf(queue.size, at + 40)).map(::real), minOf(at, 5), if (s.live) 0.0 else kotlin.math.floor(now())) }
    /** Music that plays, or that the person looks at, is not changed from outside. */
    val busy get() = playing || open || changing != null
    /** "lastQueue" came from the account: it waits here, paused, like after a new start. */
    fun fetched() {
        if (busy) return; val last = Store.json("lastQueue", Last()); if (last.at !in last.queue.indices || last == lastNow()) return
        if (current != null) { started++; Smooth.down { if (!playing) { exo.stop(); exo.clearMediaItems(); Tube.stop(); Smooth.quiet() } } }
        queue.clear(); queue.addAll(last.queue); at = last.at; spot = last.t; spotAt = 0; length = queue[at].d; ready = false; rolling = false; misses = 0; shout()
    }
    /** Every second: the clock, the sleep timer, what was listened to, and a song stuck without internet. Without music it sleeps. */
    private suspend fun clockwork() {
        var quiet = 0; var tick = 0; var still = 0; var was = -1.0
        while (true) {
            if (!playing && sleepAt <= 0) { GiveWay.set(false); kick.receive(); GiveWay.set(playing); continue }
            delay(1000); tick++; if (tick % 4 == 0) GiveWay.set(playing)
            if (nearSleep) { val left = sleepAt - System.currentTimeMillis(); if (left <= 0) { sleepAt = 0; if (playing) pause() } else if (sounds && Smooth.rising && !Smooth.busy) Smooth.down(left) {} }
            else if (playing && !tuning && !held && rolling && Smooth.level < 1f && !Smooth.busy) Smooth.up()
            val s = current ?: continue; if (changing != null) continue
            if (!s.isYt && playing && !tuning && !held) { spot = exo.currentPosition / 1000.0; spotAt = SystemClock.elapsedRealtime(); if (!s.live && exo.duration > 0) length = exo.duration / 1000.0 }
            // Without internet YouTube's player sometimes just goes silent and says nothing. When its time stands still the song is waiting, and SAM helps it on.
            if (s.isYt && playing && rolling && !tuning && !held && !dry && !nearSleep) { still = if (spot == was) still + 1 else 0; was = spot; if (still >= (if (Net.online) 10 else 5)) { still = 0; spotAt = 0; broke(); tune(true); tell() } } else still = 0
            quiet = if (playing && tuning && !Net.online && !Saved.onPhone(s)) quiet + 1 else 0; if (quiet > 8) { quiet = 0; if (otherSaved()) playSaved() }
            if (playing && !tuning && !held && !s.live && tick % 5 == 0) { counted += 5; unwritten += 5; Lists.listen(real(s), 5, counted == 30); if (unwritten >= 60) later() }
        }
    }
}
