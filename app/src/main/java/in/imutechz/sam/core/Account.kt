package `in`.imutechz.sam.core

import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.Dispatchers
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Base64
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import `in`.imutechz.sam.feed.Videos
import `in`.imutechz.sam.music.Lists
import `in`.imutechz.sam.music.newListener
import `in`.imutechz.sam.music.str
import `in`.imutechz.sam.play.Player
import `in`.imutechz.sam.play.Tone
import `in`.imutechz.sam.ui.Toast
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.math.BigInteger
import java.security.AlgorithmParameters
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.SecureRandom
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.ECParameterSpec
import java.security.spec.ECPoint
import java.security.spec.ECPublicKeySpec
import java.security.spec.PKCS8EncodedKeySpec
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * The Google account (web: account.js). It keeps what [Keep] lists safe and brings it back on another phone. Gender, period dates, chats and files are never sent, notes and reminders only after a yes.
 * Google doesn't sign people in inside apps, so the phone's browser does it on SAM's site and hands the answer back,
 * locked with a key that never leaves this app.
 */
object Account {
    @Serializable data class User(val id: String, val name: String = "", val email: String = "", val pic: String = "")
    @Serializable private data class Answer(val user: User? = null, val data: JsonObject? = null, val rev: Long = 0, val same: Boolean = false, val ok: Boolean = false)
    @Serializable private data class Sign(val key: String, val what: String, val state: String, val until: Long)
    var user by mutableStateOf<User?>(null); private set
    /** Where the way through Google is, for SignCover. Null when nobody is signing in. */
    sealed interface Step { data object Opening : Step; data object Checking : Step; data class Done(val name: String) : Step }
    var step by mutableStateOf<Step?>(null); private set
    fun leave() { step = null }
    /** SAM is in sight again. Without an answer from Google the person came back by themselves. */
    fun back() { if (step == Step.Opening) main.launch { delay(900); if (step == Step.Opening) step = null } }
    /** Called with the access token when "Connect YouTube" succeeded. */
    var onTube: suspend (String) -> Unit = {}
    /** Called after a person signed in on a phone without a profile, with their first name. */
    var onNew: (String) -> Unit = {}
    /** These belong to the phone, not to a person. */
    private val apart = setOf("swapTo", "whose", "saver", "shortsTip", "moved", "reports", "allowAsked", "guestId", "guestTold")

    // ---- Keeping the copy. One thing at a time: loading, saving and signing out never cross.
    private val gate = Mutex()
    /** [TICK] now and then, [AWAY] when SAM is left, [NOW] after signing in, [LAST] before signing out. */
    private enum class Why { TICK, AWAY, NOW, LAST }
    private const val MARKS = "accountMarks"; private const val MINUTE = 60_000L
    private var marks: Keep.Marks? = null; private var marksOf: String? = null
    /** The saved values when the server last had all of them; [held] is how they were a moment ago. */
    private var sent: Map<String, String?>? = null; private var held: Map<String, String?> = emptyMap()
    private var triedAt = 0L; private var quietTill = 0L; private var loaded = false; private var askedAt = 0L; private var room = 1.0; private var leaving = false; private var erasing = false
    private fun clock() = android.os.SystemClock.elapsedRealtime()
    /** What was heard and watched a moment ago is still in memory: it is saved first. */
    private suspend fun settled() { Videos.keep(); Lists.writeHeard()?.join() }
    private fun raw() = Keep.names.associateWith { Store[it] }
    private suspend fun answer(t: String): Answer = withContext(Dispatchers.Default) { J.decodeFromString(t) }
    /** Marks are saved together with the lists they are about, so an erased or changed phone never mistakes missing things for deleted ones. */
    private suspend fun known(): Keep.Marks? { val t = Store[MARKS]; if (t != marksOf) { marks = t?.let { withContext(Dispatchers.Default) { runCatching { J.decodeFromString<Keep.Marks>(it).ready() }.getOrNull() } }; marksOf = t }; return marks }
    private suspend fun mark(m: Keep.Marks) { if (m == marks) return; val t = withContext(Dispatchers.Default) { J.encodeToString(m) }; if (user == null) return; marks = m; marksOf = t; Store[MARKS] = t }

