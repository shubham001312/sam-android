package `in`.imutechz.sam.music

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import `in`.imutechz.sam.ui.Chip
import `in`.imutechz.sam.ui.Ghost
import `in`.imutechz.sam.ui.Ico
import `in`.imutechz.sam.ui.Icons
import `in`.imutechz.sam.ui.Nav
import `in`.imutechz.sam.ui.RoundKey
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.look
import `in`.imutechz.sam.ui.tap
import `in`.imutechz.sam.ui.typing
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Lies over everything, also over the open player. */
@Composable fun ShareDesk() {
    // A link or a notification opens a page: the desk must not lie over it.
    LaunchedEffect(Unit) { snapshotFlow { Nav.here.id }.drop(1).collect { Desk.close() } }
    val now = Desk.work; val seen = remember { MutableTransitionState(false) }; seen.targetState = now != null; var last by remember { mutableStateOf(now) }; if (now != null && last !== now) last = now
    if (!seen.currentState && seen.isIdle && !seen.targetState) { if (last != null) LaunchedEffect(Unit) { last = null }; return }
    AnimatedVisibility(seen, enter = slideInVertically(tween(280)) { it / 5 } + fadeIn(tween(200)), exit = slideOutVertically(tween(200)) { it / 5 } + fadeOut(tween(160))) { last?.let { w -> androidx.compose.runtime.key(w) { Designer(w) } } }
}

private enum class Tool(val label: String) { Design("Design"), Colour("Colour"), Text("Text"), Sticker("Stickers"), Back("Background"), Shape("Shape") }

@Composable private fun Designer(w: Work) {
    val c = LocalContext.current; val pager = rememberPagerState { designs.size }; var tool by remember { mutableStateOf(Tool.Design) }; val go = rememberCoroutineScope(); val typing = typing()
    // From the window, not from the room left: the keyboard must not turn the page around, that would close it again.
    val lying = LocalConfiguration.current.run { screenWidthDp > screenHeightDp && screenWidthDp > 520 }
    BackHandler(Desk.work === w) { if (w.chosen != null) w.chosen = null else Desk.close() }
    LaunchedEffect(w) { w.stuff = gather(c.applicationContext, w.what) }
    // Another design: the stickers SAM had put on the old one go.
    LaunchedEffect(pager) { snapshotFlow { pager.settledPage }.drop(1).collect { if (w.card.design != it) { w.tidy(); w.card = w.card.copy(design = it) } } }
    fun show(k: Int) { go.launch { pager.scrollToPage(k) } }
    val top = @Composable { Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        RoundKey(Icons.Close, "Close") { Desk.close() }; Text("Share", Modifier.weight(1f).padding(horizontal = 6.dp).semantics { heading() }, style = Type.title.copy(fontSize = Type.head.fontSize * 1.1f), maxLines = 1)
        Row(Modifier.heightIn(min = 44.dp).tap(shape = RoundedCornerShape(22.dp), enabled = w.stuff != null) { val k = w.surprise(pager.currentPage); w.card = w.card.copy(design = k); show(k) }.background(look.soft2).padding(horizontal = 16.dp, vertical = 8.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) { Ico(Icons.Shuffle, 20.dp); Text("Surprise", style = Type.strong, maxLines = 1) }
    } }
    val tools = @Composable {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp)) { Tool.entries.forEach { t -> val on = t == tool; Box(Modifier.heightIn(min = 44.dp).tap(role = Role.Tab, shape = RoundedCornerShape(22.dp)) { tool = t }.semantics { selected = on }.padding(horizontal = 11.dp), Alignment.Center) { Text(t.label, style = Type.strong, color = if (on) look.link else look.muted, maxLines = 1) } } }
        Box(Modifier.fillMaxWidth().heightIn(min = 88.dp), Alignment.CenterStart) { val s = w.stuff; when {
            tool == Tool.Text -> OwnLine(w); tool == Tool.Shape -> Shapes(w)
            s == null -> Row(Modifier.padding(horizontal = 16.dp), Arrangement.spacedBy(10.dp)) { repeat(5) { Ghost(Modifier.size(50.dp, 72.dp), RoundedCornerShape(12.dp)) } }
            tool == Tool.Design -> Designs(w, s, pager.currentPage) { k -> go.launch { if (kotlin.math.abs(k - pager.currentPage) < 3) pager.animateScrollToPage(k) else pager.scrollToPage(k) } }
            tool == Tool.Colour -> Colours(w, s, pager.currentPage); tool == Tool.Back -> Backs(w, s, pager.currentPage); else -> Stickers(w, s)
        } }
    }
    Box(Modifier.fillMaxSize().background(look.whole).pointerInput(Unit) { awaitEachGesture { awaitFirstDown().consume() } }.semantics { paneTitle = "Share"; isTraversalGroup = true }.safeDrawingPadding().imePadding()) {
        if (lying) Row(Modifier.fillMaxSize()) {
            Box(Modifier.weight(.42f).fillMaxHeight().padding(vertical = 10.dp)) { Preview(w, pager) }
            Column(Modifier.weight(.58f).fillMaxHeight().verticalScroll(rememberScrollState()), Arrangement.Center) { top(); tools(); if (!typing) Sending(w, pager) }
        } else Column(Modifier.fillMaxSize()) { top(); Box(Modifier.weight(1f).fillMaxWidth().padding(vertical = 6.dp)) { Preview(w, pager) }; tools(); if (!typing) Sending(w, pager) else Spacer(Modifier.height(6.dp)) }
    }
}

