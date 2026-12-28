package `in`.imutechz.sam.chat

import androidx.compose.runtime.Immutable

/** An answer cut into its parts (web: `md` in chat.js). Plain data, so a part that didn't change isn't drawn again while an answer grows. */
@Immutable sealed interface Block {
    @Immutable data class Head(val level: Int, val text: String) : Block
    @Immutable data class Para(val text: String) : Block
    @Immutable data class Code(val lang: String, val body: String) : Block
    @Immutable data class Quote(val parts: List<Block>) : Block
    @Immutable data class Table(val top: List<String>, val rows: List<List<String>>) : Block
    /** [start] is the first number of a numbered list, null for dots. */
    @Immutable data class Bullets(val start: Int?, val items: List<Point>) : Block
    data object Rule : Block
}
/** [tick] is null for a normal point, else whether its box is ticked. */
@Immutable data class Point(val text: String, val tick: Boolean?, val kids: Block.Bullets?)

private class Raw(val indent: Int, val mark: String, var text: String)
private val point = Regex("""^(\s*)([-*+•]|\d{1,3}[.)])\s+(.*)""")
private val box = Regex("""^\[([ xX])\]\s+(.*)""", RegexOption.DOT_MATCHES_ALL)
private val fence = Regex("""^\s*```\s*([\w+#.-]*)""")
private val fenceEnd = Regex("""^\s*```\s*""")
private val head = Regex("""^(#{1,6})\s+(.*?)\s*#*""")
private val rule = Regex("""^\s*(?:-{3,}|\*{3,}|_{3,})\s*""")
private val quote = Regex("""^\s*>\s?""")
private val under = Regex("""^\s*\|?\s*:?-+:?\s*(\|\s*:?-+:?\s*)*\|?\s*""")
private val deeper = Regex("""^\s{2,}\S.*""")

private fun bullets(rows: List<Raw>): Block.Bullets {
    val base = rows[0].indent; val out = ArrayList<Point>(); var k = 0
    while (k < rows.size) {
        val row = rows[k++]; val from = k; while (k < rows.size && rows[k].indent > base + 1) k++
        val b = box.matchEntire(row.text)
        out += Point(b?.groupValues?.get(2) ?: row.text, b?.let { it.groupValues[1] != " " }, if (k > from) bullets(rows.subList(from, k)) else null)
    }
    return Block.Bullets(rows[0].mark.filter(Char::isDigit).toIntOrNull(), out)
}

/** Answers that were cut already: scrolling back through a talk must not do it again. May be used on any thread. */
private val known by lazy { android.util.LruCache<String, List<Block>>(80) }
/** An answer that is still being written: a bold word, code or formula that has begun is closed for now, so nobody sees its signs. */
internal fun soFar(t: String): String {
    val from = t.lastIndexOf('\n') + 1; if (t.lineSequence().count { it.trimStart().startsWith("```") } % 2 == 1) return t
    var last = t.substring(from); if (last.count { it == '`' } % 2 == 1) return t.substring(0, from) + if (last.endsWith("`")) last.dropLast(1) else "$last`"
    // One star at the very end is half of a sign that is on its way.
    if (last.endsWith("*") && !last.endsWith("**")) last = last.dropLast(1)
    if (Regex.fromLiteral("**").findAll(last).count() % 2 == 1) last = if (last.endsWith("**")) last.dropLast(2) else last.trimEnd() + "**"
    return t.substring(0, from) + last
}
fun cut(src: String): List<Block> = known.get(src) ?: blocks(src).also { known.put(src, it) }

