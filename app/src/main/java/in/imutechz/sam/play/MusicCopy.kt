package `in`.imutechz.sam.play

import android.content.Context
import android.net.Uri
import `in`.imutechz.sam.core.Item
import `in`.imutechz.sam.core.J
import `in`.imutechz.sam.music.Lists
import `in`.imutechz.sam.music.MyList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** The person's music in one file, "sam-music.json", the same as SAM 2 wrote. */
internal object MusicCopy {
    @Serializable private data class Copy(val sam: String = "", val liked: List<Item> = emptyList(), val myLists: List<MyList> = emptyList(), val kept: List<Item> = emptyList())

    /** Says everything, also what is usual, so older SAMs can read the file too. */
    private val whole = Json(J) { encodeDefaults = true }

    suspend fun write(c: Context, to: Uri): Boolean {
        val all = Copy("music", Lists.liked, Lists.mine, Lists.kept)
        return withContext(Dispatchers.IO) { runCatching { val o = c.contentResolver.openOutputStream(to, "wt") ?: return@runCatching false; o.use { it.write(whole.encodeToString(Copy.serializer(), all).toByteArray()) }; true }.getOrDefault(false) }
    }
    /** Adds what the file has to what is here. Nothing is lost, and nothing odd gets in. */
    suspend fun read(c: Context, from: Uri): Boolean {
        val d = withContext(Dispatchers.IO) { runCatching { c.contentResolver.openInputStream(from)?.use { i ->
            val b = i.readBytes(); if (b.size > 20_000_000) null else J.decodeFromString(Copy.serializer(), b.decodeToString()) } }.getOrNull() }?.takeIf { it.sam == "music" } ?: return false
        Lists.liked = plus(Lists.liked, d.liked.filter(::good)) { it.key }
        Lists.mine = plus(Lists.mine, d.myLists.filter { Regex("\\w+").matches(it.id) && it.name.isNotBlank() }.map { MyList(it.id, it.name.take(60), it.songs.filter(::good)) }) { it.id }
        Lists.kept = plus(Lists.kept, d.kept.filter { Regex("[\\w-]+").matches(it.id) && it.t in setOf("artist", "album", "list", "show") }) { it.id }
        return true
    }
    private fun good(s: Item) = s.isSong && s.title.isNotEmpty() && when (s.src) { "yt", "au" -> Regex("[\\w-]+"); "air" -> Regex("https:.+"); "ia" -> Regex("[\\w-]+/[^\\s\"'<>\\\\]+"); else -> null }?.matches(s.id) == true
    /** What is here stays first and wins; then what only the file has. */
    private fun <T> plus(here: List<T>, there: List<T>, key: (T) -> String): List<T> = (here + there).distinctBy(key)
}