// ---- The choices, one row at a time
@Composable private fun pictureOf(vararg keys: Any?, make: () -> android.graphics.Bitmap?): ImageBitmap? { var p by remember { mutableStateOf<ImageBitmap?>(null) }; LaunchedEffect(*keys) { p = withContext(brush) { runCatching(make).getOrNull() }?.asImageBitmap() }; return p }
@Composable private fun Tile(name: String, on: Boolean, w: Dp, h: Dp, pic: ImageBitmap?, onClick: () -> Unit) = Box(Modifier.size(w + 8.dp, h + 8.dp).tap(name, role = Role.RadioButton, shape = RoundedCornerShape(15.dp), onClick = onClick).semantics { selected = on }.border(2.5.dp, if (on) look.link else Color.Transparent, RoundedCornerShape(15.dp)).padding(4.dp)) {
    if (pic == null) Box(Modifier.fillMaxSize().background(look.soft, RoundedCornerShape(11.dp))) else Image(pic, null, Modifier.fillMaxSize().clip(RoundedCornerShape(11.dp)), contentScale = ContentScale.Crop)
}
@Composable private fun Choices(at: Int, content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit) { val l = rememberLazyListState(maxOf(0, at - 1)); LaunchedEffect(at) { if (l.layoutInfo.visibleItemsInfo.none { it.index == at && it.offset >= 0 && it.offset + it.size <= l.layoutInfo.viewportEndOffset }) l.animateScrollToItem(maxOf(0, at - 1)) }; LazyRow(Modifier.fillMaxWidth(), l, PaddingValues(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically, content = content) }
@Composable private fun Designs(w: Work, s: Stuff, on: Int, pick: (Int) -> Unit) = Choices(on) { itemsIndexed(designs) { k, d -> val m = w.card.mood; val b = w.card.back; Tile(d.name, k == on, 46.dp, 74.dp, pictureOf(s, m, b) { cardPicture(150, Card(k, m, b), s, "sam.example.com", false) }) { pick(k) } } }
@Composable private fun Colours(w: Work, s: Stuff, design: Int) { val on = if (w.card.mood < 0) designs[design].mood else w.card.mood; Choices(on) { itemsIndexed(moodNames) { k, n -> val m = remember(s, k) { moodOf(k, s.hues) }
    Column(Modifier.width(64.dp).tap(role = Role.RadioButton, shape = RoundedCornerShape(16.dp)) { w.card = w.card.copy(mood = k) }.semantics { selected = k == on }.padding(vertical = 5.dp), Arrangement.spacedBy(5.dp), Alignment.CenterHorizontally) {
        Canvas(Modifier.size(48.dp).border(2.5.dp, if (k == on) look.link else Color.Transparent, CircleShape).padding(5.dp).clip(CircleShape)) { drawRect(Color(m.bg)); drawArc(Color(m.bg2), -45f, 180f, true); drawCircle(Color(m.pop), size.width * .27f); drawArc(Color(m.pop2), -45f, 180f, true, Offset(size.width * .23f, size.height * .23f), Size(size.width * .54f, size.height * .54f)) }
        Text(n, style = Type.small.copy(fontSize = 12.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
    } } } }
@Composable private fun Backs(w: Work, s: Stuff, design: Int) { val on = if (w.card.back < 0) designs[design].back else w.card.back; val mood = moodFor(w.card.copy(design = design), s.hues); val m = w.card.mood; Choices(on) { itemsIndexed(backNames) { k, n -> Tile(n, k == on, 58.dp, 66.dp, pictureOf(s, m, design) { groundPicture(150, k, mood, s) }) { w.card = w.card.copy(back = k) } } } }
@Composable private fun Stickers(w: Work, s: Stuff) = Row(verticalAlignment = Alignment.CenterVertically) {
    w.chosen?.let { id -> Spacer(Modifier.width(10.dp)); RoundKey(Icons.Bin, "Remove sticker", size = 48.dp, tint = look.alert, back = look.soft) { w.drop(id) } }
    LazyRow(Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) { itemsIndexed(stickers) { k, d -> Box(Modifier.size(70.dp).tap(d.name, shape = RoundedCornerShape(18.dp)) { w.add(k) }, Alignment.Center) { Canvas(Modifier.size(54.dp)) { drawIntoCanvas { c -> val n = c.nativeCanvas; n.save(); n.translate(size.width / 2, size.height / 2); n.scale(size.width / 112, size.width / 112); sticker(n, d, s.fonts); n.restore() } } } } }
}
private const val MOST = 60
@Composable private fun OwnLine(w: Work) { val focus = LocalFocusManager.current; val v = w.card.line
    BasicTextField(v, { t -> if (t.length <= MOST || v.length < MOST) w.card = w.card.copy(line = t.take(MOST).dropLastWhile { it.isHighSurrogate() }.replace('\n', ' ')) }, Modifier.fillMaxWidth().padding(horizontal = 16.dp).semantics { contentDescription = "Your words on the card" }, textStyle = Type.body.copy(color = look.ink), singleLine = true, cursorBrush = SolidColor(look.link), keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done), keyboardActions = KeyboardActions { focus.clearFocus() }) { field ->
        Row(Modifier.background(look.soft, RoundedCornerShape(20.dp)).heightIn(min = 56.dp).padding(start = 18.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { if (v.isEmpty()) Text("Say something about it", color = look.muted, maxLines = 1, overflow = TextOverflow.Ellipsis); field() }
            if (v.isNotEmpty()) { Text("${MOST - v.length}", Modifier.padding(horizontal = 6.dp), style = Type.small, color = look.muted); RoundKey(Icons.Close, "Clear", icon = 19.dp) { w.card = w.card.copy(line = "") } }
        }
    }
}
@Composable private fun Shapes(w: Work) = Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), Arrangement.spacedBy(8.dp)) { Form.entries.forEach { f -> Chip(f.label, w.card.form == f, Modifier.heightIn(min = 46.dp)) { if (w.card.form != f) { w.tidy(); w.card = w.card.copy(form = f) } } } }

// ---- Where it goes
@Composable private fun Sending(w: Work, pager: PagerState) {
    val c = LocalContext.current; val go = rememberCoroutineScope(); val apps = remember { chatApps(c) }; val ready = w.stuff != null && w.busy == null
    fun send(name: String, act: suspend (Card) -> Unit) { if (w.busy != null) return; w.busy = name; w.chosen = null; go.launch { try { act(w.card.copy(design = pager.currentPage)) } finally { w.busy = null } } }
    BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 6.dp)) { Row(Modifier.horizontalScroll(rememberScrollState()).widthIn(min = maxWidth).padding(horizontal = 8.dp), Arrangement.SpaceEvenly) {
        for (a in apps) Way(a.name, w.busy == a.name, ready, look.card, { a.icon?.let { Image(it, null, Modifier.size(34.dp)) } ?: Ico(Icons.Share) }) { send(a.name) { k -> sendTo(c, w, k, a) } }
        Way(if (apps.isEmpty()) "Share" else "More", w.busy == "More", ready, look.main, { Ico(Icons.Share, 23.dp, Color.White) }) { send("More") { k -> sendTo(c, w, k, null) } }
        Way("Save", w.busy == "Save", ready, look.soft2, { Ico(Icons.Save, 23.dp) }) { send("Save") { k -> savePicture(c, w, k) } }
        Way("Copy link", w.busy == "Copy", w.busy == null, look.soft2, { Ico(Icons.Copy, 22.dp) }) { send("Copy") { copyLink(c, w) } }
        Way("Only link", w.busy == "Link", w.busy == null, look.soft2, { Ico(Icons.Send, 22.dp) }) { send("Link") { sendLink(c, w) } }
    } }
}
@Composable private fun Way(name: String, busy: Boolean, on: Boolean, back: Color, icon: @Composable () -> Unit, onClick: () -> Unit) = Column(Modifier.widthIn(min = 64.dp, max = 92.dp).tap(enabled = on, shape = RoundedCornerShape(18.dp), onClick = onClick).padding(horizontal = 4.dp, vertical = 5.dp), Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally) {
    Box(Modifier.size(50.dp).background(back, CircleShape), Alignment.Center) { if (busy) CircularProgressIndicator(Modifier.size(24.dp), if (back == look.main) Color.White else look.link, 2.5.dp) else icon() }
    Text(name, style = Type.small.copy(fontSize = 12.sp, lineHeight = 15.sp), maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
}
