package `in`.imutechz.sam.play

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import `in`.imutechz.sam.core.Item
import `in`.imutechz.sam.core.J
import `in`.imutechz.sam.core.Net
import `in`.imutechz.sam.music.num
import `in`.imutechz.sam.music.str
import `in`.imutechz.sam.ui.Ghost
import `in`.imutechz.sam.ui.Quiet
import `in`.imutechz.sam.ui.Toast
import `in`.imutechz.sam.ui.Type
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlin.math.abs

@Serializable internal data class Word(val t: Double, val w: String)
@Serializable internal data class Words(val timed: List<Word> = emptyList(), val plain: String = "")

/** Words of songs from LRCLIB, a free public collection. Found words stay on the phone for a month. */
internal object Lyrics {
    private val tag = Regex("\\[(\\d+):(\\d+(?:\\.\\d+)?)]")
    private val missing = HashSet<String>()
    /** How many seconds the person moved the words of a song. */
    val shifts = HashMap<String, Double>()

    private fun title(s: Item) = s.title.replace(Regex("\\s*[(\\[].*?[)\\]]"), "").split(Regex("\\s*[|｜]\\s*"))[0].replace(Regex("\\s+-\\s+.*(?:remaster|version|edit).*$", RegexOption.IGNORE_CASE), "").trim().ifEmpty { s.title }
    /** Null when nobody wrote them down. Throws when the question itself failed. */
    suspend fun of(s: Item, len: Double, clip: Boolean): Words? {
        val name = title(s); val by = s.by.split(Regex(", | & | · "))[0]; val key = "sam:lyrics/${name.lowercase()}/${by.lowercase()}" + if (clip) "/clip" else ""; if (key in missing) return null
        val t = Net.kept(key, 30 * 86400_000L, { it.isNotEmpty() }) { find(name, by, len)?.let { J.encodeToString(Words.serializer(), it) } ?: "" }
        if (t.isEmpty()) { missing += key; return null }; return runCatching { J.decodeFromString(Words.serializer(), t) }.getOrNull()
    }
    private suspend fun ask(vararg q: Pair<String, String>) = (J.parseToJsonElement(Net.text(Net.url("https://lrclib.net/api/search", *q), mapOf("User-Agent" to "SAM"))) as? JsonArray).orEmpty()
    private suspend fun find(name: String, by: String, len: Double): Words? {
        var all = ask("track_name" to name, "artist_name" to by); if (all.isEmpty()) all = ask("q" to "$name $by")
        if (all.isEmpty()) all = ask("track_name" to name).filter { len <= 0 || abs(it.num("duration") - len) < 4 }
        val far = { d: Double -> if (len > 0) abs(d - len) else 0.0 }
        val x = all.filter { it.str("syncedLyrics").isNotEmpty() || it.str("plainLyrics").isNotEmpty() }.minByOrNull { far(it.num("duration")) - if (it.str("syncedLyrics").isNotEmpty()) 8 else 0 } ?: return null
        val synced = x.str("syncedLyrics")
        val timed = if (far(x.num("duration")) < 25) synced.lines().flatMap { l -> val w = l.replace(tag, "").trim(); tag.findAll(l).map { m -> Word(m.groupValues[1].toDouble() * 60 + m.groupValues[2].toDouble(), w) } }.sortedBy { it.t } else emptyList()
        return if (timed.isNotEmpty()) Words(timed) else Words(plain = x.str("plainLyrics").ifEmpty { synced.replace(tag, "").lines().joinToString("\n") { it.trim() } })
    }
}

