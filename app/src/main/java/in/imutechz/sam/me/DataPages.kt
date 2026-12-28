package `in`.imutechz.sam.me

import `in`.imutechz.sam.feed.Taste
import `in`.imutechz.sam.core.Uid
import kotlinx.coroutines.cancelAndJoin
import android.content.Context
import android.webkit.CookieManager
import android.webkit.WebStorage
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.SingletonImageLoader
import `in`.imutechz.sam.core.Account
import `in`.imutechz.sam.core.Entries
import `in`.imutechz.sam.core.Me
import `in`.imutechz.sam.core.Net
import `in`.imutechz.sam.core.Store
import `in`.imutechz.sam.core.main
import `in`.imutechz.sam.feed.Videos
import `in`.imutechz.sam.learn.fromStore
import `in`.imutechz.sam.music.Lists
import `in`.imutechz.sam.music.Saved
import `in`.imutechz.sam.music.newListener
import `in`.imutechz.sam.play.Player
import `in`.imutechz.sam.play.Stream
import `in`.imutechz.sam.ui.Heading
import `in`.imutechz.sam.ui.Nav
import `in`.imutechz.sam.ui.Side
import `in`.imutechz.sam.ui.Toast
import `in`.imutechz.sam.ui.TopBar
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.bottomRoom
import `in`.imutechz.sam.ui.look
import `in`.imutechz.sam.ui.tap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.Locale

/** A named card in a list of settings. */
internal fun LazyListScope.part(name: String, content: @Composable () -> Unit) = item(name) { Column { Spacer(Modifier.height(12.dp)); Heading(name); Group(Modifier.padding(horizontal = Side)) { content() } } }

// ---- Storage
/** How much SAM keeps on this phone, in bytes. [away]: songs of accounts that signed out here. */
internal class Room(val saved: Long, val own: Long, val away: Long, val heard: Long, val rest: Long, val free: Long) { val all get() = saved + own + away + heard + rest }
internal suspend fun roomNow(c: Context): Room {
    val saved = Saved.downloads.map { it.file }; val own = Saved.mine.map { it.file }
    return withContext(Dispatchers.IO) {
        fun songs(l: List<String>) = l.sumOf { File(c.filesDir, "songs/$it").length() }
        val pictures = runCatching { SingletonImageLoader.get(c).diskCache?.size }.getOrNull() ?: 0; val web = runCatching { Net.http.cache?.size() }.getOrNull() ?: 0; val pages = File(c.cacheDir, "pages").listFiles()?.sumOf { it.length() } ?: 0
        val known = (saved + own).toSet(); val away = File(c.filesDir, "songs").listFiles()?.filter { it.name !in known && it.extension != "part" }?.sumOf { it.length() } ?: 0
        Room(songs(saved), songs(own), away, Stream.size, pictures + web + pages, c.filesDir.usableSpace)
    }
}
internal fun megabytes(b: Long) = when { b < 100_000 -> "Nothing yet"; b < 1_000_000 -> "Less than 1 MB"; b < 1_000_000_000 -> "${b / 1_000_000} MB"; else -> String.format(Locale.ENGLISH, "%.1f GB", b / 1e9) }
/** Pictures and answers from the internet. They come again when they are needed. */
private suspend fun clearPages(c: Context) {
    withContext(Dispatchers.IO) { runCatching { Net.http.cache?.evictAll() }; runCatching { File(c.cacheDir, "pages").listFiles()?.forEach { it.delete() } }; runCatching { SingletonImageLoader.get(c).diskCache?.clear() } }
    SingletonImageLoader.get(c).memoryCache?.clear()
}

@Composable fun StoragePage() {
    val c = LocalContext.current; var room by remember { mutableStateOf<Room?>(null) }; var again by remember { mutableIntStateOf(0) }; val saved = Saved.downloads.size; val own = Saved.mine.size
    // Clearing runs beside the screen, so the numbers are read a few times.
    LaunchedEffect(again, saved, own) { repeat(if (again == 0) 1 else 4) { room = roomNow(c); delay(400) } }
    fun songs(n: Int, b: Long?) = if (n == 0) "Nothing yet" else "$n ${if (n == 1) "song" else "songs"}" + if (b != null && b >= 100_000) ", " + megabytes(b) else ""
    fun size(b: Long?, more: String) = if (b == null) "Checking…" else if (b < 100_000) "Nothing yet" else megabytes(b) + ". " + more
    val clear = @Composable { b: Long?, what: String, act: () -> Unit -> if (b != null && b >= 100_000) Box(Modifier.heightIn(min = 44.dp).tap("Clear $what", shape = RoundedCornerShape(22.dp), onClick = act).background(look.soft).padding(horizontal = 16.dp), Alignment.Center) { Text("Clear", style = Type.strong.copy(fontSize = 14.5.sp)) } }
    Column(Modifier.fillMaxSize()) {
        TopBar("Storage")
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 6.dp, bottom = bottomRoom())) {
            item("all") { Column(Modifier.padding(horizontal = Side + 2.dp).padding(bottom = 6.dp)) { val r = room
                Text(if (r == null) "Checking…" else megabytes(r.all), style = Type.big); Text(if (r == null) "" else "Kept on this phone. " + if (r.free < 1_000_000) "The phone itself is full." else "${megabytes(r.free)} is still free.", color = look.muted)
            } }
            part("Your songs") {
                SetRow("install", Tone.music, "Downloads", songs(saved, room?.saved)) { Nav.go("music/mine/downloads") }; Rule()
                SetRow("music", Tone.music, "My files", songs(own, room?.own)) { Nav.go("music/mine/files") }
                room?.away?.takeIf { it >= 100_000 }?.let { Rule(); SetRow("lock", Tone.music, "Songs of signed-out accounts", megabytes(it) + ". They come back when that account signs in here", null) }
            }
            part("Kept to save data") {
                SetRow("voice", Tone.app, "Songs you heard", size(room?.heard, "They play again without data"), { clear(room?.heard, "the songs you heard") { Stream.clear(); again++; Toast.say("Cleared. Your downloads are still here.") } }); Rule()
                SetRow("stack", Tone.app, "Pictures and pages", size(room?.rest, "They load again when needed"), { clear(room?.rest, "pictures and pages") {
                    if (!Net.online) Toast.say("Connect to the internet first, or SAM’s pages stay empty.") else main.launch { clearPages(c.applicationContext); again++; Toast.say("Cleared") }
                } })
            }
        }
    }
}

