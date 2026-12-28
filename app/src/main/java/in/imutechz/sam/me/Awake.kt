package `in`.imutechz.sam.me

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import `in`.imutechz.sam.ui.Key
import `in`.imutechz.sam.ui.Sheet
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.look

/**
 * Some phones hold an app back once it is closed, and messages with it. Android has no permission for that, only a page in the phone's own settings.
 * SAM asks once, and only when a message really was held back ([News] notices it).
 */
object Awake {
    private val pages = mapOf(
        "vivo iqoo" to listOf("com.vivo.permissionmanager/.activity.BgStartUpManagerActivity", "com.iqoo.secure/.ui.phoneoptimize.BgStartUpManager", "com.iqoo.secure/.ui.phoneoptimize.AddWhiteListActivity"),
        "xiaomi redmi poco" to listOf("com.miui.securitycenter/com.miui.permcenter.autostart.AutoStartManagementActivity"),
        "oppo realme oneplus" to listOf("com.oplus.safecenter/.startupapp.view.StartupAppListActivity", "com.coloros.safecenter/.startupapp.StartupAppListActivity", "com.coloros.safecenter/.permission.startup.StartupAppListActivity", "com.oneplus.security/.chainlaunch.view.ChainLaunchAppListActivity"),
        "huawei" to listOf("com.huawei.systemmanager/.startupmgr.ui.StartupNormalAppListActivity"),
        "honor" to listOf("com.hihonor.systemmanager/.startupmgr.ui.StartupNormalAppListActivity"),
    )
    private val mine = listOf(Build.BRAND, Build.MANUFACTURER).map { it.lowercase() }.let { who -> pages.entries.firstOrNull { (k, _) -> k.split(" ").any { it in who } }?.value }
    /** This phone is of a make that is known to hold closed apps back. */
    val strict get() = mine != null
    fun due(c: Context) = strict && c.getSharedPreferences("news", 0).run { getBoolean("held", false) && !getBoolean("heldAsked", false) }
    fun ask(c: Context) {
        c.getSharedPreferences("news", 0).edit().putBoolean("heldAsked", true).apply()
        Sheet.open {
            Text("Your phone held a message back", style = Type.title); Spacer(Modifier.height(8.dp))
            Text("It stops SAM once SAM is closed. Switch on Autostart for SAM, and messages come on time.", color = look.muted); Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Key("Not now", Modifier.weight(1f), quiet = true) { Sheet.close() }; Key("Open settings", Modifier.weight(1f)) { Sheet.close(); open(c) } }
        }
    }
    /** The phone's own list of apps that may start by themselves. Where it can't be opened: SAM's page in the settings. */
    fun open(c: Context) {
        val l = mine.orEmpty().map { Intent().setComponent(ComponentName.unflattenFromString(it)) } + Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", c.packageName, null))
        l.any { runCatching { c.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess }
    }
}
