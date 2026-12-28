package `in`.imutechz.sam.me

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import coil3.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import `in`.imutechz.sam.BuildConfig
import `in`.imutechz.sam.chat.copyText
import `in`.imutechz.sam.core.Account
import `in`.imutechz.sam.core.Me
import `in`.imutechz.sam.core.Net
import `in`.imutechz.sam.core.Store
import `in`.imutechz.sam.core.Uid
import `in`.imutechz.sam.core.Update
import `in`.imutechz.sam.core.main
import `in`.imutechz.sam.feed.Taste
import `in`.imutechz.sam.feed.Videos
import `in`.imutechz.sam.music.Lists
import `in`.imutechz.sam.learn.fromStore
import `in`.imutechz.sam.music.Saved
import `in`.imutechz.sam.music.InviteRow
import `in`.imutechz.sam.play.Player
import `in`.imutechz.sam.play.minutesTo
import `in`.imutechz.sam.play.sleepMenu
import `in`.imutechz.sam.start
import `in`.imutechz.sam.ui.Ico
import `in`.imutechz.sam.ui.Icons
import `in`.imutechz.sam.ui.Key
import `in`.imutechz.sam.ui.Look
import `in`.imutechz.sam.ui.Nav
import `in`.imutechz.sam.ui.Panel
import `in`.imutechz.sam.ui.Sheet
import `in`.imutechz.sam.ui.Side
import `in`.imutechz.sam.ui.Sketch
import `in`.imutechz.sam.ui.Toast
import `in`.imutechz.sam.ui.TopBar
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.UpdateCard
import `in`.imutechz.sam.ui.bottomRoom
import `in`.imutechz.sam.ui.look
import `in`.imutechz.sam.ui.tap

/**
 * Profile and settings are one page: Music's last tab, and the page behind the gear on the study side ([inMusic] false).
 * It stays short: the looks, the storage and everything about data have their own pages behind one line each.
 */
@Composable fun ProfilePage(inMusic: Boolean) {
    val person by fromStore("me") { Me.now }; if (person == null) return
    Column(Modifier.fillMaxSize()) {
        if (!inMusic) TopBar("Settings")
        LazyColumn(Modifier.fillMaxSize(), rememberLazyListState(), PaddingValues(top = 6.dp, bottom = bottomRoom())) {
            item("me") { PersonCard() }
            item("invite") { InviteRow() }
            if (inMusic) item("places") { Places() }
            part("Look and battery") {
                val calm by remember { derivedStateOf { Calm.on } }
                ThemeRow(); Rule()
                SetSwitch("gear", Tone.app, "Battery saver", "Less movement. Comes on by itself when the battery is low", calm, Calm::set)
            }
            part("Music") { MusicPart() }
            part("Shorts and videos") {
                if (Taste.connected) { SetRow("star", Tone.feed, "Your YouTube", Taste.line) { Nav.go("youtube/file") }; Rule() }
                val older by fromStore("reviewFeed") { Store["reviewFeed"] != "off" }
                SetSwitch("inbox", Tone.feed, "Never run out", "Older videos again when the new ones end", older) { Store["reviewFeed"] = if (it) "on" else "off" }; Rule()
                SetRow("saved", Tone.feed, "Saved", "Videos, notes and reminders") { Nav.go("saves") }
            }
            part("Notifications") { Alerts() }
            part("Storage and privacy") {
                StorageRow(); Rule()
                SetRow("shield", Tone.lock, "Your data", if (Account.user != null) "Where it is kept, reports, delete" else "Where it is kept, reports, erase") { Nav.go("mydata") }
            }
            part("Help and about") { HelpPart() }
            item("by") { MadeBy() }
        }
    }
}

