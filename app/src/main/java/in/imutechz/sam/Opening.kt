package `in`.imutechz.sam

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.os.Build
import android.graphics.drawable.AnimatedVectorDrawable
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewAnimationUtils
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.res.ResourcesCompat
import androidx.core.splashscreen.SplashScreenViewProvider
import androidx.core.view.isVisible
import `in`.imutechz.sam.me.Calm
import `in`.imutechz.sam.ui.Look
import kotlinx.coroutines.CompletableDeferred

/**
 * What you see while SAM opens: the swirl turns from the first moment, "SAM" is written under it, then it gives way to the first page.
 * Plain views and a moving picture, because Android draws those by itself: they stay smooth while the app is still busy loading.
 */
@SuppressLint("ViewConstructor")
class Opening(c: Context, l: Look) : FrameLayout(c) {
    private val dp = resources.displayMetrics.density
    private val swirl = ImageView(c).apply { setImageResource(R.drawable.opening); imageTintList = ColorStateList.valueOf(l.mark.toArgb()) }
    private val word = ImageView(c).apply { setImageResource(R.drawable.sam_word); imageTintList = ColorStateList.valueOf(l.ink.toArgb()); visibility = INVISIBLE }
    private val line = TextView(c).apply { setTextColor(l.muted.toArgb()); textSize = 15f; gravity = Gravity.CENTER; alpha = 0f; typeface = runCatching { ResourcesCompat.getFont(c, R.font.round) }.getOrNull() }
    /** Android's start picture has one plain colour. It melts into the look's own colours. */
    private val plain = View(c).apply { setBackgroundColor(if (l.dark) 0xFF121116.toInt() else 0xFFEAF1FB.toInt()) }
    private var began = 0L; private var gone = false
    /** The writing has started; from now on the app may be busy, Android goes on drawing by itself. */
    val moving = CompletableDeferred<Unit>()

    init {
        background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(l.page.toArgb(), l.mid.toArgb(), l.end.toArgb()))
        isClickable = true; contentDescription = "SAM is opening"; importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        addView(plain, LayoutParams(-1, -1)); val s = (288 * dp).toInt(); addView(swirl, LayoutParams(s, s, Gravity.CENTER))
        addView(word, LayoutParams((86 * dp).toInt(), (36 * dp).toInt(), Gravity.CENTER).apply { topMargin = (128 * dp).toInt() })
        addView(line, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER).apply { topMargin = (182 * dp).toInt() })
        // Android's own start picture hands over in [follow]. When there was none, it starts by itself.
        postDelayed({ begin(0f) }, 700)
    }
    /** Android's start picture shows the same swirl, already turning. This one takes over at the same angle, so nothing jumps. */
    fun follow(p: SplashScreenViewProvider) {
        val since = p.iconAnimationStartMillis.takeIf { it > 0 }?.let { System.currentTimeMillis() - it } ?: 0
        begin(angle(since)); p.remove()
    }
    private fun angle(since: Long) = if (since in 1..60_000) since % TURN * 360f / TURN else 0f
    /**
     * Android puts a copy of its start picture over the app before [follow] is called, and for a moment that copy has no swirl.
     * So it is made see-through as soon as it is there: ours, right behind it, goes on.
     */
    fun watch(over: ViewGroup) { if (Build.VERSION.SDK_INT >= 31) over.setOnHierarchyChangeListener(object : ViewGroup.OnHierarchyChangeListener {
        override fun onChildViewAdded(p: View, v: View) { if (Build.VERSION.SDK_INT >= 31 && v is android.window.SplashScreenView) { v.alpha = 0f; begin(angle(v.iconAnimationStart?.let { System.currentTimeMillis() - it.toEpochMilli() } ?: 0)) } }
        override fun onChildViewRemoved(p: View, v: View) { if (Build.VERSION.SDK_INT >= 31 && v is android.window.SplashScreenView) over.setOnHierarchyChangeListener(null) }
    }) }
    private fun begin(angle: Float) {
        if (began > 0 || gone) return; began = android.os.SystemClock.uptimeMillis(); word.isVisible = true; if (Calm.on) { plain.alpha = 0f; moving.complete(Unit); return }
        plain.animate().alpha(0f).setStartDelay(60).setDuration(260).start()
        swirl.rotation = angle; (swirl.drawable as? AnimatedVectorDrawable)?.start()
        if (word.isAttachedToWindow && word.width > 0) ViewAnimationUtils.createCircularReveal(word, 0, word.height / 2, 0f, word.width * 1.1f).apply { duration = 700; interpolator = DecelerateInterpolator(1.4f) }.start()
        postOnAnimation { postOnAnimation { moving.complete(Unit) } }
    }
    /** For the one long start: the first after the update, when everything is carried over. */
    fun say(t: String) { line.text = t; line.animate().alpha(1f).setStartDelay(500).setDuration(300).start() }
    /** Milliseconds until the opening has been seen properly. */
    fun left(): Long = if (Calm.on) 0 else if (began == 0L) 1000 else (1000 - (android.os.SystemClock.uptimeMillis() - began)).coerceAtLeast(0)
    fun leave() {
        if (gone) return; gone = true
        val end = { (swirl.drawable as? AnimatedVectorDrawable)?.stop(); (parent as? android.view.ViewGroup)?.removeView(this); Unit }
        if (Calm.on) return end()
        swirl.animate().scaleX(1.25f).scaleY(1.25f).setDuration(320).start()
        animate().alpha(0f).setDuration(300).withEndAction(end).start()
    }
    companion object { private const val TURN = 1800L; /** Once per start of the app, not when only the window is made anew. */ var seen = false }
}
