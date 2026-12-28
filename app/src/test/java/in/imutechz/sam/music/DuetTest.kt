package `in`.imutechz.sam.music

import `in`.imutechz.sam.core.Item
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DuetTest {
    private fun song(id: String, by: String, title: String = "Song $id") = Item(id = id, title = title, by = by, d = 200.0)
    private val asha = List(30) { song("a$it", "Asha ${it % 6}") } + List(6) { song("x$it", "Rafi", "Known to both $it") }
    private val lata = List(24) { song("l$it", "Lata ${it % 5}") } + List(6) { song("y$it", "Rafi", "Known to both $it") }

    @Test fun bothPhonesMakeTheSameMix() = repeat(30) { d -> assertEquals(Duet.mix(asha, lata, d).map { it.key }, Duet.mix(lata, asha, d).map { it.key }) }
    @Test fun anotherMixEveryDay() = assertNotEquals(Duet.mix(asha, lata, 1).map { it.key }, Duet.mix(asha, lata, 2).map { it.key })
    @Test fun nobodyIsLeftOutAndNoSongComesTwice() = repeat(30) { d ->
        val m = Duet.mix(asha, lata, d); assertEquals(40, m.size); assertEquals(40, m.map { Likes.nameOf(it) }.toSet().size)
        val a = m.count { it.by.startsWith("Asha") }; val l = m.count { it.by.startsWith("Lata") }; assertTrue("$a and $l", a >= 12 && l >= 12); assertEquals(6, m.count { it.by == "Rafi" })
    }
    @Test fun aShortListStillWorks() { assertEquals(3, Duet.mix(listOf(song("1", "A")), listOf(song("2", "B"), song("3", "C")), 5).size); assertEquals(1, Duet.mix(emptyList(), listOf(song("2", "B")), 5).size); assertTrue(Duet.mix(emptyList(), emptyList(), 5).isEmpty()) }
    @Test fun whatTheyShare() { assertEquals(listOf("Rafi"), Duet.common(asha, lata)); assertEquals("You both like Rafi", Duet.words(listOf("Rafi"))); assertEquals("You both like A, B and C", Duet.words(listOf("A", "B", "C", "D"))) }
    @Test fun anInviteIsKnownByItsName() { assertEquals("Asha", Duet.hostOf("Asha · SAM duet")); assertNull(Duet.hostOf("Road trip")); assertEquals("Your friend", Duet.hostOf(" · SAM duet")) }
}
