package `in`.imutechz.sam.me

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import `in`.imutechz.sam.core.Me
import `in`.imutechz.sam.core.Person
import `in`.imutechz.sam.core.Store
import `in`.imutechz.sam.feed.Videos
import `in`.imutechz.sam.music.Lists
import `in`.imutechz.sam.music.Wall
import `in`.imutechz.sam.music.tongues
import `in`.imutechz.sam.ui.Nav
import `in`.imutechz.sam.ui.Toast

/** What the person has answered so far. Steps: 0 hello, 1 name, 2 goals, 4 song languages, 5 singers, 3 fields. With [only], one step is changed and saved. With [edit], name, goals and fields are gone through once more. */
internal class Meet(val from: Int, val only: Int?, start: Person, internal val edit: Boolean = false) {
    enum class Scene { Steps, Nice, Ready }
    private val was = start
    var step by mutableIntStateOf(from)
    var who by mutableStateOf(start)
    var tongues by mutableStateOf<List<String>?>(null)
    var scene by mutableStateOf(Scene.Steps)
    private var greeted: String? = if (from > 0) start.name else null

    private val askSongs get() = only == null && !edit && "music" in who.goals && !Store.has("tongues")
    /** The singers come right after the languages. Who follows some already is not asked. */
    private val askStars get() = askSongs && Lists.follows.size < 3
    val order get() = if (askStars) listOf(1, 2, 4, 5, 3) else if (askSongs) listOf(1, 2, 4, 3) else listOf(1, 2, 3)
    private var walled: Wall? = null
    /** The faces to tap, in the languages of the step before. With other languages it is another wall, and who was chosen stays chosen. */
    val wall: Wall get() { val l = tongues.orEmpty().ifEmpty { listOf("hindi", "english") }; walled?.let { if (it.langs == l) return it }; return Wall(l).also { w -> walled?.chosen?.forEach { if (!w.has(it)) w.chosen += it }; walled = w } }
    val good get() = !(step == 1 && who.name.isBlank() || step == 2 && who.goals.isEmpty() || step == 3 && who.fields.isEmpty() || step == 4 && only != null && tongues?.isEmpty() == true)
    val label get() = when { !good -> if (step == 1) "Write your name" else "Pick at least one"; step == 0 -> "Get started"; only != null -> "Save"; step != 3 -> "Continue"; Me.now != null -> "Save"; else -> "Open SAM" }
    val mayBack get() = step > from

    fun flip(l: List<String>, k: String) = if (k in l) l - k else l + k
    fun field(k: String) { who = who.copy(fields = if (k == "other") { if ("other" in who.fields) emptyList() else listOf("other") } else flip(who.fields - "other", k)) }

    fun next() {
        if (Store["agreed"] == null) Store["agreed"] = System.currentTimeMillis().toString()
        if (!good) return
        // What was changed on the way is kept, also when the person leaves before the end.
        if (edit && step < 3) { who = who.copy(name = who.name.trim()); jobs(); if (who != Me.now) keep(); step++; return }
        when (step) {
            0 -> step = 1
            1 -> { who = who.copy(name = who.name.trim()); if (only != null) save() else if (greeted != who.name) { greeted = who.name; scene = Scene.Nice } else step = 2 }
            2 -> { jobs(); if (only != null) save() else step = if (askSongs) 4 else 3 }
            4 -> { if (tongues == null) tongues = emptyList(); if (only != null) save() else step = if (askStars) 5 else 3 }
            5 -> step = 3
            else -> { who = who.copy(other = who.other?.trim()?.takeIf { "other" in who.fields && it.isNotEmpty() }); if (only != null || edit) save() else { keep(); scene = Scene.Ready } }
        }
    }
    /** Who wants a government job gets its field too. */
    private fun jobs() { if ("job" in who.goals && "job" !in was.goals && "jobs" !in who.fields) who = who.copy(fields = who.fields - "other" + "jobs") }
    fun back() { if (mayBack) step = when { step == 4 -> 2; step == 5 -> 4; step == 3 && askStars -> 5; step == 3 && askSongs -> 4; else -> step - 1 } }
    private fun keep() {
        tongues?.let { if (it.isNotEmpty()) Store.put("tongues", it); Store["tonguesAsked"] = "1" }; walled?.keep()
        val before = Me.now; Me.now = who; if (before == null || before.fields != who.fields) Videos.fresh()
    }
    private fun save() { keep(); Toast.say("Saved"); if (!Nav.back()) Nav.root("music") }

    companion object {
        /** The first time. It lives outside the page, so reading the Terms or signing in at Google loses nothing. */
        var first by mutableStateOf(Meet(0, null, Person()))
        fun again() { first = Meet(0, null, Person()) }
        /** Signed in with Google on a phone without a profile: the name is known, the rest is still asked. */
        fun signed(name: String) { val m = Meet(0, null, first.who.copy(name = name.take(24))); m.step = 1; first = m; if (Nav.here.path != "welcome") Nav.root("welcome") }
    }
}
