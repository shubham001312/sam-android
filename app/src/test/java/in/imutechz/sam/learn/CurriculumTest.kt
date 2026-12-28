package `in`.imutechz.sam.learn

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.security.MessageDigest

/** The app's courses against the web version's. tools/courses.mjs writes what the web version asks; ./build.sh test runs both. */
class CurriculumTest {
    private val web = Json.parseToJsonElement(javaClass.classLoader!!.getResource("courses.json")!!.readText()).jsonObject
    private val jobs = Json.parseToJsonElement(File("src/main/assets/jobs.json").readText()).jsonArray.mapIndexed { i, x ->
        val r = x.jsonObject.getValue("r").jsonArray
        fun s(k: Int) = r[k].jsonPrimitive.content
        fun n(k: Int) = r.getOrNull(k)?.jsonPrimitive?.doubleOrNull?.toInt()
        Job(i, s(0), s(1), n(2) ?: 0, n(3) ?: 0, n(4) ?: 0, s(5), s(6), s(7), s(8), s(9), n(10), n(11), "")
    }
    private fun JsonElement.at(k: String) = jsonObject.getValue(k)
    private fun JsonElement.text() = jsonPrimitive.contentOrNull
    private fun JsonElement.texts() = jsonArray.map { it.jsonPrimitive.content }
    private fun JsonElement.asked() = Question(at("prompt").text()!!, at("choices").texts(), at("why").text()!!, at("answer").jsonPrimitive.int)

    @Test fun `every topic asks the same`() {
        val topics = web.at("topics").jsonArray
        assertEquals(topics.map { it.at("key").text() }, bank.keys.toList())
        for (t in topics) {
            val b = bank.getValue(t.at("key").text()!!)
            assertEquals(listOf("area", "title", "rule", "example").map { t.at(it).text() }, listOf(b.area, b.title, b.rule, b.example))
            t.at("first").jsonArray.forEachIndexed { n, q -> assertEquals("${b.key} $n", q.asked(), b.make(n)) }
            val h = MessageDigest.getInstance("SHA-256")
            for (n in 0 until 700) b.make(n).let { q -> h.update(((listOf(q.prompt) + q.choices + q.why + q.answer).joinToString("\u0001") + "\u0002").toByteArray()) }
            assertEquals(b.key, t.at("hash").text(), h.digest().joinToString("") { "%02x".format(it) })
        }
    }

    @Test fun `whole courses are the same, and saved ones go on`() {
        val walks = web.at("walks").jsonArray; assertTrue(walks.size >= 40)
        for (w in walks) {
            val i = w.at("i").jsonPrimitive.int; var p = Curriculum.begin(i, w.at("start").jsonPrimitive.long, w.at("seed").jsonPrimitive.int); var finals = 0
            for (x in w.at("days").jsonArray) {
                val d = x.at("d").jsonPrimitive.int; val name = "job $i seed ${p.seed} session $d"
                if (d == Curriculum.FINAL && finals++ > 0) p = Curriculum.retry(jobs, i, p)
                assertEquals(name, d, p.next)
                p = Curriculum.withSet(i, p, d)
                assertEquals(name, x.at("title").text(), Curriculum.title(i, p, d))
                x.at("asked").jsonArray.forEachIndexed { j, q ->
                    assertEquals("$name question $j", q.asked(), Curriculum.question(jobs, i, p, d, j))
                    p = Curriculum.answer(i, p, d, q.at("mine").jsonPrimitive.int)
                }
                assertEquals(name, x.at("score").jsonPrimitive.int, Curriculum.score(jobs, i, p, d))
                assertEquals(name, x.at("next").jsonPrimitive.int, p.next); assertEquals(name, x.at("done").jsonPrimitive.int, p.count)
                assertEquals(name, x.at("order").texts(), Curriculum.order(i, p))
                assertEquals(name, x.at("misses").texts(), Curriculum.misses(p)); assertEquals(name, x.at("misses12").texts(), Curriculum.misses(p, 12))
                // What the web version saved is what the app saves, and reading it gives the same course.
                val saved = (Json.parseToJsonElement(x.at("saved").text()!!) as JsonObject).at("$i")
                assertEquals(name, saved, Json.parseToJsonElement(p.json().toString())); assertEquals(name, p, Plan.from(saved))
                p = Plan.from(saved)!!
            }
        }
    }

    @Test fun `broken courses are left alone`() {
        for (bad in listOf("null", "[]", "{}", """{"seed":1,"sets":{"0":[["nothing",3]]}}""", """{"seed":1,"sets":{"0":"x"}}""")) assertEquals(bad, null, Plan.from(Json.parseToJsonElement(bad)))
        val young = Plan.from(Json.parseToJsonElement("""{"start":1,"seed":3,"answers":{},"sets":{},"attempt":0}"""))!!
        assertEquals(0, young.next); assertTrue(Json.parseToJsonElement(young.json().toString()).at("attempt") !is JsonArray)
    }
}
