package `in`.imutechz.sam

import `in`.imutechz.sam.core.Push
import `in`.imutechz.sam.core.News
import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import android.view.MotionEvent
import android.view.View
import androidx.core.view.WindowCompat
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import `in`.imutechz.sam.core.Account
import `in`.imutechz.sam.core.Me
import `in`.imutechz.sam.core.Move
import `in`.imutechz.sam.core.Store
import `in`.imutechz.sam.core.main
import `in`.imutechz.sam.play.Floating
import `in`.imutechz.sam.play.Player
import `in`.imutechz.sam.play.Tube
import `in`.imutechz.sam.play.floatShape
import `in`.imutechz.sam.ui.Nav
import `in`.imutechz.sam.ui.SamTheme
import `in`.imutechz.sam.ui.Sheet
import `in`.imutechz.sam.ui.Shell
import `in`.imutechz.sam.ui.lookNow
import `in`.imutechz.sam.ui.lookOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch

/** The only activity. Everything else is Compose. */
class Start : ComponentActivity() {
    private var ready by mutableStateOf(false)
    /** The first page has been drawn. */
    private val page = CompletableDeferred<Unit>()
    /** An intent that came before everything was read. */
    private var early = false; private var edged = false
    private lateinit var tube: FrameLayout
    private var asked: CompletableDeferred<Boolean>? = null
    private val ask = registerForActivityResult(ActivityResultContracts.RequestPermission()) { asked?.complete(it); asked = null }

