@file:OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
package `in`.imutechz.sam.core

import `in`.imutechz.sam.ui.Art
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Who uses SAM and why. Saved as "me", the same as on the web. */
@Serializable data class Person(@EncodeDefault val name: String = "", @EncodeDefault val goals: List<String> = emptyList(), @EncodeDefault val fields: List<String> = emptyList(), val gender: String? = null, val other: String? = null)

/** A field a person can pick: [name], YouTube [channels] (numbers in the server's list), [icon] for SymbolDisc, [topic], soft and strong colour. */
data class Field(val key: String, val name: String, val channels: List<Int>, val icon: String, val topic: String, val soft: Long, val strong: Long)

object Me {
    var now: Person? get() = if (Store.has("me")) Store.json<Person?>("me", null) else null; set(v) { if (v == null) Store["me"] = null else Store.put("me", v) }
    val she get() = now?.gender == "female"
    val wantsJobs get() = now?.goals?.any { it == "job" || it == "explore" } ?: true
    private fun hex(s: String) = 0xFF000000L or s.removePrefix("#").toLong(16)
    val allFields: Map<String, Field> by lazy {
        J.parseToJsonElement(Art.asset("fields.json")).jsonObject.mapValues { (k, v) -> val a = v.jsonArray; fun s(i: Int) = (a.getOrNull(i) as? JsonPrimitive)?.contentOrNull ?: ""
            Field(k, s(0), (a[1] as? JsonArray)?.mapNotNull { it.jsonPrimitive.contentOrNull?.toIntOrNull() } ?: emptyList(), s(2), s(3), hex(s(4)), hex(s(5))) }
    }
    val fields: List<String> get() = now?.fields.orEmpty().filter { it in allFields }.ifEmpty { listOf("cs", "jobs") }
}
