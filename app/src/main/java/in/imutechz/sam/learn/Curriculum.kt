package `in`.imutechz.sam.learn

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** One question of a session: a [bank] topic, or "brief" for the job itself, and the number that makes the question. */
data class Row(val topic: String, val n: Int)

/**
 * A person's course for one job. [answers] and [sets] are by session, 0 to 13. [seed] and [attempt] choose the questions.
 * [order] is the lesson order after the starting quiz. Saved in exactly the web version's shape.
 */
data class Plan(val start: Long, val seed: Int, val answers: Map<Int, List<Int>> = emptyMap(), val sets: Map<Int, List<Row>> = emptyMap(), val attempt: Int = 0, val order: List<String>? = null, val pastTests: List<Int> = emptyList()) {
    fun done(d: Int): Boolean { val s = sets[d] ?: return false; return answers[d]?.size == s.size }
    val count get() = Curriculum.outline.indices.count(::done)
    /** The session that comes next, or -1 when the course is complete. */
    val next get() = Curriculum.outline.indices.firstOrNull { !done(it) } ?: -1

    fun json(): JsonObject = buildJsonObject {
        put("start", JsonPrimitive(start)); put("seed", JsonPrimitive(seed))
        put("answers", JsonObject(answers.toSortedMap().entries.associate { (d, a) -> "$d" to ints(a) }))
        put("sets", JsonObject(sets.toSortedMap().entries.associate { (d, s) -> "$d" to JsonArray(s.map { JsonArray(listOf(JsonPrimitive(it.topic), JsonPrimitive(it.n))) }) }))
        put("attempt", JsonPrimitive(attempt))
        order?.let { o -> put("order", JsonArray(o.map(::JsonPrimitive))) }
        if (pastTests.isNotEmpty()) put("pastTests", ints(pastTests))
    }
    companion object {
        private fun ints(l: List<Int>) = JsonArray(l.map(::JsonPrimitive))
        private fun JsonElement.int() = jsonPrimitive.double.toInt()
        /** Null when the saved course cannot be read. */
        fun from(e: JsonElement): Plan? = runCatching {
            val o = e.jsonObject
            val sets = o["sets"]?.jsonObject.orEmpty().entries.associate { (d, s) -> d.toInt() to s.jsonArray.map { r -> Row(r.jsonArray[0].jsonPrimitive.content, r.jsonArray[1].int()).also { require(it.n >= 0 && (it.topic in bank || it.topic == "brief" && it.n < 3)) } } }.filterValues { it.isNotEmpty() }
            val answers = o["answers"]?.jsonObject.orEmpty().entries.associate { (d, a) -> d.toInt() to a.jsonArray.map { it.int() } }.filter { (d, a) -> a.size <= (sets[d]?.size ?: 0) }
            Plan(o["start"]?.jsonPrimitive?.double?.toLong() ?: 0, o.getValue("seed").int(), answers, sets, o["attempt"]?.int() ?: 0,
                (o["order"] as? JsonArray)?.mapNotNull { it.jsonPrimitive.contentOrNull }?.takeIf { l -> l.size == 10 && l.all { it in bank } }, (o["pastTests"] as? JsonArray)?.map { it.int() } ?: emptyList())
        }.getOrNull()
    }
}

/** The rules of the 14-session courses (web: curriculum.js), without anything of Android, so they can be tested on a computer. */
object Curriculum {
    /** Sessions 2 to 11 are lessons and take their topic's name. */
    val outline = listOf("Starting quiz", "Role and selection") + List(10) { "" } + listOf("Targeted revision", "Final assessment")
    const val QUIZ = 0; const val ROLE = 1; const val REVISION = 12; const val FINAL = 13
    val lessons = 2..11
    private val places = bank.keys.withIndex().associate { (k, name) -> name to k }

    /** A new course with its starting quiz. */
    fun begin(i: Int, start: Long, seed: Int) = withSet(i, Plan(start, seed), QUIZ)

    /** Topics answered wrong before session [before], most often first. */
    fun misses(p: Plan, before: Int = 14): List<String> {
        val n = LinkedHashMap<String, Int>()
        for (d in p.answers.keys.filter { it < before }.sorted()) p.answers.getValue(d).forEachIndexed { j, a ->
            val (k, s) = p.sets.getValue(d)[j]; if (k != "brief" && a != bank.getValue(k).make(s).answer) n[k] = (n[k] ?: 0) + 1
        }
        return n.entries.sortedByDescending { it.value }.map { it.key }
    }
    /** The ten lessons. After the starting quiz the missed topics come first. */
    fun order(i: Int, p: Plan): List<String> = p.order ?: if (p.answers[QUIZ]?.size == 5) misses(p, 1).let { weak -> weak + syllabi[i].filter { it !in weak } } else syllabi[i]

    /** [p] with the questions of session [d] chosen. */
    fun withSet(i: Int, p: Plan, d: Int): Plan {
        if (p.sets[d] != null) return p
        val keys = order(i, p); val before = p.sets.values.flatten()
        val topics = when (d) {
            QUIZ -> listOf(0, 2, 4, 6, 8).map { keys[it] }; ROLE -> List(3) { "brief" }
            REVISION -> (misses(p, REVISION) + keys).distinct().take(5); FINAL -> keys.reversed(); else -> List(3) { keys[d - 2] }
        }
        val set = topics.mapIndexed { j, k -> Row(k, if (k == "brief") j else p.seed + places.getValue(k) * 7 + before.count { it.topic == k } + topics.take(j).count { it == k } + if (d == FINAL) p.attempt else 0) }
        return p.copy(answers = p.answers + (d to emptyList()), sets = p.sets + (d to set), order = p.order ?: keys.takeIf { p.answers[QUIZ]?.size == 5 })
    }
    fun answer(i: Int, p: Plan, d: Int, choice: Int): Plan {
        val r = p.copy(answers = p.answers + (d to p.answers[d].orEmpty() + choice))
        return if (d == QUIZ && r.done(QUIZ)) r.copy(order = order(i, r)) else r
    }
    /** Ten new questions for the final test. The old result is kept. */
    fun retry(jobs: List<Job>, i: Int, p: Plan) = p.copy(pastTests = (p.pastTests + score(jobs, i, p, FINAL)).takeLast(10), attempt = p.attempt + 10, sets = p.sets - FINAL, answers = p.answers - FINAL)

    fun question(jobs: List<Job>, i: Int, p: Plan, d: Int, j: Int): Question { val (k, s) = p.sets.getValue(d)[j]; return if (k == "brief") brief(jobs, i, s) else bank.getValue(k).make(s) }
    private fun brief(jobs: List<Job>, i: Int, j: Int): Question {
        val r = jobs[i]; val other = jobs.filter { it.org != r.org && it.stages != r.stages }
        fun ask(prompt: String, why: String, of: (Job) -> String) = question(prompt, of(r), other.map(of).distinct().take(3), why, i + j)
        return when (j) {
            0 -> ask("Which recruitment route is linked to this role?", "This is the route in the saved shortlist. Check the current notice for changes.") { it.org }
            1 -> ask("Which stage sequence is listed for this role?", "This sequence summarises the referenced cycle. See the official notice for verification and medical conditions.") { it.stages }
            else -> ask("Which description matches the job?", r.about) { it.about.split(".")[0] }
        }
    }
    fun title(i: Int, p: Plan, d: Int) = outline[d].ifEmpty { bank.getValue(order(i, p)[d - 2]).title }
    fun score(jobs: List<Job>, i: Int, p: Plan, d: Int) = p.answers[d].orEmpty().withIndex().count { (j, a) -> a == question(jobs, i, p, d, j).answer }
}
