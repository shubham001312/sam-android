package `in`.imutechz.sam.core

import kotlinx.coroutines.launch
import android.os.Handler
import android.os.HandlerThread
import android.view.FrameMetrics
import android.view.Window

/**
 * Counts the pictures that came too late while SAM moves, page by page. A page that stutters is written in the [Log], so the owner sees where.
 * Runs on its own thread; the screen never waits for it.
 */
object Frames {
    private class Sum(var all: Int = 0, var late: Int = 0, var worst: Long = 0)
    private val sums = HashMap<String, Sum>(); private var page = ""; private var hand: Handler? = null; private var ear: Window.OnFrameMetricsAvailableListener? = null
    @Volatile private var made = ""
    fun on(path: String) { synchronized(sums) { page = path } }

    fun start(w: Window) {
        if (ear != null) return
        // Was this phone running translated code? The library answers a few seconds after the start.
        if (made.isEmpty()) { made = "?"; io.launch { made = runCatching { androidx.profileinstaller.ProfileVerifier.getCompilationStatusAsync().get(60, java.util.concurrent.TimeUnit.SECONDS).let { if (it.isCompiledWithProfile) "translated" else "not translated yet, ${it.profileInstallResultCode}" } }.getOrDefault("unknown") } }
        @Suppress("DEPRECATION") val beat = runCatching { w.windowManager.defaultDisplay.refreshRate }.getOrDefault(60f).coerceIn(30f, 240f)
        val h = Handler((HandlerThread("frames", android.os.Process.THREAD_PRIORITY_BACKGROUND).apply { start() }).looper); hand = h
        ear = Window.OnFrameMetricsAvailableListener { _, m, _ ->
            if (m.getMetric(FrameMetrics.FIRST_DRAW_FRAME) == 1L) return@OnFrameMetricsAvailableListener
            // Late: a gap the eye can see, three pictures or more.
            val ms = m.getMetric(FrameMetrics.TOTAL_DURATION) / 1_000_000
            synchronized(sums) { val s = sums.getOrPut(page) { Sum() }; s.all++; if (ms > 3000 / beat) s.late++; if (ms > s.worst) s.worst = ms }
        }.also { runCatching { w.addOnFrameMetricsAvailableListener(it, h) } }
    }
    /** When SAM goes to the background: pages with many late pictures go in the log. */
    fun stop(w: Window) {
        ear?.let { runCatching { w.removeOnFrameMetricsAvailableListener(it) } }; ear = null; hand?.looper?.quitSafely(); hand = null
        val l = synchronized(sums) { sums.toMap().also { sums.clear() } }
        l.forEach { (p, s) -> if (s.all >= 240 && s.late * 100 >= s.all * 4) Log.slow(p, "${s.late} of ${s.all} pictures late, longest ${s.worst} ms, $made") }
    }
}
