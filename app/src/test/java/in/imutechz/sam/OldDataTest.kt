package `in`.imutechz.sam

import `in`.imutechz.sam.core.Entry
import `in`.imutechz.sam.core.Item
import `in`.imutechz.sam.core.Person
import `in`.imutechz.sam.music.Heard
import `in`.imutechz.sam.music.MyList
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** What SAM 2 saved must still be readable, and what this app writes must be readable for SAM 2. */
class OldDataTest {
    // The same settings as J in core/Store.kt, which needs Android.
    private val j = Json { ignoreUnknownKeys = true; isLenient = true; coerceInputValues = true; explicitNulls = false; encodeDefaults = false }
    private val songs = """[{"src":"yt","t":"song","id":"wiOSXTJK3_c","title":"A","art":"https://x/=w544-h544","v":1,"by":"B & C","byId":"UC1","album":"D","albumId":"MPRE1","d":262,"clip":"abcdefghijk","own":true},
        {"t":"song","src":"yt","id":"apple-12","title":"E","by":"F","album":null,"albumId":"apple-9","art":"u","d":null},
        {"t":"song","src":"yt","id":"x","title":"G","art":"a","other":false,"tries":1,"count":"3M plays","still":"zzz"},
        {"t":"song","src":"air","live":true,"id":"https://a.b/c","title":"H","by":"Live radio","art":"/art-radio.jpg"},
        {"t":"song","src":"ia","id":"n/a.mp3","title":"I","by":"J","art":"u","d":100,"lic":"https://creativecommons.org/licenses/by/4.0/"},
        {"t":"song","src":"au","id":"Ab1","keep":true,"title":"K","by":"L","art":"/art-lofi.jpg","d":181.5}]"""
    @Test fun songs() { val l = j.decodeFromString<List<Item>>(songs); assertEquals(6, l.size); assertEquals("yt:wiOSXTJK3_c", l[0].key); assertEquals(1, l[0].v); assertEquals(0.0, l[1].d, 0.0); assertTrue(l[3].live && l[5].keep) }
    @Test fun lists() {
        assertEquals("Mix", j.decodeFromString<List<MyList>>("""[{"id":"m1x","name":"Mix","songs":$songs},{"id":"e","name":"Empty","songs":[]}]""")[0].name)
        val h = j.decodeFromString<Map<String, Heard>>("""{"ytx":{"s":{"t":"song","src":"yt","id":"x","title":"G"},"n":3,"sec":640,"last":1766600000000},"yty":{"s":{"src":"yt","id":"y","title":"Z"},"n":0,"sec":5,"last":1766600000001}}""")
        assertEquals(640, h.getValue("ytx").sec)
    }
    @Test fun person() { val p = j.decodeFromString<Person>("""{"name":"","goals":["music"],"fields":["cs"],"gender":"private","other":""}"""); assertEquals(listOf("music"), p.goals) }
    @Test fun entries() { val l = j.decodeFromString<List<Entry>>("""[{"title":"T","body":"","kind":1,"video":"","when":"2026-12-25T18:30","ai":false,"sent":true},{"title":"N","body":"b","kind":0,"when":""}]"""); assertTrue(l[0].at != null && l[1].at == null) }
    @Test fun written() {
        assertEquals("""{"t":"song","src":"yt","id":"x","title":"G"}""", j.encodeToString(Item(id = "x", title = "G")))
        assertEquals("""{"id":"e","name":"Empty","songs":[]}""", j.encodeToString(MyList("e", "Empty")))
        assertEquals("""{"name":"","goals":[],"fields":[]}""", j.encodeToString(Person()))
    }
}
