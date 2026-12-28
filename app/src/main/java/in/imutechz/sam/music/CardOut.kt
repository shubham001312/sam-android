package `in`.imutechz.sam.music

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Path
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.graphics.vector.toPath
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.drawable.toBitmap
import coil3.SingletonImageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import `in`.imutechz.sam.R
import `in`.imutechz.sam.core.Item
import `in`.imutechz.sam.core.Net
import `in`.imutechz.sam.core.sized
import `in`.imutechz.sam.start
import `in`.imutechz.sam.ui.Art
import `in`.imutechz.sam.ui.Toast
import `in`.imutechz.sam.ui.localArt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.IOException
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

// What a card is made from, and the ways out of SAM.

/** Everything a card shows: names, times and covers that the drawing can read. Music without a cover gets one of SAM's. */
internal suspend fun gather(c: Context, w: What): Stuff {
    val mark = Path((Art.mark("sam").root.first() as VectorPath).pathData.toPath().asAndroidPath()).apply { fillType = Path.FillType.EVEN_ODD }
    val want = if (!w.list) listOf(w.songs[0].art to w.songs[0]) else (listOfNotNull(w.cover?.takeIf { it.isNotBlank() }?.let { it to null }) + w.songs.filter { it.art.isNotBlank() }.distinctBy { it.art }.map { it.art to it }).distinctBy { it.first }.take(5)
    val side = if (w.list) 520 else 900
    // Each cover has its own time, so a slow one doesn't cost the others.
    val art = coroutineScope { want.map { (u, s) -> async { withTimeoutOrNull(9000) { cover(c, u, s, side) } } }.awaitAll() }
    return withContext(Dispatchers.Default) {
        val one = w.list && !w.cover.isNullOrBlank() && art.firstOrNull() != null; val s = w.songs[0]
        val fonts = Fonts(ResourcesCompat.getFont(c, R.font.round) ?: android.graphics.Typeface.DEFAULT_BOLD, ResourcesCompat.getFont(c, R.font.wide) ?: android.graphics.Typeface.DEFAULT_BOLD)
        Stuff(w.title, if (w.list) songCount(w.songs.size) else s.by.trim().ifEmpty { if (s.live) "Live radio" else "On SAM" }, w.list, w.songs.map { Track(it.title.trim().ifEmpty { "Song" }, it.by, if (it.live) 0 else it.d.toInt().coerceIn(0, 86400)) }, art.filterNotNull().ifEmpty { listOf(bareCover(w.title, mark)) }, mark, fonts, one)
    }
}
private suspend fun cover(c: Context, u: String, s: Item?, side: Int): Bitmap? {
    suspend fun get(from: Any): Bitmap? = try { (SingletonImageLoader.get(c).execute(ImageRequest.Builder(c).data(from).size(side).allowHardware(false).memoryCachePolicy(CachePolicy.DISABLED).build()) as? SuccessResult)?.image?.toBitmap()?.let { if (it.config == Bitmap.Config.ARGB_8888) it else it.copy(Bitmap.Config.ARGB_8888, false) } } catch (e: CancellationException) { throw e } catch (e: Exception) { null } catch (e: OutOfMemoryError) { null }
    localArt(u)?.let { return get(it) }; if (!u.startsWith("http") && !u.startsWith("content:") && !u.startsWith("file:")) return null
    // A video's small picture has a bigger one. When there is none, the small one does.
    val id = Regex("https://i\\d?\\.ytimg\\.com/vi/([\\w-]{11})/").find(u)?.groupValues?.get(1)
    val b = (if (id != null && Net.online) withTimeoutOrNull(4000) { get("https://i.ytimg.com/vi/$id/hq720.jpg") } else null)
        // Without internet: the sizes the pages have shown are still on the phone.
        ?: listOf(sized(u, side), u, sized(u, 544), sized(u, 300)).distinct().firstNotNullOfOrNull { get(it) } ?: return null
    return withContext(Dispatchers.Default) { trimmed(b) }
}

// ---- The link and the words that go with the picture
/** A playlist gets its link only now, when it is really shared. */
private suspend fun linked(w: Work): String? { w.link?.let { return it }; if (!Net.online) return null; val l = withTimeoutOrNull(15000) { runCatching { linkOf(w.what.title, w.what.songs) }.getOrNull() }; if (l != null) w.link = l; return l }
private fun words(w: Work): String { val s = w.what; return (if (s.list) "${s.title} · ${songCount(s.songs.size)}" else listOf(s.title, s.songs[0].by.trim()).filter { it.isNotEmpty() }.joinToString(" · ")) + (w.link?.let { "\n$it" } ?: "") }

internal class Outlet(val name: String, val pack: String, val icon: ImageBitmap?, val story: Boolean)
/** The two places most cards go to, when they are on this phone. */
internal fun chatApps(c: Context): List<Outlet> = listOf(Triple("WhatsApp", listOf("com.whatsapp", "com.whatsapp.w4b"), false), Triple("Instagram", listOf("com.instagram.android"), true)).mapNotNull { (n, packs, story) ->
    packs.firstOrNull { runCatching { c.packageManager.getPackageInfo(it, 0) }.isSuccess }?.let { p -> Outlet(n, p, runCatching { c.packageManager.getApplicationIcon(p).toBitmap(120, 120).asImageBitmap() }.getOrNull(), story) }
}

