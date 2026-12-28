package `in`.imutechz.sam.me

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import `in`.imutechz.sam.core.Account
import `in`.imutechz.sam.core.Entries
import `in`.imutechz.sam.core.Me
import `in`.imutechz.sam.core.Store
import `in`.imutechz.sam.core.main
import `in`.imutechz.sam.feed.Cinema
import `in`.imutechz.sam.play.Player
import `in`.imutechz.sam.ui.Key
import `in`.imutechz.sam.ui.Nav
import `in`.imutechz.sam.ui.Orbit
import `in`.imutechz.sam.ui.Sheet
import `in`.imutechz.sam.ui.SketchDisc
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.Whirl
import `in`.imutechz.sam.ui.look
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Notes and reminders were promised to stay on the phone. They go to the account only after a yes, and SAM asks once. */
internal object KeepNotes {
    private var job: Job? = null
    private val calm = setOf("music", "music/library", "music/profile", "home", "careers", "courses", "saves", "alerts")
    private fun wanted() = Account.user != null && Store["notesKept"] == null && Store["notesAsked"] == null && Me.now != null && Entries.all.any { !it.cycle }
    private fun quiet() = Player.seen && Nav.here.path in calm && Sheet.content == null && !Player.open && !Player.playing && Cinema.owner == null && Account.step == null && !Orbit.on && !Whirl.on
    /** Called now and then while somebody is signed in. It waits until the person has been on one page for a few seconds with nothing else going on. */
    fun ask() {
        if (job?.isActive == true || !wanted()) return
        job = main.launch { while (wanted()) { val page = Nav.here.id; if (quiet()) { delay(4000); if (quiet() && Nav.here.id == page && wanted()) return@launch show() }; delay(3000) } }
    }
    private fun show() {
        Store["notesAsked"] = "1"
        Sheet.open {
            Box(Modifier.fillMaxWidth(), Alignment.Center) { SketchDisc("pencil", Color(Tone.you), 72.dp) }; Spacer(Modifier.height(14.dp))
            Text("Keep your notes too?", Modifier.fillMaxWidth(), style = Type.title, textAlign = TextAlign.Center); Spacer(Modifier.height(8.dp))
            Text("Your notes and reminders are only on this phone. Keep them with your SAM account, and they are there on every phone where you sign in." + if (Me.she) " Everything in PIKU stays on this phone." else "", Modifier.fillMaxWidth(), color = look.muted, textAlign = TextAlign.Center); Spacer(Modifier.height(18.dp))
            Key("Keep them", Modifier.fillMaxWidth()) { Sheet.close(); Account.keepNotes(true) }; Spacer(Modifier.height(10.dp))
            Key("Only on this phone", Modifier.fillMaxWidth(), quiet = true) { Sheet.close(); Account.keepNotes(false) }; Spacer(Modifier.height(10.dp))
            Text("You can change it in Settings, Your data.", Modifier.fillMaxWidth(), style = Type.small, color = look.muted, textAlign = TextAlign.Center)
        }
    }
}
