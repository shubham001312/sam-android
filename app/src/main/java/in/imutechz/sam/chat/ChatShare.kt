package `in`.imutechz.sam.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import `in`.imutechz.sam.core.Net
import `in`.imutechz.sam.ui.Ghost
import `in`.imutechz.sam.ui.Icons
import `in`.imutechz.sam.ui.Key
import `in`.imutechz.sam.ui.Nav
import `in`.imutechz.sam.ui.Option
import `in`.imutechz.sam.ui.Quiet
import `in`.imutechz.sam.ui.Side
import `in`.imutechz.sam.ui.TopBar
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.bottomRoom
import `in`.imutechz.sam.ui.look
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable internal fun ShareSheet(what: List<Msg>) = Column {
    val c = LocalContext.current; val scope = rememberCoroutineScope()
    var step by remember { mutableIntStateOf(0) }; var url by remember { mutableStateOf("") }; var wrong by remember { mutableStateOf("") }   // 0 choose, 1 making, 2 ready, 3 failed
    fun make() { step = 1; scope.launch {
        try { url = Chat.link(what); step = 2 } catch (e: CancellationException) { throw e } catch (e: Exception) {
            wrong = when (e.message) { "413" -> "This chat is too long for a link. Share one answer instead."; "429" -> "That was a lot of links. Try again in an hour."; else -> "Check your internet and try again." }; step = 3 }
    } }
    when (step) {
        0 -> {
            Name("Share"); Option(Icons.Share, "Send as text") { sendText(c, bareText(Chat.words(what))) }; Option(Icons.Copy, "Copy text") { copyAnswer(c, Chat.words(what)) }; Option(Icons.Out, "Make a link", close = false) { make() }
            Text("Anyone with the link can read ${if (what.size > 2) "this chat" else "this answer"}. It works for six months.", Modifier.padding(10.dp), style = Type.small, color = look.muted)
        }
        1 -> { Name("Making your link…"); Ghost(Modifier.padding(10.dp).fillMaxWidth().height(24.dp)) }
        2 -> {
            Name("Your link is ready"); SelectionContainer { Text(url, Modifier.padding(horizontal = 10.dp, vertical = 6.dp), style = Type.strong, color = look.link) }
            Option(Icons.Copy, "Copy link") { copyText(c, url) }; Option(Icons.Share, "Send link") { sendText(c, url) }
        }
        else -> { Name("Couldn’t make a link"); Text(wrong, Modifier.padding(horizontal = 10.dp, vertical = 4.dp), color = look.muted); Option(Again, "Try again", close = false) { make() } }
    }
}

// ---- A chat somebody shared
private sealed interface Got { data object Wait : Got; class Here(val l: List<Msg>) : Got; class No(val gone: Boolean) : Got }
@kotlinx.serialization.Serializable private data class Shared(val messages: List<Msg>)
@Composable fun SharedPage(id: String) {
    var round by remember { mutableIntStateOf(0) }
    val got by produceState<Got>(Got.Wait, id, round) {
        value = Got.Wait; if (!Regex("[\\w-]{12}").matches(id)) { value = Got.No(true); return@produceState }
        value = try { val t = Net.get("/share?id=$id"); Got.Here(withContext(Dispatchers.Default) { `in`.imutechz.sam.core.J.decodeFromString<Shared>(t).messages.onEach { if (!it.mine) cut(it.content) } }) } catch (e: CancellationException) { throw e } catch (e: Exception) { Got.No(e.message == "404") }
    }
    Column(Modifier.fillMaxSize()) {
        TopBar("Shared chat")
        when (val g = got) {
            Got.Wait -> Column(Modifier.padding(Side), Arrangement.spacedBy(14.dp)) { Box(Modifier.fillMaxWidth(), Alignment.CenterEnd) { Ghost(Modifier.fillMaxWidth(.6f).height(48.dp), RoundedCornerShape(21.dp)) }; listOf(1f, .92f, .97f, .6f).forEach { Ghost(Modifier.fillMaxWidth(it).height(18.dp)) } }
            is Got.No -> if (g.gone) Quiet("This link no longer works", "Shared chats are kept for six months.", icon = Icons.Words, key = "Open SAM") { Nav.root("home") }
                else Quiet("Couldn’t open this chat", if (Net.online) "SAM’s server didn’t answer. Try again in a moment." else "You are offline. Connect and try again.", icon = Icons.Words, key = "Try again") { round++ }
            is Got.Here -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = Side, end = Side, top = 6.dp, bottom = bottomRoom()), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                itemsIndexed(g.l, contentType = { _, m -> m.role }) { _, m -> if (m.mine) Bubble(m.content) else SelectionContainer { Answer(m.content, Modifier.padding(horizontal = 4.dp)) } }
                item { Box(Modifier.fillMaxWidth().padding(top = 6.dp), Alignment.Center) { Key("Ask SAM yourself") { Nav.go("chat") } } }
            }
        }
    }
}
