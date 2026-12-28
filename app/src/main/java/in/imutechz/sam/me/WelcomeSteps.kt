package `in`.imutechz.sam.me

import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import `in`.imutechz.sam.ui.typing
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import `in`.imutechz.sam.R
import `in`.imutechz.sam.core.Me
import `in`.imutechz.sam.core.main
import `in`.imutechz.sam.music.tongues
import `in`.imutechz.sam.play.Player
import `in`.imutechz.sam.ui.Icons
import `in`.imutechz.sam.ui.Ico
import `in`.imutechz.sam.ui.Nav
import `in`.imutechz.sam.ui.Pic
import `in`.imutechz.sam.ui.RoundKey
import `in`.imutechz.sam.ui.SymbolDisc
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.look
import `in`.imutechz.sam.ui.tap
import kotlinx.coroutines.delay
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.offset
import kotlinx.coroutines.flow.collectLatest

// ---- Pieces of the steps

/** The dark button that leads on. Pale until something is picked. */
@Composable internal fun InkKey(text: String, enabled: Boolean = true, shape: RoundedCornerShape = RoundedCornerShape(33.dp), tall: Dp = 62.dp, onClick: () -> Unit) {
    val back by animateColorAsState(if (enabled) look.ink else look.soft2, label = "key")
    Box(Modifier.fillMaxWidth().heightIn(min = tall).tap(enabled = enabled, shape = shape, onClick = onClick).background(back).padding(horizontal = 18.dp, vertical = 10.dp), Alignment.Center) { Text(text, style = Type.strong.copy(fontSize = 19.sp), color = if (enabled) look.page else look.ink, textAlign = TextAlign.Center) }
}
@Composable internal fun TopRow(m: Meet) = Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
    val focus = LocalFocusManager.current
    RoundKey(Icons.Back, "Back", icon = 21.dp, tint = look.link, back = look.card) { focus.clearFocus(); if (m.mayBack) m.back() else if (!Nav.back()) Nav.root("music") }
    if (m.only == null) { val order = m.order; val now = order.indexOf(m.step)
        Row(Modifier.padding(end = 8.dp).semantics(true) { contentDescription = "Step ${now + 1} of ${order.size}" }, Arrangement.spacedBy(6.dp)) {
            repeat(order.size) { n -> val on by animateFloatAsState(if (n <= now) 1f else 0f, tween(450), label = "step"); val main = look.main; Box(Modifier.size(26.dp, 6.dp).clip(CircleShape).background(look.card).border(1.dp, look.line, CircleShape).drawBehind { drawRect(main, size = Size(size.width * on, size.height)) }) }
        }
    }
}
/** The small player floats over the page when one step is changed from Profile. */
@Composable internal fun Modifier.foot(m: Meet) = navigationBarsPadding().padding(bottom = if (Player.current != null && Nav.here.path != "welcome" && !typing()) 92.dp else 14.dp)
/** Things fade out before they reach the button. */
private fun Modifier.softEnd() = drawWithCache {
    // Only the strip at the end is drawn into a picture of its own, not the whole page at every step of the scroll.
    val from = (size.height - 26.dp.toPx()).toInt().toFloat(); val strip = Rect(0f, from, size.width, size.height); val paint = Paint(); val fade = Brush.verticalGradient(listOf(Color.Black, Color.Transparent), from, size.height)
    onDrawWithContent {
        clipRect(bottom = from) { this@onDrawWithContent.drawContent() }
        drawContext.canvas.saveLayer(strip, paint)
        clipRect(top = from) { this@onDrawWithContent.drawContent(); drawRect(fade, Offset(0f, from), Size(size.width, size.height - from), blendMode = BlendMode.DstIn) }
        drawContext.canvas.restore()
    }
}

