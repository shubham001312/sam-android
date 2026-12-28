package `in`.imutechz.sam.music

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import `in`.imutechz.sam.BuildConfig
import `in`.imutechz.sam.R
import `in`.imutechz.sam.Start
import `in`.imutechz.sam.core.Account
import `in`.imutechz.sam.core.J
import `in`.imutechz.sam.core.Me
import `in`.imutechz.sam.core.Net
import `in`.imutechz.sam.core.SITE
import `in`.imutechz.sam.core.Store
import `in`.imutechz.sam.core.main
import `in`.imutechz.sam.core.note
import `in`.imutechz.sam.ui.Nav
import `in`.imutechz.sam.ui.Toast
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.net.URLEncoder

/** Somebody in SAM: a name and a SAM ID, nothing more. [s] in a search: "yes" friends, "got" they asked, "sent" asked already. [code]: the room they call from. */
@Serializable internal data class Pal(val uid: String, val name: String, val s: String = "", val code: String = "") { val first get() = name.trim().substringBefore(' ').take(24) }
@Serializable internal data class PalMe(val uid: String = "", val name: String = "", val open: Boolean = false, val key: String = "", val n: Int = 0)
/** Everything the page shows. [sent] is how many still have to answer. */
@Serializable internal data class Circle(val me: PalMe = PalMe(), val friends: List<Pal> = emptyList(), val asks: List<Pal> = emptyList(), val sent: Int = 0, val calls: List<Pal> = emptyList(), val met: Pal? = null)

/** Friends: find people, ask them, call them into a room (server: app/cloud/friends.js). Only for people who are signed in. */
internal object Pals {
    private const val KEPT = "pals"
    /** The last answer, also from the time before SAM was closed. Calls are only good while they are fresh. */
    var circle by mutableStateOf(runCatching { Store.json<Circle?>(KEPT, null) }.getOrNull()?.copy(calls = emptyList()) ?: Circle()); private set
    /** The friend I asked to let me in, and when. Their room opens by itself. */
    private var hoped = ""; private var hopedAt = 0L

    private fun fullName() = Me.now?.name?.trim()?.replace(Regex("\\s+"), " ")?.take(40).orEmpty().ifEmpty { Account.user?.name?.trim()?.substringBefore(' ')?.take(40).orEmpty() }
    private suspend fun ask(what: String, uid: String = "", code: String = "", q: String = "", open: Boolean? = null, k: String = "") = Net.post("/friends", buildJsonObject { put("do", what); put("name", fullName()); if (uid.isNotEmpty()) put("uid", uid); if (code.isNotEmpty()) put("code", code); if (q.isNotEmpty()) put("q", q); if (open != null) put("open", open); if (k.isNotEmpty()) put("k", k) }.toString(), BuildConfig.ROOMS)
    /** Answers can overtake each other, more so on a slow line. When something was changed, every list that was on its way before is old. */
    private var asked = 0; private var shown = 0
    /** Who was called into which room from this phone. */
    val called = androidx.compose.runtime.mutableStateMapOf<String, String>()
    private fun take(t: String, n: Int, change: Boolean) { if (!change && n <= shown) return; shown = if (change) asked else n; val c = J.decodeFromString(Circle.serializer(), t).copy(met = null); Perks.take(c.me.n); if (c != circle) { circle = c; Store.put(KEPT, c.copy(calls = emptyList())) }
        val fresh = SystemClock.elapsedRealtime() - hopedAt < 600_000; val room = c.calls.firstOrNull { it.uid == hoped && it.code.isNotEmpty() }; if (fresh && room != null && (!Room.on || Room.host && Room.who.size < 2)) enter(room.code) }
    /** Something is asked and the answer shown. 0 when it worked, else what the server said. */
    private suspend fun act(what: String, uid: String = "", code: String = "", open: Boolean? = null): Int = try { val whose = Account.user?.id; val n = ++asked; val t = ask(what, uid, code, open = open); if (Account.user?.id == whose) take(t, n, what != "list" || open != null); 0 } catch (e: CancellationException) { throw e } catch (e: Exception) { e.message?.toIntOrNull() ?: -1 }
    private fun sorry(n: Int) = Toast.say(when (n) { 404 -> "Nobody in SAM has this ID. Friends open “With friends” once, then they can be found."; 400 -> "That is your own ID."; 429 -> "That was a lot at once. Try again in a while."; 401 -> "Sign in again to see your friends."; else -> if (Net.online) "That didn’t work. Try again in a moment." else "No internet. Try again when you are online." })

