package `in`.imutechz.sam.core

import java.io.IOException
import android.content.Context
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.snapshots.Snapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.serializer
import kotlinx.serialization.json.Json
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Writes the whole file or nothing. The data is on the disk before the new file takes the old one's place,
 * so a phone that dies half way (flat battery, crash) never leaves an empty file behind.
 */
fun File.writeSafely(write: (java.io.OutputStream) -> Unit) {
    val next = File(path + ".new")
    java.io.FileOutputStream(next).use { o -> write(o); o.flush(); o.fd.sync() }
    if (!next.renameTo(this)) { next.delete(); throw java.io.IOException("rename") }
}
fun File.writeSafely(text: String) = writeSafely { it.write(text.toByteArray()) }
/** Reads what older versions wrote and ignores what it does not know. */
val J = Json { ignoreUnknownKeys = true; isLenient = true; coerceInputValues = true; explicitNulls = false; encodeDefaults = false }
/** Everything that touches screens or the player runs here, on the main thread. */
val main = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
val io = CoroutineScope(SupervisorJob() + Dispatchers.IO)

/**
 * What SAM remembers on this phone: text values by name, with the same names and shapes as SAM 1 and 2
 * (see app/public/desk.js, `L.xxx`), so nothing is lost and the account copy stays readable by both.
 * Reading a value inside a composable makes it update by itself. Use only from the main thread.
 */
object Store {
    private val map = ConcurrentHashMap<String, String>()
    /** Each name has its own bell: a page is drawn again only when a value it shows changed, not at every save. */
    private val bells = ConcurrentHashMap<String, MutableIntState>()
    /** Rings for a name that was never there before: who asked for it hears this one. */
    private val added = mutableIntStateOf(0)
    private lateinit var file: File
    private var soon: Job? = null
    private val shape = MapSerializer(String.serializer(), String.serializer())

    /** Keys other parts keep in sync, called after each change with the key that changed. */
    val watchers = mutableListOf<(String) -> Unit>()

    fun start(c: Context) {
        if (::file.isInitialized) return
        file = File(c.filesDir, "store.json")
        for (f in listOf(file, File(file.path + ".old"))) {
            val m = runCatching { J.decodeFromString(shape, f.readText()) }.getOrNull() ?: continue
            map.putAll(m); m.keys.forEach(::ring); break
        }
    }
    private fun ring(key: String) = Snapshot.withoutReadObservation {
        val b = bells[key]; if (b != null) b.intValue++ else { bells[key] = bell(); added.intValue++ }
    }
    /** Born in a snapshot of its own, because then every page may hear it, also one that is being made right now. */
    private fun bell(): MutableIntState { val s = Snapshot.takeSnapshot(); return try { s.enter { mutableIntStateOf(0) } } finally { s.dispose() } }

    operator fun get(key: String): String? { (bells[key] ?: added).intValue; return map[key] }
    operator fun set(key: String, value: String?) {
        if (map[key] == value) return
        if (value == null) { map.remove(key); made.remove(key) } else map[key] = value
        ring(key); soon?.cancel(); soon = main.launch { delay(400); flush() }
        watchers.forEach { it(key) }
    }
    fun has(key: String) = this[key] != null

    /** A value that was read or written stays ready, so a page that asks again costs nothing. Only good for its own [text]. */
    private class Made(val text: String, val kind: SerialDescriptor, val value: Any?)
    private val made = ConcurrentHashMap<String, Made>()
    @Suppress("UNCHECKED_CAST")
    fun <T> read(key: String, kind: KSerializer<T>, otherwise: T): T {
        val t = this[key] ?: return otherwise
        made[key]?.let { if (it.text === t && it.kind == kind.descriptor) return it.value as T }
        val v = runCatching { J.decodeFromString(kind, t) }.getOrNull() ?: return otherwise
        made[key] = Made(t, kind.descriptor, v); return v
    }
    fun <T> write(key: String, kind: KSerializer<T>, value: T) {
        val t = J.encodeToString(kind, value)
        // A copy, so nobody can change the kept one from outside. Other shapes are simply read again.
        val own: Any? = when (value) { is List<*> -> value.toList(); is Map<*, *> -> value.toMap(); else -> null }
        if (own != null) made[key] = Made(t, kind.descriptor, own)
        set(key, t)
    }
    inline fun <reified T> json(key: String, otherwise: T): T = read(key, serializer<T>(), otherwise)
    inline fun <reified T> put(key: String, value: T) = write(key, serializer<T>(), value)
    fun all(): Map<String, String> = HashMap(map)
    fun takeAll(m: Map<String, String>) { val new = m.filterKeys { !map.containsKey(it) }; map.putAll(new); new.keys.forEach(::ring); flush(); new.keys.forEach { k -> watchers.forEach { it(k) } } }
    fun eraseEverything() { val old = map.keys.toList(); map.clear(); made.clear(); old.forEach(::ring); flush(true); old.forEach { k -> watchers.forEach { it(k) } } }

    private var turn = 0L; private var wrote = 0L; private var told = false
    /** Writes to a second file first, so a phone that dies half way never loses both. [clean] also removes the spare copy. */
    fun flush(clean: Boolean = false) {
        val now = all(); val n = ++turn   // turned into text away from the screen: with long lists that takes several frames
        io.launch { synchronized(this@Store) {
            val spare = File(file.path + ".old"); if (clean) spare.delete()
            if (n < wrote) return@synchronized   // a newer one was faster
            wrote = n
            try {
                val text = J.encodeToString(shape, now)
                if (file.length() > 0 && !clean) file.copyTo(spare, true)
                file.writeSafely(text)
                told = false
            } catch (e: IOException) { Log.bad("Saving failed", e); if (!told) { told = true; main.launch { `in`.imutechz.sam.ui.Toast.say("This phone’s storage is full. New things may not be kept.") } } }
        } }
    }
}