// ---- Your data
@Composable fun DataPage() {
    val c = LocalContext.current; val user = Account.user; val tells by fromStore("reports") { Store["reports"] != "off" }; val notes by fromStore("notesKept") { Store["notesKept"] == "on" }; val tube by fromStore("tubeKept") { Store["tubeKept"] == "on" }
    Column(Modifier.fillMaxSize()) {
        TopBar("Your data")
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = bottomRoom())) {
            part("Where it is kept") {
                if (user != null) { SetRow("deploy", Tone.lock, "In your SAM account", "Profile, music, courses, videos you saved and watched, searches, what the feed learned, settings" + (if (notes) ", notes and reminders" else "") + (if (tube) ", your YouTube list" else "") + ". They come back on another phone.", null); Rule() }
                if (user == null) { SetRow("deploy", Tone.lock, "With SAM’s team", "Your name, your SAM ID, when you opened SAM, and its version.", null); Rule() }
                SetRow("lock", Tone.lock, "Only on this phone", if (user != null) (if (notes) "Chats, gender," else "Notes, reminders, chats, gender,") + (if (tube) " and period dates." else " period dates, and what SAM reads from YouTube.") else "Everything else: goals, fields, music, courses, notes, reminders, chats, period dates, and what SAM reads from YouTube.", null); Rule()
                SetRow("agent", Tone.lock, "With the AI, when you chat", "Your message, goals and fields go to Cloudflare or NVIDIA for the answer.", null); Rule()
                SetRow("shield", Tone.lock, "Privacy", "The whole page, in plain words") { Nav.go("privacy") }
                if (user != null) { Rule(); SetSwitch("pencil", Tone.lock, "Keep my notes in my account", if (Me.she) "Notes and reminders come back on another phone. PIKU stays here" else "Notes and reminders come back on another phone", notes) { Account.keepNotes(it) }
                    if (Taste.connected) { Rule(); SetSwitch("agent", Tone.lock, "Keep my YouTube list in my account", "The channels and songs you brought come back on another phone", tube) { Account.keepTube(it) } } }
            }
            part("Sent to SAM") { SetSwitch("system", Tone.app, "Problem reports", "What crashed or failed. Never your name or songs", tells) { Store["reports"] = if (it) null else "off" } }
            part("Delete") {
                if (user != null) { SetRow("database", Tone.gone, "Delete my account copy", "SAM’s server forgets you. This phone keeps everything") {
                    askFirst("Delete your account copy?", "SAM’s server forgets your name, email, picture and everything it kept for you, and you are signed out on every phone. What is on this phone stays.", "Delete the copy") { Account.erase() }
                }; Rule() }
                SetRow("offline", Tone.gone, "Erase everything on this phone", "Profile, music lists, downloads, courses and notes") {
                    askFirst("Erase everything on this phone?", "Your profile, music lists, downloads, courses, notes, reminders and period dates are deleted from this phone. This can’t be undone." + if (user != null) " You are signed out. The copy in your SAM account stays until you delete it here." else "", "Erase everything") { eraseAll(c.applicationContext) }
                }
            }
        }
    }
}

/** The person said yes to the question. The account copy on the server is not touched. */
private fun eraseAll(c: Context) = main.launch {
    Uid.erasing = true; Toast.say("Erasing…"); Player.stop(); Lists.forgetHistory()
    // Signed out first: otherwise the empty phone would be saved over the account's copy.
    if (Account.user != null) { val out = Account.signOut(c); if (withTimeoutOrNull(20_000) { out.join(); true } != true) { out.cancelAndJoin(); Account.drop() } }
    Net.session = null; Saved.everything().forEach(Saved::remove); Saved.empty(); Stream.clear()
    Uid.forget { Store.eraseEverything() }; newListener(); Store["moved"] = "erased"; Entries.plan(c); Videos.fresh(); clearPages(c)
    runCatching { WebStorage.getInstance().deleteAllData(); CookieManager.getInstance().removeAllCookies(null) }
    // Written twice, so the spare copy of the file is empty too.
    Store.flush(); Store.flush(); Meet.again(); Nav.root("welcome"); Toast.say("Everything on this phone is erased.")
}
