package `in`.imutechz.sam.piku

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

internal fun f(p: String) = DateTimeFormatter.ofPattern(p, Locale.ENGLISH)
private val dayMonth = f("d MMM"); internal val weekdayLong = f("EEEE"); internal val wholeDay = f("EEEE, d MMMM"); internal val monthYear = f("MMMM yyyy"); internal val dayYear = f("d MMMM yyyy")
internal fun LocalDate.short() = format(dayMonth)
internal fun daysWord(n: Int) = "$n day" + if (n == 1) "" else "s"
internal fun word(k: Kind) = when (k) { Kind.Period -> "period"; Kind.Expected -> "period expected"; Kind.Fertile -> "fertile"; Kind.Pms -> "PMS"; else -> "" }
/** How wide the longest of [words] is, so columns stand under each other at every text size. */
@Composable internal fun widest(words: List<String>, style: androidx.compose.ui.text.TextStyle): androidx.compose.ui.unit.Dp {
    val m = androidx.compose.ui.text.rememberTextMeasurer(); val d = LocalDensity.current
    return remember(words, style, d) { with(d) { (words.maxOfOrNull { m.measure(it, style, maxLines = 1).size.width } ?: 0).toDp() + 1.dp } }
}