@Composable private fun PersonCard() {
    val c = LocalContext.current; val person by fromStore("me") { Me.now }; val me = person ?: return; val user = Account.user
    Panel(Modifier.padding(horizontal = Side)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // The mark waits under the photo, so there is always a face.
            Box(Modifier.size(70.dp).clip(CircleShape).background(look.soft), Alignment.Center) { Cloud(54.dp, happy = me.name.isNotEmpty(), floats = false); user?.pic?.takeIf { it.startsWith("https://") }?.let { AsyncImage(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) } }
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text(me.name.ifBlank { user?.name?.ifBlank { null } ?: "You" }, Modifier.semantics { heading() }, style = Type.title, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(if (user == null) "Not signed in" else user.email.ifBlank { "Signed in" }, Modifier.padding(top = 2.dp), style = Type.small, color = look.muted)
                LaunchedEffect(user) { if (user == null) Uid.guest() }
                Uid.shown?.let { id -> Row(Modifier.heightIn(min = 34.dp).tap("Copy your ID", shape = RoundedCornerShape(10.dp)) { if (copyText(c, id)) Toast.say("Your ID is copied") }, Arrangement.spacedBy(6.dp), Alignment.CenterVertically) { FitText("ID $id", Type.small.fontSize, Modifier.weight(1f, false), look.link, Type.small); Ico(Icons.Copy, 14.dp, look.link) } }
            }
            if (user == null) Box(Modifier.heightIn(min = 44.dp).tap(shape = RoundedCornerShape(14.dp)) { Nav.go("welcome/0") }.padding(horizontal = 10.dp), Alignment.Center) { Text("Edit", style = Type.strong) }
        }
        if (user == null) Text("Sign in, and your music and courses come back on any phone.", Modifier.padding(top = 12.dp), style = Type.small, color = look.muted)
        Spacer(Modifier.height(14.dp))
        if (user == null) LaunchedEffect(Unit) { kotlinx.coroutines.delay(900); kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { Account.ready(c) } }
        if (user == null) GoogleKey("Continue with Google", Modifier.fillMaxWidth()) { if (Net.online) Account.google(c, "me") else Toast.say("No internet. Connect and try again.") }
        else Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Key("Edit", Modifier.weight(1f), quiet = true) { Nav.go("welcome/0") }; Key("Sign out", Modifier.weight(1f), quiet = true) {
            askFirst("Sign out?", "SAM goes back to its first page. Your music, courses, notes and everything else are put away on this phone and come back when you sign in again. Until then your reminders don’t ring.", "Sign out") {
                Account.signOutHome(c.applicationContext) { Sheet.close(); Videos.fresh(); Meet.again(); Nav.root("welcome") }
            }
        } }
    }
}
@Composable private fun Places() { val she by fromStore("me") { Me.she }; Row(Modifier.padding(horizontal = Side).padding(top = 14.dp), Arrangement.spacedBy(10.dp)) {
    (listOf(Triple("learn", "Study", "home"), Triple("inbox", "Shorts", "feed")) + (if (she) listOf(Triple("drop", "PIKU", "piku")) else emptyList()) + Triple("bell", "Reminders", "alerts")).forEach { (mark, name, go) ->
        Column(Modifier.weight(1f).tap(shape = RoundedCornerShape(22.dp)) { Nav.go(go) }.background(look.card).border(1.dp, look.line, RoundedCornerShape(22.dp)).padding(horizontal = 5.dp, vertical = 13.dp), Arrangement.spacedBy(7.dp), Alignment.CenterHorizontally) { Sketch(mark, 38.dp)
            // Every name gets the same height, so a long one that is written smaller doesn't make its box smaller.
            Box(Modifier.height(with(LocalDensity.current) { 14.sp.toDp() } * 1.3f), Alignment.Center) { FitText(name, 14.sp) } }
    }
} }

// ---- Music
/** The question is only there while the phone may still close SAM's music. */
@Composable private fun MusicPart() {
    val c = LocalContext.current; var free by remember { mutableStateOf(Allow.stay(c)) }; LifecycleResumeEffect(Unit) { free = Allow.stay(c); onPauseOrDispose {} }
    val stars by fromStore("keptMusic") { Lists.follows.size }
    SetRow("star", Tone.music, "Singers you like", if (stars == 0) "Tap a few, and the songs become yours" else "You follow $stars. Your songs start from them") { Nav.go("youtube") }; Rule()
    SleepRow(); Rule(); SetRow("music", Tone.music, "Sound and playback", "Equaliser, languages, radio, backup") { Nav.go("music/sound") }
    if (!free) { Rule(); SetRow("rocket", Tone.music, "Music stops by itself?", "Let SAM play when the screen is off") { Nav.go("allow") } }
}
@Composable private fun SleepRow() {
    val at = Player.sleepAt; val left by produceState(0L, at) { while (at > 0) { value = minutesTo(at, System.currentTimeMillis()); delay(10_000) } }
    SetLine("Sleep timer", when { at > 0 -> if (left > 0) "Music stops in $left min" else "On"; at < 0 -> "Music stops after this song"; else -> "Fall asleep, the music stops by itself" }, onClick = { if (Player.current == null) Toast.say("Play something first, then set the timer.") else sleepMenu() }) {
        Box(Modifier.size(42.dp).background(Color(Tone.music), CircleShape), Alignment.Center) { Ico(Icons.Moon, 23.dp, Color(0xFF1C1915)) }
    }
}

