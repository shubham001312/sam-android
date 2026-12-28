package `in`.imutechz.sam

import `in`.imutechz.sam.core.J
import `in`.imutechz.sam.core.Keep
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

/** Signing out puts everything away; signing in again must bring all of it back. */
class BackTest {
    private fun song(id: String) = """{"src":"yt","id":"$id","title":"T$id","by":"B","type":"song"}"""
    private fun ids(t: String?) = J.parseToJsonElement(t!!).jsonArray.map { it.jsonObject["id"]!!.jsonPrimitive.content }.toSet()
    private val kept = mapOf(
        "me" to """{"name":"Asha","goals":["music"],"fields":["cs"],"gender":"female"}""", "look" to "forest", "agreed" to "1", "likedSongs" to "[${song("a")},${song("b")}]",
        "entries" to """[{"title":"one","kind":1}]""", "savedFiles" to """[{"song":${song("a")},"file":"f1","at":1}]""",
        "cycle" to """{"days":["2026-12-01"],"cycle":30,"length":4,"notes":{"2026-12-01":["Tired"]}}""", "conversation" to "[1]", "unknownKey" to "stays")

    @Test fun nothingIsLostWhenNothingHappenedMeanwhile() {
        val b = Keep.back(kept, mapOf("look" to "light"), 1000); kept.forEach { (k, v) -> assertEquals(k, v, b[k]) }
    }
    @Test fun whatAGuestDidJoins() {
        val b = Keep.back(kept, mapOf("me" to """{"name":"Guest","goals":["study"],"fields":["jobs"]}""", "likedSongs" to "[${song("c")},${song("a")}]", "entries" to """[{"title":"two","kind":0}]""",
            "savedFiles" to """[{"song":${song("a")},"file":"f1","at":9},{"song":${song("c")},"file":"f2","at":9}]""", "cycle" to """{"days":["2026-12-20","2026-12-01"],"cycle":28,"length":5,"notes":{"2026-12-20":["Happy"]}}""", "lastVideo" to "x"), 1000)
        assertEquals(kept["me"], b["me"]); assertEquals("forest", b["look"]); assertEquals("x", b["lastVideo"]); assertEquals(setOf("a", "b", "c"), ids(b["likedSongs"]))
        assertEquals(2, J.parseToJsonElement(b["entries"]!!).jsonArray.size); assertEquals(2, J.parseToJsonElement(b["savedFiles"]!!).jsonArray.size)
        val c = J.parseToJsonElement(b["cycle"]!!).jsonObject; assertEquals(listOf("2026-12-01", "2026-12-20"), c["days"]!!.jsonArray.map { it.jsonPrimitive.content }); assertEquals("30", c["cycle"].toString()); assertEquals(2, c["notes"]!!.jsonObject.size)
    }
    @Test fun brokenThingsPutAwayDoNotCrash() { val b = Keep.back(kept + ("likedSongs" to "{broken"), mapOf("likedSongs" to "[${song("c")}]"), 1000); assertEquals(kept["me"], b["me"]); assertEquals(setOf("c"), ids(b["likedSongs"])) }
    /** Songs from the phone's own files are not sent to the account; coming back must not lose the ones a guest liked or listed. */
    @Test fun ownFilesOfAGuestStay() {
        val file = """{"src":"file","id":"f1","title":"Mine","by":"On this phone"}"""
        val b = Keep.back(kept + ("myLists" to """[{"id":"old","name":"Old","songs":[${song("a")}]}]"""), mapOf("likedSongs" to "[$file,${song("c")}]", "myLists" to """[{"id":"new","name":"New","songs":[${song("c")},$file,${song("a")}]},{"id":"old","name":"Old","songs":[${song("a")},$file]}]"""), 1000)
        assertEquals(setOf("a", "b", "c", "f1"), ids(b["likedSongs"])); val l = J.parseToJsonElement(b["myLists"]!!).jsonArray.associate { it.jsonObject["id"]!!.jsonPrimitive.content to it.jsonObject["songs"]!!.jsonArray.map { s -> s.jsonObject["id"]!!.jsonPrimitive.content } }
        assertEquals(listOf("c", "f1", "a"), l["new"]); assertEquals(listOf("a", "f1"), l["old"])
    }
}