/** Space above, asked for while measuring. */
private fun Modifier.below(space: () -> Dp) = layout { m, c -> val t = space().roundToPx(); val p = m.measure(c.offset(vertical = -t)); layout(p.width, c.constrainHeight(p.height + t)) { p.place(0, t) } }
/** One question on a white card, with SAM looking over it. While you type everything gets smaller, so the field and the button both stay above the keyboard. */
@Composable private fun Asking(m: Meet, happy: Boolean, title: String, go: () -> Unit, body: @Composable ColumnScope.() -> Unit) = Column(Modifier.fillMaxSize().statusBarsPadding()) {
    TopRow(m); val typing = typing(); val scroll = rememberScrollState()
    LaunchedEffect(typing) { if (typing) { delay(60); snapshotFlow { scroll.maxValue }.collectLatest { scroll.animateScrollTo(it) } } }
    // Read only where the page is measured: the keyboard comes up without making the card again for every picture.
    val over = animateDpAsState(if (typing) 0.dp else 62.dp, tween(200), label = "over"); val seen by remember { derivedStateOf { over.value > 8.dp } }
    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().verticalScroll(scroll).heightIn(min = maxHeight).foot(m).padding(horizontal = 24.dp), Arrangement.Center, Alignment.CenterHorizontally) {
            Box(Modifier.widthIn(max = 480.dp)) {
                val side = if (this@BoxWithConstraints.maxWidth < 380.dp) 14.dp else 22.dp
                Column(Modifier.below { over.value }.fillMaxWidth().shadow(if (look.dark) 0.dp else 16.dp, RoundedCornerShape(34.dp), ambientColor = Color(0x334A2FA8), spotColor = Color(0x334A2FA8)).background(look.card, RoundedCornerShape(34.dp)).padding(start = side, end = side, bottom = side).below { if (typing) 18.dp else over.value + 4.dp }, horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(if (typing) title.replace('\n', ' ') else title, Modifier.semantics { heading() }, style = if (typing) Type.head else Type.big, textAlign = TextAlign.Center); Spacer(Modifier.height(if (typing) 12.dp else 20.dp))
                    body(); Spacer(Modifier.height(16.dp)); InkKey(m.label, m.good, RoundedCornerShape(19.dp), 58.dp, go)
                }
                if (seen) Box(Modifier.align(Alignment.TopCenter).graphicsLayer { val k = over.value / 62.dp; scaleX = k; scaleY = k; alpha = k }.size(116.dp).background(look.card, CircleShape), Alignment.Center) { Cloud(84.dp, happy = happy) }
            }
        }
    }
}
/** A soft field in SAM's shape. [lead] stands before the words. */
@Composable internal fun Field(value: String, hint: String, label: String, most: Int, style: TextStyle, modifier: Modifier = Modifier, back: Color = look.soft, round: Dp = 19.dp, keys: KeyboardOptions = KeyboardOptions.Default, middle: Boolean = false, lead: (@Composable () -> Unit)? = null, onChange: (String) -> Unit) {
    val s = remember { MutableInteractionSource() }; val on by s.collectIsFocusedAsState(); val focus = LocalFocusManager.current; val shape = RoundedCornerShape(round); val put = if (middle) TextAlign.Center else TextAlign.Start
    BasicTextField(value, { onChange(it.take(most)) }, modifier.fillMaxWidth().semantics { contentDescription = label }, textStyle = style.copy(color = look.ink, textAlign = put), singleLine = true, cursorBrush = SolidColor(look.link), interactionSource = s, keyboardOptions = keys, keyboardActions = KeyboardActions { focus.clearFocus() }) { inner ->
        Row(Modifier.heightIn(min = 58.dp).background(back, shape).border(2.dp, if (on) look.link else Color.Transparent, shape).padding(horizontal = 18.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (lead != null) { lead(); Spacer(Modifier.width(12.dp)) }
            Box(Modifier.weight(1f), if (middle) Alignment.Center else Alignment.CenterStart) { if (value.isEmpty()) Text(hint, Modifier.clearAndSetSemantics {}, style = style.copy(fontWeight = FontWeight(500)), color = look.muted, maxLines = 1, overflow = TextOverflow.Ellipsis); inner() }
        }
    }
}

// ---- Steps 1 to 4

@Composable internal fun NameStep(m: Meet, go: () -> Unit) = Asking(m, m.who.name.isNotBlank(), "What should\nI call you?", go) {
    Field(m.who.name, "Your name", "Your name", 24, Type.title.copy(fontSize = 22.sp, fontWeight = FontWeight(650)), keys = KeyboardOptions(KeyboardCapitalization.Words, imeAction = ImeAction.Done), middle = true) { m.who = m.who.copy(name = it) }
    // Chosen once, it stays. Only "Private" can still become something else.
    if (Me.now?.gender in setOf("female", "male")) return@Asking
    Spacer(Modifier.height(14.dp))
    Row(Modifier.fillMaxWidth().background(look.soft, RoundedCornerShape(19.dp)).padding(4.dp).semantics(false) { contentDescription = "I am" }, Arrangement.spacedBy(4.dp)) {
        listOf("female" to "Female", "male" to "Male", "private" to "Private").forEach { (k, t) -> val on = m.who.gender == k; val back by animateColorAsState(if (on) look.main else Color.Transparent, label = "gender")
            Box(Modifier.weight(1f).heightIn(min = 48.dp).tap(role = Role.RadioButton, shape = RoundedCornerShape(15.dp)) { m.who = m.who.copy(gender = k) }.semantics { selected = on }.background(back), Alignment.Center) { FitText(t, 16.sp, Modifier.padding(horizontal = 4.dp), if (on) Color.White else look.ink) } }
    }
    if (m.who.gender == "female" || m.who.gender == "male") Text("This can’t be changed later.", Modifier.padding(top = 9.dp), style = Type.small, color = look.muted)
}

@Composable internal fun GoalStep(m: Meet, go: () -> Unit) = Column(Modifier.fillMaxSize().statusBarsPadding()) {
    TopRow(m)
    Column(Modifier.weight(1f).softEnd().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)) {
        Spacer(Modifier.height(10.dp)); Text("What do you want" + (if (m.who.name.isNotBlank()) ", ${m.who.name}" else "") + "?", Modifier.semantics { heading() }, style = Type.big)
        Text("Pick everything you like.", Modifier.padding(top = 6.dp, bottom = 20.dp), style = Type.body.copy(fontSize = 17.sp), color = look.muted)
        Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
            val pick = { g: Goal -> m.who = m.who.copy(goals = m.flip(m.who.goals, g.key)) }
            Choices.goals.dropLast(1).chunked(2).forEach { two -> Row(Modifier.height(IntrinsicSize.Max), Arrangement.spacedBy(11.dp)) { two.forEach { GoalCard(it, it.key in m.who.goals, false, Modifier.weight(1f).fillMaxHeight()) { pick(it) } }; if (two.size == 1) Spacer(Modifier.weight(1f)) } }
            Choices.goals.lastOrNull()?.let { GoalCard(it, it.key in m.who.goals, true, Modifier.fillMaxWidth()) { pick(it) } }
        }
        Spacer(Modifier.height(30.dp))
    }
    Box(Modifier.foot(m).padding(horizontal = 24.dp)) { InkKey(m.label, m.good, onClick = go) }
}
@Composable private fun GoalCard(g: Goal, on: Boolean, wide: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val s = RoundedCornerShape(26.dp); val edge by animateColorAsState(if (on) look.main else look.card, label = "edge")
    Box(modifier.tap(role = Role.Checkbox, shape = s, onClick = onClick).semantics { selected = on }.background(look.card).border(2.dp, edge, s).padding(14.dp)) {
        val words = @Composable { Column { Text(g.name, style = Type.head.copy(fontSize = 18.sp, lineHeight = 22.sp)); Text(g.line, Modifier.padding(top = 2.dp), style = Type.small, color = look.muted) } }
        if (wide) Row(verticalAlignment = Alignment.CenterVertically) { SymbolDisc(g.icon, hex(g.soft), hex(g.strong), 46.dp); Spacer(Modifier.width(13.dp)); Box(Modifier.weight(1f).padding(end = 34.dp)) { words() } }
        else Column { SymbolDisc(g.icon, hex(g.soft), hex(g.strong), 46.dp); Spacer(Modifier.height(10.dp)); words() }
        Row(Modifier.align(if (wide) Alignment.CenterEnd else Alignment.TopEnd), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
            if (g.soon) Text("Soon", Modifier.background(look.soft, RoundedCornerShape(12.dp)).padding(horizontal = 9.dp, vertical = 3.dp), style = Type.small.copy(fontSize = 12.sp, fontWeight = FontWeight(680)), color = look.link)
            Tick(on, 26.dp)
        }
    }
}
@Composable internal fun Tick(on: Boolean, size: Dp, modifier: Modifier = Modifier) { val k by animateFloatAsState(if (on) 1f else 0f, spring(.55f, 500f), label = "tick"); if (k > .01f) Box(modifier.graphicsLayer { scaleX = k; scaleY = k }.size(size).background(look.main, CircleShape), Alignment.Center) { Ico(Icons.Check, size * .62f, Color.White) } }

