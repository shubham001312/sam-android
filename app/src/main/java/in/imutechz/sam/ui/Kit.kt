package `in`.imutechz.sam.ui

import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.graphics.vector.VectorPainter
import androidx.compose.ui.platform.LocalDensity
import coil3.request.error
import coil3.request.ImageRequest
import coil3.compose.LocalPlatformContext
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import `in`.imutechz.sam.R
import `in`.imutechz.sam.core.sized
import `in`.imutechz.sam.play.Player
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.launch

/** The page's side margin, and the room left at the bottom for the bar and the small player. */
val Side = 16.dp
val BarHeight = 68.dp

/** A press that gives a little. Every tappable thing uses this. */
fun Modifier.tap(label: String? = null, enabled: Boolean = true, role: Role = Role.Button, shape: Shape? = null, onLong: (() -> Unit)? = null, onClick: () -> Unit): Modifier = composed {
    val s = remember { MutableInteractionSource() }
    this.then(Press(s, enabled)).then(if (shape != null) Modifier.clip(shape) else Modifier).then(if (label != null) Modifier.semantics { contentDescription = label } else Modifier)
        .combinedClickable(s, androidx.compose.material3.ripple(), enabled = enabled, role = role, onLongClick = onLong, onClick = onClick)
}

/** The giving of [tap]. It costs nothing until a finger is down: lists have dozens of these, and none of them makes its line anew. */
private data class Press(val from: InteractionSource, val on: Boolean) : ModifierNodeElement<PressNode>() {
    override fun create() = PressNode(from, on)
    override fun update(node: PressNode) = node.now(from, on)
    override fun InspectorInfo.inspectableProperties() { name = "press" }
}
private class PressNode(private var from: InteractionSource, private var on: Boolean) : Modifier.Node(), LayoutModifierNode {
    private var grown by mutableFloatStateOf(1f); private var moves by mutableStateOf(false); private var job: Job? = null
    private val layer: GraphicsLayerScope.() -> Unit = { scaleX = grown; scaleY = grown }

    override fun onAttach() = listen()
    override fun onDetach() { grown = 1f; moves = false }
    fun now(from: InteractionSource, on: Boolean) { val new = from !== this.from; this.from = from; this.on = on; if (new && isAttached) listen() }
    private fun listen() {
        job?.cancel(); job = coroutineScope.launch {
            var down = 0
            from.interactions.mapNotNull { i -> when (i) { is PressInteraction.Press -> ++down; is PressInteraction.Release, is PressInteraction.Cancel -> { down = maxOf(0, down - 1); down }; else -> null } }.collectLatest { n ->
                val to = if (n > 0 && on) .97f else 1f; if (to == grown) { if (to == 1f) moves = false; return@collectLatest }
                moves = true; animate(grown, to, animationSpec = tween(110)) { v, _ -> grown = v }; if (to == 1f) moves = false
            }
        }
    }
    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult { val p = measurable.measure(constraints); return layout(p.width, p.height) { if (moves) p.placeWithLayer(0, 0, layerBlock = layer) else p.place(0, 0) } }
}

/** A cover or photo. [spare] is a picture inside the app, shown while loading fails. [size] in pixels picks the right file from the server. */
@Composable fun Pic(url: String?, modifier: Modifier = Modifier, shape: Shape = RoundedCornerShape(14.dp), size: Int = 300, spare: Int = R.drawable.art_mix, crop: ContentScale = ContentScale.Crop, label: String? = null) {
    val u = remember(url, size, spare) { localArt(url) ?: url?.takeIf { it.startsWith("http") || it.startsWith("content:") || it.startsWith("file:") }?.let { sized(it, size) } ?: spare }
    // The spare picture is only read when it is needed, not for every row of a list.
    val c = LocalPlatformContext.current; val ask = remember(u, spare) { ImageRequest.Builder(c).data(u).error(spare).build() }
    AsyncImage(ask, label, modifier.clip(shape).background(look.soft), contentScale = crop)
}
/** SAM 2 saved its own pictures as "/art-lofi.jpg". */
fun localArt(url: String?): Int? = when (url?.removePrefix("/")?.removeSuffix(".jpg")) {
    "art-mix" -> R.drawable.art_mix; "art-lofi" -> R.drawable.art_lofi; "art-radio" -> R.drawable.art_radio; "art-podcast" -> R.drawable.art_podcast
    "art-files" -> R.drawable.art_files; "art-liked" -> R.drawable.art_liked; "art-history" -> R.drawable.art_history; "art-top" -> R.drawable.art_top
    else -> null
}

