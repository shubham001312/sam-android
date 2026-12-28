package `in`.imutechz.sam.core

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import androidx.annotation.RequiresApi
import `in`.imutechz.sam.BuildConfig
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import okhttp3.CookieJar
import java.io.File
import java.time.format.DateTimeParseException

/**
 * What went wrong, for SAM's owner: crashes, freezes, songs that would not play, services that did not answer.
 * It waits in a file on the phone until SAM's server takes it, so nothing is lost while the phone or the server is unreachable.
 * Never in it: names, songs, searches, chats, notes, period dates, or who the person is. Only "Report a problem" adds something typed: the person's own words.
 */
object Log {
    @Serializable data class Bad(val kind: String, val title: String, val stack: String = "", val trail: String = "", val n: Int = 1, val at: Long = 0, val words: String = "") { val key get() = kind + title + words + if (kind == "report") "" else stack.lineSequence().take(6).joinToString() }
    @Serializable private data class Report(val v: String, val sdk: Int, val phone: String, val list: List<Bad>)

    private lateinit var app: Context
    private lateinit var file: File
    private val list = LinkedHashMap<String, Bad>()
    private val steps = ArrayDeque<String>()
    /** The last few again, for a report somebody writes: the others are gone from the list once they were sent. */
    private var past = emptyList<Bad>()
    private var sending = false; private var dirty = false
    private val on get() = Store["reports"] != "off"