@Composable internal fun SongStep(m: Meet, go: () -> Unit) = Asking(m, true, "What do you\nlisten to?", go) { TongueKeys(m.tongues.orEmpty()) { k -> m.tongues = m.flip(m.tongues.orEmpty(), k) } }

// A well known singer for each language, the same pictures as on the web.
private val faces = mapOf(
    "hindi" to ("https://lh3.googleusercontent.com/W_yOqnKSDYyeVOY_AsXhuAtb6rW3vCL3GtJ9DA1GxWOrJfyeSOqzvTv_TkFHijdkVPXWutASBlRFPg" to R.drawable.art_hindi),
    "bangla" to ("https://yt3.googleusercontent.com/it8qNm9PPJKW6o_2C7C89xgGhkbA101ibbkMeQuDNW6uEfZp7dH8eAu1w1QCMZlfRxiuGo86SQ" to R.drawable.art_bangla),
    "english" to ("https://lh3.googleusercontent.com/jQoBIAS6JjFGpcqQY1M_Mh3AasOvFENCdVRxkgax1a0K6qiq7AgE3MbJ6Jtt-Jndcarvoawmrg66KTny" to R.drawable.art_english),
    "punjabi" to ("https://lh3.googleusercontent.com/k7sgqqcV5VScaMZtTmS8W_tfouLVBpgyJII0epYE2Vjw1-zzhGgUCV51aHxZn6cmZKKJgUfNlIVpZg" to R.drawable.art_punjabi),
    "tamil" to ("https://lh3.googleusercontent.com/wBG4jypwBcEGHd-qSbM2_4B46WPEhlOCjusCOEkxdnsoIC4WLS9LmFARZsE854pB-vAEYlsp4x2yiHE" to R.drawable.art_south),
    "telugu" to ("https://yt3.googleusercontent.com/Jn3s6U5foBczx3HoJuiVN6euF7QRB1b8rsp3lecxZ7EwumQ-27E_iR2uu8fJV0H6cctb74s5nut_dhM" to R.drawable.art_south),
    "kpop" to ("https://lh3.googleusercontent.com/pvJ1n3OBNXcz80KquAr-BY3ZRpp4Vfv8IHBk1SHBkJPF6eGhYJqaO3H5meVIQwb-BTOv0VsckNtPow" to R.drawable.art_kpop),
    "devotional" to ("https://yt3.googleusercontent.com/3_aXOzmvqweQgBaXbFLccZlhXq2-AMo_ZaCjCKnulj8kicdbf1fw-_3thbSD_3ujOY4K3lzz1A" to R.drawable.art_devotional))
