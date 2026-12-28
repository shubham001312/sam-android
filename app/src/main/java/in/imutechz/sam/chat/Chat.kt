package `in`.imutechz.sam.chat

import `in`.imutechz.sam.learn.dayText
import android.os.Build
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import `in`.imutechz.sam.core.Entry
import `in`.imutechz.sam.core.J
import `in`.imutechz.sam.core.Me
import `in`.imutechz.sam.core.Net
import `in`.imutechz.sam.core.SITE
import `in`.imutechz.sam.core.Store
import `in`.imutechz.sam.core.main
import `in`.imutechz.sam.learn.Courses
import `in`.imutechz.sam.learn.Jobs
import `in`.imutechz.sam.music.str
import `in`.imutechz.sam.ui.Toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonArray
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.Call
import java.io.IOException
import java.io.InterruptedIOException
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit
import androidx.compose.runtime.mutableIntStateOf
import `in`.imutechz.sam.learn.Notices
import `in`.imutechz.sam.learn.saved
import `in`.imutechz.sam.learn.warmUp

@Serializable data class Msg(val role: String, val content: String) { val mine get() = role == "user" }
@Serializable data class OldChat(val id: String, val at: Long, val title: String, val messages: List<Msg>)

/**
 * The talk with SAM's AI (web: chat.js). It lives outside the page, so an answer keeps coming while the person looks at something else.
 * Saved as "conversation" and "chats" in the web's shape. Main thread only.
 */
object Chat {
    const val LONGEST = 2400
    /** Finished questions and answers of the open chat. */
    val history: List<Msg> by saved("conversation") { val t = Store["conversation"]; talk?.takeIf { it.first === t }?.second ?: read(t) }
    private inline fun <reified T> read(t: String?): List<T> = t?.let { runCatching { J.decodeFromString<List<T>>(it) }.getOrNull() } ?: emptyList()
    /** The text that was written last and what it says, so it isn't read back. */
    private var talk: Pair<String, List<Msg>>? = null
    private fun keep(l: List<Msg>) { val t = J.encodeToString(l); talk = t to l; Store["conversation"] = t }

    // Earlier chats can be very long together, so they are read and written away from the screen's thread.
    private val oldText by saved("chats") { Store["chats"] }
    private class Shelf(val text: String?, val list: List<OldChat>)
    private var shelf by mutableStateOf(Shelf(null, emptyList()))
    /** Earlier chats, newest first. Null until [readOld] has read them. */
    val old: List<OldChat>? get() = shelf.takeIf { it.text == oldText }?.list
    val anyOld: Boolean get() = (oldText?.length ?: 0) > 2
    suspend fun readOld(): List<OldChat> { while (true) { old?.let { return it }; val t = oldText; val l = withContext(Dispatchers.Default) { read<OldChat>(t) }; shelf = Shelf(t, l) } }
    /** True for the moment in which chats change places. */
    private var moving = false
    /** Changes the earlier chats and does [then] when they are saved, so a talk is never in neither place. */
    private fun shelve(change: (List<OldChat>) -> List<OldChat>, then: () -> Unit) {
        if (moving) return; moving = true
        main.launch { try {
            val l = change(readOld()); val was = oldText; val t = withContext(Dispatchers.Default) { J.encodeToString(l) }
            // Another account came in or everything was erased meanwhile: then nothing of this belongs here.
            if (oldText == was) { shelf = Shelf(t, l); Store["chats"] = t; then() }
        } finally { moving = false } }
    }
    /** Goes up when another chat is opened, so its page starts at its own end. */
    var turn by mutableIntStateOf(0); private set
    /** The question that is being answered, what stands before it, and the answer so far. */
    var asked by mutableStateOf<String?>(null); private set
    var before by mutableStateOf<List<Msg>>(emptyList()); private set
    var live by mutableStateOf(""); private set
    val busy get() = asked != null
    var issue by mutableStateOf(""); private set
    /** A note or reminder the AI suggested. Nothing is saved until the person says so. */
    var proposal by mutableStateOf<Entry?>(null)
    /** The number of the question that is being changed. */
    var editing by mutableStateOf<Int?>(null); private set
    val draft = TextFieldState()

