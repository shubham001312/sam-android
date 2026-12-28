package `in`.imutechz.sam.chat

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.em

// ---- Inside a line: bold, italic, struck out, code, links and simple maths.
private val greek = mapOf("alpha" to "α", "beta" to "β", "gamma" to "γ", "delta" to "δ", "Delta" to "Δ", "theta" to "θ", "lambda" to "λ", "mu" to "μ", "pi" to "π", "sigma" to "σ", "Sigma" to "Σ", "phi" to "φ", "omega" to "ω", "Omega" to "Ω",
    "times" to "×", "cdot" to "·", "div" to "÷", "pm" to "±", "leq" to "≤", "le" to "≤", "geq" to "≥", "ge" to "≥", "neq" to "≠", "ne" to "≠", "approx" to "≈", "infty" to "∞", "rightarrow" to "→", "to" to "→", "Rightarrow" to "⇒", "degree" to "°", "circ" to "°",
    "sum" to "∑", "int" to "∫", "partial" to "∂", "quad" to " ", "qquad" to "  ", "epsilon" to "ε", "eta" to "η", "rho" to "ρ", "tau" to "τ", "psi" to "ψ", "Pi" to "Π", "Phi" to "Φ", "in" to "∈", "notin" to "∉", "cup" to "∪", "cap" to "∩", "subset" to "⊂", "forall" to "∀", "exists" to "∃", "neg" to "¬", "angle" to "∠", "triangle" to "△", "therefore" to "∴", "leftarrow" to "←",
    "dots" to "…", "ldots" to "…", "cdots" to "…", "mathbf" to "", "operatorname" to "", "displaystyle" to "", "text" to "", "mathrm" to "", "left" to "", "right" to "")
private val frac = Regex("""\\[dt]?frac\{([^{}]*)\}\{([^{}]*)\}"""); private val root = Regex("""\\sqrt\{([^{}]*)\}"""); private val choose = Regex("""\\binom\{([^{}]*)\}\{([^{}]*)\}"""); private val gap = Regex("""\\[,;:! ]"""); private val word = Regex("""\\([A-Za-z]+)""")
private val shift = Regex("""\^\{([^{}]*)\}|\^(\w)|_\{([^{}]*)\}|_(\w)"""); private val leftover = Regex("""[{}\\]""")
// A price is no formula: "$5 and $10" stays as it is.
private val hold = Regex("""`([^`]+)`|\$\$([^\$]+)\$\$|\\\((.+?)\\\)|\\\[(.+?)\\\]|\$(?=\S)([^\$\n]*[\\\^_=][^\$\n]*?|(?<!\d\$)(?![^\$\n]*(?:[A-Za-z]{3}| [A-Za-z]{2,} ))[A-Za-z0-9 ()+\-−*/!.,<>|:%]{0,40}[^\s\$](?=\$(?!\d|(?!th\b|s\b)[A-Za-z])))\$|\[([^\]]+)\]\((https?://[^\s)]+)\)|(https?://[^\s<]+[^\s<.,;:!?)])""")
private val emphasis = Regex("""\*\*\*(.+?)\*\*\*|\*\*(.+?)\*\*|(?<!\w)__(.+?)__(?!\w)|~~(.+?)~~|(?<![\w*])\*([^\s*](?:[^*]*[^\s*])?)\*(?![\w*])|(?<!\w)_([^\s_](?:[^_]*[^\s_])?)_(?!\w)""", RegexOption.DOT_MATCHES_ALL)
private val slot = Regex("\u0001(\\d+)\u0001")

internal class Writer(val b: AnnotatedString.Builder, val link: Color, val back: Color, val open: (String) -> Unit) {
    fun line(t: String) { val kept = ArrayList<MatchResult>(); styled(hold.replace(t.replace("\u0001", "")) { kept += it; "\u0001${kept.size - 1}\u0001" }, kept) }
    private fun styled(t: String, kept: List<MatchResult>) {
        var at = 0
        for (m in emphasis.findAll(t)) {
            plain(t.substring(at, m.range.first), kept); at = m.range.last + 1
            val g = (1..6).first { m.groups[it] != null }
            val s = when (g) { 1 -> SpanStyle(fontWeight = FontWeight(750), fontStyle = FontStyle.Italic); 2, 3 -> SpanStyle(fontWeight = FontWeight(720)); 4 -> SpanStyle(textDecoration = TextDecoration.LineThrough); else -> SpanStyle(fontStyle = FontStyle.Italic) }
            b.withStyle(s) { styled(m.groupValues[g], kept) }
        }
        plain(t.substring(at), kept)
    }
    private fun plain(t: String, kept: List<MatchResult>) {
        var at = 0
        for (m in slot.findAll(t)) { b.append(t.substring(at, m.range.first)); at = m.range.last + 1; kept.getOrNull(m.groupValues[1].toInt())?.let(::held) }
        b.append(t.substring(at))
    }
    private fun held(m: MatchResult) {
        val g = m.groupValues
        when {
            m.groups[1] != null -> b.withStyle(SpanStyle(fontFamily = FontFamily.Monospace, fontSize = .9.em, background = back)) { append(g[1]) }
            m.groups[6] != null -> to(g[7]) { styled(g[6], emptyList()) }
            m.groups[8] != null -> to(g[8]) { b.append(g[8].substringAfter("://").removePrefix("www.").take(46)) }
            else -> maths(g[2] + g[3] + g[4] + g[5])
        }
    }
    private fun to(url: String, text: () -> Unit) = b.withLink(LinkAnnotation.Url(url, TextLinkStyles(SpanStyle(color = link, textDecoration = TextDecoration.Underline))) { open(url) }) { text() }
    private fun maths(src: String) {
        var t = gap.replace(src, " "); t = choose.replace(t, "C($1, $2)"); repeat(3) { t = frac.replace(t, "($1)/($2)"); t = root.replace(t, "√($1)") }
        t = word.replace(t) { greek[it.groupValues[1]] ?: it.groupValues[1] }
        b.withStyle(SpanStyle(fontFamily = FontFamily.Serif, fontSize = 1.06.em)) {
            var at = 0; fun put(s: String) { append(leftover.replace(s, "")) }
            for (m in shift.findAll(t)) {
                put(t.substring(at, m.range.first)); at = m.range.last + 1; val up = m.groups[1] != null || m.groups[2] != null
                withStyle(SpanStyle(baselineShift = if (up) BaselineShift.Superscript else BaselineShift.Subscript, fontSize = .72.em)) { put(m.groupValues.drop(1).joinToString("")) }
            }
            put(t.substring(at))
        }
    }
}