fun blocks(src: String): List<Block> {
    val l = src.replace("\r", "").split('\n'); val out = ArrayList<Block>(); var k = 0
    fun numbered(r: String) = r[0].isDigit()
    fun table(n: Int) = '|' in l[n] && n + 1 < l.size && ("--" in l[n + 1] || '|' in l[n + 1]) && under.matches(l[n + 1])
    fun cells(t: String) = t.trim().removePrefix("|").removeSuffix("|").split('|').map(String::trim)
    fun starts(n: Int) = fence.containsMatchIn(l[n]) || head.matches(l[n]) || quote.containsMatchIn(l[n]) || rule.matches(l[n]) || point.matches(l[n]) || table(n)
    while (k < l.size) {
        val t = l[k]
        if (t.isBlank()) { k++; continue }
        val f = fence.find(t)
        if (f != null) {
            val body = ArrayList<String>(); k++; while (k < l.size && !fenceEnd.matches(l[k])) body += l[k++]; k++
            out += Block.Code(f.groupValues[1].ifEmpty { "code" }, body.joinToString("\n")); continue
        }
        val h = head.matchEntire(t); if (h != null) { out += Block.Head(minOf(3, h.groupValues[1].length), h.groupValues[2]); k++; continue }
        if (rule.matches(t)) { out += Block.Rule; k++; continue }
        if (quote.containsMatchIn(t)) { val q = ArrayList<String>(); while (k < l.size && quote.containsMatchIn(l[k])) q += quote.replaceFirst(l[k++], ""); out += Block.Quote(blocks(q.joinToString("\n"))); continue }
        if (table(k)) {
            val top = cells(t); val rows = ArrayList<List<String>>(); k += 2
            while (k < l.size && '|' in l[k]) { val r = cells(l[k++]); rows += List(top.size) { r.getOrElse(it) { "" } } }
            out += Block.Table(top, rows); continue
        }
        if (point.matches(t)) {
            val rows = ArrayList<Raw>()
            while (k < l.size) {
                val m = point.matchEntire(l[k])
                if (m != null) {
                    val (space, mark, text) = m.destructured
                    if (rows.isNotEmpty() && space.length <= rows[0].indent + 1 && numbered(mark) != numbered(rows[0].mark)) break
                    rows += Raw(space.length, mark, text); k++
                } else if (l[k].isBlank()) { var n = k; while (n < l.size && l[n].isBlank()) n++; if (n < l.size && (point.matches(l[n]) || deeper.matches(l[n]))) k = n else break }
                else if (deeper.matches(l[k]) && !fence.containsMatchIn(l[k])) rows.last().text += "\n" + l[k++].trim()
                else break
            }
            out += bullets(rows); continue
        }
        val p = arrayListOf(t); k++; while (k < l.size && l[k].isNotBlank() && !starts(k)) p += l[k++]
        out += Block.Para(p.joinToString("\n") { it.trimEnd() })
    }
    return out
}

private val marks = listOf(
    Regex("""^\s*```.*$""", RegexOption.MULTILINE) to "", Regex("""^#{1,6}\s+""", RegexOption.MULTILINE) to "",
    Regex("""\*\*(.+?)\*\*""") to "$1", Regex("""`([^`]+)`""") to "$1", Regex("""^(\s*)[*+]\s""", RegexOption.MULTILINE) to "$1• ",
)
/** The words without the formatting signs, for messages and notes in other apps. */
fun bareText(s: String): String {
    val out = ArrayList<String>(); val part = ArrayList<String>(); var code = false
    fun words() { if (part.isNotEmpty()) out += marks.fold(part.joinToString("\n")) { t, (r, w) -> r.replace(t, w) }; part.clear() }
    // Code stays as it is: "# " is a comment there, not a heading.
    for (l in s.lines()) if (code) { if (fenceEnd.matches(l)) code = false else out += l } else if (fence.containsMatchIn(l)) { words(); code = true } else part += l
    words(); return out.joinToString("\n").trim()
}
/** What is read aloud: no addresses, no table lines. */
fun spokenText(s: String) = bareText(s).lines().filterNot { it.isNotBlank() && ('-' in it && under.matches(it) || rule.matches(it)) }.joinToString("\n") { it.trim().trim('|').removePrefix("- ").removePrefix("> ").replace("|", ", ") }
    .replace(Regex("""\[([^\]]+)\]\(https?://[^\s)]+\)"""), "$1").replace(Regex("""https?://\S+"""), "").replace(Regex("""[*_•$\\]"""), " ").trim()

/** The same text as HTML, so a copy keeps its bold words and tables in Docs or mail. */
fun htmlText(s: String): String = blocks(s).joinToString("") { html(it) }
private fun safe(t: String) = t.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
private fun html(t: String) = safe(t).replace(Regex("""`([^`]+)`"""), "<code>$1</code>").replace(Regex("""\[([^\]]+)\]\((https?://[^\s)]+)\)"""), "<a href=\"$2\">$1</a>")
    .replace(Regex("""\*\*(.+?)\*\*"""), "<b>$1</b>").replace(Regex("""(?<![\w*])\*([^\s*](?:[^*]*[^\s*])?)\*(?![\w*])"""), "<i>$1</i>").replace("\n", "<br>")
private fun html(b: Block): String = when (b) {
    is Block.Head -> "<h${b.level + 1}>${html(b.text)}</h${b.level + 1}>"; is Block.Para -> "<p>${html(b.text)}</p>"; is Block.Code -> "<pre><code>${safe(b.body)}</code></pre>"
    is Block.Quote -> "<blockquote>${b.parts.joinToString("") { html(it) }}</blockquote>"; Block.Rule -> "<hr>"
    is Block.Table -> "<table><tr>${b.top.joinToString("") { "<th>${html(it)}</th>" }}</tr>${b.rows.joinToString("") { r -> "<tr>${r.joinToString("") { "<td>${html(it)}</td>" }}</tr>" }}</table>"
    is Block.Bullets -> { val tag = if (b.start != null) "ol" else "ul"; "<$tag${if (b.start != null) " start=\"${b.start}\"" else ""}>${b.items.joinToString("") { "<li>${when (it.tick) { null -> ""; true -> "☑ "; else -> "☐ " }}${html(it.text)}${it.kids?.let { k -> html(k) } ?: ""}</li>" }}</$tag>" }
}
