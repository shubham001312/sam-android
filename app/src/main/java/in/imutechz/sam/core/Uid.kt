package `in`.imutechz.sam.core

import kotlinx.serialization.json.put
import kotlinx.serialization.json.buildJsonObject
import `in`.imutechz.sam.BuildConfig
import java.security.SecureRandom

/**
 * The ID a person sees in Profile and the owner sees in the admin. Signed in: from the account's short code, the same on every phone.
 * Without signing in: a random number made on this phone. It says nothing about the phone or the person, and erasing SAM makes a new one.
 */
object Uid {
    private const val KEY = "guestId"
    /** Null until [guest] made one. Reading it in a composable keeps it fresh. */
    val shown: String? get() = Account.user?.let { "SAM" + it.id.take(8).uppercase() } ?: Store[KEY]?.let { "GUEST$it" }
    @Synchronized fun guest(): String = Store[KEY] ?: ByteArray(4).also(SecureRandom()::nextBytes).joinToString("") { "%02X".format(it) }.also { Store[KEY] = it }

    // ---- The name of somebody without an account, for the owner's list of users (Privacy, "Your ID")
    private const val TOLD = "guestTold"
    /** Sends the name when it is new. In the body, never in an address. */
    suspend fun tell() {
        if (erasing) return
        Store[GONE]?.let { if (drop(it)) Store[GONE] = null }
        // Signed in, the account is in the list and the server drops the guest. Signed out again, the name has to be sent anew.
        if (Account.user != null) { if (Store[TOLD] != null) Store[TOLD] = null; return }
        val name = Me.now?.name?.trim().orEmpty().take(40); // Told again every month: the server forgets a guest who was away for long.
        val mark = name + "|" + System.currentTimeMillis() / (30 * 86400_000L); if (name.isEmpty() || Store[TOLD] == mark) return; val g = guest()
        runCatching { Net.post("/news", buildJsonObject { put("g", g); put("name", name); put("v", BuildConfig.VERSION_NAME) }.toString()) }.onSuccess { if (Store[KEY] == g) Store[TOLD] = mark }
    }
    /** Everything on the phone was erased while the server couldn't be told: the old number, until it is. */
    private const val GONE = "guestGone"
    /** While everything is being erased nobody tells the server anew that this guest is here. */
    @Volatile var erasing = false
    private suspend fun drop(g: String) = runCatching { Net.post("/news", buildJsonObject { put("g", g); put("gone", true) }.toString()) }.isSuccess
    /** Everything on the phone is erased by [erase]: the server forgets this guest too, now or at the next start with internet. */
    suspend fun forget(erase: suspend () -> Unit) { val g = Store[KEY]; val done = g == null || kotlinx.coroutines.withTimeoutOrNull(5000) { drop(g) } == true; erase(); if (!done) Store[GONE] = g; erasing = false }
}
