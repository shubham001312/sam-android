package `in`.imutechz.sam.play

import android.os.Process
import `in`.imutechz.sam.core.io
import kotlinx.coroutines.launch
import java.io.File

/**
 * On a busy phone the song and SAM's own work want the processor at the same moment, and a decoder that waits too long is heard.
 * While music plays, the workers that sort lists and open pictures step back behind it. Without music they have their full speed again.
 */
internal object GiveWay {
    /** Behind the decoder (0), and still before everything Android calls background (10), which would hardly move at all. */
    private const val BEHIND = 8
    @Volatile private var on = false
    /** Asked again every few seconds: new workers come and go. */
    fun set(music: Boolean) { if (!music && !on) return; on = music; io.launch { runCatching {
        for (t in File("/proc/self/task").listFiles().orEmpty()) { val id = t.name.toIntOrNull() ?: continue
            // A worker may end while it is looked at.
            // Read anew for each one: the music may have stopped a moment ago.
            runCatching { val to = if (on) BEHIND else 0; if (File(t, "comm").readText().startsWith("DefaultDispatch") && Process.getThreadPriority(id) != to) Process.setThreadPriority(id, to) } }
    } } }
}
