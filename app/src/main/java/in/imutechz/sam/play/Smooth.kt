package `in`.imutechz.sam.play

import android.os.SystemClock
import `in`.imutechz.sam.core.main
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * The sound never jumps. It glides down before a pause, a stop, the next song or a jump, and up when music starts.
 */
internal object Smooth {
    /** 0..1, where the glide is now. */
    var level = 1f; private set
    /** Lower while another app speaks over the music, such as a navigation voice. */
    private var duck = 1f
    /** Where the glide goes. */
    private var goal = 1f
    /** The sound is up, or on its way there. */
    val rising get() = audible && goal >= 1f
    /** SAM may be heard now. */
    var audible = false; private set
    private var job: Job? = null; private var ducking: Job? = null
    /** A glide is under way. */
    val busy get() = job?.isActive == true

    /** 0 while this phone still looks for the place its friends are at: nobody hears it searching. */
    private var veil = 1f; private var lifting: Job? = null
    fun veil(on: Boolean) {
        val to = if (on) 0f else 1f; lifting?.cancel(); if (veil == to) return
        if (!audible || level <= .02f) { veil = to; return apply() }
        val from = veil; val ms = if (on) 110f else 620f
        lifting = main.launch { val start = SystemClock.uptimeMillis(); while (true) { val p = ((SystemClock.uptimeMillis() - start) / ms).coerceAtMost(1f); veil = from + (to - from) * p * p * (3 - 2 * p); apply(); if (p >= 1f) break; delay(25) } }
    }
    private var last = 0f
    fun apply() {
        val v = (level * duck * veil).coerceIn(0f, 1f); if (v > 0f && last <= 0f) Focus.heardNow(); last = v
        // Both players: while one song glides out, the current song can already be the next one, or none.
        Tube.volume((v * 100).roundToInt()); runCatching { Player.exo.volume = v }
    }
    private fun glide(to: Float, ms: Long, then: () -> Unit = {}) {
        goal = to; job?.cancel(); val from = level
        if (from == to || ms <= 0) { level = to; apply(); then(); return }
        job = main.launch {
            val start = SystemClock.uptimeMillis()
            while (true) {
                val p = ((SystemClock.uptimeMillis() - start).toFloat() / ms).coerceAtMost(1f)
                level = from + (to - from) * p * p * (3 - 2 * p); apply()
                if (p >= 1f) break; delay(25)
            }
            then()
        }
    }
    /** Silence first, then [then]. When nothing can be heard it runs at once. */
    fun down(ms: Long = 240, then: () -> Unit) { if (!audible || level <= 0.02f) { job?.cancel(); goal = 0f; level = 0f; apply(); then() } else glide(0f, ms, then) }
    /** Before sound starts: silent. If the sound was still gliding down, it comes back up instead. */
    fun start() {
        if (audible) { if (busy || level < 1f) up(); return }
        job?.cancel(); goal = 0f; level = 0f; audible = true; apply()
    }
    /** A new song: silent until it really sounds, then [up]. */
    fun fresh() { job?.cancel(); goal = 0f; level = 0f; audible = true; apply() }
    /** The music can be heard now. A glide that is already on its way up goes on, it never starts again. */
    fun up(ms: Long = 380) { audible = true; if (goal >= 1f && (busy || level >= 1f)) apply() else glide(1f, ms) }
    /** The player really stopped. */
    fun quiet() { job?.cancel(); audible = false; if (!Focus.has) unduck() }
    /** Nobody will tell us any more that the other voice has ended, so the music is not kept low for it. */
    fun unduck() { ducking?.cancel(); if (duck != 1f) { duck = 1f; apply() } }
    fun duck(on: Boolean) {
        ducking?.cancel(); val from = duck; val to = if (on) .25f else 1f
        ducking = main.launch { for (k in 1..8) { duck = from + (to - from) * k / 8f; apply(); delay(30) } }
    }
}
