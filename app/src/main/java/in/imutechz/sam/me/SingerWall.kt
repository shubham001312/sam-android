package `in`.imutechz.sam.me

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import `in`.imutechz.sam.core.Item
import `in`.imutechz.sam.core.Net
import `in`.imutechz.sam.core.sized
import `in`.imutechz.sam.music.Wall
import `in`.imutechz.sam.music.columns
import `in`.imutechz.sam.ui.Ghost
import `in`.imutechz.sam.ui.Ico
import `in`.imutechz.sam.ui.Icons
import `in`.imutechz.sam.ui.Quiet
import `in`.imutechz.sam.ui.Side
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.breakable
import `in`.imutechz.sam.ui.look
import `in`.imutechz.sam.ui.tap
import kotlinx.coroutines.delay

/**
 * Singers' faces to tap, with a search above for whoever is missing. Used by the welcome step and by the page behind "Singers you like".
 * [head] scrolls away with the faces, [foot] is the small line at the very end.
 */
@Composable internal fun SingerWall(w: Wall, modifier: Modifier = Modifier, tapped: Item? = null, foot: (@Composable () -> Unit)? = null, head: @Composable () -> Unit) = Column(modifier) {
    var text by remember { mutableStateOf("") }; var found by remember { mutableStateOf<List<Item>?>(null) }; var none by remember { mutableStateOf(false) }; var failed by remember { mutableStateOf(false) }; var tries by remember { mutableIntStateOf(0) }
    val focus = LocalFocusManager.current; val grid = rememberLazyGridState(); val asks = text.trim().length > 1; val n = columns(96); val full: androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope.() -> GridItemSpan = { GridItemSpan(maxLineSpan) }
    LaunchedEffect(w) { w.open(tapped) }
    LaunchedEffect(text, tries, Net.online) {
        if (!asks) { found = null; none = false; failed = false; return@LaunchedEffect }
        // The answers for the letters before stay until the new ones are here.
        delay(300); val l = w.find(text.trim()); failed = l == null; none = l?.isEmpty() == true; found = l; grid.requestScrollToItem(0)
    }
    Field(text, "Search a singer", "Search a singer", 60, Type.body, Modifier.padding(horizontal = Side).padding(bottom = 8.dp), look.card, 19.dp, KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search), lead = { Ico(Icons.Find, 20.dp, look.muted) }) { text = it; grid.requestScrollToItem(0) }
    val list = if (asks) found else w.shown
    LazyVerticalGrid(GridCells.Fixed(n), Modifier.fillMaxSize(), grid, PaddingValues(start = Side, end = Side, bottom = 22.dp), horizontalArrangement = Arrangement.spacedBy(13.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (!asks) item("head", full, "head") { head() }
        if (asks && none) item("none", full, "none") { Quiet("Nobody found", "Try another spelling, or only the first name.", icon = Icons.Find) }
        else if (asks && failed) item("failed", full, "none") {
            // Grey faces at once, so the tap is seen to do something.
            Quiet(if (Net.online) "Couldn’t search now" else "No internet", if (Net.online) "Try again in a moment." else "The search needs internet. You can still choose from the faces on this page.", icon = Icons.Find, key = "Try again") { failed = false; found = null; tries++ }
        } else if (list == null) items(n * 4, { "ghost$it" }, contentType = { "wait" }) { GhostFace() }
        else items(list, { it.id }, contentType = { if (it.t == "wait") "wait" else "face" }) { x ->
            if (x.t == "wait") GhostFace(Modifier.animateItem()) else Face(x, w, Modifier.animateItem()) { w.flip(x, asks); if (asks && w.has(x)) { text = ""; focus.clearFocus(); grid.requestScrollToItem(0) } }
        }
        if (foot != null && !asks) item("foot", full, "foot") { foot() }
    }
}
/** As high as a real one with any text size, so nothing jumps when the singer comes. */
@Composable private fun GhostFace(modifier: Modifier = Modifier) = Column(modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) { Ghost(Modifier.fillMaxWidth().aspectRatio(1f), CircleShape); Box(Modifier.fillMaxWidth().padding(top = 7.dp), Alignment.TopCenter) { Text("", style = FaceName, minLines = 2); Ghost(Modifier.padding(top = 4.dp).fillMaxWidth(.66f).height(12.dp)) } }

private val FaceName = Type.small.copy(fontWeight = Type.strong.fontWeight)
@Composable private fun Face(x: Item, w: Wall, modifier: Modifier, onTap: () -> Unit) {
    // Only the tapped face is made again, not the whole wall.
    val on by remember(x.id, w) { derivedStateOf { w.has(x) } }; val gap by animateDpAsState(if (on) 6.dp else 0.dp, spring(.6f, 500f), label = "face")
    Column(modifier.fillMaxWidth().tap(role = Role.Checkbox, shape = RoundedCornerShape(20.dp), onClick = onTap).semantics { selected = on }.padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f).border(3.dp, if (on) look.main else Color.Transparent, CircleShape).padding(gap.coerceAtLeast(0.dp))) { Portrait(x, Modifier.fillMaxSize()); Tick(on, 28.dp, Modifier.align(Alignment.BottomEnd)) }
        Text(x.title.breakable(), Modifier.padding(top = 7.dp), style = FaceName, color = if (on) look.link else look.ink, textAlign = TextAlign.Center, maxLines = 2, minLines = 2, overflow = TextOverflow.Ellipsis)
    }
}
/** A singer's picture, round. Until it is there, and without internet, the first letters of the name stand in its place. */
@Composable internal fun Portrait(x: Item, modifier: Modifier = Modifier) = Box(modifier.clip(CircleShape).background(look.soft2), Alignment.Center) {
    Text(remember(x.title) { x.title.split(' ', '-', '.').filter { it.isNotEmpty() }.take(2).joinToString("") { it.take(1) }.uppercase() }, Modifier.clearAndSetSemantics {}, style = Type.title, color = look.link, maxLines = 1)
    if (x.art.isNotEmpty()) AsyncImage(remember(x.art) { sized(x.art, 300) }, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
}
