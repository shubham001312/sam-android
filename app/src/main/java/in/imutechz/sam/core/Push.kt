package `in`.imutechz.sam.core

import kotlinx.coroutines.flow.drop
import androidx.compose.runtime.snapshotFlow
import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import `in`.imutechz.sam.BuildConfig
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Messages that arrive at once, also when SAM is closed. Google's push service wakes the phone.
 * It is on when native/firebase.json was filled in before the build; until then [News] looks every few hours.
 */
class Push : FirebaseMessagingService() {
    override fun onMessageReceived(m: RemoteMessage) { val d = m.data
        // Google may still send for a moment after the phone left a topic.
        d["jobs"]?.let { t -> if (JobNews.since(applicationContext).keys.none { it in t.split(" ") }) return }
        if (d["kind"] == "friend") return `in`.imutechz.sam.music.Pals.came(applicationContext, d)
        News.show(applicationContext, d["id"] ?: return, d["title"] ?: return, d["text"] ?: "", d["go"] ?: "") }
    override fun onNewToken(t: String) { main.launch { JobNews.again(applicationContext); tell(applicationContext, t) } }

    companion object {
        val on get() = BuildConfig.PUSH_APP.isNotEmpty()
        /** Before any message can arrive: called when the app's process starts. */
        fun ready(c: Context) {
            if (!on || FirebaseApp.getApps(c).isNotEmpty()) return
            FirebaseApp.initializeApp(c, FirebaseOptions.Builder().setApplicationId(BuildConfig.PUSH_APP).setProjectId(BuildConfig.PUSH_PROJECT).setApiKey(BuildConfig.PUSH_KEY).setGcmSenderId(BuildConfig.PUSH_SENDER).build())
        }
        /** Joins the messages for everyone, and tells SAM's server which phone belongs to the person signed in. */
        fun start(c: Context) {
            JobNews.start(c); if (!on) return
            runCatching { FirebaseMessaging.getInstance().subscribeToTopic("all").addOnSuccessListener { val k = c.getSharedPreferences("news", 0); if (!k.contains("joined")) k.edit().putLong("joined", System.currentTimeMillis()).apply() }; FirebaseMessaging.getInstance().token.addOnSuccessListener { t -> main.launch { tell(c, t) } } }
            // Signing in later: the server hears at once which phone this is, not at SAM's next start.
            main.launch { snapshotFlow { Account.user?.id }.drop(1).collect { id -> if (id == null) c.getSharedPreferences("news", 0).edit().remove("push").apply() else runCatching { FirebaseMessaging.getInstance().token.addOnSuccessListener { t -> main.launch { tell(c, t) } } } } }
        }
        /** Once a week for the same phone and person, so the server is hardly asked. */
        private suspend fun tell(c: Context, t: String) {
            val who = Account.user?.id ?: return; val kept = c.getSharedPreferences("news", 0); val now = "$who ${t.hashCode()} ${Net.session.hashCode()} ${System.currentTimeMillis() / (7 * 86400_000L)}"
            if (kept.getString("push", "") == now) return
            runCatching { Net.post("/push", buildJsonObject { put("token", t) }.toString()) }.onSuccess { kept.edit().putString("push", now).apply() }
        }
        /** Before signing out, while the server still knows who this is. */
        suspend fun leave(c: Context) { if (!on) return; val t = kotlinx.coroutines.suspendCancellableCoroutine<String?> { k -> FirebaseMessaging.getInstance().token.addOnCompleteListener { k.resumeWith(Result.success(if (it.isSuccessful) it.result else null)) } } ?: return
            runCatching { Net.post("/push", buildJsonObject { put("token", t); put("off", true) }.toString()) }; c.getSharedPreferences("news", 0).edit().remove("push").apply() }
    }
}
