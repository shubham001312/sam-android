package `in`.imutechz.sam.chat

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import `in`.imutechz.sam.core.Store
import `in`.imutechz.sam.core.main
import `in`.imutechz.sam.play.Player
import `in`.imutechz.sam.ui.Toast
import kotlinx.coroutines.launch
import java.util.Locale

/** Reads an answer aloud with the phone's own voice. Main thread only. */
object Voice {
    /** The number of the message that is being read, or -1. */
    var at by mutableIntStateOf(-1); private set
    private var engine: TextToSpeech? = null
    private var ready = false
    private var run = 0

    fun say(c: Context, k: Int, text: String) {
        stop(); val words = spokenText(text); if (words.isBlank()) return Toast.say("There is nothing to read here.")
        if (Player.playing) Player.pause()
        at = k; val mine = ++run
        if (ready) return speak(words, mine)
        engine?.shutdown()
        engine = TextToSpeech(c.applicationContext) { ok -> main.launch { if (ok == TextToSpeech.SUCCESS) { ready = true; if (mine == run && at == k) speak(words, mine) } else { close(); Toast.say("This phone has no reading voice. Add one in its Text-to-speech settings.") } } }
    }
    private fun speak(words: String, mine: Int) {
        val e = engine ?: return
        fun has(a: Char, b: Char) = words.any { it in a..b }
        val (tag, name) = when { has('\u0980', '\u09ff') -> "bn" to "Bangla"; has('\u0900', '\u097f') -> "hi" to "Hindi"; has('\u0a00', '\u0a7f') -> "pa" to "Punjabi"; has('\u0b80', '\u0bff') -> "ta" to "Tamil"; has('\u0c00', '\u0c7f') -> "te" to "Telugu"; else -> "en" to "English" }
        if (e.setLanguage(Locale(tag, "IN")) < 0 && e.setLanguage(Locale(tag)) < 0) { stop(); return Toast.say("This phone has no $name voice. Add it in its Text-to-speech settings.") }
        val parts = pieces(words)
        e.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            private fun end(id: String?) { main.launch { if (id == "$mine-${parts.lastIndex}" && mine == run) at = -1 } }
            override fun onStart(id: String?) {}
            override fun onDone(id: String?) = end(id)
            @Deprecated("The older form is still called on some phones") override fun onError(id: String?) = fail()
            override fun onError(id: String?, code: Int) = fail()
            private fun fail() { main.launch { if (mine == run && at >= 0) { stop(); Toast.say("Reading stopped. Try again.") } } }
        })
        parts.forEachIndexed { k, p -> e.speak(p, if (k == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, "$mine-$k") }
    }
    /** The phone's voice takes a limited length at once, so a long answer is handed over line by line. */
    private fun pieces(s: String): List<String> = s.lines().map(String::trim).filter { l -> l.any(Char::isLetterOrDigit) }.flatMap { it.chunked(1500) }.ifEmpty { listOf(s.take(1500)) }

    fun stop() { if (at < 0) return; at = -1; run++; runCatching { engine?.stop() } }
    /** Gives the voice back to the phone when the chat is left. */
    fun close() { stop(); engine?.shutdown(); engine = null; ready = false }

    /** The language for speaking a question: the person's first music language. */
    val hears: String get() = when (Store.json<List<String>?>("tongues", null)?.firstOrNull()) { "bangla" -> "bn-IN"; "hindi" -> "hi-IN"; "tamil" -> "ta-IN"; "telugu" -> "te-IN"; "punjabi" -> "pa-IN"; else -> "en-IN" }
}
