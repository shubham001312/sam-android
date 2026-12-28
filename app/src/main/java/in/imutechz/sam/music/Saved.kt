package `in`.imutechz.sam.music

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.mutableStateMapOf
import `in`.imutechz.sam.core.Item
import `in`.imutechz.sam.core.Net
import `in`.imutechz.sam.core.Store
import `in`.imutechz.sam.core.writeSafely
import `in`.imutechz.sam.ui.Toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.security.MessageDigest

/** Sound kept on this phone: downloads whose owner allows it, and the person's own files. */
object Saved {
    @Serializable data class Kept(val song: Item, val file: String, val at: Long)
    private lateinit var dir: File
    private lateinit var app: Context
    /** How far each download is, 0..1, by song key. */
    val busy = mutableStateMapOf<String, Float>()

    fun start(c: Context) { app = c.applicationContext; dir = File(c.filesDir, "songs").apply { mkdirs() }; dir.listFiles { f -> f.name.endsWith(".part") }?.forEach { it.delete() } }
    /** Newest first. Safe to read in a composable. */
    val downloads: List<Kept> get() = downloadsNow.get()
    val mine: List<Kept> get() = mineNow.get()
    private val downloadsNow = Known("savedFiles") { Store.json("savedFiles", emptyList<Kept>()) }; private val mineNow = Known("ownFiles") { Store.json("ownFiles", emptyList<Kept>()) }
    fun has(s: Item) = downloads.any { it.song.key == s.key }
    fun fileOf(s: Item): File? = (if (s.src == "file") mine else downloads).firstOrNull { it.song.key == s.key }?.let { File(dir, it.file) }?.takeIf { it.isFile } 
    /** The same song as a file of the person's own: it needs no internet and never waits. Only when name, singer and length agree. */
    fun twin(s: Item): Item? = if (!s.isYt) null else mine.firstOrNull { twins(it.song, s) && File(dir, it.file).isFile }?.song
    internal fun twins(file: Item, s: Item): Boolean = (file.d <= 0 || s.d <= 0 || kotlin.math.abs(file.d - s.d) < 6) && Likes.nameOf(file) == Likes.nameOf(s) && Rank.singers(file.by).any { it in Rank.singers(s.by) } && !Rank.odd(file) && !Rank.odd(s)
    /** Plays without internet: saved, or heard before in full when its owner allows keeping it. */
    fun onPhone(s: Item?) = s != null && (fileOf(s) != null || Tunes.maySave(s) && `in`.imutechz.sam.play.Stream.whole(s))
    /** Every file, also of people who signed out here. */
    fun empty() { dir.listFiles()?.forEach { it.delete() } }
    fun everything(): List<Item> = (downloads + mine).map { it.song }
    private fun name(key: String) = MessageDigest.getInstance("SHA-1").digest(key.toByteArray()).joinToString("") { "%02x".format(it) }.take(24)

