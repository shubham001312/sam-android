package `in`.imutechz.sam.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import `in`.imutechz.sam.core.main
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Where the person is. A place is a path like the web version's address: "music", "music/open/UC123", "role/4", "course/2".
 * [go] opens a place on top, [root] switches to another top level place, [back] returns.
 */
object Nav {
    data class Stop(val path: String, val id: Int)
    /** Numbers never come back, also not after Android closed SAM: a page must not get the saved state of another one. */
    internal val born = (System.currentTimeMillis() / 1000 % 1_000_000_000).toInt()
    private var n = born
    val stack = mutableStateListOf(Stop("music", born))
    val here get() = stack.last()
    /** +1 when the last move went deeper, -1 when it went back, 0 for a switch. */
    var turn by mutableIntStateOf(0); private set
    /** Every top level place. A switch between them never piles up. */
    val roots = setOf("music", "music/search", "music/radio", "music/library", "music/profile", "home", "careers", "courses", "feed", "piku", "welcome")

    fun go(path: String) {
        if (path == here.path) return
        if (path in roots) return root(path)
        turn = 1; stack.add(Stop(path, ++n)); if (stack.size > 40) stack.removeAt(1)
    }
    /** Music's own five pages keep Music's front page under them; the same for the study pages and Home. */
    fun root(path: String) {
        turn = 0; stack.clear()
        val base = when { path.startsWith("music/") -> "music"; path == "careers" || path == "courses" || path == "feed" || path == "piku" -> "home"; else -> null }
        if (base != null) stack.add(Stop(base, ++n)); stack.add(Stop(path, ++n))
    }
    fun replace(path: String) { turn = 0; stack[stack.lastIndex] = Stop(path, ++n) }
    fun back(): Boolean { if (stack.size < 2) return false; turn = -1; stack.removeAt(stack.lastIndex); return true }
}

/** A short line at the bottom of the screen. */
object Toast {
    var text by mutableStateOf<String?>(null); private set
    private var job: Job? = null
    fun clear() { job?.cancel(); text = null }
    fun say(s: String) { text = s; job?.cancel(); job = main.launch { delay(3600); text = null } }
}

/** The one panel that slides up from below: menus, small forms, questions. Opening another replaces it. */
object Sheet {
    var content by mutableStateOf<(@Composable () -> Unit)?>(null); private set
    fun open(c: @Composable () -> Unit) { content = c }
    fun close() { content = null }
}
