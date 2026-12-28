package `in`.imutechz.sam.me

import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.os.BatteryManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.createLifecycleAwareWindowRecomposer
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import `in`.imutechz.sam.core.Store
import `in`.imutechz.sam.ui.Toast

/**
 * The battery saver ("saver"): every movement on SAM's screens stands still, wherever it was written, because Compose asks here how fast to move.
 * A low battery or a very small phone turns it on by itself; the switch in Profile has the last word.
 */
object Calm : MotionDurationScale {
    private var weak by mutableStateOf(false)
    private var phone by mutableFloatStateOf(1f)
    private var up = false
    val on: Boolean get() = Store["saver"].let { it == "on" || weak && it != "off" }
    override val scaleFactor: Float get() = if (on) 0f else phone

    fun set(v: Boolean) { Store["saver"] = if (v) "on" else "off"; Toast.say(if (v) "Battery saver on" else "Battery saver off") }

    /** Called once for the activity's screen, before its content is set. */
    @OptIn(ExperimentalComposeUiApi::class)
    fun over(v: ComposeView, life: Lifecycle) { start(v.context.applicationContext); v.setParentCompositionContext(v.createLifecycleAwareWindowRecomposer(this, life)) }

    private fun start(c: Context) {
        if (up) return; up = true
        val small = c.getSystemService(ActivityManager::class.java).isLowRamDevice
        fun battery(i: Intent?) {
            val max = i?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100; val now = i?.getIntExtra(BatteryManager.EXTRA_LEVEL, max) ?: max
            weak = small || i?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) == 0 && now * 5 <= max
        }
        weak = small
        battery(ContextCompat.registerReceiver(c, object : BroadcastReceiver() { override fun onReceive(c: Context, i: Intent) = battery(i) }, IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED))
        fun read() { phone = Settings.Global.getFloat(c.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) }
        read(); c.contentResolver.registerContentObserver(Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), false, object : ContentObserver(Handler(Looper.getMainLooper())) { override fun onChange(self: Boolean) = read() })
    }
}
