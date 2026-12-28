package `in`.imutechz.sam.music

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import `in`.imutechz.sam.core.Account
import `in`.imutechz.sam.core.J
import `in`.imutechz.sam.core.Net
import `in`.imutechz.sam.core.Store
import `in`.imutechz.sam.me.GoogleKey
import `in`.imutechz.sam.ui.Key
import `in`.imutechz.sam.ui.Toast
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.tap
import kotlinx.serialization.Serializable

/**
 * Somebody's friend link was opened. With the link's secret ([key]) the two are friends at once; a SAM ID alone only asks.
 * It waits for the sign-in and for the internet, also when SAM is closed meanwhile, and then goes on by itself.
 */
internal object Linked {
    @Serializable internal data class Link(val uid: String, val key: String = "", val name: String = "")
    enum class Now { Going, Friends, Already, Asked, Own, Gone, Many, Failed }
    private const val KEPT = "friendLink"
    var link by mutableStateOf(runCatching { Store.json<Link?>(KEPT, null) }.getOrNull()); private set
    var now by mutableStateOf(Now.Going); private set
    fun open(uid: String, key: String, name: String) { val l = Link(uid, key, name); link = l; now = Now.Going; Store.put(KEPT, l) }
    fun again() { now = Now.Going }
    /** Whose friends these are. Somebody else who signs in on this phone doesn't see it. */
    private var by: String? = null
    val old get() = now != Now.Going && now != Now.Failed && by != Account.user?.id
    /** What is settled goes away when the person goes on. */
    fun done() { if (link != null && now != Now.Going && now != Now.Failed) close() }
    fun close() { link = null; Store[KEPT] = null }
    suspend fun go() { val l = link ?: return; val (n, met) = Pals.link(l.uid, l.key); if (link != l) return; by = Account.user?.id
        now = when { n == 400 -> Now.Own; n == 404 -> Now.Gone; n == 429 -> Now.Many; n != 0 -> Now.Failed; met == null -> Now.Asked; met.s == "was" -> Now.Already; else -> Now.Friends }
        if (met != null && met.name.isNotEmpty()) link = l.copy(name = met.name); if (now != Now.Failed && now != Now.Many) Store[KEPT] = null }
}

/** The picture of two people meeting, in place of the room while a friend link is open. */
@Composable internal fun LinkedPart() {
    if (Linked.old) { LaunchedEffect(Unit) { Linked.close() }; return }; DisposableEffect(Unit) { onDispose { Linked.done() } }
    val l = Linked.link ?: return; val c = LocalContext.current; val user = Account.user; val now = Linked.now; val name = l.name.trim().substringBefore(' ').ifEmpty { "your friend" }; val done = now == Linked.Now.Friends || now == Linked.Now.Already
    LaunchedEffect(l.uid, user?.id, Net.online, now) { if (user != null && Net.online && now == Linked.Now.Going) Linked.go() }
    val wears = remember(name) { dress(listOf(myName(), name)) }; val touch = remember { Touch() }
    Stage(Soul("You", wears[0]), if (done) Soul(name, wears[1]) else null, hueOf(l.uid), done, touch, "Heart", solo = true, search = user != null && Net.online && now == Linked.Now.Going, knock = now == Linked.Now.Asked, onHold = { touch.mine = it }, onTap = { touch.sent++ }) {
        when {
            done -> { Say(if (now == Linked.Now.Already) "You and $name are friends already" else "You and $name are friends", "Now one tap is enough to listen together."); Spacer(Modifier.height(18.dp))
                Key("Listen with $name", Modifier.fillMaxWidth(), back = Color.White, ink = skies[hueOf(l.uid)].back) { Linked.close(); Pals.call(l.uid, name) }; Later("Later") }
            now == Linked.Now.Own -> { Say("This is your own link", "Send it to a friend. Whoever opens it is your friend at once."); Later("All right") }
            now == Linked.Now.Asked -> { Say("$name was asked", "This link is an older one, so they have to say yes first. You get a note."); Later("All right") }
            now == Linked.Now.Gone -> { Say("This link leads nowhere", "The account behind it is gone. Ask your friend for a new link."); Later("Close") }
            now == Linked.Now.Many -> { Say("That was a lot at once", "Try the link again tomorrow."); Later("Close") }
            now == Linked.Now.Failed -> { Say("That didn’t work", "Your friend’s link is kept here."); Spacer(Modifier.height(18.dp)); Key("Try again", Modifier.fillMaxWidth(), back = Color.White, ink = skies[hueOf(l.uid)].back) { Linked.again() }; Later("Close") }
            user == null -> { Say("Be friends with $name", "Sign in once. Then you are friends, and your friends stay with you on every phone."); Spacer(Modifier.height(18.dp)); GoogleKey("Continue with Google", Modifier.fillMaxWidth()) { if (Net.online) Account.google(c, "me") else Toast.say("No internet. Connect and try again.") }; Later("Not now") }
            !Net.online -> { Say("Waiting for the internet", "You and $name become friends as soon as it is back."); Later("Not now") }
            else -> Say("You and $name…", "One moment.")
        }
    }
}
@Composable private fun Later(text: String) = Column { Spacer(Modifier.height(8.dp)); Text(text, Modifier.tap(shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp)) { Linked.close() }.padding(horizontal = 18.dp, vertical = 12.dp), style = Type.strong, color = Color.White) }
