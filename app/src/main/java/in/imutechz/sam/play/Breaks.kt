package `in`.imutechz.sam.play

import android.os.SystemClock
import `in`.imutechz.sam.core.Log
import `in`.imutechz.sam.core.Net

/** Notes every gap in the middle of a song for the problem reports: how long, which player, SAM open or not. Never which song. */
internal object Breaks {
    private var from = 0L; private var lost = false; private var hidden = false
    fun began() { if (from == 0L) { from = SystemClock.elapsedRealtime(); lost = !Net.online; hidden = !Player.seen } else if (!Net.online) lost = true }
    /** The person paused, jumped or chose another song: not a break. */
    fun forget() { from = 0L }
    fun over(yt: Boolean) { val f = from; from = 0L; if (f > 0) title(SystemClock.elapsedRealtime() - f, yt, hidden, lost || !Net.online)?.let { Log.bad(it) } }
    /** Few different texts, so the reports count them together. Shorter than half a second is hardly heard. */
    fun title(ms: Long, yt: Boolean, hidden: Boolean, lost: Boolean): String? = if (ms < 500) null else
        "Song broke for " + (when { ms < 5000 -> "under 5 s"; ms < 20_000 -> "5 to 20 s"; else -> "over 20 s" }) + (if (yt) ", YouTube" else ", own player") + (if (hidden) ", SAM in the background" else ", SAM open") + (if (lost) ", no internet" else "")
}
