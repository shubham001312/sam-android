package `in`.imutechz.sam.ui

import `in`.imutechz.sam.core.Net
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import android.os.SystemClock
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import `in`.imutechz.sam.core.Update
import `in`.imutechz.sam.play.Player
import kotlinx.coroutines.delay

/** A new version is out: Update or Not now. Asked when SAM opens, once a day at most. */
@Composable internal fun AskUpdate() {
    val c = LocalContext.current; val life = LocalLifecycleOwner.current
    // Also when SAM comes back after a while: with music it can stay open for days.
    LaunchedEffect(Unit) { if (Update.isNew(c)) { delay(900); Toast.say("SAM is updated. You have version ${`in`.imutechz.sam.BuildConfig.VERSION_NAME}.") } }
    LaunchedEffect(Unit) { var looked = 0L; life.repeatOnLifecycle(Lifecycle.State.RESUMED) {
        if (looked > 0 && SystemClock.elapsedRealtime() - looked < 6 * 3600_000L) return@repeatOnLifecycle
        delay(if (looked == 0L) 1200 else 2500); val f = Update.look(); if (Net.online) looked = SystemClock.elapsedRealtime(); if (f == null) return@repeatOnLifecycle; Update.ahead(c, f)
        while (Nav.here.path in setOf("welcome", "allow") || Player.open || Sheet.content != null) delay(3000)
        if (Update.waiting(c)) { Update.start(c, f); Sheet.open { UpdateCard(f) } } else if (Update.mayAsk(f)) Sheet.open { UpdateCard(f) }
    } }
    LaunchedEffect(Unit) { life.repeatOnLifecycle(Lifecycle.State.RESUMED) {
        delay(9000); if (!`in`.imutechz.sam.me.Awake.due(c)) return@repeatOnLifecycle
        while (Nav.here.path in setOf("welcome", "allow") || Player.open || Sheet.content != null) delay(3000)
        `in`.imutechz.sam.me.Awake.ask(c)
    } }
}
/** One tap, and the new SAM is in. The first time Android wants its own switch turned on. */
@Composable fun UpdateCard(f: Update.Fresh) {
    val c = LocalContext.current; val step = Update.step
    DisposableEffect(Unit) { onDispose { Update.reset() } }
    // Back from the switch.
    LifecycleResumeEffect(Unit) { if (Update.step == Update.Step.Switch && Update.may(c)) Update.start(c, f); onPauseOrDispose { } }
    val (title, text) = when (step) {
        Update.Step.Ask -> "A new SAM is ready" to "Version ${f.name}. Your songs and settings stay."
        Update.Step.Switch -> "One switch, only this once" to "Turn on “Allow from this source” for SAM and come back. After that, updates take one tap."
        Update.Step.Loading -> "Getting version ${f.name}" to "Your songs and settings stay. SAM closes for a moment to finish."
        Update.Step.Installing -> "Installing version ${f.name}" to "SAM closes now. Tap the message “SAM is updated” to open it again."
        Update.Step.Failed -> "The update didn’t work" to "Check your internet and try again. Or let your browser get the file, then open it."
    }
    val busy = step == Update.Step.Loading || step == Update.Step.Installing
    if (busy) Box(Modifier.fillMaxWidth().padding(bottom = 14.dp), Alignment.Center) { androidx.compose.animation.Crossfade(step, animationSpec = tween(260), label = "update") { if (it == Update.Step.Installing) ChalkLoader(120.dp) else ChalkMeter(Update.part, 120.dp) } }
    Text(title, if (busy) Modifier.fillMaxWidth() else Modifier, style = Type.title, textAlign = if (busy) androidx.compose.ui.text.style.TextAlign.Center else null); Spacer(Modifier.height(6.dp)); Text(text, if (busy) Modifier.fillMaxWidth() else Modifier, color = look.muted, textAlign = if (busy) androidx.compose.ui.text.style.TextAlign.Center else null)
    Spacer(Modifier.height(18.dp)); if (busy) return
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Key(if (step == Update.Step.Failed) "Use browser" else "Not now", Modifier.weight(1f), quiet = true) { if (step == Update.Step.Failed) Update.browser(c); Sheet.close() }
        Key(when (step) { Update.Step.Ask -> "Update"; Update.Step.Switch -> "Open settings"; else -> "Try again" }, Modifier.weight(1f)) { if (step == Update.Step.Switch) Update.openSwitch(c) else Update.start(c, f) }
    }
}
