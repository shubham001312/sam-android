package `in`.imutechz.sam.learn

/** One topic of the practice bank. [make] gives the same question for the same number, always. */
class Topic(val key: String, val area: String, val title: String, val rule: String, val example: String, val make: (Int) -> Question)
data class Question(val prompt: String, val choices: List<String>, val why: String, val answer: Int)

/**
 * SAM's own practice material, word for word and number for number the web version's (curriculum.js): a course begun there goes on
 * here with the same questions. The order of the topics counts, it is part of a question's number. Checked by CurriculumTest.
 */
val bank: Map<String, Topic> = LinkedHashMap<String, Topic>().apply {
    fun topic(key: String, area: String, title: String, rule: String, example: String, make: (Int) -> Question) { put(key, Topic(key, area, title, rule, example, make)) }
    /** Rows are question, right answer, three wrong ones, reason. */
    fun fixed(key: String, area: String, title: String, rule: String, example: String, vararg rows: List<String>) = topic(key, area, title, rule, example) { n -> val r = rows[n % rows.size]; question(r[0], r[1], r.subList(2, 5), r[5], n) }

    topic("percent", "Arithmetic", "Percentage change",
        "Find the original quantity. Divide the change by that original, then multiply by 100. For a target after a rise, multiply the original by 1 + rate/100.",
        "A score rises from 60 to 75. The gain is 15. Divide by 60 to get 0.25, or 25%.") { n ->
        val b = 4 + n; val rate = 5 * (1 + n % 8); val v = 20 * b; val delta = rate * b / 5
        if (n % 2 == 1) number("$v applications increase by $rate%. What is the new total?", v + delta, "$rate% of $v = $delta. Add it to $v to obtain ${v + delta}.", n, b)
        else number("A count rises from $v to ${v + delta}. Find the percentage increase.", rate, "The rise is $delta. Calculate 100 × $delta ÷ $v = $rate%.", n, 5)
    }
    topic("ratio", "Arithmetic", "Ratios and shares",
        "Add the ratio terms to get the total number of parts. Divide the whole by this sum. Multiply by the part you need.",
        "Split 80 in the ratio 3 : 5. Eight parts give 10 each, so the two shares are 30 and 50.") { n ->
        val a = 2 + n % 5; val b = a + 1 + n % 3; val k = 7 + n; val odd = n % 2 == 1
        number("Split ${(a + b) * k} files between A and B in the ratio $a : $b. How many does ${if (odd) "A" else "B"} get?", (if (odd) a else b) * k, "One part = ${(a + b) * k} ÷ ${a + b} = $k. Multiply $k by ${if (odd) a else b}.", n, k)
    }
    topic("average", "Data skills", "Recover a missing value",
        "Convert averages to totals before combining groups. Keep a separate count of how many values appear in each total.",
        "Five scores average 20. Four sum to 72. The missing score is 5 × 20 − 72 = 28.") { n ->
        val a = 20 + n; val b = 3 + n % 7; val c = a + 2 * (n % 8) - 4
        number("$b observations average $a. The first ${b - 1} total ${a * b - c}. Find the last value.", c, "Target total = $b × $a = ${b * a}. Subtract ${a * b - c} to get $c.", n, 2)
    }
    topic("speed", "Arithmetic", "Speed, distance and time",
        "Match units first. Distance equals speed times time. To convert km/h to m/s multiply by 5/18. When a whole train passes a point, it travels its own length.",
        "At 72 km/h a 200 m train moves at 20 m/s. It passes a pole in 200 ÷ 20 = 10 seconds.") { n ->
        val v = 10 + 5 * (n % 5); val s = 8 + n; val len = v * s; val kmh = v * 18 / 5
        if (n % 2 == 1) number("At $kmh km/h a $len m train passes a pole. How many seconds does it take?", s, "$kmh × 5/18 = $v m/s. Time = $len ÷ $v = $s seconds.", n, 2)
        else number("A train at $kmh km/h passes a pole in $s seconds. Find its length in metres.", len, "Convert speed to $v m/s. Multiply by $s seconds to get $len m.", n, v)
    }
    topic("work", "Arithmetic", "Combined work rates",
        "Treat the entire task as one unit. A person taking d hours has rate 1/d. Add independent rates and invert the sum to get time.",
        "One operator needs 6 hours, another 12. Their hourly output is 1/6 + 1/12 = 1/4, so together they need 4 hours.") { n ->
        val k = n + 2
        number("A finishes in ${3 * k} hours, B in ${6 * k}. Working independently at constant rates, how many hours together?", 2 * k, "Per hour they finish 2/${6 * k} + 1/${6 * k} = 1/${2 * k}. Invert that rate.", n, k)
    }
    topic("series", "Reasoning", "Number patterns",
        "List successive differences. If they vary, check their differences too. Verify the same rule at every step.",
        "2, 5, 10, 17 has gaps 3, 5, 7. With a constant second difference of 2, the next gap is 9, giving 26.") { n ->
        val k = 2 + n; val a = 2 + n % 7; val b = 1 + n % 4; val s = List(5) { j -> k + a * j + b * j * (j - 1) / 2 }
        number("${s.take(4).joinToString(", ")}, ? Continue with constant second differences.", s[4], "The gaps are $a, ${a + b}, ${a + 2 * b}. Add $b each time. The next gap is ${a + 3 * b}, so the answer is ${s[4]}.", n, b)
    }
    topic("order", "Reasoning", "Ranks and ordering",
        "A position counted from opposite ends includes the same person twice. For two different people, convert both positions to the same direction before subtracting.",
        "In a line of 30, 8th from the back is 30 − 8 + 1 = 23rd from the front.") { n ->
        val a = n + 6; val b = 5 + n % 11; val total = a + b - 1
        if (n % 2 == 1) number("A candidate is $a places from the front counting herself as one, and $b from the back counting herself. How long is the line?", total, "$a + $b counts her twice. Subtract one to get $total.", n)
        else number("A queue has $total people. What position from the front is position $b from the back?", a, "$total − $b + 1 = $a. Include the person at the position itself.", n)
    }
    topic("attention", "Reasoning", "Spot a transcription error",
        "Separate long codes into blocks. Compare each block in order, then check the digits within a suspicious block. Watch for transposed digits.",
        "K7-148-26 versus K7-184-26 differs only in the middle block. Read 1, 4, 8 back one digit at a time.") { n ->
        val a = 231 + n; val b = 31 + n % 57; val p = "R${1 + n % 9}"; val z = "$p-$a-$b"
        question("Which code exactly matches $z?", z, listOf("$p-${a + 10}-$b", "$p-$a-${b + 1}", "$p-${a + 1}-$b"), "The three blocks must read $p, $a, $b, in that order.", n)
    }
    topic("algebra", "Maths", "Linear equations",
        "Undo addition or subtraction first. Then divide both sides by the coefficient of the unknown. Substitute to check the result.",
        "For 4x + 3 = 23, subtract 3, then divide by 4. Check 4 × 5 + 3 = 23.") { n ->
        val x = n + 3; val k = 2 + n % 8; val d = 5 + n % 10
        number("Solve for x.  ${k}x + $d = ${k * x + d}", x, "Subtract $d from both sides to get ${k}x = ${k * x}. Divide by $k to get $x.", n)
    }
    topic("area", "Maths", "Mensuration",
        "A rectangle has area length × width and perimeter twice the sum of its sides. For a triangle, use half the product of base and perpendicular height.",
        "A triangle with base 8 cm and height 5 cm occupies half an 8 by 5 rectangle, or 20 cm².") { n ->
        val a = 2 * n + 8; val b = n % 9 + 6
        if (n % 2 == 1) number("A triangle has base $a cm and perpendicular height $b cm. Find its area in cm².", a * b / 2, "Half the product = $a × $b ÷ 2 = ${a * b / 2} cm².", n, 2)
        else number("What is the perimeter in cm of a $a cm by $b cm rectangle?", 2 * (a + b), "Count both pairs of sides. 2 × ($a + $b) = ${2 * (a + b)} cm.", n, 2)
    }
    topic("prob", "Maths", "Counting outcomes",
        "For equally likely outcomes, count favourable outcomes and divide by all outcomes. For one draw, include every colour in the denominator.",
        "A bag contains 3 black and 7 white beads. One random draw gives a black bead with probability 3/10.") { n ->
        val a = 3 + n; val b = 2 * a + 1; val all = a + b
        question("A bag contains $a blue and $b white tokens. Pick one uniformly. What is the probability of blue?", "$a/$all", listOf("$b/$all", "$a/$b", "${a - 1}/$all"), "There are $a blue tokens among $all. Each token is equally likely.", n)
    }
    topic("motion", "Physics", "Constant acceleration",
        "For constant acceleration, final velocity v = u + at. Keep the signs of velocity and acceleration consistent with the direction you chose.",
        "Starting at 5 m/s and accelerating by 2 m/s² for 4 s gives 5 + 2 × 4 = 13 m/s.") { n ->
        val t = 3 + n; val a = 2 + n % 6; val u = 5 + n % 9
        number("Initial velocity $u m/s, acceleration $a m/s², time $t s. Find final velocity in m/s.", u + a * t, "Change in velocity = $a × $t = ${a * t}. Add $u to get ${u + a * t} m/s.", n, a)
    }
    topic("power", "Physics", "Current and power",
        "For a resistor V = IR and P = VI. When you know resistance and current, substitute to get P = I²R.",
        "With 3 A through 4 Ω, the voltage is 12 V. Power is 12 × 3 = 36 W.") { n ->
        val r = 5 + n; val i = 2 + n % 7
        number("$i A flows through a $r Ω resistor. What power does it dissipate in watts?", i * i * r, "Voltage = $i × $r = ${i * r} V. Multiply by $i A to get ${i * i * r} W.", n, r)
    }
    topic("slope", "Maths", "Derivatives",
        "For a positive integer p, differentiate xᵖ by multiplying by p and lowering the exponent by one. A constant term contributes zero.",
        "For f(x) = 4x² + 3x + 7, the slope is 8x + 3. At x = 2 it is 19.") { n ->
        val a = 2 + n % 9; val b = 3 + n % 5; val x = n + 2
        number("If f(x) = ${a}x² + ${b}x + 1, find f′($x).", 2 * a * x + b, "f′(x) = ${2 * a}x + $b. Substitute $x to get ${2 * a * x + b}.", n, a)
    }
    topic("loops", "C programming", "Trace a loop by hand",
        "Write columns for i and the accumulator. Check the loop condition before each iteration. Determine the last included value before computing the sum.",
        "For s = 0 and i from 0 through 3 inclusive, adding i gives successive sums 0, 1, 3, 6. Try tracing on paper before using a compiler.") { n ->
        val a = 4 + n % 50; val b = 1 + n / 5; val sum = a * (a - 1) / 2
        number("What is s after this C code?\nint s = $b;\nfor (int i=0; i<$a; i++) s += i;", b + sum, "The loop adds 0 through ${a - 1}. Their sum is $a × ${a - 1} / 2 = $sum. Add the initial $b.", n, a)
    }
    topic("search", "Algorithms", "Halving a search space",
        "A perfect binary decision tree can distinguish 2ᵏ equally sized paths after k binary decisions. Draw the first two splits before counting the remaining levels.",
        "Exactly halving 32 candidates gives 16, 8, 4, 2, 1. That takes five decisions.") { n ->
        val k = 3 + n % 17; val m = 1 shl k
        number("How many exact halvings take $m candidates to one?", k, "$m = 2 to the power $k. Each halving removes one factor of 2.", n)
    }
    topic("graph", "Discrete maths", "Count graph edges",
        "In an undirected graph each edge contributes two to the sum of degrees. If every vertex has degree d, multiply the vertex count by d and divide by two.",
        "In a simple cycle with 8 vertices, all degrees equal 2. The edge count is 8 × 2 ÷ 2 = 8.") { n ->
        val v = 10 + 2 * n; val d = 2 + n % 6
        number("An undirected simple graph has $v vertices of degree $d each. How many edges?", v * d / 2, "The degree sum is ${v * d}. Every edge has two ends, so divide by two.", n, v / 2)
    }
    topic("db", "Databases", "Understand SQL counts",
        "COUNT(*) counts all rows. COUNT(column) skips NULL values. Repeated non-NULL values still count unless DISTINCT is requested.",
        "For values 4, 4, NULL, 9 the three counts COUNT(*), COUNT(x) and COUNT(DISTINCT x) are 4, 3 and 2.") { n ->
        val t = n + 15; val a = 2 + n % 6; val odd = n % 2 == 1
        number("Table T has $t rows. Column x is NULL in $a rows. What does SELECT COUNT(${if (odd) "x" else "*"}) FROM T return?", if (odd) t - a else t, if (odd) "Exclude NULLs. $t − $a = ${t - a}." else "COUNT(*) counts every row, including all $a with NULL.", n, a)
    }
    topic("bits", "Networks", "IPv4 address blocks",
        "An IPv4 address has 32 bits. Subtract the prefix length from 32 to count varying bits. Raise 2 to this number to count every address in the block.",
        "A /24 leaves 8 varying bits, giving 256 total addresses. A question about usable hosts needs a separate check.") { n ->
        val b = 3 + n % 14; val a = 1 shl b
        number("How many total IPv4 addresses belong to a /${32 - b} block, including all reserved addresses?", a, "There are 32 − ${32 - b} = $b varying bits. Two choices per bit give $a addresses.", n, a / 2)
    }
    topic("os", "Operating systems", "Scheduling and waiting time",
        "For jobs arriving together on one processor, draw a timeline. First-come, first-served runs each job to completion. Waiting time ends when a job starts.",
        "If A, B, C take 3, 5 and 2 ms and all arrive at zero in that order, C starts at 8 ms and finishes at 10 ms.") { n ->
        val a = n + 2; val b = 3 + n % 7; val c = 1 + n % 4
        number("A, B, C arrive at time 0 and run in that order for $a, $b, $c ms. With no overhead, how long does C wait in ms?", a + b, "C waits for A and B. Their combined duration is $a + $b = ${a + b} ms.", n, c)
    }
    fixed("english", "English", "Find the real subject",
        "Bracket phrases between the subject and verb. A singular head noun takes a singular verb. Read the simplified sentence aloud before replacing the bracketed words.",
        "The box [of forms] is missing. The subject is “box”, so “is” agrees with it.",
        listOf("Each of the files ___ a number.", "has", "have", "are having", "were", "Each is singular. Read it as “Each has a number.”"),
        listOf("The keys to the cabinet ___ on the desk.", "are", "is", "has", "was", "Keys is plural, even though cabinet is singular."),
        listOf("Neither of these forms ___ valid. Choose the formal singular form.", "is", "are", "were", "have", "Neither takes is in formal singular agreement."),
        listOf("The quality of the reports ___ improved.", "has", "have", "are", "were", "Quality is the head noun."),
        listOf("Two bundles of paper ___ missing yesterday.", "were", "was", "is", "has", "Bundles is plural and yesterday points to the past."),
        listOf("One of the trains ___ late every day.", "runs", "run", "running", "have run", "One is the head of the subject. The regular action calls for runs."),
        listOf("My notes on the exam ___ useful.", "are", "is", "was", "has", "Notes is the plural subject."),
        listOf("A series of delays ___ affected the route.", "has", "have", "are", "were", "A series is a singular subject."))
    fixed("writing", "English", "Write a clear official note",
        "State the action, object and deadline in the opening sentence. Distinguish what the record establishes from what you infer. Use an explicit actor when responsibility matters.",
        "Replace “Necessary action may be taken soon” with “The section lead should send the revised list by 4 pm on Friday.”",
        listOf("Which sentence assigns a specific action and deadline?", "Riya will file the report by noon.", "The report needs attention.", "File soon.", "It will be done.", "The sentence names the person, task and deadline."),
        listOf("Which phrase most directly replaces “at this point in time”?", "now", "recent", "before", "time permitting", "Now preserves the meaning in one word."),
        listOf("The register has no signature. Which statement stays within the evidence?", "The signature field is blank.", "The officer was absent.", "Someone erased it.", "The form is fraudulent.", "Only the blank field was observed."),
        listOf("Choose the active form of “The file was checked by Arun.”", "Arun checked the file.", "Arun checks the file.", "Arun will check the file.", "The file checked Arun.", "Keep Arun as actor and the verb in the past."),
        listOf("Choose the clearest subject line.", "Approval requested for July roster", "Important", "Regarding this", "Please see", "The action and document are both specified."),
        listOf("Which phrase best replaces “in the event that”?", "if", "because", "despite", "since", "If introduces a condition."),
        listOf("Choose the measurable statement.", "Three of five forms arrived.", "Many arrived.", "Most are fine.", "We did well.", "A count with a denominator can be checked."))
    fixed("logic", "Reasoning", "Draw a valid conclusion",
        "Draw nested circles for “all” and overlapping circles for “some”. A one-way condition cannot be reversed without further evidence. Choose only what must follow.",
        "All pens are tools. Some tools are blue. Blue pens are possible, yet no blue pen is guaranteed.",
        listOf("All A are B. All B are C. Which follows?", "All A are C", "All C are A", "No A are C", "No B are C", "The A circle sits inside B, which sits inside C."),
        listOf("No files are books. Some records are files. Which follows?", "Some records are not books", "All records are books", "No books exist", "All records are files", "The records that are files cannot be books."),
        listOf("Some A are B. All B are C. Which follows?", "Some A are C", "All A are C", "All C are B", "No A are C", "At least one A belongs to B and therefore to C."),
        listOf("If a form is accepted, it has a stamp. A form has no stamp. What follows?", "It was not accepted", "It was accepted", "It was lost", "It is new", "The missing necessary condition rules out acceptance."),
        listOf("All pilots are trained. Mira is trained. Is Mira a pilot?", "Cannot determine", "Definitely yes", "Definitely no", "Only at night", "Other trained people may exist."),
        listOf("Some books are blue. No blue object is heavy. Which follows?", "Some books are not heavy", "All books are heavy", "No books exist", "All books are blue", "The blue books are examples of books that cannot be heavy."),
        listOf("All X are Y. No Y is Z. Which follows?", "No X is Z", "All Z are X", "Some Z are X", "All Y are X", "X is contained in Y, which is disjoint from Z."))
    fixed("ga", "General awareness", "Read a public notice",
        "Separate the issuing authority, cycle, eligibility cutoff and exam date. Recheck amendments on the issuing authority’s portal. Summarise one current notice in your own words and keep its URL.",
        "Practice notice — Applications close 8 May. Qualification must be held on 1 June. An exam in July does not move the qualification deadline.",
        listOf("A sample notice requires a degree by 1 June. Result declared 2 June. Does this meet that date?", "No", "Yes", "Depends on exam date", "Depends on posting", "2 June falls after 1 June. Always check any applicable exception in the actual notice."),
        listOf("A result announces a shortlist. Which event has been confirmed?", "Shortlisting", "Appointment", "Joining", "Posting", "Appointment and joining require separate evidence."),
        listOf("A corrigendum changes the exam date only. What changed?", "Exam date", "Qualification date", "Age limit", "Pay scale", "Read the scope of the amendment literally."),
        listOf("Which is the strongest starting source for a vacancy count?", "Latest official vacancy statement", "Coaching thumbnail", "Forum prediction", "Old mock test", "Check the issuing agency and revision date."),
        listOf("Which number measures application pressure for one recruitment?", "Its applicants divided by its vacancies", "All GATE takers", "Its basic pay", "Its interview marks", "The numerator and denominator must refer to the same recruitment and population."),
        listOf("What should you check before reusing last year’s SC cutoff?", "Same stage, scale and category", "Only job title", "City weather", "Form colour", "A cutoff belongs to its specific cycle, stage, category and scoring system."),
        listOf("A training video and a revised official notice disagree. Which takes priority for that cycle?", "Applicable official revision", "Most viewed video", "Older infographic", "An anonymous reply", "Check the authenticated publication and the clauses it amends."))
    fixed("bn", "Bengali", "Read an instruction precisely",
        "In a short Bengali instruction, underline the action word and circle the deadline. Translate the whole sentence before choosing a response. Write a two-sentence summary in Bengali afterwards.",
        "“শুক্রবারের মধ্যে ফর্ম জমা দিন।” asks you to submit the form by Friday.",
        listOf("What does “আজ” mean?", "Today", "Friday", "Tomorrow", "Evening", "আজ refers to today."),
        listOf("“দুপুর বারোটায় আসুন।” When should you arrive?", "Noon", "Midnight", "At dawn", "At sunset", "দুপুর means midday, and বারোটায় means at twelve."),
        listOf("What action does “লিখুন” request?", "Write", "Read", "Listen", "Leave", "লিখুন is a polite imperative meaning write."),
        listOf("Translate “কোথায়”.", "Where", "Why", "Who", "When", "কোথায় asks about location."),
        listOf("What does “আগামীকাল” mean?", "Tomorrow", "Yesterday", "Today", "Last week", "আগামী signals the coming day."),
        listOf("“নাম পড়ুন।” asks you to do what?", "Read the name", "Change the date", "Leave the room", "Write a new form", "পড়ুন is a polite request to read."))
}

