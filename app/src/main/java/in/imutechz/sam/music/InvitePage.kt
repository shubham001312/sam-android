package `in`.imutechz.sam.music

import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import `in`.imutechz.sam.R
import `in`.imutechz.sam.core.Account
import `in`.imutechz.sam.core.Log
import `in`.imutechz.sam.core.Me
import `in`.imutechz.sam.core.Net
import `in`.imutechz.sam.core.SITE
import `in`.imutechz.sam.learn.fromStore
import `in`.imutechz.sam.me.GoogleKey
import `in`.imutechz.sam.me.SetRow
import `in`.imutechz.sam.me.Tone
import `in`.imutechz.sam.me.Calm
import `in`.imutechz.sam.me.Group
import `in`.imutechz.sam.ui.Heading
import `in`.imutechz.sam.ui.Ico
import `in`.imutechz.sam.ui.Icons
import `in`.imutechz.sam.ui.Key
import `in`.imutechz.sam.ui.Nav
import `in`.imutechz.sam.me.Rule
import `in`.imutechz.sam.ui.Side
import `in`.imutechz.sam.ui.Toast
import `in`.imutechz.sam.ui.TopBar
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.bottomRoom
import `in`.imutechz.sam.ui.look
import `in`.imutechz.sam.ui.tap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** The line in Profile, right under the person. */
@Composable internal fun InviteRow() { val n by fromStore("brought") { Perks.friends }
    Column(Modifier.padding(horizontal = Side).padding(top = 14.dp)) { Group { SetRow("community", Tone.app, "Share SAM", when { n >= Perks.LOOK -> "$n friends came by your link"; n > 0 -> "$n of ${Perks.LOOK} friends for the Marigold look"; else -> "Send a card with your name" }) { Nav.go("invite") } } }
}
/** Which card lies ready as a file, and how far the one in the making is. */
private object CardFile { var key by mutableStateOf(""); var part by mutableFloatStateOf(0f); var failed by mutableStateOf(false) }