    val waits get() = hoped.isNotEmpty() && SystemClock.elapsedRealtime() - hopedAt < 600_000
    suspend fun refresh() { if (Account.user != null) act("list") }
    /** People whose name sounds like [q], or the one with this SAM ID. Null when it could not be asked. */
    suspend fun find(q: String): List<Pal>? = try { J.parseToJsonElement(ask("find", q = q)).list("found").map { J.decodeFromJsonElement(Pal.serializer(), it) } } catch (e: CancellationException) { throw e } catch (e: Exception) { if (e.message == "429") sorry(429); null }
    fun open(on: Boolean) = main.launch { val n = act("list", open = on); if (n != 0) sorry(n) }
    suspend fun befriend(p: Pal): Boolean { val n = act("ask", p.uid); if (n != 0) sorry(n) else if (circle.friends.any { it.uid == p.uid }) Toast.say("You and ${p.first} are friends") else Toast.say("${if (p.name.isEmpty()) "They" else p.first} will get a note"); return n == 0 }
    /** Somebody's friend link was opened. What the server says, and who it was: null when they have to say yes first. */
    suspend fun link(uid: String, key: String): Pair<Int, Pal?> = try { val whose = Account.user?.id; val n = ++asked; val t = ask("link", uid, k = key); if (Account.user?.id == whose) take(t, n, true); val m = J.parseToJsonElement(t).obj("met"); 0 to m?.let { Pal(uid, it.str("name"), if (it.yes("was")) "was" else "yes") } } catch (e: CancellationException) { throw e } catch (e: Exception) { (e.message?.toIntOrNull() ?: -1) to null }
    /** The link I gave away stops working, and I get another one. */
    fun newLink() = main.launch { val n = act("newlink"); if (n != 0) sorry(n) else Toast.say("Your old link only asks now. Send the new one.") }
    fun yes(p: Pal) = main.launch { val n = act("yes", p.uid); if (n != 0) sorry(n) else if (circle.friends.any { it.uid == p.uid }) Toast.say("You and ${p.first} are friends") else befriend(p) }   // the question was over already: now I ask
    fun no(p: Pal) = main.launch { val n = act("no", p.uid); if (n != 0) sorry(n) }
    fun drop(p: Pal) = main.launch { val n = act("drop", p.uid); if (n != 0) sorry(n) }
    /** Calls a friend into my room, and makes one first when there is none. */
    fun call(uid: String, name: String) = main.launch {
        if (Room.waits != null) Room.leave(); if (!Room.on && !Room.make()) return@launch sorry(-1); val code = Room.code ?: return@launch; called[uid] = code; val n = act("call", uid, code); if (n != 0) { called -= uid; sorry(n) } else Toast.say("$name gets a note with your room")
    }
    /** Asks a friend to let me in. When they do, the room opens here by itself. */
    fun knock(p: Pal) = main.launch { val n = act("call", p.uid); if (n != 0) sorry(n) else { hoped = p.uid; hopedAt = SystemClock.elapsedRealtime(); Toast.say("${p.first} was asked. The room opens when they let you in.") } }
    fun enter(code: String) {
        hoped = ""; if (!Net.online) return Toast.say("No internet. Try again when you are online.")
        if (Room.host && Room.who.size > 1 && code != Room.code) sure("Close your room?", "You are listening with ${Room.partner?.name ?: "friends"} there. It closes for everybody when you go.", "Go to the other room") { into(code) } else into(code)
    }
    private fun into(code: String) { circle = circle.copy(calls = circle.calls.filter { it.code != code }); Room.join(code); Nav.go("music/duet") }
    /** My own link. Whoever opens it is my friend at once: the part after k is the secret that makes it so. */
    fun link() = "$SITE/s/f/${circle.me.uid}" + listOfNotNull(circle.me.key.ifEmpty { null }?.let { "k=$it" }, Me.now?.name?.trim()?.ifEmpty { null }?.let { "n=" + URLEncoder.encode(myName(), "UTF-8") }).joinToString("&").let { if (it.isEmpty()) "" else "?$it" }

    // ---- Notes on the phone
    /** A tap on a note: into a friend's room, or a friend is let in. */
    fun go(path: String) { val p = path.split('/'); val x = p.getOrNull(2).orEmpty(); Nav.go("music/duet")
        when (p.getOrNull(1)) { "room" -> Room.codeIn(x)?.let(::enter); "let" -> if (Regex("SAM[0-9A-F]{8}").matches(x)) main.launch {
            // Only when this friend really asked in the last ten minutes: a link or another app can't let anybody in.
            refresh(); val f = circle.calls.firstOrNull { it.uid == x && it.code.isEmpty() } ?: return@launch Toast.say(if (Net.online) "Nobody is waiting at the door any more." else "No internet. Try again when you are online."); call(f.uid, f.first) } } }
    /** From Google's push service, also while SAM is closed. A call is gone after ten minutes. */
    fun came(c: Context, d: Map<String, String>) { if (Store["accountNow"] == null) return   // signed out while the phone had no internet
        val go = d["go"] ?: return; val title = d["title"] ?: return; val calls = go.startsWith("friend/")
        show(c, title, d["text"].orEmpty(), go, if (calls) 600_000 else 0); main.launch { runCatching { refresh() } } }
    fun show(c: Context, title: String, text: String, go: String, gone: Long = 0) = note(c, "friends", R.string.friends, true, ("pal$title").hashCode(), title, text, Intent(c, Start::class.java).putExtra("go", go), gone)
    /** Signed out: friends belong to the account. */
    fun clear() { circle = Circle(); hoped = ""; Store[KEPT] = null }
}