/** The finished picture, 1080 wide. Older ones go; the last two stay, because another app may still be reading them. */
private suspend fun picture(c: Context, w: Work, k: Card): File? { val s = w.stuff ?: return null; val link = w.short; return withContext(brush) { try {
    val dir = File(c.cacheDir, "cards").apply { mkdirs() }; dir.listFiles()?.sortedByDescending { it.lastModified() }?.forEachIndexed { n, f -> if (n > 1 || System.currentTimeMillis() - f.lastModified() > 86400_000) f.delete() }
    val b = try { cardPicture(1080, k, s, link, true) } catch (e: OutOfMemoryError) { cardPicture(720, k, s, link, true) }
    val f = File(dir, "SAM-${System.currentTimeMillis()}.jpg"); try { f.outputStream().use { if (!b.compress(Bitmap.CompressFormat.JPEG, 96, it)) throw IOException("jpeg") } } finally { b.recycle() }; f
} catch (e: IOException) { null } catch (e: OutOfMemoryError) { null } } }

/** Hands picture, words and link to [to], or lets the person choose an app. */
internal suspend fun sendTo(c: Context, w: Work, k: Card, to: Outlet?) {
    if (linked(w) == null) noLink(w)
    val f = picture(c, w, k) ?: return Toast.say("Couldn’t make the picture. Free some space and try again.")
    val u = try { FileProvider.getUriForFile(c, "${c.packageName}.cards", f) } catch (e: IllegalArgumentException) { return Toast.say("Couldn’t open the share menu.") }
    val i = Intent(Intent.ACTION_SEND).setType("image/jpeg").putExtra(Intent.EXTRA_STREAM, u).putExtra(Intent.EXTRA_TEXT, words(w)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION); i.clipData = ClipData.newRawUri("SAM card", u)
    if (to != null) i.setPackage(to.pack)
    // Instagram lists several ways in; the one for stories is taken when it says so. A story keeps no words, so the link waits on the clipboard.
    if (to?.story == true) { c.packageManager.queryIntentActivities(i, 0).firstOrNull { "story" in it.activityInfo.name.lowercase() }?.let { i.component = ComponentName(it.activityInfo.packageName, it.activityInfo.name) }; w.link?.let { copy(c, it) } }
    try { c.startActivity(if (to == null) Intent.createChooser(i, null) else i)
        // The phone's own message: SAM's would stay behind Instagram, unseen.
        if (to?.story == true && w.link != null) android.widget.Toast.makeText(c.applicationContext, "Link copied. Add it with Instagram’s Link sticker.", android.widget.Toast.LENGTH_LONG).show()
    } catch (e: Exception) { Toast.say(if (to == null) "Couldn’t open the share menu." else "${to.name} didn’t open. Try More.") }
}
internal suspend fun sendLink(c: Context, w: Work) { val l = linked(w) ?: return noLink(w); share(c, words(w).removeSuffix("\n$l"), l) }
internal suspend fun copyLink(c: Context, w: Work) { val l = linked(w) ?: return noLink(w); copy(c, l); if (Build.VERSION.SDK_INT < 33) Toast.say("Link copied") }
private fun noLink(w: Work) = Toast.say(if (w.what.songs.none { it.src != "file" }) "These songs are only on your phone, so there is no link. The picture still works." else if (!Net.online) "The link needs internet. The picture still works." else "Couldn’t make a link. Try again, or share the picture.")
private fun copy(c: Context, t: String) { runCatching { c.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("SAM", t)) } }

/** Puts the picture into the phone's gallery, in Pictures/SAM. Only Android 9 and older ask for a permission. */
internal suspend fun savePicture(c: Context, w: Work, k: Card) {
    if (Build.VERSION.SDK_INT < 29 && c.start()?.allow(Manifest.permission.WRITE_EXTERNAL_STORAGE) != true) return Toast.say("Allow storage for SAM, then the picture can be saved.")
    linked(w); val f = picture(c, w, k) ?: return Toast.say("Couldn’t make the picture. Free some space and try again.")
    val name = "SAM " + w.what.title.replace(Regex("[^\\p{L}\\p{M}\\p{N} -]"), "").trim().take(40) + " " + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")) + ".jpg"
    val ok = withContext(Dispatchers.IO) { runCatching { if (Build.VERSION.SDK_INT >= 29) intoGallery(c, f, name) else { val d = File(@Suppress("DEPRECATION") Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "SAM").apply { mkdirs() }; val o = f.copyTo(File(d, name)); MediaScannerConnection.scanFile(c, arrayOf(o.path), arrayOf("image/jpeg"), null) } }.isSuccess }
    Toast.say(if (ok) "Saved to your gallery" else "Couldn’t save the picture. Free some space and try again.")
}
@androidx.annotation.RequiresApi(29) private fun intoGallery(c: Context, f: File, name: String) {
    val r = c.contentResolver; val v = ContentValues().apply { put(MediaStore.Images.Media.DISPLAY_NAME, name); put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg"); put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/SAM"); put(MediaStore.Images.Media.IS_PENDING, 1) }
    val u: Uri = r.insert(MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), v) ?: throw IOException("gallery")
    try { (r.openOutputStream(u) ?: throw IOException("gallery")).use { o -> f.inputStream().use { it.copyTo(o) } }; r.update(u, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null) } catch (e: Exception) { r.delete(u, null, null); throw e }
}