/** Mixes the choices with a seed made of the prompt and [n]. The arithmetic is 32 bits wide, like the web version's Math.imul. */
fun question(prompt: String, correct: String, wrong: List<String>, why: String, n: Int): Question {
    val choices = (listOf(correct) + wrong).distinct().toMutableList(); var state = n + 1
    prompt.forEachIndexed { k, c -> if (!(c.isLowSurrogate() && k > 0 && prompt[k - 1].isHighSurrogate())) state = state * 31 + c.code }
    for (i in choices.lastIndex downTo 1) {
        state = 1664525 * state + 1013904223
        val j = (((state.toLong() and 0xffffffffL) * (i + 1)) ushr 32).toInt()
        val x = choices[i]; choices[i] = choices[j]; choices[j] = x
    }
    return Question(prompt, choices, why, choices.indexOf(correct))
}
private fun number(prompt: String, result: Int, why: String, n: Int, step: Int = 1) = question(prompt, "$result", listOf("${result + step}", "${result - step}", "${result + 2 * step}"), why, n)

/** Ten lesson topics for each job, by its number in the list. */
val syllabi: List<List<String>> = listOf(
    "percent ratio english series average logic algebra area ga writing",
    "speed work ratio attention order series average logic algebra percent",
    "ratio percent ga series speed english logic average area writing",
    "average percent ratio english algebra logic series writing area ga",
    "english writing ga percent logic average order attention ratio db",
    "speed percent ga ratio area order series logic work average",
    "logic english percent series ga order ratio area average writing",
    "algebra speed motion power slope prob ratio english attention logic",
    "loops search graph db os bits prob algebra logic percent",
    "bn ga percent series english order ratio logic average writing"
).map { it.split(" ") }
