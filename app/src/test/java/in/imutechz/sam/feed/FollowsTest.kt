package `in`.imutechz.sam.feed

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FollowsTest {
    @Test fun aLineOfTheFile() {
        val at = "UCuAXFkgsw1L7xaCfnd5JJOw"
        assertEquals(at to "Arijit Singh", Taste.followIn("$at,http://www.youtube.com/channel/$at,Arijit Singh"))
        assertEquals(at to "Rock, \"Pop\" & more", Taste.followIn("$at,http://www.youtube.com/channel/x,\"Rock, \"\"Pop\"\" & more\"\r"))
        listOf("Channel Id,Channel Url,Channel Title", "", "kJQP7kiw5Fk,2026-01-01", "a comment about $at,x,y").forEach { assertNull(it, Taste.followIn(it)) }
    }
}
