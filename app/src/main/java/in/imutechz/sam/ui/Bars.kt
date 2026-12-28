package `in`.imutechz.sam.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.geometry.Offset
import androidx.compose.runtime.remember
import androidx.compose.runtime.key
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import `in`.imutechz.sam.core.Me
import `in`.imutechz.sam.play.Player

/** SAM and its mark on the left: tap them. Study, Music and, for female users, PIKU on the right. */
@Composable internal fun TopStrip(path: String) {
    val modes = listOf("home" to "Study", "music" to "Music") + if (Me.she) listOf("piku" to "PIKU") else emptyList()
    val on = when { path == "piku" -> 2; path.startsWith("music") -> 1; else -> 0 }
    Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = Side, vertical = 8.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        // A new song: the swirl turns round once.
        val song = Player.current?.key; val spin = remember { Animatable(0f) }; val first = remember { booleanArrayOf(true) }
        LaunchedEffect(song) { if (first[0]) first[0] = false else { spin.snapTo(0f); if (song != null) { spin.animateTo(720f, tween(1500, easing = FastOutSlowInEasing)); spin.snapTo(0f) } } }
        Box(Modifier.onGloballyPositioned { val r = it.boundsInRoot(); Whirl.from = Offset(r.left + r.height * .5f, r.center.y) }.tap("SAM", shape = RoundedCornerShape(16.dp), onLong = { Whirl.go() }) { Orbit.show() }.padding(vertical = 7.dp)) { Brand(spin = spin) }
        val w = if (modes.size == 3) 68.dp else 76.dp; val x by animateDpAsState(w * on, spring(.8f, 500f), label = "mode")
        Box(Modifier.height(44.dp).clip(RoundedCornerShape(22.dp)).background(look.card).border(1.dp, look.line, RoundedCornerShape(22.dp)).padding(4.dp)) {
            Box(Modifier.offset(x).width(w).fillMaxHeight().background(look.main, RoundedCornerShape(18.dp)))
            Row { modes.forEachIndexed { k, (go, name) -> Box(Modifier.width(w).fillMaxHeight().tap(role = Role.Tab, shape = RoundedCornerShape(18.dp)) { if (k != on) Nav.root(go) }.semantics { selected = k == on }, Alignment.Center) { Text(name, style = Type.strong.copy(fontSize = 14.5.sp), color = if (k == on) Color.White else look.ink, maxLines = 1) } } }
        }
    }
}

private data class Tab(val go: String, val name: String, val icon: ImageVector)
@Composable internal fun BottomBar(path: String) {
    val tabs = if (path.startsWith("music")) listOf(Tab("music", "Home", Icons.Home), Tab("music/search", "Explore", Icons.Find), Tab("music/radio", "Radio", Icons.Radio), Tab("music/library", "Library", Icons.Library), Tab("music/profile", "Profile", Icons.Person))
    else listOfNotNull(Tab("home", "Home", Icons.Home), Tab("careers", "Jobs", Icons.Case).takeIf { Me.wantsJobs }, Tab("courses", "Learn", Icons.Book), Tab("feed", "Feed", Icons.Reel))
    val on = tabs.indexOfFirst { it.go == path }.coerceAtLeast(0)
    BoxWithConstraints(Modifier.fillMaxWidth().shadow(if (look.dark) 0.dp else 14.dp, RoundedCornerShape(30.dp), ambientColor = Color(0x335A45B8), spotColor = Color(0x335A45B8)).height(BarHeight).background(look.card, RoundedCornerShape(30.dp)).border(1.dp, look.line, RoundedCornerShape(30.dp)).padding(5.dp)) {
        val w = maxWidth / tabs.size; val x by animateDpAsState(w * on, spring(.82f, 420f), label = "tab")
        Box(Modifier.offset(x).width(w).fillMaxHeight().background(look.soft2, RoundedCornerShape(25.dp)))
        Row { tabs.forEachIndexed { k, t -> Column(Modifier.width(w).fillMaxHeight().tap(role = Role.Tab, shape = RoundedCornerShape(25.dp)) { Nav.root(t.go) }.semantics { selected = k == on }, Arrangement.Center, Alignment.CenterHorizontally) { Ico(t.icon, 23.dp); Spacer(Modifier.height(2.dp)); Text(t.name, style = Type.small.copy(fontSize = 12.sp, lineHeight = 15.sp), maxLines = 1, overflow = TextOverflow.Clip) } } }
    }
}
