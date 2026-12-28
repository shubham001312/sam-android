package `in`.imutechz.sam.learn

import `in`.imutechz.sam.core.Store
import `in`.imutechz.sam.ui.Nav
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlin.random.Random

/** The 14-session courses (web: curriculum.js). Saved as "coursesV1" and "activeCourse" in the same shape. */
object Courses {
    private var text: String? = null; private var tree = JsonObject(emptyMap()); private var read: Map<Int, Plan> = emptyMap()
    /** Every course of this person by job number. Reading it in a composable updates it by itself. */
    val plans: Map<Int, Plan> get() {
        val t = Store["coursesV1"]; if (t == text) return read
        tree = t?.let { runCatching { Json.parseToJsonElement(it).jsonObject }.getOrNull() } ?: JsonObject(emptyMap())
        read = tree.entries.mapNotNull { (k, v) -> val i = k.toIntOrNull()?.takeIf { it in syllabi.indices && it in Jobs.all.indices } ?: return@mapNotNull null; Plan.from(v)?.let { i to it } }.toMap(); text = t
        return read
    }
    /** What is written is known already, so an answer in a session doesn't read all courses again. */
    private fun keep(i: Int, p: Plan) { val all = plans; tree = JsonObject(tree + ("$i" to p.json())); read = all + (i to p); val t = tree.toString(); text = t; Store["coursesV1"] = t }

    fun has(i: Int): Boolean = i in plans
    /** Course numbers, the one in use first. */
    fun active(): List<Int> { val now = Store["activeCourse"]?.toIntOrNull(); return plans.entries.sortedWith(compareByDescending<Map.Entry<Int, Plan>> { it.key == now }.thenByDescending { it.value.start }).map { it.key } }
    /** Makes the course for job [i] when needed and opens it. */
    fun build(i: Int) {
        if (i !in syllabi.indices) return
        if (!has(i)) keep(i, Curriculum.begin(i, System.currentTimeMillis(), Random.nextInt(60)))
        use(i); Nav.go("course/$i")
    }
    fun use(i: Int) { Store["activeCourse"] = "$i" }
    /** Finished sessions of 14. */
    fun finished(i: Int): Int = plans[i]?.count ?: 0
    /** Names of the topics this person missed most. */
    fun weak(i: Int, n: Int = 4): List<String> = plans[i]?.let { Curriculum.misses(it).take(n).map { k -> bank.getValue(k).title } } ?: emptyList()

    /** Chooses the questions of session [d] and remembers them. */
    fun open(i: Int, d: Int) { val p = plans[i] ?: return; use(i); val q = Curriculum.withSet(i, p, d); if (q !== p) keep(i, q) }
    /** The answer to question [j], once. */
    fun answer(i: Int, d: Int, j: Int, choice: Int) { val p = Curriculum.withSet(i, plans[i] ?: return, d); if (p.answers[d]?.size == j && !p.done(d)) keep(i, Curriculum.answer(i, p, d, choice)) }
    fun retryFinal(i: Int) { val p = plans[i] ?: return; if (p.done(Curriculum.FINAL)) keep(i, Curriculum.retry(Jobs.all, i, p)); Nav.go("session/$i/${Curriculum.FINAL}") }
}
