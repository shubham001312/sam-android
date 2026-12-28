package `in`.imutechz.sam.play

import android.app.PendingIntent
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Looper
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player.Commands
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import `in`.imutechz.sam.Start
import `in`.imutechz.sam.R
import `in`.imutechz.sam.core.main
import `in`.imutechz.sam.core.sized
import `in`.imutechz.sam.music.Lists
import `in`.imutechz.sam.ui.localArt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The player outside the app: notification, lock screen, headset keys, watches, cars and the phone's "island". It keeps the music alive with the screen off. */
class PlayService : MediaSessionService() {
    private var session: MediaSession? = null
    private lateinit var face: Face
    private val like = SessionCommand("like", Bundle.EMPTY); private val mix = SessionCommand("shuffle", Bundle.EMPTY)

    override fun onCreate() {
        super.onCreate(); (application as `in`.imutechz.sam.App).wake()
        face = Face(); shown = keysNow()
        setMediaNotificationProvider(DefaultMediaNotificationProvider.Builder(this).setChannelId("player").setChannelName(R.string.player).build().apply { setSmallIcon(R.drawable.ic_sam) })
        session = MediaSession.Builder(this, face).setSessionActivity(PendingIntent.getActivity(this, 20, Intent(this, Start::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("player", true), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)).setMediaButtonPreferences(keys())
            .setCallback(object : MediaSession.Callback {
                override fun onConnect(s: MediaSession, c: MediaSession.ControllerInfo): MediaSession.ConnectionResult = MediaSession.ConnectionResult.AcceptedResultBuilder(s).setAvailableSessionCommands(MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon().add(like).add(mix).build()).build()
                override fun onCustomCommand(s: MediaSession, c: MediaSession.ControllerInfo, x: SessionCommand, a: Bundle): ListenableFuture<SessionResult> { when (x.customAction) { "like" -> Player.current?.let { Lists.like(Player.real(it)) }; "shuffle" -> Player.flipShuffle() }; Player.onChange(); return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS)) }
                /** Earphones and cars send "play" by themselves when they connect. That is not the person: without music playing it is ignored for a moment. */
                override fun onMediaButtonEvent(s: MediaSession, c: MediaSession.ControllerInfo, i: Intent): Boolean {
                    val k = androidx.core.content.IntentCompat.getParcelableExtra(i, Intent.EXTRA_KEY_EVENT, android.view.KeyEvent::class.java)?.keyCode
                    return !Player.playing && Focus.justJoined() && (k == android.view.KeyEvent.KEYCODE_MEDIA_PLAY || k == android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE || k == android.view.KeyEvent.KEYCODE_HEADSETHOOK)
                }
                /** SAM that was closed stays closed until it is opened. */
                override fun onPlaybackResumption(s: MediaSession, c: MediaSession.ControllerInfo): ListenableFuture<MediaSession.MediaItemsWithStartPosition> = Futures.immediateFailedFuture(UnsupportedOperationException())
            }).build()
        Player.onChange = { val now = keysNow(); if (now != shown) { shown = now; session?.setMediaButtonPreferences(keys()) }; face.look(); if (Player.current == null) stopSelf() }
        addSession(session!!)
    }
    /** The keys are only sent again when they look different: each time Android draws the whole notification anew. */
    private var shown = Triple(false, false, false)
    private fun keysNow() = Triple(Hearts.has(Player.current?.let(Player::real)), Player.shuffle, Player.current?.live == true)
    private fun keys(): ImmutableList<CommandButton> { val on = Hearts.has(Player.current?.let(Player::real)); if (Player.current?.live == true) return ImmutableList.of(); return ImmutableList.of(
        CommandButton.Builder(if (on) CommandButton.ICON_HEART_FILLED else CommandButton.ICON_HEART_UNFILLED).setDisplayName(getString(if (on) R.string.unlike else R.string.like)).setSessionCommand(like).build(),
        CommandButton.Builder(if (Player.shuffle) CommandButton.ICON_SHUFFLE_ON else CommandButton.ICON_SHUFFLE_OFF).setDisplayName(getString(R.string.shuffle)).setSessionCommand(mix).build()) }
    override fun onGetSession(c: MediaSession.ControllerInfo) = session
    /** A play key outside SAM (earphones, a car, the phone's own music card) starts this service with a promise: a notification within seconds. When nothing begins to play there is none, and Android would end the app. */
    override fun onStartCommand(i: Intent?, flags: Int, id: Int): Int { val r = super.onStartCommand(i, flags, id); if (i?.action != null) main.launch { delay(2500); promise() }; return r }
    private fun promise() {
        if (session == null || (if (Build.VERSION.SDK_INT >= 29) foregroundServiceType != 0 else Player.playing)) return   // it plays, and its notification is there
        runCatching {
            NotificationManagerCompat.from(this).createNotificationChannel(NotificationChannelCompat.Builder("player", NotificationManagerCompat.IMPORTANCE_LOW).setName(getString(R.string.player)).build())
            ServiceCompat.startForeground(this, 7, NotificationCompat.Builder(this, "player").setSmallIcon(R.drawable.ic_sam).setContentTitle("SAM").setSilent(true).build(), if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0)
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        }
        if (Player.current == null) stopSelf()
    }
    override fun onTaskRemoved(i: Intent?) { if (!Player.playing || Player.current?.isYt == true) { Player.pause(); Player.remember(); `in`.imutechz.sam.core.Store.flush(); stopSelf() } }
    override fun onDestroy() { Player.onChange = {}; session?.release(); session = null; super.onDestroy() }

    /** Shows [Player] to Android in the form it knows. */
    private class Face : SimpleBasePlayer(Looper.getMainLooper()) {
        fun look() = invalidateState()
        /** The queue is told again at every change, so its songs are made only once, and only those near the current one are told: hundreds would be compared and sent each time. */
        private val made = HashMap<String, Pair<`in`.imutechz.sam.core.Item, MediaItemData>>()
        /** The first song of the queue that Android knows. */
        private var from = 0
        private var now: Triple<`in`.imutechz.sam.core.Item, Double, MediaItemData>? = null
        private val still = Commands.Builder().addAll(androidx.media3.common.Player.COMMAND_PLAY_PAUSE, androidx.media3.common.Player.COMMAND_PREPARE, androidx.media3.common.Player.COMMAND_STOP, androidx.media3.common.Player.COMMAND_SEEK_TO_NEXT, androidx.media3.common.Player.COMMAND_SEEK_TO_PREVIOUS, androidx.media3.common.Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM, androidx.media3.common.Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM, androidx.media3.common.Player.COMMAND_SEEK_TO_MEDIA_ITEM, androidx.media3.common.Player.COMMAND_GET_CURRENT_MEDIA_ITEM, androidx.media3.common.Player.COMMAND_GET_METADATA, androidx.media3.common.Player.COMMAND_GET_TIMELINE, androidx.media3.common.Player.COMMAND_SET_SHUFFLE_MODE, androidx.media3.common.Player.COMMAND_SET_REPEAT_MODE).build()
        private val all = still.buildUpon().add(androidx.media3.common.Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM).build()
        override fun getState(): State {
            val size = Player.queue.size; val here = Player.at.coerceIn(0, maxOf(0, size - 1)); from = maxOf(0, here - 10)
            val q = Player.queue.subList(from, minOf(size, here + 41)).toList(); val n = q.size; val at = here - from
            val used = HashSet<String>(); if (made.size > 300) made.clear()
            return State.Builder().setAvailableCommands(if (Player.current?.live == true) still else all).setPlayWhenReady(Player.playing, androidx.media3.common.Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST).setPlaybackSuppressionReason(if (Player.held) androidx.media3.common.Player.PLAYBACK_SUPPRESSION_REASON_TRANSIENT_AUDIO_FOCUS_LOSS else androidx.media3.common.Player.PLAYBACK_SUPPRESSION_REASON_NONE)
                .setPlaybackState(if (n == 0) androidx.media3.common.Player.STATE_IDLE else if (Player.tuning) androidx.media3.common.Player.STATE_BUFFERING else androidx.media3.common.Player.STATE_READY)
                .setShuffleModeEnabled(Player.shuffle).setRepeatMode(when (Player.repeat) { "all" -> androidx.media3.common.Player.REPEAT_MODE_ALL; "one" -> androidx.media3.common.Player.REPEAT_MODE_ONE; else -> androidx.media3.common.Player.REPEAT_MODE_OFF })
                .setPlaybackParameters(androidx.media3.common.PlaybackParameters(Player.speed))
                .setPlaylist(q.mapIndexed { k, s ->
                    var uid = s.key; while (!used.add(uid)) uid += "+"
                    if (k != at) made[uid]?.let { (was, ready) -> if (was == s) return@mapIndexed ready }
                    val d = if (k == at && Player.length > 0) Player.length else s.d
                    now?.let { (was, long, ready) -> if (k == at && was == s && long == d && ready.uid == uid) return@mapIndexed ready }
                    val art = localArt(s.art)?.let { Uri.parse("android.resource://in.imutechz.sam/$it") } ?: s.art.takeIf { it.startsWith("https:") }?.let { Uri.parse(sized(it, 544)) }
                    val m = MediaMetadata.Builder().setTitle(s.title).setArtist(s.by).setAlbumTitle(s.album ?: "SAM").setArtworkUri(art).setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC).setIsPlayable(true).setIsBrowsable(false).build()
                    MediaItemData.Builder(uid).setMediaItem(MediaItem.Builder().setMediaId(s.key).setMediaMetadata(m).build()).setMediaMetadata(m).setIsSeekable(!s.live).setDurationUs(if (s.live || d <= 0) C.TIME_UNSET else (d * 1_000_000).toLong()).setIsDynamic(s.live).build().also { if (k == at) now = Triple(s, d, it) else made[uid] = s to it }
                }).setCurrentMediaItemIndex(if (n == 0) C.INDEX_UNSET else at).setContentPositionMs((Player.now() * 1000).toLong()).build()
        }
        private fun done(): ListenableFuture<*> = Futures.immediateVoidFuture()
        override fun handleSetPlayWhenReady(on: Boolean): ListenableFuture<*> { if (on) Player.resume() else Player.pause(); return done() }
        override fun handlePrepare() = done()
        override fun handleStop(): ListenableFuture<*> { Player.pause(); return done() }
        override fun handleSetShuffleModeEnabled(on: Boolean): ListenableFuture<*> { if (on != Player.shuffle) Player.flipShuffle(); return done() }
        override fun handleSetRepeatMode(m: Int): ListenableFuture<*> { Player.repeatAs(when (m) { androidx.media3.common.Player.REPEAT_MODE_ALL -> "all"; androidx.media3.common.Player.REPEAT_MODE_ONE -> "one"; else -> "off" }); return done() }
        override fun handleSetMediaItems(l: MutableList<MediaItem>, k: Int, ms: Long): ListenableFuture<*> = done()
        override fun handleSeek(k: Int, ms: Long, how: Int): ListenableFuture<*> {
            when (how) { androidx.media3.common.Player.COMMAND_SEEK_TO_NEXT, androidx.media3.common.Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM -> Player.next(); androidx.media3.common.Player.COMMAND_SEEK_TO_PREVIOUS, androidx.media3.common.Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM -> Player.prev()
                else -> if (k != C.INDEX_UNSET && from + k != Player.at) Player.jump(from + k) else Player.seek(if (ms == C.TIME_UNSET) 0.0 else ms / 1000.0) }
            return done()
        }
    }
}
