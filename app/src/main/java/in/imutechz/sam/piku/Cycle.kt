@file:OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
package `in`.imutechz.sam.piku

import `in`.imutechz.sam.core.Entries
import `in`.imutechz.sam.core.Entry
import `in`.imutechz.sam.core.Store
import androidx.compose.runtime.getValue
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt
import `in`.imutechz.sam.learn.saved

/** What a person marked, saved as "cycle" in the web's shape. [days] are period days "2026-12-25", [notes] are feelings by day. It never leaves this phone. */
@Serializable data class CycleData(@EncodeDefault val days: List<String> = emptyList(), @EncodeDefault val cycle: Int = 28, @EncodeDefault val length: Int = 5, @EncodeDefault val notes: Map<String, List<String>> = emptyMap())
enum class Kind { None, Period, Expected, Fertile, Pms }
data class Span(val from: LocalDate, val to: LocalDate) { val days get() = apart(from, to) + 1; operator fun contains(d: LocalDate) = d in from..to }
/** An expected period and the day an egg is likely before it. */
data class Ahead(val period: Span, val egg: LocalDate)
fun apart(a: LocalDate, b: LocalDate) = ChronoUnit.DAYS.between(a, b).toInt()
private fun date(s: String) = runCatching { LocalDate.parse(s) }.getOrNull()

/** Everything that follows from the marked days (web: `cycleFacts` in cycle.js, the same sums). */
class Facts(c: CycleData, val today: LocalDate) {
    val marked: Set<LocalDate> = c.days.mapNotNullTo(sortedSetOf(), ::date)
    /** Days marked next to each other make one period. A single missed day does not split it. */
    val periods: List<Span> = buildList { for (d in marked) { val p = lastOrNull(); if (p != null && apart(p.to, d) <= 2) set(lastIndex, p.copy(to = d)) else add(Span(d, d)) } }
    private val gaps = periods.zipWithNext { a, b -> apart(a.from, b.from) }.filter { it in 15..60 }.takeLast(6)
    private val lengths = periods.filter { it.to < today }.map { it.days }.takeLast(6)
    /** How many cycles the average comes from. */
    val known = gaps.size
    val every = if (gaps.isEmpty()) c.cycle.coerceIn(15, 60) else gaps.average().roundToInt()
    val lasts = if (lengths.isEmpty()) c.length.coerceIn(1, 15) else lengths.average().roundToInt()
    val last: Span? = periods.lastOrNull { it.from <= today }
    val day = if (last == null) 0 else apart(last.from, today) + 1
    val on = last != null && today <= last.to
    val next: LocalDate? = last?.from?.plusDays(every.toLong())
    /** Days past the expected start; negative while it is still ahead. */
    val late = next?.let { apart(it, today) } ?: 0
    // If a period is late, plan from today and not from a date that has passed.
    val ahead: List<Ahead> = if (next == null) emptyList() else (0..5).map { k -> val from = (if (late > 0) today else next).plusDays((k * every).toLong()); Ahead(Span(from, from.plusDays(lasts - 1L)), from.minusDays(14)) }

    fun kind(d: LocalDate): Kind {
        if (d in marked) return Kind.Period
        if (last == null || d < last.from) return Kind.None
        for (a in ahead) {
            if (d in a.period && d >= today) return Kind.Expected
            if (d >= a.egg.minusDays(5) && d <= a.egg) return Kind.Fertile
            if (d >= a.period.from.minusDays(4) && d < a.period.from) return Kind.Pms
        }
        return Kind.None
    }
}

/** What someone marks again and again: [word], and when it usually comes. */
data class Habit(val word: String, val times: Int, val text: String)
/** Feelings marked in at least two different cycles, the most common first. They are counted from the start, or back from the next period when they come just before it. */
fun habits(notes: Map<String, List<String>>, f: Facts): List<Habit> = buildList {
    class At(val cycle: Int, val day: Int, val before: Int?)
    val all = HashMap<String, MutableList<At>>()
    for ((s, words) in notes) { val d = date(s) ?: continue; val k = f.periods.indexOfLast { it.from <= d }; if (k < 0) continue; val day = apart(f.periods[k].from, d) + 1; if (day > 60) continue
        for (w in words) all.getOrPut(w) { ArrayList() } += At(k, day, f.periods.getOrNull(k + 1)?.let { apart(d, it.from) }) }
    fun middle(l: List<Int>) = l.sorted()[l.size / 2]
    for ((w, l) in all) { val cycles = l.distinctBy { it.cycle }.size; if (cycles < 2) continue
        val before = l.mapNotNull { it.before }; val late = before.size * 2 > l.size && middle(before) <= 7 && middle(l.map { it.day }) > 10
        add(Habit(w, cycles, if (late) middle(before).let { "about $it day${if (it == 1) "" else "s"} before your period" } else "around day ${middle(l.map { it.day })}")) }
}.sortedWith(compareByDescending<Habit> { it.times }.thenBy { it.word }).take(4)

object Cycle {
    /** Read again only when these dates changed, not after everything else SAM saves. */
    val now: CycleData? by saved("cycle") { Store.json<CycleData?>("cycle", null) }
    private fun keep(c: CycleData) = Store.put("cycle", c)
    private fun CycleData.with(d: Collection<LocalDate>) = copy(days = (days + d.map { "$it" }).distinct().sorted())

    /** The first answer: when the last one began and the usual lengths. */
    fun begin(start: LocalDate, length: Int, cycle: Int) = keep(CycleData(cycle = cycle, length = length).with(List(length) { start.plusDays(it.toLong()) }))
    fun lengths(length: Int, cycle: Int) { now?.let { keep(it.copy(length = length, cycle = cycle)) } }
    fun flip(d: LocalDate) { now?.let { c -> keep(if ("$d" in c.days) c.copy(days = c.days - "$d") else c.with(listOf(d))) } }
    fun feel(d: LocalDate, word: String) { now?.let { c -> val l = c.notes["$d"].orEmpty(); val n = if (word in l) l - word else l + word; keep(c.copy(notes = if (n.isEmpty()) c.notes - "$d" else c.notes + ("$d" to n))) } }
    fun starts(today: LocalDate) { now?.let { c -> keep(c.with(List(Facts(c, today).lasts) { today.plusDays(it.toLong()) })) } }
    /** On its last day the period can go on for one more; before that it ends today. True when a day was added. */
    fun ends(today: LocalDate): Boolean {
        val c = now ?: return false; val last = Facts(c, today).last ?: return false
        if (today == last.to) { keep(c.with(listOf(today.plusDays(1)))); return true }
        keep(c.copy(days = c.days.filter { s -> date(s)?.let { it <= today || it > last.to } ?: false })); return false
    }
    /** Puts a reminder two days before the next expected period. Returns its day. */
    fun remind(f: Facts): LocalDate? {
        if (f.ahead.size < 2) return null; var d = f.ahead[0].period.from.minusDays(2); if (d <= f.today) d = f.ahead[1].period.from.minusDays(2)
        Entries.all = listOf(Entry("Pack your essentials", kind = 1, `when` = "${d}T09:00", cycle = true)) + Entries.all.filterNot { it.cycle }; return d
    }
    fun erase() { Store["cycle"] = null; if (Entries.all.any { it.cycle }) Entries.all = Entries.all.filterNot { it.cycle } }
}
val feelings = listOf("Cramps", "Headache", "Tired", "Bloated", "Low mood", "Happy", "Light flow", "Heavy flow")
