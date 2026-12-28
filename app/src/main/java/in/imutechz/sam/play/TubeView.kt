package `in`.imutechz.sam.play

import android.app.PictureInPictureParams
import android.os.Build
import android.util.Rational
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.annotation.RequiresApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.viewinterop.AndroidView
import `in`.imutechz.sam.start
import `in`.imutechz.sam.ui.Icons
import `in`.imutechz.sam.ui.Notice
import `in`.imutechz.sam.ui.Pic
import `in`.imutechz.sam.ui.RoundKey
import `in`.imutechz.sam.ui.Turned

/** The place where YouTube's own player is seen. Nothing may lie on top of it while it plays. */
@Composable internal fun TubeBox(modifier: Modifier = Modifier) {
    AndroidView({ c -> FrameLayout(c).also { it.setBackgroundColor(android.graphics.Color.BLACK); Tube.lend(it) } }, modifier, onRelease = { Tube.back(it) })
    val view = LocalView.current; val on = Player.playing
    DisposableEffect(on) { view.keepScreenOn = on; onDispose { view.keepScreenOn = false } }
}

@RequiresApi(26) internal fun floatShape(auto: Boolean): PictureInPictureParams = PictureInPictureParams.Builder().setAspectRatio(Rational(16, 9)).apply { if (Build.VERSION.SDK_INT >= 31) setAutoEnterEnabled(auto).setSeamlessResizeEnabled(false) }.build()

/** Lies over everything: only the video, in Android's small window or as full screen. It also tells Android when the small window makes sense. */
@Composable fun Floating() {
    val a = LocalContext.current.start(); val may = Player.watching
    LaunchedEffect(may) { if (Build.VERSION.SDK_INT >= 31 && a != null && a.canFloat()) runCatching { a.setPictureInPictureParams(floatShape(may)) } }
    val shows = Player.current?.isYt == true && Player.video
    if (Player.floating) Box(Modifier.fillMaxSize().background(Color.Black)) { if (shows) TubeBox(Modifier.fillMaxSize()) else Pic(Player.current?.art, Modifier.fillMaxSize(), RectangleShape, 540) }
    else if (Player.wide && shows) Wide()
}
@Composable private fun Wide() {
    BackHandler { Player.wide = false }; Turned()
    // The picture leaves a strip at the side for the way back, so no button lies on the video.
    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black).pointerInput(Unit) {}.displayCutoutPadding(), Alignment.Center) {
        val upright = maxHeight > maxWidth; val w = if (upright) maxWidth else min(maxWidth - 104.dp, maxHeight * 16 / 9)
        TubeBox(Modifier.size(w, w * 9 / 16))
        RoundKey(Icons.Close, "Leave full screen", Modifier.align(Alignment.TopStart).padding(top = 4.dp, start = 2.dp), size = 48.dp, tint = Color.White) { Player.wide = false }
        Notice(Modifier.align(Alignment.BottomCenter).padding(bottom = 20.dp))
    }
}
