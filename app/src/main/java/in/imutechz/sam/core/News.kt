package `in`.imutechz.sam.core

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.app.NotificationManagerCompat
import `in`.imutechz.sam.BuildConfig
import `in`.imutechz.sam.R
import `in`.imutechz.sam.Start
import `in`.imutechz.sam.music.list
import `in`.imutechz.sam.music.num
import `in`.imutechz.sam.music.str
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

/** Messages from SAM's owner, and job news. The phone asks when SAM opens and every few hours, also while SAM is closed. */
class News : JobService() {
    override fun onStartJob(p: JobParameters): Boolean { io.launch { look(applicationContext, false); runCatching { JobNews.look(applicationContext) }; Log.send(); jobFinished(p, false) }; return true }
    override fun onStopJob(p: JobParameters) = false
    companion object {
        private var asked = 0L; @Volatile private var told = 0L; private var seeing: kotlinx.coroutines.Job? = null
        /** Somebody without an account is noted at their first visit, and taken off when they sign in, without waiting for the next start. */
        private fun see(c: Context) { if (seeing != null) return; seeing = main.launch { androidx.compose.runtime.snapshotFlow { (Store["me"] != null) to Account.user?.id }.drop(1).collect { (here, _) -> if (here) io.launch { look(c, true) } } } }
        /** SAM comes to the front again, perhaps after days in the background. */
        fun back(c: Context) { if (told > 0 && System.currentTimeMillis() - told > 20 * 3600_000L) { told = System.currentTimeMillis(); io.launch { look(c.applicationContext, true) } } }
        fun start(c: Context) {
            see(c.applicationContext); val s = c.getSystemService(JobScheduler::class.java)
            if (s.getPendingJob(5) == null) runCatching { s.schedule(JobInfo.Builder(5, ComponentName(c, News::class.java)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(if (Push.on) 24 * 3600_000L else 4 * 3600_000L).setPersisted(true).build()) }
            if (System.currentTimeMillis() - asked < 600_000) return; asked = System.currentTimeMillis(); io.launch { look(c.applicationContext, true); runCatching { JobNews.look(c.applicationContext) } }
        }
        /** A message is shown once, whether it was pushed or found by looking. */
        @Synchronized fun show(c: Context, id: String, title: String, text: String, go: String) {
            val kept = c.getSharedPreferences("news", 0); val seen = kept.getString("seen", "")!!.split(" "); if (id.isEmpty() || title.isEmpty() || id in seen) return
            kept.edit().putString("seen", (listOf(id) + seen).take(120).joinToString(" ")).apply()
            note(c, "news", R.string.news, true, id.hashCode(), title, text, if (go.startsWith("https://")) Intent(Intent.ACTION_VIEW, Uri.parse(go)) else Intent(c, Start::class.java).apply { if (go.isNotEmpty()) putExtra("go", go) })
        }
        /** [opened]: somebody opened SAM, so the server may note that this guest was here today. */
        private suspend fun look(c: Context, opened: Boolean) { runCatching {
            val kept = c.getSharedPreferences("news", 0); val after = kept.getLong("after", 0); val r = J.parseToJsonElement(Net.get("/news?after=" + (if (after == 0L) "" else "$after") + if (opened && Store["me"] != null && !Uid.erasing) "&g=${Uid.guest()}&v=${BuildConfig.VERSION_NAME}" else ""))
            if (opened) { told = System.currentTimeMillis(); Uid.tell() }
            val seen = kept.getString("seen", "")!!.split(" "); val joined = kept.getLong("joined", 0); val now = r.num("now").toLong()
            // A message that should have been pushed long ago and is only found now: the phone kept SAM asleep.
            if (after != 0L && joined != 0L && NotificationManagerCompat.from(c).areNotificationsEnabled() && r.list("list").any { m -> m.str("id") !in seen && (m.str("id").dropLast(3).toLongOrNull() ?: 0L) in joined..now - 900_000 }) kept.edit().putBoolean("held", true).apply()
            r.list("list").reversed().forEach { m -> show(c, m.str("id"), m.str("title"), m.str("text"), m.str("go")) }
            kept.edit().putLong("after", r.num("now").toLong()).apply()
        } }
    }
}
