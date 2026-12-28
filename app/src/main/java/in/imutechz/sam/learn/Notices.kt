package `in`.imutechz.sam.learn

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import `in`.imutechz.sam.core.Account
import `in`.imutechz.sam.ui.Panel
import `in`.imutechz.sam.ui.Sketch
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.look

/** The official updates, kept while SAM is open, and what they change in the job list. */
object Notices {
    var all by mutableStateOf<List<Notice>?>(null); private set
    /** What the phone has is shown at once, so slow internet never holds a page back. Then the newest ones, when the site answers. */
    suspend fun load() { if (all == null) { val had = Jobs.kept(); if (all == null) all = had }; Jobs.fresh()?.let { all = it } }
    private val videoId = Regex("[\\w-]{11}")
    private val official = Regex("^https://(?:[\\w.-]+\\.)?(?:gov\\.in|nic\\.in|aai\\.aero|cris\\.org\\.in|csir\\.res\\.in)/")
    /** When job [j] can be applied for: 2, 3 or 4. The newest official notice wins over the list. */
    fun applies(j: Job): Int = all?.firstOrNull { it.role == j.i && it.eligibility in 2..4 && official.containsMatchIn(it.url) }?.eligibility ?: j.when_
    /** The newest guide video for job [j]. */
    fun guide(j: Job): String = all?.firstOrNull { it.role == j.i && it.video?.matches(videoId) == true }?.video ?: j.video
}
/** The updates for a page: null until they are read. */
@Composable internal fun notices(): List<Notice>? { LaunchedEffect(Unit) { Notices.load() }; return Notices.all }

internal val eligibility = listOf("", "", "Final semester", "Degree by cutoff", "Graduate only")

/** One official update. */
@Composable internal fun NoticeCard(x: Notice, modifier: Modifier = Modifier) { val c = LocalContext.current
    Panel(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) { Sketch("inbox", 40.dp); Spacer(Modifier.width(12.dp)); Text("Source update · ${dayText(x.date)}", style = Type.small, color = look.muted) }
        Spacer(Modifier.height(8.dp)); Text(x.title, style = Type.head)
        if (x.body.isNotBlank()) { Spacer(Modifier.height(5.dp)); Text(x.body, style = Type.body) }
        if (x.url.startsWith("https://")) WordLink("Read source", Modifier.padding(top = 4.dp), out = true) { Account.browse(c, x.url) }
    }
}