    /** The player waits with heavy work until the finger rests. */
    override fun dispatchTouchEvent(e: MotionEvent): Boolean { Tube.finger = android.os.SystemClock.uptimeMillis(); return super.dispatchTouchEvent(e) }
    override fun onCreate(old: Bundle?) {
        val first = installSplashScreen()
        super.onCreate(old); val opening = if (old == null && !Opening.seen) Opening(this, lookOf(this)) else null; Opening.seen = true
        if (opening == null) first.setKeepOnScreenCondition { !ready } else { first.setOnExitAnimationListener(opening::follow); opening.watch(window.decorView as ViewGroup) }
        (application as App).wake()
        val whole = FrameLayout(this); val d = resources.displayMetrics.density
        // YouTube's player waits under the screens. A touch on an empty spot above it must not reach it: that paused songs and opened YouTube.
        tube = object : FrameLayout(this) { override fun dispatchTouchEvent(e: MotionEvent?) = false; override fun dispatchGenericMotionEvent(e: MotionEvent?) = false
            // The screens cover it completely. Painting it all the same, sixty times a second, cost half of the battery that music needs.
            override fun dispatchDraw(c: android.graphics.Canvas) {} }
        tube.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS; tube.descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
        whole.addView(tube, FrameLayout.LayoutParams((320 * d).toInt(), (180 * d).toInt())); Tube.attach(tube)
        val screens = ComposeView(this); whole.addView(screens, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)); 
        opening?.let { whole.addView(it, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)) }; setContentView(whole)
        // The battery saver holds every movement still.
        `in`.imutechz.sam.me.Calm.over(screens, lifecycle)
        screens.setContent {
            val l = lookNow(); val dark = l.dark || `in`.imutechz.sam.music.Desk.work == null && (Nav.here.path == "feed" || Player.open)
            LaunchedEffect(dark) {
                // The whole window is set up once. Later only the colour of the clock and the keys changes, so opening the player doesn't lay everything out again.
                if (!edged) { edged = true; val s = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT); enableEdgeToEdge(s, s); if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false }
                dim = dark; clock()
            }
            if (ready) SamTheme(l) { Shell(); Floating(); `in`.imutechz.sam.music.SamLinks.Land(); LaunchedEffect(Unit) { drawn(2); page.complete(Unit) } }
        }
        main.launch { opening?.moving?.await()
            if (Move.needed(this@Start)) { opening?.say("Bringing your music and settings over"); Move.run(this@Start) }; if (Me.now == null) Nav.root("welcome"); ready = true; if (old == null || early) take(intent)
            // The first page is made behind the opening, which leaves when that page has been drawn.
            opening?.let { page.await(); kotlinx.coroutines.delay(it.left()); it.leave() }; clock()
            // Once per start: is the AI there? SAM's server counts the openings with it, as on the web.
            kotlinx.coroutines.delay(5000); `in`.imutechz.sam.chat.Chat.look() }
    }
    private var dim = false
    /** The colour of the phone's clock and keys. Android's opening picture puts its own back when it leaves, so this is said again after it. */
    private fun clock() { if (edged) WindowCompat.getInsetsController(window, window.decorView).run { isAppearanceLightStatusBars = !dim; isAppearanceLightNavigationBars = !dim } }
    override fun onWindowFocusChanged(on: Boolean) { super.onWindowFocusChanged(on); if (on) clock() }
    /** Waits until the screen was drawn [n] times. */
    private suspend fun drawn(n: Int) = repeat(n) { kotlinx.coroutines.suspendCancellableCoroutine<Unit> { go -> window.decorView.postOnAnimation { go.resumeWith(Result.success(Unit)) } } }
    override fun onNewIntent(i: Intent) { super.onNewIntent(i); setIntent(i); if (ready) take(i) else early = true }
    /** Where the notification, a shortcut or Google sign-in wants to go. */
    private fun take(i: Intent) {
        // Each way in counts once: Android hands the old one over again when SAM is opened from the list of recent apps.
        setIntent(Intent(this, Start::class.java)); if (i.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        val u = i.data
        if (u?.scheme == "samapp" && u.host == "signed") { u.getQueryParameter("d")?.let(Account::signed); return }
        // A shared song or playlist. Without a profile it waits for the end of the first pages.
        if (u?.scheme == "https" && u.path?.startsWith("/s/") == true && `in`.imutechz.sam.music.SamLinks.came(u.toString())) return
        if (Me.now == null) return
        `in`.imutechz.sam.ui.Orbit.close()
        if (i.getBooleanExtra("player", false)) { if (Player.current != null) Player.open = true; return }
        val note = i.getStringExtra("go"); val to = note ?: u?.takeIf { it.host == "sam.example.com" }?.fragment?.removePrefix("/") ?: return
        // What a note leads to must be seen: the player and an open sheet would lie over it.
        Sheet.close(); Player.open = false
        if (note?.startsWith("friend/") == true) `in`.imutechz.sam.music.Pals.go(to) else if (Regex("[\\w/-]{1,80}").matches(to)) Nav.go(to)
    }
    // ---- A playing video stays in sight in a small window when you go to another app
    fun canFloat() = Build.VERSION.SDK_INT >= 26 && packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
    override fun onUserLeaveHint() { super.onUserLeaveHint(); if (Build.VERSION.SDK_INT in 26..30 && canFloat() && Player.watching) runCatching { enterPictureInPictureMode(floatShape(false)) } }
    override fun onPictureInPictureModeChanged(on: Boolean, c: Configuration) { super.onPictureInPictureModeChanged(on, c); Player.floating = on; if (on) Sheet.close() else if (!lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) Player.pause() }

    override fun onStart() { super.onStart(); `in`.imutechz.sam.core.Frames.start(window); Player.seen = true; Account.back(); if (!Push.on) News.start(applicationContext) else News.back(applicationContext) }
    override fun onStop() { `in`.imutechz.sam.core.Frames.stop(window); Player.seen = false; if (Build.VERSION.SDK_INT >= 31) splashScreen.setSplashScreenTheme(if (lookOf(this).dark) R.style.Start_Dark else R.style.Start_Light); super.onStop()
        // When the screen goes off the phone slows down, and all the saving at that very moment could make the music stutter. With music on it waits until the phone is calm.
        val keep = { Player.remember(); `in`.imutechz.sam.feed.Videos.keep(); Store.flush() }; if (Player.playing) `in`.imutechz.sam.core.main.launch { kotlinx.coroutines.delay(3000); keep() } else keep() }
    override fun onDestroy() { Tube.detach(tube); super.onDestroy() }

    /** Asks the phone for a permission. True when it was given, now or before. */
    suspend fun allow(what: String): Boolean {
        if (ContextCompat.checkSelfPermission(this, what) == PackageManager.PERMISSION_GRANTED) return true
        val d = CompletableDeferred<Boolean>(); asked?.complete(false); asked = d; ask.launch(what); return d.await()
    }
    suspend fun allowNotes() = Build.VERSION.SDK_INT < 33 || allow(Manifest.permission.POST_NOTIFICATIONS)
}
/** The activity behind a composable's context. */
fun Context.start(): Start? { var c: Context? = this; while (c is android.content.ContextWrapper) { if (c is Start) return c; c = c.baseContext }; return null }
