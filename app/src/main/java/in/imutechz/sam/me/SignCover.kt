package `in`.imutechz.sam.me

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import `in`.imutechz.sam.core.Account
import `in`.imutechz.sam.ui.ChalkLoader
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.look

/** Covers the whole screen from the tap on "Continue with Google" until the person is in, so nothing jumps on the way. */
@Composable fun SignCover() {
    val step = Account.step
    // While it fades away it keeps its last words.
    var shown by remember { mutableStateOf(step) }; if (step != null) shown = step
    AnimatedVisibility(step != null, enter = fadeIn(tween(220)), exit = fadeOut(tween(420))) {
        BackHandler { if (Account.step is Account.Step.Opening) Account.leave() }
        Column(Modifier.fillMaxSize().background(look.whole).pointerInput(Unit) { detectTapGestures { } }.padding(28.dp).semantics { liveRegion = LiveRegionMode.Polite }, Arrangement.Center, Alignment.CenterHorizontally) {
            val s = shown
            ChalkLoader(done = s is Account.Step.Done)
            Spacer(Modifier.height(30.dp))
            AnimatedContent(when (s) { is Account.Step.Done -> if (s.name.isEmpty()) "You’re in" else "Hi, ${s.name}"; Account.Step.Checking -> "Signing you in"; else -> "Opening Google" }, transitionSpec = { fadeIn(tween(260, 90)) togetherWith fadeOut(tween(140)) using SizeTransform(clip = false) }, label = "words") { Text(it, Modifier.fillMaxWidth(), style = Type.title, textAlign = TextAlign.Center) }
        }
    }
}
