package `in`.imutechz.sam.me

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.look
import `in`.imutechz.sam.ui.typing

/** The welcome's question after the languages: a few taps, and the first songs are not everybody's songs. Nobody has to answer. */
@Composable internal fun SingerStep(m: Meet, go: () -> Unit) {
    val w = m.wall; val n = w.chosen.size
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        TopRow(m)
        SingerWall(w, Modifier.weight(1f)) {
            Column(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 10.dp)) {
                Text("Who do you like to hear?", Modifier.semantics { heading() }, style = Type.big)
                Text("Tap a few singers. Your first songs start from them.", Modifier.padding(top = 6.dp), style = Type.body.copy(fontSize = 17.sp), color = look.muted)
            }
        }
        // While the keyboard is open the faces need the room.
        if (!typing()) Box(Modifier.padding(top = 8.dp).foot(m).padding(horizontal = 24.dp)) { InkKey(if (n == 0) "Skip this" else if (n < 3) "Go on with $n" else "Done", onClick = go) }
    }
}