@Composable internal fun TongueKeys(on: List<String>, flip: (String) -> Unit) = Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
    tongues.entries.chunked(4).forEach { row -> Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { row.forEach { (k, t) -> val yes = k in on; val gap by animateDpAsState(if (yes) 6.dp else 0.dp, spring(.6f, 500f), label = "face")
        Column(Modifier.weight(1f).tap(role = Role.Checkbox, shape = RoundedCornerShape(18.dp)) { flip(k) }.semantics { selected = yes }.padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.widthIn(max = 74.dp).fillMaxWidth().aspectRatio(1f).padding(1.dp).border(3.dp, if (yes) look.main else Color.Transparent, CircleShape).padding(gap.coerceAtLeast(0.dp))) {
                Pic(faces[k]?.let { it.first + "=w300-h300-p-l90-rj" }, Modifier.fillMaxSize(), CircleShape, 240, faces[k]?.second ?: R.drawable.art_mix); Tick(yes, 24.dp, Modifier.align(Alignment.BottomEnd))
            }
            Spacer(Modifier.height(7.dp)); FitText(t.name, 13.5.sp, Modifier.fillMaxWidth(), if (yes) look.link else look.ink)
        }
    }; repeat(4 - row.size) { Spacer(Modifier.weight(1f)) } } }
}