// ---- Notifications
private fun noteSettings(c: Context) { runCatching { c.startActivity((if (android.os.Build.VERSION.SDK_INT >= 26) Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, c.packageName) else Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", c.packageName, null))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
/** True when messages may come in. Asks the phone first, and says where to look when it says no. */
private suspend fun letIn(c: Context): Boolean {
    if (c.start()?.allowNotes() == true && NotificationManagerCompat.from(c).areNotificationsEnabled()) return true
    Sheet.open { Text("Notifications are off for SAM", style = Type.title); Spacer(Modifier.height(8.dp)); Text("Your phone blocks them. Turn them on in the phone’s settings, then look at this switch again.", color = look.muted); Spacer(Modifier.height(20.dp)); Key("Open settings", Modifier.fillMaxWidth()) { Sheet.close(); noteSettings(c) } }
    return false
}
@Composable private fun Alerts() {
    val c = LocalContext.current; val phoneSays = { NotificationManagerCompat.from(c).areNotificationsEnabled() }
    var phone by remember { mutableStateOf(phoneSays()) }; var wanted by rememberSaveable { mutableStateOf(false) }
    // The person may have changed it in the phone's settings meanwhile.
    LifecycleResumeEffect(Unit) { phone = phoneSays(); if (wanted && phone) { wanted = false; Store["allow"] = "yes" }; onPauseOrDispose {} }
    val allow by fromStore("allow") { Store["allow"] == "yes" }; val jobs by fromStore("jobNotes") { Store["jobNotes"] != "off" }
    SetSwitch("bell", Tone.bell, "Reminder alerts", "They ring even when SAM is closed", allow && phone) { want -> main.launch {
        val may = want && letIn(c); phone = phoneSays(); Store["allow"] = if (may) "yes" else "no"; wanted = want && !may
        if (!want || may) Toast.say(if (may) "Alerts are on" else "Alerts are off")
    } }; Rule()
    // Written anew each time, so who follows it hears of it also when only the phone's permission changed. It stays wished for while the phone blocks everything, so it comes on together with the phone's own switch.
    SetSwitch("business", Tone.bell, "Job notices", "Only for the jobs you saved or want", jobs && phone) { want -> main.launch {
        if (!want) { Store["jobNotes"] = "off"; Toast.say("Job notices are off") } else { val may = letIn(c); phone = phoneSays(); Store["jobNotes"] = null; Store["jobNotes"] = "on"; if (may) Toast.say("Job notices are on") }
    } }; Rule()
    SetRow("inbox", Tone.bell, "News from SAM", if (phone) "On. Change it in your phone’s settings" else "Off. Tap to let messages in", { Ico(Icons.Out, 19.dp, look.muted) }) { main.launch {
        if (phone || c.start()?.allowNotes() != true || !phoneSays()) noteSettings(c) else { phone = true; Toast.say("News from SAM is on") }
    } }
    if (Awake.strict) { Rule(); SetRow("rocket", Tone.bell, "Messages come late?", "Switch on Autostart for SAM", { Ico(Icons.Out, 19.dp, look.muted) }) { Awake.open(c) } }
}

// ---- Storage, help
@Composable private fun StorageRow() {
    val c = LocalContext.current; val used by produceState<Long?>(null) { value = roomNow(c).all }
    SetRow("database", Tone.lock, "Storage", used?.takeIf { it >= 100_000 }?.let { "${megabytes(it)} used. See and clear it" } ?: "Downloads and heard songs") { Nav.go("storage") }
}
/** The newest version, as far as SAM knows. Looked up when this page opens, at most twice an hour, and whenever the person asks. */
private object Newest {
    var fresh by mutableStateOf<Update.Fresh?>(null); private set
    var busy by mutableStateOf(false); private set
    private var at = 0L
    fun look() { if (System.currentTimeMillis() - at < 1800_000) return; at = System.currentTimeMillis(); main.launch { val f = Update.look(); if (f != null) fresh = f; if (!Net.online) at = 0 } }   // no answer doesn’t undo a version that was found
    fun ask() { if (busy) return; busy = true; main.launch { try {
        val f = Update.look(); if (f != null) { fresh = f; return@launch }
        // No newer one, or no answer at all? Only a real answer counts as "newest".
        Toast.say(if (runCatching { Net.get("/app.txt") }.isSuccess) { fresh = null; "You have the newest SAM" } else if (Net.online) "Couldn’t check. Try again in a moment." else "No internet. Connect and try again.")
    } finally { busy = false } } }
}
@Composable private fun HelpPart() {
    val c = LocalContext.current; LaunchedEffect(Unit) { Newest.look() }; val f = Newest.fresh
    SetRow("pencil", Tone.app, "Report a problem", "Tell us what went wrong") { reportSheet() }; Rule()
    if (f != null) SetRow("install", Tone.app, "New version ${f.name}", "Tap to update. Your songs and settings stay") { Update.start(c, f); Sheet.open { UpdateCard(f) } }
    else SetRow("done", Tone.app, "SAM ${BuildConfig.VERSION_NAME}", if (Newest.busy) "Checking…" else "Tap to check for updates") { Newest.ask() }
    Rule(); SetRow("signpost", Tone.app, "Terms", "What you accept when you use SAM") { Nav.go("terms") }
}