private sealed interface Got { data object Failed : Got; data class Here(val words: Words?) : Got }
@Composable internal fun LyricsPane(s: Item, modifier: Modifier = Modifier) = Box(modifier.fillMaxWidth()) {
    if (s.live) return@Box Quiet("Live radio has no lyrics")
    val clip = Player.video && s.clip != null; val key = s.face + clip
    var again by remember { mutableIntStateOf(0) }; var got by remember(key) { mutableStateOf<Got?>(null) }
    LaunchedEffect(key, again) { got = null; got = try { Got.Here(Lyrics.of(s, if (Player.length > 0) Player.length else s.d, clip)) } catch (e: CancellationException) { throw e } catch (e: Exception) { Got.Failed } }
    when (val g = got) {
        null -> Column(Modifier.fillMaxWidth().padding(top = 26.dp).semantics { contentDescription = "Loading lyrics" }, Arrangement.spacedBy(20.dp)) { for (w in listOf(.82f, .56f, .7f, .82f, .56f, .7f)) Ghost(Modifier.fillMaxWidth(w).height(22.dp), RoundedCornerShape(9.dp)) }
        Got.Failed -> Scrolls { Quiet(if (Net.online) "The lyrics didn’t load" else "No internet", if (Net.online) "" else "Lyrics you opened before still work.", key = "Try again") { again++ } }
        is Got.Here -> { val w = g.words; if (w == null) Scrolls { Quiet("No lyrics for this song", "Nobody has written them down yet.") } else if (w.timed.isNotEmpty()) Running(w.timed, key) else Scrolls { Text(w.plain, Modifier.padding(vertical = 16.dp), style = Type.body.copy(fontSize = 18.sp, lineHeight = 29.sp), color = Color.White) } }
    }
}
@Composable private fun Scrolls(content: @Composable () -> Unit) = Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) { content() }

/** Words that follow the song. Touching a line goes there; scrolling by hand is left alone for a few seconds. */
@Composable private fun Running(lines: List<Word>, key: String) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val list = rememberLazyListState(); val now = songClock(180); var shift by remember(key) { mutableDoubleStateOf(Lyrics.shifts[key] ?: 0.0) }; var heldUntil by remember { mutableLongStateOf(0L) }
    val on by remember(lines, now) { derivedStateOf { val t = now.value + shift + .15; val k = lines.binarySearchBy(t) { it.t }; if (k >= 0) k else -k - 2 } }
    val pulled by list.interactionSource.collectIsDraggedAsState()
    LaunchedEffect(pulled) { if (pulled) heldUntil = Long.MAX_VALUE else if (heldUntil != 0L) heldUntil = System.currentTimeMillis() + 3500 }
    LaunchedEffect(on, lines) { if (System.currentTimeMillis() > heldUntil) list.animateScrollToItem(maxOf(0, on)) }
    LazyColumn(Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithCache { val fade = Brush.verticalGradient(0f to Color.Transparent, .12f to Color.Black, .84f to Color.Black, 1f to Color.Transparent); onDrawWithContent { drawContent(); drawRect(fade, blendMode = BlendMode.DstIn) } },
        list, PaddingValues(top = maxHeight * .34f, bottom = maxHeight * .6f)) {
        itemsIndexed(lines, key = { k, _ -> k }) { k, l ->
            val here = k == on; val a by animateFloatAsState(if (here) 1f else .5f, tween(250), label = "line"); val z by animateFloatAsState(if (here) 1.04f else 1f, tween(250), label = "line")
            Text(l.w.ifEmpty { "♪" }, Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClickLabel = "Play from here", role = Role.Button) { heldUntil = 0; Player.seek(maxOf(0.0, l.t - shift)) }
                .padding(top = 9.dp, bottom = 9.dp, end = 14.dp).graphicsLayer { compositingStrategy = CompositingStrategy.ModulateAlpha; alpha = a; scaleX = z; scaleY = z; transformOrigin = TransformOrigin(0f, .5f) }, style = Type.title.copy(fontSize = 23.sp, lineHeight = 29.sp, fontWeight = FontWeight(700)), color = Color.White)
        }
    }
    val move = { d: Double -> shift += d; Lyrics.shifts[key] = shift; Toast.say(if (shift == 0.0) "Lyrics as they were" else "Lyrics ${abs(shift)} s ${if (shift > 0) "earlier" else "later"}") }
    Row(Modifier.align(Alignment.BottomEnd).padding(bottom = 4.dp).background(Color(0xFF2B2835), CircleShape).border(1.dp, Color(0x40FFFFFF), CircleShape), verticalAlignment = Alignment.CenterVertically) {
        Nudge("−", "Lyrics earlier") { move(.5) }; Text("Timing", style = Type.small.copy(fontSize = 12.sp), color = Color.White); Nudge("+", "Lyrics later") { move(-.5) }
    }
}
@Composable private fun Nudge(sign: String, label: String, onClick: () -> Unit) = Box(Modifier.clip(CircleShape).clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = label }.heightIn(min = 44.dp).padding(horizontal = 16.dp), Alignment.Center) { Text(sign, style = Type.head, color = Color.White) }
