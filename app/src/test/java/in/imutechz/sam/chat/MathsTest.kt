package `in`.imutechz.sam.chat

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import org.junit.Assert.assertEquals
import org.junit.Test

class MathsTest {
    private fun seen(t: String) = AnnotatedString.Builder().also { Writer(it, Color.Blue, Color.Gray) {}.line(t) }.toAnnotatedString().text
    @Test fun shortFormulas() { assertEquals("So 4! is 24", seen("So \$4!\$ is 24")); assertEquals("take n + 1 of x", seen("take \$n + 1\$ of \$x\$")); assertEquals("(a+b) × c", seen("\$(a+b) \\times c\$")) }
    @Test fun pricesStay() { for (t in listOf("It costs \$5 and \$10", "from \$5-\$10 a day", "\$5, \$10 or \$20", "only \$5", "It is \$5 per month, or \$ if you like", "\$5 to 10\$", "costs 5\$-10\$ here", "a \$20 note and a US\$ bill")) assertEquals(t, seen(t)); assertEquals("the nth of ab + c", seen("the \$n\$th of \$ab + c\$")) }
    @Test fun longerFormulas() { assertEquals("x2 = (1)/(2)", seen("\$x^2 = \\frac{1}{2}\$")); assertEquals("5 cm", seen("\\(5\\,cm\\)")); assertEquals("C(n, k)", seen("\$\\binom{n}{k}\$")); assertEquals("√(16) ≤ 4", seen("\\[\\sqrt{16} \\leq 4\\]")) }
}