@Composable internal fun FieldStep(m: Meet, go: () -> Unit) = BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding()) {
    val columns = if (maxWidth < 340.dp || LocalDensity.current.fontScale > 1.15f && maxWidth < 420.dp) 1 else 2
    var text by remember { mutableStateOf("") }; val list = rememberLazyListState(); val typing = typing()
    val found = remember(text) { val want = text.lowercase().split(Regex("[\\s,]+")).filter { it.isNotEmpty() }; Choices.groups.map { g -> g.name to g.fields.filter { f -> val w = f.words.split(' '); want.all { x -> w.any { it.startsWith(x) } } }.map { it.key } }.filter { it.second.isNotEmpty() } }
    val own = "other" in m.who.fields; val focus = LocalFocusManager.current
    // The search stays in sight at the top while its answers change below.
    LaunchedEffect(text) { if (text.isNotEmpty() && list.firstVisibleItemIndex >= 1) list.scrollToItem(1) }
    LaunchedEffect(own) { if (own) { delay(60); list.animateScrollToItem((list.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)) } }
    Column(Modifier.fillMaxSize()) {
        TopRow(m)
        LazyColumn(Modifier.weight(1f).softEnd(), list, PaddingValues(start = 24.dp, end = 24.dp, bottom = 34.dp)) {
            item("title") { Column(Modifier.padding(top = 10.dp, bottom = 16.dp)) { Text("Who do you want to be?", Modifier.semantics { heading() }, style = Type.big); Text("Pick your field. More than one is fine.", Modifier.padding(top = 6.dp), style = Type.body.copy(fontSize = 17.sp), color = look.muted) } }
            item("search") { Field(text, "Doctor, pilot, lawyer…", "Search fields", 40, Type.body.copy(fontSize = 17.sp), Modifier.padding(bottom = 6.dp), look.card, 29.dp, KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search), lead = { Ico(Icons.Find, 22.dp, look.link) }) { text = it } }
            found.forEach { (name, keys) ->
                item("g:$name") { Text(name, Modifier.padding(top = 14.dp, bottom = 9.dp).semantics { heading() }, style = Type.strong, color = look.muted) }
                items(keys.chunked(columns), { "f:" + it.first() }) { row -> Row(Modifier.padding(bottom = 9.dp).height(IntrinsicSize.Max), Arrangement.spacedBy(9.dp)) { row.forEach { k -> FieldKey(k, k in m.who.fields, Modifier.weight(1f).fillMaxHeight()) { m.field(k) } }; repeat(columns - row.size) { Spacer(Modifier.weight(1f)) } } }
            }
            if (found.isEmpty()) item("none") { Text("I don’t have that one yet. Tap “None of these” and tell me about it.", Modifier.padding(top = 14.dp).semantics { liveRegion = LiveRegionMode.Polite }, color = look.muted) }
            item("other") { FieldKey("other", own, Modifier.padding(top = 13.dp).fillMaxWidth(), "None of these") { focus.clearFocus(); if (!own && found.isEmpty() && m.who.other.isNullOrBlank()) m.who = m.who.copy(other = text.trim()); m.field("other") } }
            if (own) item("own") { Column(Modifier.padding(top = 14.dp)) { Text("Tell me in your own words", Modifier.padding(bottom = 8.dp), style = Type.strong); Field(m.who.other.orEmpty(), "I want to…", "Tell me in your own words", 60, Type.body.copy(fontSize = 17.sp), back = look.card, round = 29.dp, keys = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Done)) { m.who = m.who.copy(other = it) } } }
        }
        Box(Modifier.foot(m).padding(horizontal = 24.dp)) { InkKey(m.label, m.good, tall = if (typing) 50.dp else 62.dp, onClick = go) }
    }
}
@Composable private fun FieldKey(k: String, on: Boolean, modifier: Modifier, name: String = Me.allFields[k]?.name ?: k, onClick: () -> Unit) {
    val s = RoundedCornerShape(28.dp); val edge by animateColorAsState(if (on) look.main else look.card, label = "edge"); val f = Me.allFields[k]
    Row(modifier.heightIn(min = 56.dp).tap(role = Role.Checkbox, shape = s, onClick = onClick).semantics { selected = on }.background(look.card).border(2.dp, edge, s).padding(start = 8.dp, end = 11.dp, top = 7.dp, bottom = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        if (on) Box(Modifier.size(38.dp).background(look.main, CircleShape), Alignment.Center) { Ico(Icons.Check, 21.dp, Color.White) } else SymbolDisc(f?.icon ?: "auto_awesome", Color(f?.soft ?: 0xFFE9E6F5), Color(f?.strong ?: 0xFF5B3FC4), 38.dp)
        Spacer(Modifier.width(9.dp)); Text(name, Modifier.weight(1f), style = Type.strong.copy(fontSize = 15.sp, lineHeight = 18.sp), color = if (on) look.link else look.ink)
    }
}
