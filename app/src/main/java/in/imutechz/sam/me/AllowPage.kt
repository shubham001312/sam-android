package `in`.imutechz.sam.me

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import `in`.imutechz.sam.core.Store
import `in`.imutechz.sam.ui.Ico
import `in`.imutechz.sam.ui.Icons
import `in`.imutechz.sam.ui.Key
import `in`.imutechz.sam.ui.Mark
import `in`.imutechz.sam.ui.Nav
import `in`.imutechz.sam.ui.SketchDisc
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.look
import `in`.imutechz.sam.ui.tap
import androidx.activity.compose.BackHandler
import `in`.imutechz.sam.play.Player
import `in`.imutechz.sam.start
import android.os.SystemClock
import androidx.compose.runtime.mutableLongStateOf

/** What SAM needs from the phone, asked once at the start, each with its reason. */
object Allow {
    fun notes(c: Context) = Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(c, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    /** The phone may otherwise close SAM's music to save battery. */
    fun stay(c: Context) = c.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(c.packageName)
    fun due(c: Context) = Store["allowAsked"] == null && !(notes(c) && stay(c))
}

@SuppressLint("BatteryLife")
@Composable fun AllowPage() {
    val c = LocalContext.current
    var notes by remember { mutableStateOf(Allow.notes(c)) }; var stay by remember { mutableStateOf(Allow.stay(c)) }
    // 0 nothing, 1 asking for notifications and then the battery, 2 asking for the battery only
    var step by rememberSaveable { mutableStateOf(0) }
    fun leave() { Store["allowAsked"] = "1"; if (!Nav.back()) Nav.root("music") }   // Profile opens this page too, and going back leads there
    fun look() { notes = Allow.notes(c); stay = Allow.stay(c); if (notes && Build.VERSION.SDK_INT >= 33 && Store["allow"] == null) Store["allow"] = "yes" }
    val battery = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { look(); step = 0 }
    // The phone asks at most twice. After that it says no by itself without showing anything, and only its settings can change that.
    var askedAt by remember { mutableLongStateOf(0L) }; fun asks() = c.start()?.shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS) == true
    fun askBattery() { runCatching { battery.launch(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${c.packageName}"))) }.onFailure { step = 0; runCatching { c.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) } } }
    val bell = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { yes ->
        look(); if (step == 1 && !stay) { step = 2; askBattery() } else { if (!yes && !asks() && SystemClock.uptimeMillis() - askedAt < 900) runCatching { c.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, c.packageName)) }; step = 0 }
    }
    fun askNotes(all: Boolean) { step = if (all) 1 else 3; askedAt = SystemClock.uptimeMillis(); if (Build.VERSION.SDK_INT >= 33) bell.launch(Manifest.permission.POST_NOTIFICATIONS) }
    // Going back means "Not now". Without this the music page would send the person straight here again.
    BackHandler { leave() }
    LifecycleResumeEffect(Unit) { look(); onPauseOrDispose { } }
    val rise = remember { Animatable(0f) }; LaunchedEffect(Unit) { rise.animateTo(1f, tween(420)) }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 22.dp).padding(bottom = if (Player.current != null) 82.dp else 0.dp).graphicsLayer { alpha = rise.value; translationY = (1 - rise.value) * 60f }) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(44.dp))
            Box(Modifier.size(112.dp).background(look.card, CircleShape).border(1.dp, look.line, CircleShape), Alignment.Center) { Mark(74.dp) }
            Spacer(Modifier.height(24.dp))
            Text(if (notes && stay) "All set" else if (notes || stay) "One quick yes" else "Two quick yeses", style = Type.big, textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            Text(if (notes && stay) "SAM has everything it needs." else "So your music never stops and nothing is missed.", color = look.muted, textAlign = TextAlign.Center)
            Spacer(Modifier.height(30.dp))
            Need("bell", Color(0xFFFFE9B8), "Notifications", "Song buttons on your lock screen, your reminders, and news from SAM.", notes) { askNotes(false) }
            Spacer(Modifier.height(12.dp))
            Need("music", Color(0xFFFFD0E8), "Keep playing", "Music goes on when you lock the phone or open another app.", stay) { step = 2; askBattery() }
            Spacer(Modifier.height(20.dp))
            Row(verticalAlignment = Alignment.CenterVertically) { Ico(Icons.Check, 16.dp, look.muted); Spacer(Modifier.width(7.dp)); Text("Nothing else. No contacts, no location, no camera.", style = Type.small, color = look.muted) }
            Spacer(Modifier.height(20.dp))
        }
        if (notes && stay) Key("Open SAM", Modifier.fillMaxWidth().padding(bottom = 18.dp)) { leave() }
        else {
            Key(if (notes || stay) "Allow" else "Allow both", Modifier.fillMaxWidth(), enabled = step == 0) { if (!notes) askNotes(true) else { step = 2; askBattery() } }
            Box(Modifier.fillMaxWidth().padding(vertical = 6.dp).tap(shape = RoundedCornerShape(22.dp)) { leave() }.heightIn(min = 46.dp), Alignment.Center) { Text("Not now", style = Type.strong, color = look.muted) }
        }
    }
}

@Composable private fun Need(mark: String, tone: Color, title: String, why: String, done: Boolean, onAllow: () -> Unit) =
    Row(Modifier.fillMaxWidth().tap(enabled = !done, shape = RoundedCornerShape(26.dp), onClick = onAllow).background(look.card).border(1.dp, look.line, RoundedCornerShape(26.dp)).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        SketchDisc(mark, tone, 52.dp); Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) { Text(title, style = Type.head); Text(why, style = Type.small, color = look.muted) }
        Spacer(Modifier.width(12.dp))
        AnimatedContent(done, label = "done") { yes ->
            if (yes) Box(Modifier.size(34.dp).background(Color(0xFF1C7348), CircleShape), Alignment.Center) { Ico(Icons.Check, 20.dp, Color.White, "Allowed") }
            else Box(Modifier.size(34.dp).border(2.dp, look.line, CircleShape))
        }
    }
