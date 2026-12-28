package `in`.imutechz.sam.core

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import `in`.imutechz.sam.BuildConfig
import `in`.imutechz.sam.R
import `in`.imutechz.sam.Start
import `in`.imutechz.sam.play.Player
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.time.LocalDate

/**
 * A newer SAM than the one on this phone. SAM gets the file itself and hands it to Android, which puts it in only when it carries
 * the same signature as this one. From Android 12 on that needs no question; before, Android asks once more.
 */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
object Update {
    @Serializable data class Fresh(val code: Int, val name: String)
    enum class Step { Ask, Switch, Loading, Installing, Failed }
    var step by mutableStateOf(Step.Ask); private set
    /** How much of the file is here, 0 to 100. */
    var part by mutableIntStateOf(0); private set
    private var job: Job? = null; private var getting: Deferred<File>? = null; private var of = 0
    private fun file(c: Context, f: Fresh): Deferred<File> { getting?.let { if (of == f.code && (it.isActive || !it.isCancelled && it.getCompletionExceptionOrNull() == null)) return it }; of = f.code; part = 0; return main.async(Dispatchers.IO) { fetch(c, f) }.also { getting = it } }
    /** On Wi-Fi the file comes quietly beforehand. Then the tap has nothing left to wait for. */
    fun ahead(context: Context, f: Fresh) { if (!Net.metered && Net.online) file(context.applicationContext, f) }

