package `in`.imutechz.sam.chat

import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import `in`.imutechz.sam.core.Me
import `in`.imutechz.sam.core.Net
import `in`.imutechz.sam.core.Store
import `in`.imutechz.sam.learn.newEntry
import `in`.imutechz.sam.play.Player
import `in`.imutechz.sam.ui.Ico
import `in`.imutechz.sam.ui.Icons
import `in`.imutechz.sam.ui.Key
import `in`.imutechz.sam.ui.RoundKey
import `in`.imutechz.sam.ui.Side
import `in`.imutechz.sam.ui.Toast
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.look
import `in`.imutechz.sam.ui.tap
import kotlinx.coroutines.launch
import `in`.imutechz.sam.learn.fromStore

// ---- Below: next questions, what went wrong, and the box to write in
@Composable internal fun Footer(c: android.content.Context) = Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(top = 6.dp, bottom = 8.dp)) {
    val focus = remember { FocusRequester() }; val typed by remember { derivedStateOf { Chat.draft.text.isNotBlank() } }; val busy = Chat.busy; val editing = Chat.editing
    val tongues by fromStore("tongues") { Store.json<List<String>?>("tongues", null) }; val job by fromStore("me") { Me.now?.goals?.firstOrNull() == "job" }
    LaunchedEffect(editing) { if (editing != null) runCatching { focus.requestFocus() } }
    val idea = Chat.proposal
    if (idea != null && !busy) Key("Review " + listOf("note", "reminder", "video", "exam update")[idea.kind], Modifier.padding(horizontal = Side).padding(bottom = 8.dp).fillMaxWidth(), icon = Icons.Bell.takeIf { idea.kind == 1 } ?: Icons.Pen) { newEntry(idea) }
    else if (!busy && !typed && editing == null && Chat.history.lastOrNull()?.mine == false) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = Side).padding(bottom = 8.dp), Arrangement.spacedBy(8.dp)) {
        nextAsks(tongues).forEach { q -> Box(Modifier.heightIn(min = 44.dp).tap(shape = RoundedCornerShape(22.dp)) { tutor(q) }.background(look.card).padding(horizontal = 16.dp, vertical = 10.dp), Alignment.Center) { Text(q, style = Type.strong.copy(fontSize = Type.small.fontSize * 1.08f), maxLines = 1) } }
    }
    if (Chat.issue.isNotEmpty()) Text(Chat.issue, Modifier.fillMaxWidth().padding(horizontal = Side + 4.dp).padding(bottom = 8.dp).semantics { liveRegion = LiveRegionMode.Polite }, style = Type.small, color = look.alert)
    if (editing != null) Row(Modifier.fillMaxWidth().padding(start = Side + 6.dp, end = Side), verticalAlignment = Alignment.CenterVertically) { Ico(Icons.Pen, 17.dp, look.muted); Text("Changing your question. What came after it goes.", Modifier.weight(1f).padding(horizontal = 9.dp), style = Type.small, color = look.muted); RoundKey(Icons.Close, "Keep it as it was", icon = 19.dp, tint = look.muted) { Chat.dropEdit() } }

    val keyboard = LocalFocusManager.current
    Row(Modifier.padding(horizontal = Side).fillMaxWidth().background(look.card, RoundedCornerShape(30.dp)).padding(6.dp), verticalAlignment = Alignment.Bottom) {
        BasicTextField(Chat.draft, Modifier.weight(1f).focusRequester(focus).semantics { contentDescription = "Message" },
            // A long paste is cut to what the AI can read.
            inputTransformation = InputTransformation { if (length > Chat.LONGEST) replace(Chat.LONGEST, length, "") },
            textStyle = Type.body.copy(color = look.ink), cursorBrush = SolidColor(look.link), lineLimits = TextFieldLineLimits.MultiLine(1, 5),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Send), onKeyboardAction = { if (!Chat.busy) { Chat.send(); keyboard.clearFocus() } },
            decorator = { inner -> Box(Modifier.heightIn(min = 48.dp).padding(start = 14.dp, end = 4.dp, top = 12.dp, bottom = 12.dp), Alignment.CenterStart) { if (Chat.draft.text.isEmpty()) Text(if (job) "Ask about an exam or lesson…" else "Ask me anything…", style = Type.body, color = look.muted, maxLines = 1, overflow = TextOverflow.Ellipsis); inner() } })
        MicKey(c)
        RoundKey(if (busy) Icons.Stop else Icons.Send, if (busy) "Stop" else "Send", size = 48.dp, tint = Color.White, back = look.main, enabled = busy || typed) { if (busy) Chat.stop() else { Chat.send(); keyboard.clearFocus() } }
    }
    val line = Chat.line
    Text(when { !Net.online || line != null && line.connected == null -> "Chat is offline right now"; line == null -> " "; line.connected == true -> "Answers by ${line.by} AI. It can be wrong, so check what matters."; else -> "Chat is not switched on yet" },
        Modifier.fillMaxWidth().padding(horizontal = Side).padding(top = 7.dp), style = Type.small, color = look.muted, textAlign = TextAlign.Center)
}
private fun nextAsks(tongues: List<String>?) = listOf("Explain it simpler", "Give an example", "Quiz me on this") + listOfNotNull(mapOf("bangla" to "Say it in Bangla", "hindi" to "Say it in Hindi", "tamil" to "Say it in Tamil", "telugu" to "Say it in Telugu", "punjabi" to "Say it in Punjabi")[tongues?.firstOrNull { it != "english" }])

/** Asking Android takes a moment, so it is asked once. */
private var listens: Boolean? = null
/** The phone's own listener writes down what is said. Phones without one don't show the key. */
@Composable private fun MicKey(c: android.content.Context) {
    val can = listens ?: remember { (Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).resolveActivity(c.packageManager) != null).also { listens = it } }; if (!can) return
    val hear = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val said = r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.trim().orEmpty()
        if (said.isNotEmpty()) Chat.write((Chat.draft.text.toString().trimEnd() + " " + said).trim().take(Chat.LONGEST))
    }
    RoundKey(Icons.Mic, "Speak your question", size = 48.dp, tint = look.link) {
        Voice.stop(); if (Player.playing) Player.pause()
        runCatching { hear.launch(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(RecognizerIntent.EXTRA_LANGUAGE, Voice.hears).putExtra(RecognizerIntent.EXTRA_PROMPT, "Ask your question")) }.onFailure { Toast.say("Couldn’t listen on this phone. Type your question instead.") }
    }
}
