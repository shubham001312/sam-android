package `in`.imutechz.sam.music

import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import `in`.imutechz.sam.core.Account
import `in`.imutechz.sam.core.Net
import `in`.imutechz.sam.me.Allow
import `in`.imutechz.sam.me.GoogleKey
import `in`.imutechz.sam.me.SetSwitch
import `in`.imutechz.sam.start
import `in`.imutechz.sam.ui.Ico
import `in`.imutechz.sam.ui.Icons
import `in`.imutechz.sam.ui.Key
import `in`.imutechz.sam.ui.Nav
import `in`.imutechz.sam.ui.Option
import `in`.imutechz.sam.ui.RoundKey
import `in`.imutechz.sam.ui.Sheet
import `in`.imutechz.sam.ui.Toast
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.look
import `in`.imutechz.sam.ui.tap
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Somebody's small face. The same name has the same face on every phone. */
@Composable internal fun PalFace(name: String, size: Dp = 48.dp, sad: Boolean = false) { val w = remember(name) { dress(listOf(name))[0] }; Canvas(Modifier.size(size)) { person(Offset(this.size.width / 2, this.size.height * .56f), this.size.width * .36f, w, null, Feel(sad = if (sad) 1f else 0f), 0f, 0) } }
@Composable private fun Small(text: String, main: Boolean = false, label: String = text, onClick: () -> Unit) = Box(Modifier.heightIn(min = 44.dp).tap(label, shape = RoundedCornerShape(22.dp), onClick = onClick).background(if (main) look.main else look.soft).padding(horizontal = 17.dp, vertical = 9.dp), Alignment.Center) { Text(text, style = Type.strong, color = if (main) Color.White else look.ink, maxLines = 1) }
@Composable private fun Who(p: Pal, sub: String?, onClick: (() -> Unit)? = null, end: @Composable () -> Unit) = Row(Modifier.fillMaxWidth().then(if (onClick != null) Modifier.tap(shape = RoundedCornerShape(18.dp), onClick = onClick) else Modifier).heightIn(min = 62.dp).padding(horizontal = 4.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
    PalFace(p.name); Spacer(Modifier.width(11.dp)); Column(Modifier.weight(1f)) { Text(p.name, style = Type.strong, maxLines = 1, overflow = TextOverflow.Ellipsis); if (sub != null) Text(sub, style = Type.small, color = look.muted, maxLines = 1, overflow = TextOverflow.Ellipsis) }; Spacer(Modifier.width(8.dp)); end() }
/** Somebody wants something from me now. */
@Composable private fun Call(p: Pal, words: String, yes: String, no: String?, onNo: () -> Unit, onYes: () -> Unit) = Column(Modifier.fillMaxWidth().padding(bottom = 10.dp).background(look.card, RoundedCornerShape(24.dp)).border(1.dp, look.line, RoundedCornerShape(24.dp)).padding(14.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically) { PalFace(p.name, 54.dp); Spacer(Modifier.width(12.dp)); Text(words, Modifier.weight(1f), style = Type.strong) }; Spacer(Modifier.height(11.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { if (no != null) Key(no, Modifier.weight(1f), quiet = true, onClick = onNo); Key(yes, Modifier.weight(1f), onClick = onYes) } }

/** On top of the page: friends who call me into their room, who want into mine, and people who want to be friends. */
@Composable internal fun PalCalls() = Column(Modifier.fillMaxWidth().animateContentSize()) {
    val user = Account.user ?: return@Column; val l = Pals.circle
    // Looks again now and then while the page is open, and more often while a friend is asked to open the door.
    val life = LocalLifecycleOwner.current.lifecycle; LaunchedEffect(user.id, Net.online, life) { life.repeatOnLifecycle(Lifecycle.State.STARTED) { while (true) { Pals.refresh(); delay(if (Pals.waits) 4000 else 25_000) } } }
    for (p in l.calls) if (p.code.isEmpty()) Call(p, "${p.first} wants to listen with you", "Let in", null, {}) { Pals.call(p.uid, p.first) } else if (p.code != Room.code) Call(p, "${p.first} saved you an earphone", "Join", null, {}) { Pals.enter(p.code) }
    for (p in l.asks) Call(p, "${p.name} wants to be your friend", "Yes", "No", { Pals.no(p) }) { Pals.yes(p) }
}

/** Friends on the page "With friends": whom I have, and how to find more. */
@Composable internal fun PalsPart() = Column(Modifier.fillMaxWidth().animateContentSize()) {
    val c = LocalContext.current; val user = Account.user; val l = Pals.circle; val scope = rememberCoroutineScope()
    Text("Friends", style = Type.head); Spacer(Modifier.height(4.dp))
    if (user == null) {
        Text("Sign in, then you can find your friends and call them into a room with one tap.", color = look.muted); Spacer(Modifier.height(14.dp))
        LaunchedEffect(Unit) { Account.ready(c) }; GoogleKey("Continue with Google", Modifier.fillMaxWidth()) { if (Net.online) Account.google(c, "me") else Toast.say("No internet. Connect and try again.") }; return@Column
    }
    // The easy way first: one link, and nobody has to search or answer.
    Text(if (l.friends.isEmpty()) "Send your link. Whoever opens it in SAM is your friend at once." else "Tap Invite, and they are one tap away from your song.", color = look.muted); Spacer(Modifier.height(12.dp))
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) { Key("Send my friend link", Modifier.weight(1f), quiet = l.friends.isNotEmpty(), icon = Icons.Share, back = if (l.friends.isEmpty()) look.main else look.card, enabled = l.me.uid.isNotEmpty()) { share(c, "Be my friend in SAM, then we can listen together", Pals.link()) }; RoundKey(Icons.Dots, "More about my link", enabled = l.me.uid.isNotEmpty(), tint = look.muted) { linkMenu(c) } }
    Spacer(Modifier.height(8.dp))
    var q by rememberSaveable { mutableStateOf("") }; var found by remember { mutableStateOf<List<Pal>?>(null) }; var asking by remember { mutableStateOf(false) }
    LaunchedEffect(q) { val t = q.trim(); if (t.length < 2) { found = null; asking = false; return@LaunchedEffect }; asking = true; delay(320); found = Pals.find(t) ?: found; asking = false }
    Spacer(Modifier.height(8.dp)); Row(Modifier.fillMaxWidth().heightIn(min = 54.dp).background(look.card, RoundedCornerShape(27.dp)).border(1.dp, look.line, RoundedCornerShape(27.dp)).padding(start = 18.dp, end = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Ico(Icons.Find, 21.dp, look.muted); Spacer(Modifier.width(11.dp))
        BasicTextField(q, { q = it.take(40) }, Modifier.weight(1f).semantics { contentDescription = "Find people by name or SAM ID" }, textStyle = Type.body.copy(color = look.ink), singleLine = true, cursorBrush = SolidColor(look.link), keyboardOptions = KeyboardOptions(KeyboardCapitalization.Words, autoCorrectEnabled = false, imeAction = ImeAction.Search)) { field -> Box(contentAlignment = Alignment.CenterStart) { if (q.isEmpty()) Text("Name or SAM ID", color = look.muted, maxLines = 1); field() } }
        if (q.isNotEmpty()) RoundKey(Icons.Close, "Clear", icon = 18.dp) { q = "" }
    }
    val hits = found
    if (q.trim().length >= 2) { Spacer(Modifier.height(6.dp))
        if (hits == null) Text(if (asking) "Looking…" else "Couldn’t look just now. Try again in a moment.", Modifier.padding(horizontal = 4.dp, vertical = 10.dp), color = look.muted)
        else if (hits.isEmpty()) { if (!asking) Text("Nobody found. Send your link instead: whoever opens it is your friend at once.", Modifier.padding(horizontal = 4.dp, vertical = 10.dp), color = look.muted) }
        else for (p in hits) { val s = if (l.friends.any { it.uid == p.uid }) "yes" else if (l.asks.any { it.uid == p.uid }) "got" else if (p.s == "got" || p.s == "yes") "" else p.s; Who(p, p.uid) { when (s) { "yes" -> Small("Invite", label = "Invite ${p.name}") { Pals.call(p.uid, p.first) }; "got" -> Small("Yes", true, "Be friends with ${p.name}") { Pals.yes(p) }; "sent" -> Text("Asked", Modifier.padding(end = 12.dp), color = look.muted)
            else -> Small("Add", true, "Ask ${p.name} to be friends") { scope.launch { if (Pals.befriend(p)) found = found?.map { if (it.uid == p.uid) it.copy(s = "sent") else it } } } } } }
    } else {
        if (l.friends.isNotEmpty()) Spacer(Modifier.height(8.dp))
        for (p in l.friends) Who(p, null, { palMenu(p) }) { Small("Invite", label = "Invite ${p.name} to listen with you") { Pals.call(p.uid, p.first) } }
        if (l.sent > 0) Text(if (l.sent == 1) "One friend still has to answer." else "${l.sent} friends still have to answer.", Modifier.padding(horizontal = 4.dp, vertical = 8.dp), style = Type.small, color = look.muted)
    }
    Spacer(Modifier.height(4.dp))
    var notes by remember { mutableStateOf(Allow.notes(c)) }
    if (!notes) { Spacer(Modifier.height(10.dp)); Key("Tell me when friends call", Modifier.fillMaxWidth(), quiet = true, icon = Icons.Bell, back = look.card) { scope.launch { c.start()?.let { notes = it.allowNotes(); if (!notes) Toast.say("Allow notifications for SAM in your phone’s settings.") } } } }
    Spacer(Modifier.height(8.dp)); if (l.me.uid.isNotEmpty()) SetSwitch("users", 0xFF6099D3, "Friends can find me", if (l.me.open) "By the name “${l.me.name}”. They see only that and your SAM ID." else "Off: only your link and your SAM ID lead to you.", l.me.open) { Pals.open(it) }
}
private fun linkMenu(c: android.content.Context) = Sheet.open {
    Text("Your friend link", style = Type.title); Spacer(Modifier.height(4.dp)); Text("Give it only to people you want as friends. Your SAM ID is ${Pals.circle.me.uid}.", color = look.muted); Spacer(Modifier.height(8.dp))
    Option(Icons.Share, "Send it") { share(c, "Be my friend in SAM, then we can listen together", Pals.link()) }
    Option(Icons.Person, "Send it on a card with your name") { Nav.go("invite") }
    Option(Icons.Copy, "Copy it") { c.getSystemService(android.content.ClipboardManager::class.java).setPrimaryClip(android.content.ClipData.newPlainText("SAM", Pals.link())); Toast.say("Link copied") }
    Option(Icons.Repeat, "Make a new link", close = false) { sure("Make a new link?", "The old one stops making friends. Your friends stay your friends.", "New link") { Pals.newLink() } }
}
private fun palMenu(p: Pal) = Sheet.open {
    Row(verticalAlignment = Alignment.CenterVertically) { PalFace(p.name, 56.dp); Spacer(Modifier.width(12.dp)); Column { Text(p.name, style = Type.title, maxLines = 2, overflow = TextOverflow.Ellipsis); Text(p.uid, style = Type.small, color = look.muted) } }; Spacer(Modifier.height(8.dp))
    Option(Icons.Music, "Invite to my room") { Pals.call(p.uid, p.first) }
    Option(Icons.Person, "Ask to join ${p.first}") { Pals.knock(p) }
    Option(Icons.Bin, "Remove friend", close = false) { sure("Remove ${p.name}?", "You won’t get calls from each other any more. ${p.first} isn’t told.", "Remove") { Pals.drop(p) } }
}