    /** First of all when SAM starts, so that a crash in the rest is seen too. */
    fun start(c: Context) {
        if (::app.isInitialized) return
        app = c.applicationContext; file = File(c.filesDir, "wrong.json")
        runCatching { if (file.isFile) J.decodeFromString<List<Bad>>(file.readText()).forEach { list[it.key] = it } }
        runCatching { past = J.decodeFromString<List<Bad>>(c.getSharedPreferences("wrong", 0).getString("past", null) ?: "[]") }
        val before = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e -> runCatching { put(Bad("crash", name(e), stack(e), trail())); write() }; before?.uncaughtException(t, e) }
        if (Build.VERSION.SDK_INT >= 30) io.launch { runCatching { exits() } }
    }
    /** The kind of page that was opened, never which song, course or person. PIKU stays private. */
    fun step(path: String) {
        val at = place(path)
        synchronized(list) { if (steps.lastOrNull() != at) { steps.addLast(at); while (steps.size > 12) steps.removeFirst() } }
    }
    private fun place(path: String): String { val p = path.split("/"); return when { p[0] == "piku" -> "a page"; p[0] == "music" && p.getOrNull(1) in setOf("search", "radio", "library", "profile", "open", "mine", "stats", "sound") -> "music " + p[1]; else -> p[0] } }
    /** A page that did not move smoothly, from [Frames]. */
    fun slow(path: String, detail: String) { if (!::app.isInitialized) return; put(Bad("slow", "Slow page: " + place(path), trail = detail)); io.launch { write() } }
    /** What a person wrote under "Report a problem". It goes at once, also when the automatic reports are off: they asked for it. */
    fun tell(words: String) { if (!::app.isInitialized) return; put(Bad("report", "Written by a person", text("").take(4000), trail(), words = words.take(1000))); io.launch { write(); send() } }
    /** The same report as text, to copy. */
    fun text(words: String) = buildString {
        if (words.isNotEmpty()) append(words).append("\n\n")
        append("SAM ").append(BuildConfig.VERSION_NAME).append(" (").append(BuildConfig.VERSION_CODE).append(") · ").append(phone()).append(" · Android ").append(Build.VERSION.RELEASE).append('\n')
        append("Pages: ").append(trail().ifEmpty { "none" }).append('\n')
        val l = synchronized(list) { past }; if (l.isEmpty()) append("SAM noted no errors.\n")
        l.forEach { x -> append('\n').append(java.text.SimpleDateFormat("d MMM HH:mm", java.util.Locale.ENGLISH).format(java.util.Date(x.at))).append("  ").append(x.kind).append(": ").append(x.title).append('\n'); if (x.kind == "slow") append(x.trail).append('\n') else if (x.stack.isNotEmpty()) append(x.stack.trimEnd()).append('\n') }
    }.trimEnd()
    private fun phone() = (Build.MANUFACTURER.replaceFirstChar { it.uppercase() } + " " + Build.MODEL).take(40)
    /** Something failed but SAM goes on. [what] is our own fixed text, without anything the person typed or plays. */
    fun bad(what: String, e: Throwable? = null) { if (!::app.isInitialized) return; put(Bad("problem", what + (e?.let { ": " + name(it) } ?: ""), e?.let(::stack) ?: "", trail())); io.launch { write() } }

    private fun put(b: Bad) = synchronized(list) {
        val x = b.copy(at = System.currentTimeMillis()); val old = list[x.key]
        if (old != null) list[x.key] = x.copy(n = minOf(500, old.n + x.n)) else { if (list.size >= 40) list.entries.firstOrNull { it.value.kind == "problem" || it.value.kind == "slow" }?.let { list.remove(it.key) } ?: return@synchronized; list[x.key] = x }
        if (x.kind != "report") { past = (listOf(x.copy(stack = x.stack.take(600), n = 1)) + past.filter { it.key.take(80) != x.key.take(80) }).take(6); val kept = past; runCatching { app.getSharedPreferences("wrong", 0).edit().putString("past", J.encodeToString(kept)).apply() } }
        dirty = true
    }
    @Synchronized private fun write() { val l = synchronized(list) { if (!dirty) return; dirty = false; list.values.toList() }; runCatching { file.writeSafely(J.encodeToString(l)) } }
    private fun trail() = synchronized(list) { steps.joinToString(" > ") }

    /** The kind of error, and its text only when that can't hold something personal: errors about data repeat the data. */
    private fun name(e: Throwable): String {
        val root = generateSequence(e) { it.cause }.take(8).last(); val kind = root.javaClass.simpleName.ifEmpty { "Error" }
        val all = generateSequence(e) { it.cause }.take(8).toList()
        val private = all.any { it is SerializationException || it is DateTimeParseException || it is NumberFormatException } || all.any { x -> x.stackTrace.any { it.className.startsWith("in.imutechz.sam.piku") || it.className.startsWith("in.imutechz.sam.chat") } }
        return if (private) kind else kind + (root.message?.let { ": " + plain(it) } ?: "")
    }
    private fun plain(s: String) = s.lineSequence().first().replace(Regex("\"[^\"]*\"|“[^”]*”|'[^']*'"), "…").replace(Regex("\\w+://\\S+|\\S+@\\S+|/data/\\S+|content:\\S+"), "…").replace(Regex("\\b\\w+:[\\w-]{6,}"), "…").replace(Regex("\\d{3,}"), "#").take(140)
    private fun stack(e: Throwable) = buildString {
        generateSequence(e) { it.cause }.take(4).toList().asReversed().forEachIndexed { k, x ->
            if (k > 0) append("in ").append(x.javaClass.simpleName).append('\n')
            val own = x.stackTrace.filter { it.className.startsWith("in.imutechz") }; (x.stackTrace.take(8) + own.take(12)).distinct().forEach { append("at ").append(it.className.removePrefix("in.imutechz.sam.")).append('.').append(it.methodName).append('(').append(it.fileName ?: "?").append(':').append(it.lineNumber).append(")\n") }
        }
    }.take(2300)

    /** What Android wrote down about the last times SAM ended: freezes, crashes below Kotlin, and music that was closed by the phone. */
    @RequiresApi(30) private fun exits() {
        val kept = app.getSharedPreferences("wrong", 0); val since = kept.getLong("exits", System.currentTimeMillis() - 86400_000)
        val l = app.getSystemService(ActivityManager::class.java).getHistoricalProcessExitReasons(null, 0, 10).filter { it.timestamp > since && it.processName == app.packageName }
        kept.edit().putLong("exits", maxOf(since, l.maxOfOrNull { it.timestamp } ?: since)).apply()
        for (x in l) when (x.reason) {
            ApplicationExitInfo.REASON_ANR -> put(Bad("freeze", "SAM stopped answering", runCatching { x.traceInputStream?.bufferedReader()?.use { r -> r.lineSequence().take(20_000).dropWhile { !it.startsWith("\"main\"") }.drop(1).takeWhile { it.isNotBlank() }.map { it.trim() }.filter { it.startsWith("at ") }.take(25).joinToString("\n") } }.getOrNull() ?: ""))
            ApplicationExitInfo.REASON_CRASH_NATIVE -> put(Bad("crash", "Crash below Kotlin, signal ${x.status}"))
            ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> put(Bad("problem", "Android closed SAM: it used too much"))
            ApplicationExitInfo.REASON_LOW_MEMORY -> if (x.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND_SERVICE) put(Bad("problem", "Android closed SAM while it was in use: memory full, SAM held ${x.pss / 102400 * 100} MB"))
        }
        write()
    }

    /** Hands the list to SAM's server: when SAM opens and at its quiet look every few hours. At most every three hours, a crash sooner. */
    suspend fun send() {
        if (!::app.isInitialized || sending) return
        // A pretend phone on a computer is slow by itself: its numbers would only mislead.
        if (Build.HARDWARE == "ranchu" || Build.HARDWARE == "goldfish") return
        val kept = app.getSharedPreferences("wrong", 0); val now = System.currentTimeMillis()
        val l = synchronized(list) { if (!on && list.values.removeAll { it.kind != "report" }) dirty = true; list.values.sortedBy { when (it.kind) { "report" -> 0; "problem", "slow" -> 2; else -> 1 } }.take(10) }
        if (l.isEmpty()) { write(); return }
        if (now - kept.getLong("tried", 0) < when (l.first().kind) { "report" -> 0L; "problem", "slow" -> 3 * 3600_000L; else -> 15 * 60_000L }) return
        sending = true
        try {
            kept.edit().putLong("tried", now).apply()
            // Sent without the signed-in session: the report belongs to nobody.
            val body = J.encodeToString(Report(BuildConfig.VERSION_NAME, Build.VERSION.SDK_INT, phone(), l))
            val code = runCatching { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { Net.http.newBuilder().cookieJar(CookieJar.NO_COOKIES).build().newCall(Net.postRequest("/oops", body)).execute().use { it.code } } }.getOrDefault(0)
            // Taken, or refused for good. Anything else (no internet, server full for today) waits for the next time.
            if (code == 204 || code == 400 || code == 413) { synchronized(list) { l.forEach { x -> val y = list[x.key] ?: return@forEach; if (y.n > x.n) list[x.key] = y.copy(n = y.n - x.n) else list.remove(x.key) }; dirty = true }; io.launch { write() } }
        } finally { sending = false }
    }
}
