package `in`.imutechz.sam.me

import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import `in`.imutechz.sam.core.Store
import `in`.imutechz.sam.learn.fromStore
import `in`.imutechz.sam.start
import `in`.imutechz.sam.ui.Flow
import `in`.imutechz.sam.play.LineChoice
import `in`.imutechz.sam.ui.Heading
import `in`.imutechz.sam.ui.Icons
import `in`.imutechz.sam.ui.Ico
import `in`.imutechz.sam.ui.Look
import `in`.imutechz.sam.ui.Nav
import `in`.imutechz.sam.ui.Side
import `in`.imutechz.sam.ui.Spot
import `in`.imutechz.sam.ui.TopBar
import `in`.imutechz.sam.ui.bottomRoom
import `in`.imutechz.sam.ui.look
import `in`.imutechz.sam.ui.spot
import `in`.imutechz.sam.ui.tap
import `in`.imutechz.sam.ui.tints
import `in`.imutechz.sam.ui.worlds
import `in`.imutechz.sam.music.Perks

private val plains = listOf("light" to "Light", "dark" to "Dark", "phone" to "Auto")

/** The theme: Light, Dark and Auto with their main colour, then the fifteen whole looks. */
@Composable fun LooksPage() = Column(Modifier.fillMaxSize()) {
    TopBar("Theme")
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 6.dp, bottom = bottomRoom())) {
        item("plain") { Group(Modifier.padding(horizontal = Side)) { Column(Modifier.padding(15.dp)) { Tiles(plains); Tints() } } }
        item("line") { Column { Spacer(Modifier.height(12.dp)); Heading("Song line in the player"); Column(Modifier.padding(horizontal = Side)) { LineChoice() } } }
        item("worlds") { Column { Spacer(Modifier.height(12.dp)); Heading("More looks"); Group(Modifier.padding(horizontal = Side)) { Column(Modifier.padding(15.dp)) { Tiles(worlds.map { it.key to it.value.name }) } } } }
    }
}
/** The line in Profile. Its disc is a small piece of the look in use. */
@Composable internal fun ThemeRow() {
    val now by fromStore("look") { Store["look"] ?: "light" }; val tint by fromStore("tint") { Store["tint"] ?: "purple" }; val w = worlds[now]
    SetLine("Theme", w?.name ?: listOfNotNull(plains.firstOrNull { it.first == now }?.second ?: "Light", tints[tint]?.first).joinToString(", "), onClick = { Nav.go("theme") }) {
        Box(Modifier.size(42.dp).clip(CircleShape).drawBehind { if (w != null) world(w) else plainLook(now) }.border(1.dp, look.line, CircleShape))
    }
}

@Composable private fun Tiles(all: List<Pair<String, String>>) {
    val now by fromStore("look") { Store["look"] ?: "light" }
    // Two rows at once, the others one by one when the page stands: fifteen together held it still while it opened. On a tall screen all are seen at once.
    val rows = remember(all) { all.chunked(3) }; val tall = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp > 1000; var many by rememberSaveable { mutableIntStateOf(if (tall) rows.size else 2) }
    LaunchedEffect(rows.size) { if (many < rows.size) { kotlinx.coroutines.delay(280); while (many < rows.size) { withFrameNanos { }; many++ } } }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { rows.take(many).forEach { row -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { row.forEach { (k, name) -> LookTile(k, name, now == k, Modifier.weight(1f)) } } } }
}
/** The main colour, only for Light, Dark and Auto: a whole look brings its own. */
@Composable private fun Tints() {
    val c = LocalContext.current; val now by fromStore("look") { Store["look"] ?: "light" }
    AnimatedVisibility(now !in worlds) {
        val tint by fromStore("tint") { Store["tint"] ?: "purple" }
        Row(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 2.dp), Arrangement.SpaceBetween) { listOf("purple", "blue", "pink", "green", "orange").mapNotNull { k -> tints[k]?.let { k to it } }.forEach { (k, t) -> val on = tint == k; val spot = remember { Spot() }
            Box(Modifier.spot(spot).size(54.dp).tap("${t.first} main colour", role = Role.RadioButton, shape = CircleShape) { if (!on) Flow.over(c.start(), spot.at) { Store["tint"] = k } }.semantics { selected = on }.border(3.dp, if (on) t.second else Color.Transparent, CircleShape).padding(6.dp).background(t.second, CircleShape), Alignment.Center) { if (on) Ico(Icons.Check, 19.dp, Color.White) }
        } }
    }
}
@Composable private fun LookTile(k: String, name: String, on: Boolean, modifier: Modifier) {
    val s = RoundedCornerShape(20.dp); val w = worlds[k]; val edge = look.line; val c = LocalContext.current; val spot = remember { Spot() }; val mine by fromStore("brought") { Perks.has(k) }
    Column(modifier.spot(spot).tap(role = Role.RadioButton, shape = s) { if (!mine) Nav.go("invite") else if (!on) Flow.over(c.start(), spot.at) { Store["look"] = k } }.semantics { selected = on }.background(look.soft).border(2.dp, if (on) look.link else Color.Transparent, s).padding(start = 8.dp, end = 8.dp, top = 9.dp, bottom = 10.dp), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().height(74.dp).clip(RoundedCornerShape(13.dp)).drawBehind { if (w != null) world(w) else plainLook(k) }.then(if (w == null) Modifier.border(1.dp, edge, RoundedCornerShape(13.dp)) else Modifier))
        FitText(if (mine) name else "For 3 friends", 13.5.sp, Modifier.fillMaxWidth())
    }
}
/** Five overlapping pills in the look's own colours. */
private fun DrawScope.world(w: Look) {
    drawRect(Brush.verticalGradient(listOf(w.page, w.end))); val r = CornerRadius(12.dp.toPx()); val box = Size(size.width * .56f, 24.dp.toPx())
    w.pills.forEachIndexed { n, c -> val at = Offset(size.width * .22f, (9 + 9 * n).dp.toPx()); drawRoundRect(Color(0x12000000), at - Offset(0f, 2.dp.toPx()), box, r); drawRoundRect(c, at, box, r) }
}
private fun DrawScope.plainLook(k: String) {
    val light = Color(0xFFEAF1FB); val dark = Color(0xFF121116)
    if (k == "phone") { drawRect(light, size = Size(size.width / 2, size.height)); drawRect(dark, Offset(size.width / 2, 0f), Size(size.width / 2, size.height)); return }
    drawRect(if (k == "dark") dark else light); val r = CornerRadius(2.dp.toPx())
    drawRoundRect(if (k == "dark") Color(0xFFF4F2FA) else Color.White, Offset(11.dp.toPx(), 16.dp.toPx()), Size(size.width * .55f, 11.dp.toPx()), r)
    drawRoundRect(if (k == "dark") Color(0xFF4A4656) else Color(0xFFCFD6E6), Offset(11.dp.toPx(), 37.dp.toPx()), Size(size.width * .72f, 8.dp.toPx()), r)
}
