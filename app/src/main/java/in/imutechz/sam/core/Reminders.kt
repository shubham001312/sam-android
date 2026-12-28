package `in`.imutechz.sam.core

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import `in`.imutechz.sam.R
import `in`.imutechz.sam.Start
import `in`.imutechz.sam.music.list
import kotlinx.serialization.Serializable
import java.time.LocalDateTime
import java.time.ZoneId

/** The person's own notes, reminders and videos, "entries" in [Store]. kind: 0 Note, 1 Reminder, 2 Video, 3 Exam update. [when] is local time "2026-12-25T18:30". [cycle] marks PIKU's own reminder. */
@Serializable data class Entry(val title: String = "", val body: String = "", val kind: Int = 0, val video: String? = null, val `when`: String? = null, val ai: Boolean = false, val sent: Boolean = false, val cycle: Boolean = false) {
    val at: Long? get() = `when`?.takeIf { it.isNotEmpty() }?.let { runCatching { LocalDateTime.parse(it).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() }.getOrNull() }
}
object Entries {
    var all: List<Entry> get() = Store.json("entries", emptyList()); set(v) = Store.put("entries", v)
    /** Reminders ring only when the person allowed it ("allow" is "yes"). Runs by itself after every change of "entries" or "allow". */
    fun plan(c: Context) {
        // Android may ring a few minutes late. A reminder whose time just passed but that has not rung stays in the list and rings now.
        val waiting = Ring.read(c).toSet(); val now = System.currentTimeMillis()
        // Reminders that came back with the account: nobody was asked on this phone, but its notifications are on.
        if (Store["allow"] == null && all.any { (it.at ?: 0) > now } && NotificationManagerCompat.from(c).areNotificationsEnabled()) Store["allow"] = "yes"
        Ring.keep(c, if (Store["allow"] == "yes") all.mapNotNull { e -> e.at?.let { Ring.One(e.title, it) }?.takeIf { it.at > now || it in waiting } }.sortedBy { it.at }.take(60) else emptyList())
    }
}

/** Reminders ring here, also when SAM is closed or the phone was restarted. */
class Ring : BroadcastReceiver() {
    @Serializable data class One(val title: String, val at: Long)
    override fun onReceive(c: Context, i: Intent) {
        val now = System.currentTimeMillis(); val (due, left) = read(c).partition { it.at <= now + 1000 }
        due.forEach { note(c, "reminders", R.string.reminders, true, it.hashCode(), it.title, "Reminder from SAM", Intent(c, Start::class.java).putExtra("go", "alerts")) }; keep(c, left)
    }
    companion object {
        internal fun read(c: Context) = c.getSharedPreferences("ring", 0).getString("list", null)?.let { runCatching { J.decodeFromString<List<One>>(it) }.getOrNull() } ?: emptyList()
        fun keep(c: Context, l: List<One>) {
            c.getSharedPreferences("ring", 0).edit().putString("list", J.encodeToString(l)).apply()
            val a = c.getSystemService(AlarmManager::class.java); val p = PendingIntent.getBroadcast(c, 1, Intent(c, Ring::class.java).setAction("ring"), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            a.cancel(p); l.minOfOrNull { it.at }?.let { a.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, it, p) }
        }
    }
}