/**
 * Each icon of one size is painted once and used everywhere: a list has dozens, and each was painted anew when its row came.
 * It must be drawn at exactly this size, with a tint always or never, or the picture spoils for the others.
 */
@Composable internal fun kept(i: ImageVector, size: Dp): VectorPainter { val k = size.value to LocalDensity.current.density
    return painted[i]?.get(k) ?: rememberVectorPainter(i).also { painted.getOrPut(i) { HashMap() }[k] = it } }
private val painted = java.util.IdentityHashMap<ImageVector, HashMap<Pair<Float, Float>, VectorPainter>>()
@Composable fun Ico(i: ImageVector, size: Dp = 24.dp, tint: Color = look.ink, label: String? = null, modifier: Modifier = Modifier) = Icon(kept(i, size), label, modifier.size(size), tint)
/** A round button with only an icon; at least 44 dp to touch. */
@Composable fun RoundKey(i: ImageVector, label: String, modifier: Modifier = Modifier, size: Dp = 44.dp, icon: Dp = 24.dp, tint: Color = look.ink, back: Color = Color.Transparent, enabled: Boolean = true, onClick: () -> Unit) =
    Box(modifier.size(size).tap(label, enabled, shape = CircleShape, onClick = onClick).background(back, CircleShape), Alignment.Center) { Ico(i, icon, if (enabled) tint else tint.copy(alpha = tint.alpha * .4f)) }

/** The main button. [quiet] is the light version. */
@Composable fun Key(text: String, modifier: Modifier = Modifier, quiet: Boolean = false, icon: ImageVector? = null, enabled: Boolean = true, back: Color = if (quiet) look.soft else look.main, ink: Color = if (quiet) look.ink else Color.White, onClick: () -> Unit) =
    Row(modifier.defaultMinSize(minHeight = 52.dp).tap(enabled = enabled, shape = RoundedCornerShape(26.dp), onClick = onClick).background(back).padding(horizontal = 24.dp, vertical = 10.dp), Arrangement.Center, Alignment.CenterVertically) {
        // The words themselves get paler. A layer that came and went with [enabled] took the background with it.
        val tone = if (enabled) ink else ink.copy(alpha = ink.alpha * .5f)
        if (icon != null) { Ico(icon, 21.dp, tone); Spacer(Modifier.width(9.dp)) }; Text(text, style = Type.strong, color = tone, textAlign = TextAlign.Center)
    }
private val ChipName = Type.strong.copy(fontSize = Type.small.fontSize * 1.08f); private val BarName = Type.title.copy(fontSize = Type.head.fontSize * 1.1f)
/** A small choice in a row of choices. */
@Composable fun Chip(text: String, on: Boolean, modifier: Modifier = Modifier, icon: ImageVector? = null, onClick: () -> Unit) =
    Row(modifier.heightIn(min = 42.dp).tap(role = Role.Tab, shape = RoundedCornerShape(21.dp), onClick = onClick).background(if (on) look.main else look.card).border(1.dp, if (on) Color.Transparent else look.line, RoundedCornerShape(21.dp)).padding(horizontal = 17.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) { Ico(icon, 19.dp, if (on) Color.White else look.ink); Spacer(Modifier.width(7.dp)) }; Text(text, style = ChipName, color = if (on) Color.White else look.ink, maxLines = 1)
    }