    suspend fun look(): Fresh? = runCatching { val (a, b) = Net.get("/app.txt").trim().split(" "); Fresh(a.toInt(), b).takeIf { it.code > BuildConfig.VERSION_CODE && Regex("[\\d.]{1,12}").matches(b) } }.getOrNull()
    /** True once a day for the same version, so "Not now" is respected. */
    fun mayAsk(f: Fresh): Boolean { val k = "${f.code} ${LocalDate.now()}"; if (Store["newAppLater"] == k) return false; Store["newAppLater"] = k; return true }
    /** The old way, when the new one fails: the browser gets the file. */
    fun browser(c: Context) { runCatching { c.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("$SITE/SAM.apk")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }

    fun may(c: Context) = Build.VERSION.SDK_INT < 26 || c.packageManager.canRequestPackageInstalls()
    /** Android's own switch for apps that may install. Some phones close SAM when it is turned on, so SAM writes down what it was doing. */
    fun openSwitch(c: Context) {
        if (Build.VERSION.SDK_INT < 26) return; kept(c).edit().putLong("at", System.currentTimeMillis()).commit()
        runCatching { c.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${c.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.onFailure { step = Step.Failed }
    }
    /** SAM was closed at the switch and is open again: the update goes on by itself. */
    fun waiting(c: Context): Boolean { val k = kept(c); val at = k.getLong("at", 0); if (at == 0L) return false; val on = System.currentTimeMillis() - at < 900_000 && may(c) && step == Step.Ask; k.edit().remove("at").apply(); return on }
    private fun kept(c: Context) = c.getSharedPreferences("update", 0)
    private fun folder(c: Context) = File(c.cacheDir, "update")

    /** True once, the first time the new SAM opens. */
    fun isNew(c: Context): Boolean { val k = kept(c); if (!k.getBoolean("new", false)) return false; k.edit().remove("new").apply(); runCatching { c.getSystemService(android.app.NotificationManager::class.java).cancel(77) }; return true }
    fun reset() { if (job?.isActive != true) step = Step.Ask }
    /** One tap: gets the file and puts it in. */
    fun start(context: Context, f: Fresh) {
        val c = context.applicationContext; if (job?.isActive == true || step == Step.Installing) return
        if (!may(c)) { step = Step.Switch; return }
        kept(c).edit().remove("at").apply(); step = Step.Loading
        job = main.launch {
            val file = try { file(c, f).await().also { part = 100; delay(520) } } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { if (e !is IOException) Log.bad("Getting the update failed", e); step = Step.Failed; return@launch }
            if (!file.isFile) { getting = null; step = Step.Failed; return@launch }   // the phone cleaned up meanwhile
            step = Step.Installing; Player.remember(); Store.flush(); kept(c).edit().putBoolean("tell", true).commit()
            runCatching { withContext(Dispatchers.IO) { put(c, file) } }.onFailure { Log.bad("Installing the update failed", it); step = Step.Failed }
        }
    }
    private fun good(c: Context, file: File, code: Int): Boolean { @Suppress("DEPRECATION") val p = c.packageManager.getPackageArchiveInfo(file.path, 0) ?: return false; @Suppress("DEPRECATION") return p.packageName == c.packageName && p.versionCode >= code }
    private fun fetch(c: Context, f: Fresh): File {
        val dir = folder(c).apply { mkdirs() }; val file = File(dir, "SAM-${f.name}.apk"); if (file.isFile && good(c, file, f.code)) { hot(file, f.code); part = 100; return file }
        dir.listFiles()?.forEach { it.delete() }; val half = File(dir, "half")
        Net.http.newBuilder().cache(null).build().newCall(Request.Builder().url("$SITE/SAM.apk").header("Cache-Control", "no-cache").build()).execute().use { r ->
            val body = r.body; if (!r.isSuccessful || body == null) throw IOException("${r.code}"); val all = body.contentLength(); var had = 0L
            body.byteStream().use { from -> half.outputStream().use { to -> val b = ByteArray(64 * 1024); while (true) { val n = from.read(b); if (n < 0) break; to.write(b, 0, n); had += n; if (all > 0) { val p = (had * 100 / all).toInt(); if (p != part) part = p } }; to.fd.sync() } }
            if (all > 0 && had != all) throw IOException("short")
        }
        if (!good(c, half, f.code) || !half.renameTo(file)) throw IOException("not the new SAM"); hot(file, f.code); return file
    }
    /** What Android translates while it installs. Without it the new SAM is slow until the phone has been idle on its charger. It is a help, never a must. */
    private fun listOf(apk: File) = File(apk.path.removeSuffix(".apk") + ".dm")
    private fun hot(apk: File, code: Int) { val to = listOf(apk); if (Build.VERSION.SDK_INT < 28 || to.isFile) return; runCatching {
        Net.http.newBuilder().cache(null).callTimeout(8, java.util.concurrent.TimeUnit.SECONDS).build().newCall(Request.Builder().url("$SITE/SAM-$code-${if (Build.VERSION.SDK_INT >= 31) 31 else 28}.dm").header("Cache-Control", "no-cache").build()).execute().use { r ->
            val b = r.body?.bytes(); if (r.isSuccessful && b != null && b.size in 100..500_000 && b[0] == 'P'.code.toByte() && b[1] == 'K'.code.toByte()) to.writeBytes(b)
        }
    } }
    private fun put(c: Context, file: File) {
        val dm = listOf(file).takeIf { it.isFile }
        val from = c.packageManager.packageInstaller; from.mySessions.forEach { runCatching { from.abandonSession(it.sessionId) } }
        val how = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply { setAppPackageName(c.packageName); setSize(file.length() + (dm?.length() ?: 0L)); if (Build.VERSION.SDK_INT >= 31) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED) }
        val id = from.createSession(how)
        from.openSession(id).use { s ->
            s.openWrite("base.apk", 0, file.length()).use { out -> file.inputStream().use { it.copyTo(out) }; s.fsync(out) }
            if (dm != null) s.openWrite("base.dm", 0, dm.length()).use { out -> dm.inputStream().use { it.copyTo(out) }; s.fsync(out) }
            s.commit(PendingIntent.getBroadcast(c, 7, Intent(c, Installed::class.java).setAction("installed"), PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0).intentSender)
        }
    }
    /** What Android says about it. */
    internal fun answer(c: Context, i: Intent) {
        when (val n = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> { @Suppress("DEPRECATION") val ask = i.getParcelableExtra<Intent>(Intent.EXTRA_INTENT); runCatching { c.startActivity(ask!!.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.onFailure { step = Step.Failed } }
            PackageInstaller.STATUS_SUCCESS -> {}
            PackageInstaller.STATUS_FAILURE_ABORTED -> { kept(c).edit().remove("tell").apply(); step = Step.Ask }
            else -> {
                // Once more without the list: it must never stand in the way of an update.
                val apk = folder(c).listFiles()?.firstOrNull { it.name.endsWith(".apk") }; val dm = apk?.let(::listOf)
                if (apk != null && dm?.isFile == true) { dm.delete(); Log.bad("Android refused the update with its list, answer $n"); io.launch { runCatching { put(c, apk) }.onFailure { step = Step.Failed } } }
                else { kept(c).edit().remove("tell").apply(); Log.bad("Android refused the update, answer $n"); step = Step.Failed }
            }
        }
    }
    /** The new SAM is in. Android closed the old one for it, so a message leads back. */
    internal fun arrived(c: Context) {
        folder(c).deleteRecursively(); val k = kept(c); if (!k.getBoolean("tell", false)) return; k.edit().clear().putBoolean("new", true).apply()
        note(c, "news", R.string.news, true, 77, "SAM is updated", "Version ${BuildConfig.VERSION_NAME} is ready. Tap to open.", Intent(c, Start::class.java))
    }
}
class Installed : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) { if (i.action == Intent.ACTION_MY_PACKAGE_REPLACED) Update.arrived(c) else if (i.action == "installed") Update.answer(c, i) }
}