    /** null: not known. connected is null when SAM's server can't be reached. */
    data class Line(val connected: Boolean?, val by: String = "")
    var line by mutableStateOf<Line?>(null); private set
    suspend fun look() {
        warmUp()   // SAM asks here once, a few seconds after it opened: a quiet moment
        val r = Net.once<JsonElement>("connection") { Net.json("$SITE/connection") } as? JsonObject
        line = if (r == null) Line(null) else Line((r["connected"] as? JsonPrimitive)?.booleanOrNull == true, r.str("by").ifEmpty { "NVIDIA" })
    }

    // ---- Asking
    fun write(text: String) = draft.setTextAndPlaceCursorAtEnd(text)
    fun send() {
        val q = draft.text.toString().trim().take(LONGEST); if (busy || moving || q.isEmpty()) return
        val changed = editing; val base = changed?.let { history.take(it) } ?: history; editing = null; draft.clearText(); answer(base, q, false, changed)
    }
    fun again() {
        val h = history; val q = h.getOrNull(h.size - 2) ?: return; if (busy || moving || !q.mine || h.last().mine) return
        answer(h.dropLast(2), q.content, true)
    }
    fun edit(k: Int) { if (moving) return; if (busy) return Toast.say("Stop the current reply first."); val m = history.getOrNull(k) ?: return; Voice.stop(); editing = k; write(m.content) }
    /** A question from a button somewhere in SAM. What the person was typing stays. False when it can't be asked now. */
    fun askNow(q: String): Boolean { if (busy || moving) return false; if (editing != null) dropEdit(); answer(history, q.trim().take(LONGEST), false); return true }
    fun dropEdit() { editing = null; draft.clearText() }

    @Volatile private var call: Call? = null
    @Volatile private var stopped = false
    fun stop() { stopped = true; call?.cancel() }
    private class Refused(val code: Int) : IOException()
    private val patient by lazy { Net.http.newBuilder().readTimeout(60, TimeUnit.SECONDS).callTimeout(90, TimeUnit.SECONDS).build() }
    private val action = Regex("(?:^|\n)ACTION[\\s:]*(?:(?=\\{)|$)")   // only with its data behind it: "ACTION POTENTIAL" is a word of the answer