/** "Share SAM": the card as the friend will see it, its colour, and what friends bring. */
@Composable internal fun InvitePage() {
    val c = LocalContext.current; val person by fromStore("me") { Me.now }; val name = remember(person?.name) { myName() }; val n by fromStore("brought") { Perks.friends }; val user = Account.user; val uid = Pals.circle.me.uid
    var hue by rememberSaveable { androidx.compose.runtime.mutableIntStateOf(0) }
    val card = remember(name, hue, n >= Perks.WIRE) { AppCard(name, hue, n >= Perks.WIRE, ResourcesCompat.getFont(c, R.font.round) ?: Typeface.DEFAULT_BOLD) }
    LaunchedEffect(user?.id, Net.online) { if (user != null && Net.online) Pals.refresh() }
    // The film is made while the person still looks, so that sending is one tap. Another colour begins it anew.
    LaunchedEffect(card.key) { if (CardFile.key == card.key && AppCard.file(c).exists()) return@LaunchedEffect; CardFile.key = ""; CardFile.part = 0f; CardFile.failed = false; delay(500)
        try { withContext(Dispatchers.Default) { val f = AppCard.file(c); f.delete(); AppCard(name, hue, n >= Perks.WIRE, ResourcesCompat.getFont(c, R.font.round) ?: Typeface.DEFAULT_BOLD).film(f, 480) { CardFile.part = it } }; CardFile.key = card.key }
        catch (e: CancellationException) { throw e } catch (e: Exception) { CardFile.failed = true; Log.bad("The card could not be made: ${e.javaClass.simpleName}") } catch (e: OutOfMemoryError) { CardFile.failed = true } }
    var wait by remember { mutableStateOf<String?>(null) }; val apps = remember { chatApps(c) }; val chat = apps.firstOrNull { it.name == "WhatsApp" }; val link = if (user != null && uid.isNotEmpty()) Pals.link() else SITE; val words = "$name listens on SAM, a free music app: songs, live radio, podcasts and lyrics, listening together with friends, and lessons too.\n$link"
    fun send(to: String?) { if (CardFile.failed) return share(c, words.substringBefore('\n'), link); if (CardFile.key == card.key) AppCard.send(c, AppCard.file(c), words, to) else wait = to.orEmpty() }
    LaunchedEffect(CardFile.key, CardFile.failed, wait) { val to = wait ?: return@LaunchedEffect; if (CardFile.failed || CardFile.key == card.key) { wait = null; send(to.ifEmpty { null }) } }
    Column(Modifier.fillMaxSize()) { TopBar("Share SAM")
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 6.dp, bottom = bottomRoom()), horizontalAlignment = Alignment.CenterHorizontally) {
            item("card") { Preview(card, Modifier.padding(horizontal = Side).widthIn(max = 330.dp)) }
            item("hue") { Row(Modifier.padding(top = 12.dp), Arrangement.spacedBy(4.dp)) { skies.forEachIndexed { k, s -> Box(Modifier.size(44.dp).tap("Colour ${k + 1}", role = Role.RadioButton, shape = CircleShape) { hue = k }.semantics { selected = k == hue }.border(2.dp, if (k == hue) look.link else Color.Transparent, CircleShape).padding(6.dp).background(Brush.linearGradient(listOf(s.blush, s.back)), CircleShape)) } } }
            item("send") { Column(Modifier.padding(horizontal = Side).padding(top = 14.dp).widthIn(max = 420.dp), Arrangement.spacedBy(9.dp)) { val busy = wait != null; val part = "Drawing it… ${(CardFile.part * 100).toInt()}%"
                if (chat != null) Key(if (busy && wait!!.isNotEmpty()) part else "Send on WhatsApp", Modifier.fillMaxWidth(), enabled = !busy) { send(chat.pack) }
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) { Key(if (busy && wait!!.isEmpty()) part else if (chat != null) "More" else "Send it", Modifier.weight(1f), quiet = chat != null, icon = Icons.Share, enabled = !busy) { send(null) }
                    Key("Copy link", Modifier.weight(1f), quiet = true, icon = Icons.Copy) { runCatching { c.getSystemService(android.content.ClipboardManager::class.java).setPrimaryClip(android.content.ClipData.newPlainText("SAM", link)) }; Toast.say("Link copied") } } } }
            item("perks") { Column(Modifier.fillMaxWidth()) { Spacer(Modifier.height(14.dp)); Heading("When friends come")
                Group(Modifier.padding(horizontal = Side)) {
                    Perk("At once", "You are friends in SAM, without asking", true, user != null); Rule()
                    Perk("1 friend", "Your wire turns golden, on your card and in your rooms", n >= Perks.WIRE, user != null); Rule()
                    Perk("${Perks.LOOK} friends", "The Marigold look, only for people who bring friends", n >= Perks.LOOK, user != null) }
                Text(if (user != null) "Friends count when they are new to SAM and sign in with your link. ${if (n == 0) "Nobody yet." else if (n == 1) "One so far." else "$n so far."}" else "Sign in first. Your link then carries your name, and SAM can count the friends it brings.", Modifier.padding(horizontal = Side + 4.dp, vertical = 10.dp), style = Type.small, color = look.muted)
                if (user == null) GoogleKey("Continue with Google", Modifier.fillMaxWidth().padding(horizontal = Side)) { if (Net.online) Account.google(c, "invite") else Toast.say("No internet. Connect and try again.") } } }
        }
    }
}
@Composable private fun Perk(name: String, line: String, done: Boolean, on: Boolean) = Row(Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
    Column(Modifier.weight(1f)) { Text(name, style = Type.strong); Text(line, style = Type.small, color = look.muted) }
    Spacer(Modifier.width(10.dp)); if (done && on) Box(Modifier.size(28.dp).background(look.soft2, CircleShape), Alignment.Center) { Ico(Icons.Check, 17.dp, look.link, "Done") }
}
/** The card, moving as the friend will see it. With little movement or a low battery it stands still. */
@Composable private fun Preview(card: AppCard, modifier: Modifier) {
    var t by remember { mutableFloatStateOf(0f) }; var wide by remember { androidx.compose.runtime.mutableIntStateOf(0) }; var shown by remember { mutableStateOf<AppCard?>(null) }; val calm = Calm.on
    LaunchedEffect(card, wide) { if (wide > 0) { withContext(Dispatchers.Default) { card.prepare(wide) }; shown = card } }
    LaunchedEffect(calm, shown != null) { if (calm || shown == null) { t = 0f; return@LaunchedEffect }; val from = withFrameNanos { it }; while (true) withFrameNanos { t = ((it - from) / 1e9 % AppCard.LONG).toFloat() } }
    Canvas(modifier.fillMaxWidth().aspectRatio(100 / AppCard.HIGH).onSizeChanged { wide = it.width }.clip(RoundedCornerShape(24.dp)).background(skies[card.hue].back).semantics { contentDescription = "Your card: ${card.name} listens on SAM, a free music app" }) { shown?.takeIf { it.ready(size.width.toInt()) }?.run { draw(t) } }
}