@Composable fun Panel(modifier: Modifier = Modifier, pad: Dp = 16.dp, content: @Composable ColumnScope.() -> Unit) = Column(modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(look.card).border(1.dp, look.line, RoundedCornerShape(24.dp)).padding(pad), content = content)
/** A section's name, with "See all" when there is more. */
@Composable fun Heading(text: String, modifier: Modifier = Modifier, more: String = "See all", onMore: (() -> Unit)? = null) =
    Row(modifier.fillMaxWidth().padding(horizontal = Side).heightIn(min = 46.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, Modifier.weight(1f).semantics { heading() }, style = Type.head, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (onMore != null) Text(more, Modifier.tap(shape = RoundedCornerShape(12.dp), onClick = onMore).padding(horizontal = 8.dp, vertical = 11.dp), style = Type.small, color = look.muted)
    }
/** One line in a list: icon or picture, name, a smaller line, and what is at the end. */
@Composable fun Line(title: String, modifier: Modifier = Modifier, sub: String? = null, lead: (@Composable () -> Unit)? = null, end: (@Composable () -> Unit)? = { Ico(Icons.Chevron, 19.dp, look.muted) }, onClick: (() -> Unit)? = null) =
    Row(modifier.fillMaxWidth().then(if (onClick != null) Modifier.tap(shape = RoundedCornerShape(18.dp), onClick = onClick) else Modifier).heightIn(min = 58.dp).padding(horizontal = 6.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (lead != null) { lead(); Spacer(Modifier.width(13.dp)) }
        Column(Modifier.weight(1f)) { Text(title, style = Type.strong, maxLines = 2, overflow = TextOverflow.Ellipsis); if (!sub.isNullOrBlank()) Text(sub, style = Type.small, color = look.muted, maxLines = 2, overflow = TextOverflow.Ellipsis) }
        if (end != null) { Spacer(Modifier.width(10.dp)); end() }
    }
/** One choice in a [Sheet]. It closes the sheet and then acts. */
@Composable fun Option(icon: ImageVector, text: String, on: Boolean = false, tint: Color = look.ink, close: Boolean = true, onClick: () -> Unit) =
    Row(Modifier.fillMaxWidth().tap(shape = RoundedCornerShape(16.dp)) { if (close) Sheet.close(); onClick() }.heightIn(min = 54.dp).padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) { Ico(icon, 23.dp, if (on) look.link else tint); Spacer(Modifier.width(16.dp)); Text(text, Modifier.weight(1f), style = Type.strong, color = if (on) look.link else tint); if (on) Ico(Icons.Check, 20.dp, look.link) }

/** The grey shape of what is about to appear. */
@Composable fun Ghost(modifier: Modifier, shape: Shape = RoundedCornerShape(14.dp)) {
    val a by rememberInfiniteTransition(label = "wait").animateFloat(.45f, 1f, infiniteRepeatable(tween(850), RepeatMode.Reverse), label = "wait")
    // One shape alone can be drawn paler without a picture of its own.
    Box(modifier.graphicsLayer { alpha = a; compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.ModulateAlpha }.background(look.soft, shape))
}
/** Nothing here yet, or something went wrong: say it kindly and offer the next step. */
@Composable fun Quiet(title: String, text: String = "", modifier: Modifier = Modifier, icon: ImageVector? = null, key: String? = null, onKey: () -> Unit = {}) =
    Column(modifier.fillMaxWidth().padding(horizontal = 34.dp, vertical = 40.dp), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
        if (icon != null) Box(Modifier.size(74.dp).background(look.soft, CircleShape), Alignment.Center) { Ico(icon, 32.dp, look.link) }
        Text(title, style = Type.head, textAlign = TextAlign.Center); if (text.isNotEmpty()) Text(text, style = Type.body, color = look.muted, textAlign = TextAlign.Center)
        if (key != null) { Spacer(Modifier.height(6.dp)); Key(key, onClick = onKey) }
    }
/** The bar at the top of a page you opened: back, name, and buttons at the end. */
@Composable fun TopBar(title: String, modifier: Modifier = Modifier, onBack: () -> Unit = { if (!Nav.back()) Nav.root("music") }, keys: @Composable RowScope.() -> Unit = {}) =
    Row(modifier.fillMaxWidth().statusBarsPadding().heightIn(min = 60.dp).padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        RoundKey(Icons.Back, "Back", onClick = onBack)
        Text(title, Modifier.weight(1f).padding(horizontal = 6.dp).semantics { heading() }, style = BarName, maxLines = 1, overflow = TextOverflow.Ellipsis); keys()
    }
/** Space at the end of a scrolling page, so the last thing is never behind the bar or the small player. */
@Composable fun bottomRoom(): Dp {
    // Only whether there is a song counts: the page is not made anew at every next one.
    val music by remember { derivedStateOf { Player.current != null } }
    return WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + BarHeight + 30.dp + (if (music) 74.dp else 0.dp)
}
/** The keyboard is on screen. Some phones go on saying "visible" after it closed, or when it floats: only one that takes room counts. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable fun typing(): Boolean {
    val ime = androidx.compose.foundation.layout.WindowInsets.ime; val d = androidx.compose.ui.platform.LocalDensity.current
    val room by remember(ime, d) { androidx.compose.runtime.derivedStateOf { ime.getBottom(d) > 0 } }
    return room && androidx.compose.foundation.layout.WindowInsets.isImeVisible
}