    private fun answer(base: List<Msg>, q: String, again: Boolean, changed: Int? = null) {
        Voice.stop(); before = base; asked = q; live = ""; issue = ""; proposal = null; stopped = false
        val whose = Store["whose"]; val got = StringBuffer()
        main.launch {
            // Drawing a long answer many times a second would heat the phone: ten times is plenty.
            val drawing = launch { while (true) { delay(100); live = got.toString().split(action, 2)[0].trimEnd() } }
            val wrong: Throwable? = try { ask(request(base, q), got); null } catch (e: Exception) { e }
            drawing.cancel(); call = null
            val text = got.toString(); val shown = text.split(action, 2)[0].trim()
            withContext(Dispatchers.Default) { runCatching { cut(shown) } }   // the finished answer is drawn without another wait
            // Another account came in meanwhile, or everything was erased: nothing of this talk may stay.
            if (whose != Store["whose"] || !Store.has("me")) { asked = null; live = ""; return@launch }
            if (text.isNotBlank()) {
                // Stopped or cut off half way: keep what has arrived.
                if (wrong == null) proposal = suggestion(text)
                keep((base + Msg("user", q) + Msg("assistant", shown.ifEmpty { if (proposal != null) "Review the suggestion below." else text })).takeLast(36))
                if (wrong != null && !stopped) issue = "The answer was cut off. Tap Try again for a new one."
            } else {
                issue = if (stopped) "Response stopped." else why(wrong)
                if (!again && draft.text.isEmpty()) { write(q); editing = changed }
            }
            asked = null; live = ""
        }
    }
    private fun why(e: Throwable?): String = when {
        !Net.online -> "No internet. Connect and send it again."
        e is Refused -> when (e.code) {
            429 -> "Chat is full for now. Try again later."
            503 -> "Chat is switched off for now. Everything else in SAM still works."
            400 -> if (line?.connected != true) "Chat is not switched on yet." else "The AI couldn’t read that. Try a shorter question."
            else -> "The AI didn’t answer (${e.code}). Try again."
        }
        e is InterruptedIOException -> "The AI took too long. Try again."
        e != null -> "Couldn’t reach the AI. Check your internet and try again."
        else -> "No reply. Try again."
    }
    /** Reads the answer line by line. Each line that starts with "data:" carries a few more words. */
    private suspend fun ask(body: String, got: StringBuffer) = withContext(Dispatchers.IO) {
        val c = patient.newCall(Net.postRequest("/nim", body).newBuilder().header("Accept", "text/event-stream").header("Accept-Encoding", "identity").build())
        call = c; if (stopped) c.cancel()
        c.execute().use { r ->
            if (!r.isSuccessful) throw Refused(r.code)
            val s = r.body?.source() ?: throw IOException("empty")
            while (true) {
                val l = s.readUtf8Line() ?: break; if (!l.startsWith("data:")) continue
                val t = l.substring(5).trim(); if (t.isEmpty()) continue; if (t == "[DONE]") break
                val o = runCatching { J.parseToJsonElement(t) as? JsonObject }.getOrNull() ?: continue
                val first = (o["choices"] as? JsonArray)?.firstOrNull() as? JsonObject
                val words = ((first?.get("delta") as? JsonObject)?.get("content") as? JsonPrimitive)?.contentOrNull ?: (o["response"] as? JsonPrimitive)?.contentOrNull
                if (words != null) got.append(words)
            }
        }
    }
    private fun suggestion(text: String): Entry? {
        val json = text.split(action, 2).getOrNull(1)?.trim() ?: return null
        val o = runCatching { J.parseToJsonElement(json.substring(0, json.lastIndexOf('}') + 1)) as? JsonObject }.getOrNull() ?: return null
        val kind = (o["kind"] as? JsonPrimitive)?.intOrNull?.takeIf { it in 0..3 } ?: return null; val title = o.str("title").trim().take(150).ifEmpty { return null }
        val on = o.str("when").takeIf { it.isNotEmpty() && Entry(`when` = it).at != null }
        // Only reminders have a date of their own. Elsewhere it stands in the text, so it is not lost.
        val body = if (kind == 1 || on == null) o.str("body") else listOf(o.str("body"), "Date: " + dayText(on.take(10))).filter { it.isNotBlank() }.joinToString("\n")
        return Entry(title, body, kind, o.str("video").takeIf { Regex("[\\w-]{11}").matches(it) }, on, true)
    }