    fun start() {
        user = Store.json<User?>("accountNow", null); held = raw()
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver { override fun onStop(owner: LifecycleOwner) { main.launch { keep(Why.AWAY) } } })
        main.launch { look(); while (true) { delay(30_000); if (!loaded && Net.online && clock() - askedAt > 2 * MINUTE) look(); keep(Why.TICK); if (loaded) `in`.imutechz.sam.me.KeepNotes.ask() } }
    }
    /** Asks the server who is signed in here, and takes over what other phones saved. Without internet it is asked again later. */
    suspend fun look() {
        val new = Me.now == null
        val u = gate.withLock {
            val pass = Net.session ?: return; askedAt = clock(); val rev = known()?.rev ?: 0
            var r = runCatching { answer(Net.get("/account" + if (rev > 0) "?rev=$rev" else "")) }.getOrNull() ?: return
            if (Net.session != pass) return
            val who = r.user ?: return forget()
            if (r.same && who.id != Store["whose"]) { r = runCatching { answer(Net.get("/account")) }.getOrNull() ?: return; if (Net.session != pass || r.user?.id != who.id) return }
            settle(who, r); who
        }
        if (new) { if (Me.now == null) onNew(u.name.substringBefore(' ')) else if (`in`.imutechz.sam.ui.Nav.here.path == "welcome") `in`.imutechz.sam.ui.Nav.root("music") }
    }
    private fun forget() { `in`.imutechz.sam.music.Pals.clear(); Net.session = null; user = null; Store["accountNow"] = null; sent = null; loaded = false; quietTill = 0; room = 1.0; leaving = false; erasing = false }

    /** Sends what changed, a few minutes apart: the server may write only so often a day. */
    private suspend fun keep(why: Why) = gate.withLock { save(why) }
    private val emptied = setOf("heardSongs", "heardDays", "songSearches", "lastQueue")
    private suspend fun save(why: Why) {
        val u = user ?: return; if (leaving && why != Why.LAST) return; if (why != Why.TICK) { settled(); if (user?.id != u.id) return }
        var now = raw()
        // "Erase everything" empties the history just before it signs out. That is not the wish to lose the account's history.
        if (why == Why.LAST && erasing) now = now + held.filter { (k, v) -> v != null && now[k] == null && k in emptied }
        held = now; val done = sent; if (now == done) return
        val small = done != null && now.all { (k, v) -> k in Keep.history || done[k] == v }
        val wait = when (why) { Why.TICK -> if (small) 15 * MINUTE else 3 * MINUTE; Why.AWAY -> if (small) 3 * MINUTE else 0; else -> 0 }
        val may = Net.online && clock() >= quietTill && (triedAt == 0L || clock() - triedAt >= wait)
        if (!may && why == Why.TICK) return
        repeat(3) {
            val old = known(); val was = now; val part = room
            val (m, t) = withContext(Dispatchers.Default) { val m = Keep.note(was, old, System.currentTimeMillis() / 1000); m to if (may) Keep.pack(was, m, part) else "" }
            if (user?.id != u.id || Store["whose"] != u.id) return
            if (!may) { if (m != marks) { mark(m); Store.flush() }; return }
            val sum = Keep.sum(t); if (sum == m.sum) { mark(m); sent = was; return }
            triedAt = clock()
            val a = try { answer(Net.post("/account", "{\"do\":\"save\",\"rev\":${m.rev},\"data\":$t}")) } catch (e: Exception) { if (e is kotlinx.coroutines.CancellationException) throw e; mark(m); return refused(e.message, was) }
            if (user?.id != u.id || Store["whose"] != u.id) return
            if (a.ok) { mark(m.copy(rev = a.rev, sum = sum)); sent = was; return }
            // Another phone was faster. Its things and these are joined and sent again.
            mark(m); take(u, a.data, a.rev); now = raw(); held = now
        }
    }
    private fun refused(code: String?, was: Map<String, String?>) { when (code) {
        "401" -> { forget(); Toast.say("You were signed out. Sign in again in Profile.") }
        "413" -> if (room > .2) room *= .6 else { sent = was; Log.bad("The account copy is too big") }
        "400" -> { sent = was; Log.bad("The account copy was refused: 400") }   // asking again would change nothing
        "429" -> quietTill = clock() + 30 * MINUTE
    } }

    /** Joins the server's copy with what is on this phone. */
    private suspend fun take(u: User, data: JsonObject?, rev: Long) {
        for (turn in 1..4) {
            settled(); val here = raw(); val old = known(); val now = System.currentTimeMillis() / 1000
            val make = { val m = Keep.note(here, old, now); if (data == null) Keep.Joined(emptyMap(), m) else Keep.join(here, m, data) }
            // Something can be tapped meanwhile: then it is joined once more, the last time without a pause.
            val j = runCatching { if (turn < 4) withContext(Dispatchers.Default) { make() } else make() }.getOrElse { if (it is kotlinx.coroutines.CancellationException) throw it; Log.bad("The account copy couldn’t be read", it); return }
            if (user?.id != u.id || Store["whose"] != u.id) return
            // What was watched meanwhile is still in memory, and would be lost under the joined list.
            Videos.keep(); if (raw() != here) continue
            // The queue of another phone waits its turn while music plays here.
            (if (Player.busy) j.changes - "lastQueue" else j.changes).forEach { (k, v) -> Store[k] = v }; if ("lastQueue" in j.changes) Player.fetched()
            if ("soundShape" in j.changes) { Tone.start(); if (Player.current != null) Tone.follow() }
            held = raw(); return mark(j.marks.copy(rev = rev, sum = if (data == null) 0 else j.marks.sum))   // no copy there any more: the next save sends everything
        }
    }

    private fun personal(key: String) = !key.startsWith("person:") && key !in apart && key != "accountNow" && key != "signNow"
    /** Puts everything of the person away under their number. Only the look stays, unless [all]. */
    private suspend fun putAway(id: String, all: Boolean) {
        // Stopping forgets the queue, but it belongs to the person who comes back later.
        Player.remember(); val queue = Store["lastQueue"]; Player.stop(); settled()
        val own = (Store.all() + listOfNotNull(queue?.let { "lastQueue" to it })).filterKeys(::personal)
        Store["person:$id"] = J.encodeToString(own); own.keys.forEach { if (all || it != "look" && it != "tint") Store[it] = null }
    }
    // The first account on this phone takes what is already here. Any other account gets its own, separate things.
    private suspend fun settle(u: User, r: Answer) {
        val was = Store["whose"]
        if (was != null && was != u.id) {
            putAway(was, true)
            Store.json("person:${u.id}", emptyMap<String, String>()).forEach { (k, v) -> Store[k] = v }; Store["person:${u.id}"] = null; newListener(); Tone.start()
        } else if (was == null && Store["person:${u.id}"] != null) {
            // They signed out here before. What was done meanwhile without an account joins their things.
            settled(); val put = Store.json("person:${u.id}", emptyMap<String, String>()); val here = Store.all().filterKeys(::personal)
            val back = runCatching { Keep.back(put, here, System.currentTimeMillis() / 1000) }.getOrElse { Log.bad("Joining what was put away failed", it); here + put }
            back.forEach { (k, v) -> Store[k] = v }; if (put.isNotEmpty()) Store["person:${u.id}"] = null; newListener(); Tone.start()
        } else if (was == null) { settled(); Store["watched"]?.let { Store["watched"] = Keep.fresh(it) } }
        Player.fetched(); Store["whose"] = u.id; user = u; Store.put("accountNow", u); sent = null; loaded = true; quietTill = 0
        if (!r.same) take(u, r.data, r.rev)
    }
    private suspend fun tokenIn(token: String) {
        val r = runCatching { answer(Net.post("/account", buildJsonObject { put("do", "in"); put("token", token) }.toString())) }.getOrNull(); val u = r?.user
        if (u == null) { step = null; return Toast.say("Google sign-in didn’t work. Try again.") }
        if (Store["agreed"] == null) Store["agreed"] = System.currentTimeMillis().toString()
        gate.withLock { settle(u, r) }
        // The next page is made behind the cover, which then fades away.
        step = Step.Done(u.name.substringBefore(' ')); delay(620)
        if (Me.now == null) onNew(u.name.substringBefore(' ')) else `in`.imutechz.sam.ui.Nav.root("music")
        delay(420); step = null; keep(Why.NOW)
    }
    fun signOut(c: Context? = null) = main.launch { leaving = true; erasing = clock() - Lists.clearedAt < 1500; keep(Why.LAST); if (c != null) Push.leave(c); gate.withLock { runCatching { Net.post("/account", "{\"do\":\"out\"}") }; gone("Signed out. Your things stay on this phone.") } }
    /** Signing out by hand: the last changes are saved, everything is put away for the next time, and [then] opens the first page. Without internet it doesn't wait long. */
    fun signOutHome(c: Context, then: () -> Unit) {
        val id = user?.id ?: return; if (leaving) return; leaving = true; Toast.say("Signing out…"); Player.pause(); Player.remember()
        main.launch {
            withTimeoutOrNull(10_000) { keep(Why.LAST); Push.leave(c) }
            gate.withLock { withTimeoutOrNull(5_000) { runCatching { Net.post("/account", "{\"do\":\"out\"}") } }; putAway(id, false); Store["whose"] = null; newListener(); forget(); held = raw(); Store.flush(); then(); Toast.clear() }
        }
    }
    /** The answer to "Keep your notes too?". A no takes them out of the account copy; here they stay. */
    fun keepNotes(on: Boolean) = main.launch {
        val v = if (on) "on" else "off"; Store["notesKept"] = v; keep(Why.NOW); if (Store["notesKept"] != v) return@launch
        val done = sent?.get("notesKept") == v; Toast.say(if (on) { if (done) "Your notes are kept with your account now" else "Your notes go along when SAM is online" } else if (done) "Your notes are out of your account. They stay on this phone." else "Your notes leave your account as soon as SAM is online")
    }
    /** The same for what they brought from YouTube. */
    fun keepTube(on: Boolean) = main.launch {
        val v = if (on) "on" else "off"; Store["tubeKept"] = v; keep(Why.NOW); if (Store["tubeKept"] != v) return@launch
        val done = sent?.get("tubeKept") == v; Toast.say(if (on) { if (done) "Your YouTube list is kept with your account now" else "Your YouTube list goes along when SAM is online" } else if (done) "Your YouTube list is out of your account. It stays on this phone." else "It leaves your account as soon as SAM is online")
    }
    fun erase() = main.launch { gate.withLock { runCatching { Net.post("/account", "{\"do\":\"erase\"}") }.onSuccess { for (k in listOf(MARKS, "notesKept", "notesAsked", "tubeKept")) Store[k] = null; gone("Your SAM account copy is deleted.") }.onFailure { if (it.message == "401") gone("You were signed out. Sign in again to delete the copy.") else Toast.say("Couldn’t delete it. Check your internet and try again.") } } }
    /** Everything is being erased and the server didn't answer in time: this phone forgets the account anyway. */
    fun drop() = forget()
    private fun gone(say: String) { forget(); Toast.say(say) }

    // ---- The way through the browser. what: "me" to sign in, "tube" to connect YouTube.
    private fun b64(b: ByteArray) = Base64.encodeToString(b, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    private fun un(s: String) = Base64.decode(s, Base64.URL_SAFE)
    private fun raw(p: ECPoint): ByteArray {
        fun f(n: BigInteger): ByteArray { val b = n.toByteArray(); val o = ByteArray(32); val k = minOf(32, b.size); b.copyInto(o, 32 - k, b.size - k, b.size); return o }
        return byteArrayOf(4) + f(p.affineX) + f(p.affineY)
    }
    fun google(c: Context, what: String) {
        val pair = KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1")) }.generateKeyPair()
        val state = b64(ByteArray(18).also { SecureRandom().nextBytes(it) })
        Store.put("signNow", Sign(b64(pair.private.encoded), what, state, System.currentTimeMillis() + 15 * 60_000)); Store.flush()
        val l = `in`.imutechz.sam.ui.lookOf(c); fun hex(x: androidx.compose.ui.graphics.Color) = "%06x".format(x.toArgb() and 0xFFFFFF)
        // The page in the browser wears the same colours, so it feels like one app.
        val page = "$SITE/signin#$what.$state." + b64(raw((pair.public as ECPublicKey).w)) + "." + listOf(l.page, l.end, l.card, l.ink, l.muted, l.mark).joinToString("-", transform = ::hex)
        if (what == "me") step = Step.Opening
        main.launch { delay(if (what == "me") 260 else 0); browse(c, page, l.page.toArgb()); delay(12_000); if (step == Step.Opening && `in`.imutechz.sam.play.Player.seen) step = null }
    }
    /** From samapp://signed?d=… */
    fun signed(d: String) {
        // Any page or app can open this address. Only the answer that belongs to a sign-in started here counts, and nothing else ends one.
        val w = Store.json<Sign?>("signNow", null) ?: return; if (d.length > 9000) return
        if (w.until < System.currentTimeMillis()) { Store["signNow"] = null; step = null; return Toast.say("That took too long. Try again.") }
        val token = runCatching {
            val (pub, iv, box) = d.split('.').map(::un); check(pub.size == 65 && pub[0] == 4.toByte())
            val spec = AlgorithmParameters.getInstance("EC").apply { init(ECGenParameterSpec("secp256r1")) }.getParameterSpec(ECParameterSpec::class.java); val f = KeyFactory.getInstance("EC")
            val at = ECPoint(BigInteger(1, pub.copyOfRange(1, 33)), BigInteger(1, pub.copyOfRange(33, 65)))
            // Only a point that is really on the curve is used.
            val p = (spec.curve.field as java.security.spec.ECFieldFp).p; check((at.affineY.pow(2) - at.affineX.pow(3) - spec.curve.a * at.affineX - spec.curve.b).mod(p) == BigInteger.ZERO)
            val secret = KeyAgreement.getInstance("ECDH").apply { init(f.generatePrivate(PKCS8EncodedKeySpec(un(w.key)))); doPhase(f.generatePublic(ECPublicKeySpec(at, spec)), true) }.generateSecret()
            val r = J.parseToJsonElement(Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.DECRYPT_MODE, SecretKeySpec(secret, "AES"), GCMParameterSpec(128, iv)) }.doFinal(box).decodeToString())
            check(r.str("state") == w.state); r.str("token").also { check(it.isNotEmpty()) }
        }.getOrNull() ?: return Toast.say("Google sign-in didn’t work. Try again.").also { step = null }
        Store["signNow"] = null; if (w.what == "me") step = Step.Checking
        main.launch { if (w.what == "tube") onTube(token) else tokenIn(token) }
    }
    private var warm = false
    /** Wakes the phone's browser before it is needed, so Google opens at once. */
    fun ready(c: Context) {
        if (warm || !Net.online) return; val app = c.applicationContext
        runCatching { androidx.browser.customtabs.CustomTabsClient.getPackageName(app, null)?.let { warm = androidx.browser.customtabs.CustomTabsClient.connectAndInitialize(app, it) } }
    }
    /** Opens a web page outside SAM. */
    fun browse(c: Context, url: String, bar: Int? = null) {
        if (!url.startsWith("https://")) return
        runCatching { CustomTabsIntent.Builder().apply { if (bar != null) { setDefaultColorSchemeParams(androidx.browser.customtabs.CustomTabColorSchemeParams.Builder().setToolbarColor(bar).setNavigationBarColor(bar).build()); setStartAnimations(c, android.R.anim.fade_in, android.R.anim.fade_out); setExitAnimations(c, android.R.anim.fade_in, android.R.anim.fade_out) } }.build().apply { if (c !is android.app.Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }.launchUrl(c, Uri.parse(url)) }.onFailure { runCatching { c.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.onFailure { Toast.say("No browser on this phone can open that.") } }
    }
}
