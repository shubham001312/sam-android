package `in`.imutechz.sam.ui

import android.app.Activity
import android.content.pm.ActivityInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import `in`.imutechz.sam.start

/**
 * Full screen for a video. A wide one lies on its side and turns with the phone to both sides, also when the phone's own
 * turning is switched off. A tall one stays upright. [normal] always gives everything back.
 */
object Turn {
    fun full(a: Activity?, tall: Boolean = false) {
        val w = a?.window ?: return
        a.requestedOrientation = if (tall) ActivityInfo.SCREEN_ORIENTATION_PORTRAIT else ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        WindowCompat.getInsetsController(w, w.decorView).run { systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE; hide(WindowInsetsCompat.Type.systemBars()) }
    }
    fun normal(a: Activity?) {
        val w = a?.window ?: return
        a.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        WindowCompat.getInsetsController(w, w.decorView).show(WindowInsetsCompat.Type.systemBars())
    }
}
/** Full screen for as long as this is on the page. */
@Composable fun Turned(tall: Boolean = false) {
    val a = LocalContext.current.start()
    DisposableEffect(a, tall) { Turn.full(a, tall); onDispose { Turn.normal(a) } }
}
