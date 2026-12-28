package `in`.imutechz.sam.chat

import org.junit.Assert.assertEquals
import org.junit.Test

class BareTextTest {
    @Test fun aHalfWrittenAnswerShowsNoSigns() {
        val whole = "Two **big** things:\n1. **First one** is `x = 1` here"; for (n in 1..whole.length) { val t = soFar(whole.take(n)); val seen = Regex("""\*\*(.+?)\*\*|`([^`]+)`""").replace(t) { it.groupValues[1] + it.groupValues[2] }; org.junit.Assert.assertFalse("$n: $t", '*' in seen || '`' in seen) }
        assertEquals("```\na ** b", soFar("```\na ** b")); assertEquals("done **well**", soFar("done **well**"))
    }
    @Test fun codeStaysAsItIs() = assertEquals("Look\n• one\n# a comment\n* 2\nDone well", bareText("## Look\n* one\n```python\n# a comment\n* 2\n```\nDone **well**"))
    @Test fun codeThatWasCutOffStaysToo() = assertEquals("Hi\n# x", bareText("Hi\n```\n# x"))
}