    /** Keeps [s] on the phone, or removes it when it is there already. True when it worked. Ask [Tunes.maySave] first. */
    suspend fun toggle(s: Item, quiet: Boolean = false): Boolean {
        if (has(s)) { remove(s); if (!quiet) Toast.say("Removed from downloads"); return true }
        if (!Tunes.maySave(s) || busy.containsKey(s.key)) return false
        busy[s.key] = 0f; if (!quiet) Toast.say("Downloading…")
        val f = File(dir, name(s.key))
        val ok = runCatching { fetch(Tunes.url(s), f) { busy[s.key] = it } }
        busy.remove(s.key)
        if (ok.isSuccess) { Store.put("savedFiles", listOf(Kept(s, f.name, System.currentTimeMillis())) + downloads); if (!quiet) Toast.say("Saved. It plays without internet.") }
        else { File(f.path + ".part").delete(); Toast.say(if (ok.exceptionOrNull()?.message?.contains("ENOSPC") == true) "Not enough space on this phone." else "Couldn’t download it. Try again.") }
        return ok.isSuccess
    }
    /** Somebody who signed out on this phone has the same song: their lists wait under "person:". */
    private fun shared(file: String) = Store.all().any { (k, v) -> k.startsWith("person:") && file in v }
    fun remove(s: Item) { val k = (downloads + mine).firstOrNull { it.song.key == s.key } ?: return; if (!shared(k.file)) File(dir, k.file).delete(); Store.put("savedFiles", downloads.filter { it.song.key != s.key }); Store.put("ownFiles", mine.filter { it.song.key != s.key }) }
    private suspend fun fetch(url: String, to: File, tell: (Float) -> Unit = {}) = withContext(Dispatchers.IO) {
        if (!url.startsWith("https://")) throw IOException("not allowed")
        val part = File(to.path + ".part")
        Net.http.newCall(Request.Builder().url(url).header("User-Agent", "SAM").build()).execute().use { r ->
            val type = r.header("content-type") ?: ""; if (!r.isSuccessful || type.startsWith("text/")) throw IOException("${r.code}")
            val all = r.body!!.contentLength(); var got = 0L; var shown = 0L
            java.io.FileOutputStream(part).use { o -> val b = ByteArray(64 shl 10); r.body!!.byteStream().use { i -> while (true) { val n = i.read(b); if (n < 0) break; o.write(b, 0, n); got += n; if (got - shown > 200_000) { shown = got; val p = if (all > 0) (got.toFloat() / all).coerceAtMost(.99f) else .5f; withContext(Dispatchers.Main) { tell(p) } } } } }
            if (got < 50_000 || all in 1..<Long.MAX_VALUE && got < all) { part.delete(); throw IOException("short") }
        }
        // The song is on the disk before it counts as saved.
        java.io.FileOutputStream(part, true).use { it.fd.sync() }
        if (!part.renameTo(to)) throw IOException("rename")
    }
    /** Copies songs the person picked from their phone. Returns how many. */
    suspend fun add(list: List<Uri>): Int = withContext(Dispatchers.IO) {
        val out = list.mapNotNull { u -> runCatching {
            var title = "Song"; var size = 0L
            app.contentResolver.query(u, null, null, null, null)?.use { c -> if (c.moveToFirst()) { c.getColumnIndex(OpenableColumns.DISPLAY_NAME).takeIf { it >= 0 }?.let { title = c.getString(it) ?: title }; c.getColumnIndex(OpenableColumns.SIZE).takeIf { it >= 0 }?.let { size = c.getLong(it) } } }
            val s0 = Item(src = "file", id = "f$size-" + name(title), title = title.substringBeforeLast('.'), by = "On this phone", art = "/art-files.jpg"); val f = File(dir, name(s0.key))
            // Only a whole copy takes the place: a full phone must not leave half a song, or break the one that was there.
            val part = File(f.path + ".part"); try { app.contentResolver.openInputStream(u)!!.use { i -> java.io.FileOutputStream(part).use { o -> i.copyTo(o); o.fd.sync() } }; if (!part.renameTo(f)) throw IOException("rename") } catch (e: Exception) { part.delete(); throw e }
            val s = MediaMetadataRetriever().run { try { setDataSource(f.path); s0.copy(title = extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)?.takeIf { it.isNotBlank() } ?: s0.title, by = extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)?.takeIf { it.isNotBlank() } ?: s0.by, d = (extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toDoubleOrNull() ?: 0.0) / 1000) } catch (e: RuntimeException) { s0 } finally { release() } }
            Kept(s, f.name, System.currentTimeMillis())
        }.getOrNull() }
        withContext(Dispatchers.Main) { Store.put("ownFiles", (out + mine).distinctBy { it.song.key }) }; out.size
    }
    /** From SAM 2: a song's bytes as it was kept there. */
    fun take(song: Item, own: Boolean, bytes: ByteArray, at: Long) { val f = File(dir, name(song.key)); f.writeSafely { it.write(bytes) }; val k = Kept(song, f.name, at); `in`.imutechz.sam.core.main.launch { if (own) Store.put("ownFiles", (mine + k).distinctBy { it.song.key }) else Store.put("savedFiles", (downloads + k).distinctBy { it.song.key }) } }
}
