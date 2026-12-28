package `in`.imutechz.sam.learn

import `in`.imutechz.sam.core.JobNews
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

/** Job notices go only to who saved or wants the job. */
class JobNewsTest {
    private fun topics(jobs: List<Int> = emptyList(), goals: List<String> = emptyList(), fields: List<String> = emptyList()) = JobNews.topics(jobs, goals, fields).toList()
    @Test fun nobodyElse() { assertEquals(emptyList<String>(), topics(goals = listOf("music", "college", "explore"), fields = listOf("cs", "commerce", "army"))) }
    @Test fun savedOnly() { assertEquals(listOf("ssc-cgl"), topics(listOf(0, 3, 6))); assertEquals(listOf("cris", "gate"), topics(listOf(8), listOf("music"))); assertEquals(emptyList<String>(), topics(listOf(7))) }
    @Test fun wantsAJob() { assertEquals(listOf("new"), topics(goals = listOf("job"))); assertEquals(listOf("ibps", "new", "wbp-si"), topics(listOf(9), listOf("job"), listOf("commerce"))); assertEquals(listOf("new"), topics(fields = listOf("jobs"))) }
    @Test fun ownFirstButNotOld() {
        fun day(n: Long) = java.time.LocalDate.now().minusDays(n).toString()
        val l = listOf(Notice("own, old", day(300), on = listOf("wbp-si")), Notice("other", day(1), on = listOf("gate")), Notice("own", day(9), on = listOf("wbp-si")))
        assertEquals(listOf("own", "other", "own, old"), Jobs.order(l, setOf("wbp-si")).map { it.title })
    }
    @Test fun fromTheServer() {
        val j = Json { ignoreUnknownKeys = true; isLenient = true; coerceInputValues = true; explicitNulls = false }
        val n = j.decodeFromString<List<Notice>>("""[{"id":"j0d90228e1158","title":"CGL 2026 - Final Result","date":"2026-12-24","url":"https://ssc.gov.in/x","head":"SSC CGL: Result","on":["ssc-cgl"],"at":1766600000000,"tell":["ssc-cgl"]},{"title":"GATE 2027 CS paper schedule released","date":"2026-12-14","url":"https://x"}]""")
        assertEquals(1766600000000, n[0].at); assertEquals(listOf("ssc-cgl"), n[0].about); assertEquals(listOf("gate"), n[1].about); assertEquals("", n[1].id)
    }
}