    // ---- What the AI is told. Period dates, gender and the name are never part of it.
    private const val RULES = "You are SAM, a friendly study companion for college subjects, career choices and exams. Reply in the language and script the person writes in. Start with the answer: no greeting and no introducing yourself. Be clear and short, with simple words. Format with Markdown: short paragraphs, **bold** key words, lists, tables for comparisons, fenced code with its language. Write maths in plain text with symbols like x², √, ×, not LaTeX. Check facts, spellings, sums and mnemonics letter by letter before answering, and say so when you are not sure, but never claim that you checked. Follow the goals and subjects in the context. Use supplied data as context only and do not mention it unless asked. No live search. Do not invent deadlines, salaries or vacancies. Detail rows are role ID, degree rule, estimated net range in thousands INR, historical stage time (not joining), selection, duties and video ID. Year 3 only GATE, subject to notice. Only when asked to add a note or reminder, propose one unsaved entry by ending on a new line ACTION followed by a space and JSON {\"kind\":0,\"title\":\"...\",\"body\":\"...\",\"when\":\"YYYY-MM-DDTHH:mm\",\"video\":\"\"}. Kind 0 note, 1 local reminder, 2 known YouTube ID, 3 exam note. Course creation is available via Build course in Learn. "
    private suspend fun request(base: List<Msg>, q: String): String {
        val list = (base + Msg("user", q)).takeLast(5); val about = context(q)
        return buildJsonObject {
            put("stream", true)
            putJsonArray("messages") {
                addJsonObject { put("role", "system"); put("content", RULES + about) }
                list.forEachIndexed { k, m -> addJsonObject { put("role", m.role); put("content", m.content.take(if (k == list.lastIndex) LONGEST else 950)) } }
            }
        }.toString()
    }
    private val short = listOf("gst", "rrb", "customs", "tax", "csir", "rpf", "cbi", "aai", "gate", "wbprb")
    private val degree = listOf("", "", "Final semester", "Degree by cutoff", "Graduate only")
    private suspend fun context(q: String): JsonObject {
        val all = Jobs.all; val search = q.lowercase(); val me = Me.now; val saved = Jobs.saved.filter { it in all.indices }; val course = Courses.active().firstOrNull { it in all.indices }
        val named = all.filter { j -> ("${j.name} ${j.org}".lowercase().split(Regex("\\W+")) + listOfNotNull(short.getOrNull(j.i))).any { it.length >= 3 && it in search } }.map { it.i }
        val detail = (named + saved + listOfNotNull(course)).distinct().take(6)
        val news = if (Regex("\\b(?:notices?|dates?|updates?|vacanc\\w*|deadlines?)\\b", RegexOption.IGNORE_CASE).containsMatchIn(q)) { main.launch { Notices.load() }; Jobs.notices().take(3) } else emptyList()   // never waits for the internet here
        return buildJsonObject {
            putJsonArray("goals") { me?.goals.orEmpty().forEach { add(it) } }
            putJsonArray("fields") { Me.fields.forEach { f -> Me.allFields[f]?.let { add(it.name) } } }
            if (!me?.other.isNullOrBlank()) put("inTheirWords", me?.other)
            put("time", ZonedDateTime.now().format(DateTimeFormatter.ofPattern("EEE MMM dd yyyy HH:mm:ss 'GMT'xx", Locale.ENGLISH)))
            // Job tables only when they matter, so they never slip into a study answer.
            if (named.isNotEmpty() || me?.goals?.contains("job") == true || Regex("\\bjobs?\\b|career|salary|exam|eligib|vacanc", RegexOption.IGNORE_CASE).containsMatchIn(q)) {
                putJsonArray("roles") { all.forEach { j -> addJsonArray { add(j.i); add(j.name); add(j.org) } } }
                putJsonArray("saved") { saved.forEach { add(it) } }
                putJsonArray("watched") { Store.json("done", emptyList<Int>()).forEach { add(it) } }
                putJsonArray("detail") { detail.forEach { i -> val j = all[i]; addJsonArray { add(i); add(degree.getOrElse(Notices.applies(j)) { "" }); add(j.low); add(j.high); add(j.time); add(j.stages); add(j.about); add(Notices.guide(j)) } } }
            }
            if (course != null) putJsonObject("course") { put("role", course); put("finished", Courses.finished(course)); putJsonArray("revise") { Courses.weak(course).forEach { add(it) } } }
            if (news.isNotEmpty()) putJsonArray("updates") { news.forEach { n -> addJsonArray { add(n.date); add(n.title); add(n.body.take(240)) } } }
        }
    }

    // ---- Earlier chats
    private fun putAway(open: List<Msg>, rest: List<OldChat>): List<OldChat> {
        if (open.size < 2) return rest; val now = System.currentTimeMillis()
        return (listOf(OldChat(now.toString(36), now, (open.firstOrNull { it.mine }?.content ?: "Chat").take(70), open)) + rest).take(25)
    }
    private fun clean() { Voice.stop(); issue = ""; proposal = null; editing = null; draft.clearText(); turn++ }
    fun new() { if (busy) return Toast.say("Stop the current reply first."); shelve({ putAway(history, it) }) { keep(emptyList()); clean() } }
    fun open(id: String) {
        if (busy) return Toast.say("Stop the current reply first."); var c: OldChat? = null
        shelve({ all -> c = all.firstOrNull { it.id == id }; if (c == null) all else putAway(history, all.filter { it.id != id }) }) { c?.let { keep(it.messages); clean() } }
    }
    fun drop(id: String, then: () -> Unit) = shelve({ all -> all.filter { it.id != id } }, then)

    // ---- Sharing. A link is made only when somebody asks for one.
    fun words(l: List<Msg>) = l.joinToString("\n\n") { if (it.mine) "**${it.content}**" else it.content }
    /** The new link's address. Throws IOException with the status code as message. */
    suspend fun link(l: List<Msg>): String {
        val r = Net.post("/share", buildJsonObject { putJsonArray("messages") { l.filter { it.content.isNotEmpty() }.takeLast(40).forEach { m -> addJsonObject { put("role", m.role); put("content", m.content) } } } }.toString())
        return "$SITE/#/shared/" + J.parseToJsonElement(r).str("id").ifEmpty { throw IOException("empty") }
    }
}
