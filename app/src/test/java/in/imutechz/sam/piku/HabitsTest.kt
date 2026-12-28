package `in`.imutechz.sam.piku

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class HabitsTest {
    private val today = LocalDate.of(2026, 12, 26)
    private val starts = listOf(100L, 72L, 44L, 16L).map { today.minusDays(it) }
    private val days = starts.flatMap { a -> (0L..3L).map { "${a.plusDays(it)}" } }
    private fun at(vararg n: Pair<LocalDate, String>) = n.groupBy({ "${it.first}" }, { it.second })
    private fun find(notes: Map<String, List<String>>) = habits(notes, Facts(CycleData(days, notes = notes), today))

    @Test fun onceIsNotAHabit() = assertTrue(find(at(starts[0] to "Cramps", starts[0].plusDays(1) to "Cramps")).isEmpty())
    @Test fun countedFromTheStart() { val h = find(at(starts[0] to "Cramps", starts[1] to "Cramps", starts[2].plusDays(1) to "Cramps")).single(); assertEquals(3, h.times); assertEquals("around day 1", h.text) }
    @Test fun countedBackFromTheNextPeriod() = assertEquals("about 2 days before your period", find(at(starts[1].minusDays(2) to "Low mood", starts[2].minusDays(2) to "Low mood", starts[3].minusDays(1) to "Low mood")).single().text)
    @Test fun oneDayIsWrittenAsOne() = assertEquals("about 1 day before your period", find(at(starts[1].minusDays(1) to "Tired", starts[2].minusDays(1) to "Tired")).single().text)
    @Test fun nothingMarkedAndDaysBeforeTheFirstPeriod() { assertTrue(find(emptyMap()).isEmpty()); assertTrue(find(at(starts[0].minusDays(9) to "Happy", starts[0].minusDays(3) to "Happy", LocalDate.of(2020, 1, 1) to "Happy")).isEmpty()); assertTrue(find(mapOf("wrong" to listOf("Happy"))).isEmpty()) }
    @Test fun theMostCommonComesFirst() = assertEquals(listOf("Cramps", "Tired"), find(at(starts[0] to "Tired", starts[1] to "Tired", starts[0] to "Cramps", starts[1] to "Cramps", starts[2] to "Cramps")).map { it.word })
}
