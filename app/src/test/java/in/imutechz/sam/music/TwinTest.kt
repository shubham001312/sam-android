package `in`.imutechz.sam.music

import `in`.imutechz.sam.core.Item
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The person's own file takes the place of a YouTube song only when it surely is the same one. */
class TwinTest {
    private val song = Item(id = "abcdefghijk", title = "Kesariya", by = "Arijit Singh, Pritam", d = 268.0)
    private fun file(title: String = "Kesariya", by: String = "Arijit Singh", d: Double = 268.4) = Item(src = "file", id = "f1", title = title, by = by, d = d)
    @Test fun theSameSong() { assertTrue(Saved.twins(file(), song)); assertTrue(Saved.twins(file(d = 0.0), song)) }
    @Test fun notTheSameSong() { assertFalse(Saved.twins(file(title = "Kesariya Dance Mix"), song)); assertFalse(Saved.twins(file(by = "On this phone"), song)); assertFalse(Saved.twins(file(by = "Shreya Ghoshal"), song)); assertFalse(Saved.twins(file(d = 190.0), song)) }
}
