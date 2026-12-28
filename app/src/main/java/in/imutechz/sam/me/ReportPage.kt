package `in`.imutechz.sam.me

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import `in`.imutechz.sam.core.Log
import `in`.imutechz.sam.ui.Key
import `in`.imutechz.sam.ui.Sheet
import `in`.imutechz.sam.ui.Toast
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.look

/** "Report a problem" in Profile: the person's own words, with SAM's technical log beside them. */
internal fun reportSheet() = Sheet.open { ReportBox() }

@Composable private fun ReportBox() {
    val c = LocalContext.current; var words by rememberSaveable { mutableStateOf("") }; val fine = words.isNotBlank()
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp)) {
        Text("Report a problem", style = Type.title)
        Text("What went wrong, and what did you do just before?", color = look.muted)
        BasicTextField(words, { words = it.take(1000) }, Modifier.fillMaxWidth().semantics { contentDescription = "What went wrong" }, textStyle = Type.body.copy(color = look.ink), cursorBrush = SolidColor(look.link), keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)) { field ->
            Box(Modifier.fillMaxWidth().background(look.soft, RoundedCornerShape(20.dp)).border(1.dp, look.line, RoundedCornerShape(20.dp)).padding(16.dp).heightIn(min = 110.dp)) { if (words.isEmpty()) Text("For example: the song stops when I lock the phone", color = look.muted); field() }
        }
        Text("SAM adds its version, your phone’s model and its own error log. Not your name, songs, chats or period dates.", style = Type.small, color = look.muted)
        Key("Send", Modifier.fillMaxWidth(), enabled = fine) { Log.tell(words.trim()); Sheet.close(); Toast.say("Thank you. Your report is on its way.") }
        Key("Copy the report", Modifier.fillMaxWidth(), quiet = true) {
            c.getSystemService(android.content.ClipboardManager::class.java).setPrimaryClip(android.content.ClipData.newPlainText("SAM report", Log.text(words.trim()))); Toast.say("Copied")
        }
    }
}
