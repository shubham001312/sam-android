package `in`.imutechz.sam.learn

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import `in`.imutechz.sam.core.Entries
import `in`.imutechz.sam.core.Store
import `in`.imutechz.sam.start
import `in`.imutechz.sam.ui.Toast
import kotlinx.coroutines.delay

/**
 * The time, a few times a minute while the page is on screen. A reminder that comes due says so here once,
 * unless the phone itself rings for it. Read the value as low as possible: what reads it is drawn again each time.
 */
@Composable internal fun rememberNow(): State<Long> {
    val now = remember { mutableLongStateOf(System.currentTimeMillis()) }; val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner) { owner.repeatOnLifecycle(Lifecycle.State.STARTED) { while (true) {
        now.longValue = System.currentTimeMillis()
        if (Store["allow"] != "yes") { val all = myEntries; val due = all.filter { !it.sent && (it.at ?: Long.MAX_VALUE) <= now.longValue }
            if (due.isNotEmpty()) { Entries.all = all.map { if (it in due) it.copy(sent = true) else it }; Toast.say(due.joinToString(", ") { it.title }) } }
        delay(15_000)
    } } }
    return now
}

/** True when the phone lets SAM ring. */
internal fun mayRing(c: Context) = NotificationManagerCompat.from(c).areNotificationsEnabled()
/** Asks for notifications and remembers the answer. */
internal suspend fun askToRing(c: Context): Boolean { val ok = c.start()?.allowNotes() == true && mayRing(c); Store["allow"] = if (ok) "yes" else "no"; return ok }
/** Android asks only twice. After that only the phone's settings can turn notifications on. */
internal fun settingsNeeded(c: Context) = Build.VERSION.SDK_INT < 33 || c.start()?.shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS) == false
internal fun openNoteSettings(c: Context) {
    val app = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + c.packageName))
    val i = if (Build.VERSION.SDK_INT >= 26) Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, c.packageName) else app
    runCatching { c.startActivity(i) }.onFailure { runCatching { c.startActivity(app) } }
}
