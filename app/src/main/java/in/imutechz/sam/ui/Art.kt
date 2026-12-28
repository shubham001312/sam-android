package `in`.imutechz.sam.ui

import android.content.Context
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import `in`.imutechz.sam.R
import `in`.imutechz.sam.core.J
import kotlinx.serialization.Serializable

/** The hand-drawn pictures (web: `ink(name)`) and the field icons (web: `symbol(name)`), read once from assets. */
object Art {
    @Serializable private data class P(val d: String, val f: String? = null, val s: String? = null, val w: Float = 1f)
    private lateinit var app: Context
    fun start(c: Context) { app = c.applicationContext }
    fun asset(name: String): String = app.assets.open(name).use { it.readBytes().decodeToString() }
    private val marks by lazy { J.decodeFromString<Map<String, List<P>>>(asset("marks.json")) }
    private val symbols by lazy { J.decodeFromString<Map<String, String>>(asset("symbols.json")) }
    private val made = java.util.concurrent.ConcurrentHashMap<String, ImageVector>()
    /** Reads the two big files away from the screen, before the first page wants them. */
    fun warm() { marks.size; symbols.size }
    private fun colour(h: String?) = when { h == null || h == "none" -> null; h == "currentColor" -> SolidColor(Color.Black); else -> SolidColor(Color(android.graphics.Color.parseColor(if (h.length == 4) "#" + h.drop(1).map { "$it$it" }.joinToString("") else h))) }
    /** [ink] replaces the dark outline, so a drawing also reads on dark cards. */
    fun mark(name: String, ink: Color? = null): ImageVector = made.getOrPut("$name$ink") {
        val side = when (name) { "sam" -> 100f; "imu" -> 64f; else -> 120f }
        ImageVector.Builder(name, 24.dp, 24.dp, side, side).apply { (marks[name] ?: emptyList()).forEach { p ->
            val s = if (ink != null && (p.s == "#1c1915" || p.s == "currentColor")) SolidColor(ink) else colour(p.s)
            addPath(addPathNodes(p.d), PathFillType.EvenOdd, fill = if (ink != null && p.f == "currentColor") SolidColor(ink) else colour(p.f), stroke = s, strokeLineWidth = if (s == null) 0f else p.w, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round)
        } }.build()
    }
    fun symbol(name: String): ImageVector = made.getOrPut("s:$name") { ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).addPath(addPathNodes(symbols[name] ?: ""), fill = SolidColor(Color.Black)).build() }
}
/** A hand-drawn picture: drop music gear home inbox chart search done calendar shield bell business learn install star trophy code pencil palette coffee rocket users saved … */
@Composable fun Sketch(name: String, size: Dp = 38.dp, modifier: Modifier = Modifier, onDark: Boolean = look.dark) = Image(kept(Art.mark(name, if (onDark) Color(0xFFF4F2FA) else null), size), null, modifier.size(size))
/** A drawing on its own light disc; the outline stays dark there. */
@Composable fun SketchDisc(name: String, tone: Color, size: Dp = 46.dp, modifier: Modifier = Modifier) = Box(modifier.size(size).background(tone, CircleShape), Alignment.Center) { Sketch(name, size * .62f, onDark = false) }
@Composable fun SymbolDisc(name: String, back: Color, ink: Color, size: Dp = 44.dp, modifier: Modifier = Modifier) = Box(modifier.size(size).clip(CircleShape).background(back), Alignment.Center) { Icon(kept(Art.symbol(name), size * .56f), null, Modifier.size(size * .56f), ink) }

/** SAM's swirl. It breathes with [turning] while SAM works. */
@Composable fun Mark(size: Dp, modifier: Modifier = Modifier, turning: Boolean = false, tint: Color = look.mark) {
    val a = if (turning) rememberInfiniteTransition(label = "turn").animateFloat(0f, 360f, infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart), label = "turn").value else 0f
    Icon(Art.mark("sam"), null, modifier.size(size).graphicsLayer { rotationZ = a }, tint)
}
/** The swirl, and "SAM" in chalk to its right: logo left, name right, everywhere. */
@Composable fun Brand(modifier: Modifier = Modifier, height: Dp = 17.dp, spin: androidx.compose.animation.core.Animatable<Float, *>? = null) = Row(modifier.semantics(mergeDescendants = true) { contentDescription = "SAM" }, Arrangement.spacedBy(7.dp), Alignment.CenterVertically) {
    Mark(height * 1.75f, if (spin == null) Modifier else Modifier.graphicsLayer { rotationZ = spin.value }); Image(painterResource(R.drawable.sam_word), null, Modifier.height(height), colorFilter = ColorFilter.tint(look.ink))
}
