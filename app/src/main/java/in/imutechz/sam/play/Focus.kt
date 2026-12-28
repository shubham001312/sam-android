package `in`.imutechz.sam.play

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.ContextCompat

/**
 * One app sounds at a time on a phone. ExoPlayer arranges that itself; for YouTube songs this does it:
 * a call or another player pauses them, a short interruption ends by itself, and pulling out the headphones stops them.
 */
internal object Focus : AudioManager.OnAudioFocusChangeListener {
    enum class Answer { YES, LATER, NO }
    private lateinit var sound: AudioManager
    private var request: AudioFocusRequest? = null
    var has = false; private set
    /** Some web views ask Android for the sound themselves, right after we did. Then the web view holds it, pauses and goes on by itself, and we stop asking. */
    private var webAsks = false
    private var asked = 0L
    private var joined = 0L
    /** When YouTube's page was last turned from silent to heard: only then it asks Android for the sound, however long it has been playing silently. */
    private var heard = -60_000L
    fun heardNow() { heard = SystemClock.elapsedRealtime() }
    /** Earphones or a car connected in the last seconds. */
    fun justJoined() = joined > 0 && SystemClock.elapsedRealtime() - joined < 12_000

    fun start(c: Context) {
        sound = c.getSystemService(AudioManager::class.java)
        ContextCompat.registerReceiver(c, object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) { if (Player.current?.isYt == true && Player.playing) Player.pause() }
        }, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY), ContextCompat.RECEIVER_NOT_EXPORTED)
        val since = SystemClock.elapsedRealtime()
        sound.registerAudioDeviceCallback(object : android.media.AudioDeviceCallback() {
            // Android also tells once what is there already.
            override fun onAudioDevicesAdded(l: Array<out android.media.AudioDeviceInfo>) { if (SystemClock.elapsedRealtime() - since > 1500 && l.any { it.isSink && it.type != android.media.AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }) joined = SystemClock.elapsedRealtime() }
        }, Handler(Looper.getMainLooper()))
    }
    /** The phone rings, or somebody talks. */
    fun calling() = ::sound.isInitialized && sound.mode != AudioManager.MODE_NORMAL
    fun ask(): Answer {
        asked = SystemClock.elapsedRealtime()
        if (!has) Smooth.unduck()
        if (has || webAsks) return Answer.YES
        val r = if (Build.VERSION.SDK_INT >= 26) sound.requestAudioFocus(request ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            .setAcceptsDelayedFocusGain(true).setOnAudioFocusChangeListener(this, Handler(Looper.getMainLooper())).build().also { request = it })
        else @Suppress("DEPRECATION") sound.requestAudioFocus(this, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN)
        has = r == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        return when (r) { AudioManager.AUDIOFOCUS_REQUEST_GRANTED -> Answer.YES; AudioManager.AUDIOFOCUS_REQUEST_DELAYED -> Answer.LATER; else -> Answer.NO }
    }
    fun give() {
        has = false; if (!::sound.isInitialized) return
        if (Build.VERSION.SDK_INT >= 26) request?.let(sound::abandonAudioFocusRequest) else @Suppress("DEPRECATION") sound.abandonAudioFocus(this)
    }
    override fun onAudioFocusChange(change: Int) {
        if (change == AudioManager.AUDIOFOCUS_LOSS) has = false
        if (Player.current?.isYt != true) return
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS -> { val n = SystemClock.elapsedRealtime(); if (Player.playing && !Player.held && (Player.tuning || n - asked < 3000 || n - Player.soundFrom < 3000 || n - heard < 6000)) webAsks = true else Player.interrupted(false) }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> { has = false; Player.interrupted(true) }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> Smooth.duck(true)
            AudioManager.AUDIOFOCUS_GAIN -> { has = true; Smooth.duck(false); Player.goOn() }
        }
    }
}
