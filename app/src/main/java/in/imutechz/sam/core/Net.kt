package `in`.imutechz.sam.core

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import `in`.imutechz.sam.BuildConfig
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonElement
import okhttp3.Cache
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

const val SITE = "https://sam.example.com"

/** The internet. SAM's own server only answers the app, so every request to it carries the app's name. */
object Net {
    lateinit var http: OkHttpClient private set
    /** False when the phone has no internet. Safe to read in a composable. */
    var online by mutableStateOf(true); private set
    /** True on mobile data with data saver on, or on a metered connection. */
    var metered by mutableStateOf(false); private set
    private val agent = "Android SAMApp/${BuildConfig.VERSION_CODE}"
    private val asked = LinkedHashMap<String, Deferred<Any?>>(); private val askedAt = HashMap<String, Long>()

    fun start(c: Context) {
        if (::http.isInitialized) return
        val jar = object : CookieJar {
            // One cookie matters: the signed-in session. It is kept in the app's private storage.
            override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) { if (url.host == "sam.example.com") cookies.firstOrNull { it.name == "__Host-sam" }?.let { k -> main.launch { session = if (k.value.isEmpty() || k.expiresAt < System.currentTimeMillis()) null else k.value } } }
            override fun loadForRequest(url: HttpUrl): List<Cookie> = if (url.host != "sam.example.com") emptyList() else listOfNotNull(session?.let { Cookie.Builder().name("__Host-sam").value(it).hostOnlyDomain("sam.example.com").path("/").secure().httpOnly().build() })
        }
        kept = c.getSharedPreferences("session", 0); memo = kept.getString("sam", null)
        http = OkHttpClient.Builder().cookieJar(jar).connectTimeout(12, TimeUnit.SECONDS).readTimeout(25, TimeUnit.SECONDS).cache(Cache(File(c.cacheDir, "web"), 20L shl 20))
            .addInterceptor { x -> x.proceed(if (x.request().url.host == "sam.example.com") x.request().newBuilder().header("User-Agent", agent).build() else x.request()) }.build()
        pages = File(c.cacheDir, "pages").apply { mkdirs() }; tidy()
        val m = c.getSystemService(ConnectivityManager::class.java)
        online = m.activeNetwork != null
        m.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(n: Network) { main.launch { online = true } }
            override fun onLost(n: Network) { main.launch { online = m.activeNetwork != null } }
            override fun onCapabilitiesChanged(n: Network, k: NetworkCapabilities) { main.launch { metered = !k.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED); online = true } }
        })
    }
    private lateinit var kept: android.content.SharedPreferences
    @Volatile private var memo: String? = null
    /** The signed-in session, or null. */
    var session: String?
        get() = memo
        set(v) { memo = v; kept.edit().apply { if (v == null) remove("sam") else putString("sam", v) }.apply() }

    /** True when the internet really answers, not only when the phone shows bars. */
    suspend fun works(): Boolean = withContext(Dispatchers.IO) {
        listOf("https://www.google.com/generate_204", "https://cloudflare.com/cdn-cgi/trace").any { u -> runCatching { http.newBuilder().cache(null).connectTimeout(4, TimeUnit.SECONDS).readTimeout(4, TimeUnit.SECONDS).callTimeout(5, TimeUnit.SECONDS).build().newCall(Request.Builder().url(u).build()).execute().use { it.isSuccessful } }.getOrDefault(false) }
    }
    /** A service SAM needs said no. Worth knowing, because then many people miss the same thing. */
    private fun refused(url: HttpUrl, code: Int) { if (code == 401 || code == 404) return; val h = url.host; val who = when { h == "sam.example.com" -> "SAM’s server"; h.endsWith("youtube.com") -> "YouTube"; h.endsWith("audius.co") -> "Audius"; h.endsWith("archive.org") -> "Internet Archive"; h.endsWith("apple.com") -> "Apple’s search"; h.endsWith("radio-browser.info") -> "Radio list"; h.endsWith("lrclib.net") -> "Lyrics"; else -> return }; Log.bad("$who answered $code") }
    /** The body of [url] as text. Throws IOException when it fails. */
    suspend fun text(url: String, headers: Map<String, String> = emptyMap()): String = withContext(Dispatchers.IO) {
        http.newCall(Request.Builder().url(url).apply { headers.forEach { (k, v) -> header(k, v) } }.build()).execute().use { if (!it.isSuccessful) { refused(it.request.url, it.code); throw IOException("${it.code}") }; it.body!!.string() }
    }
    suspend fun json(url: String, headers: Map<String, String> = emptyMap()): JsonElement = read(text(url, headers))
    /** Reads JSON away from the screen's thread: answers can be hundreds of kilobytes. */
    suspend fun read(t: String): JsonElement = withContext(Dispatchers.Default) { J.parseToJsonElement(t) }
    /** A path of SAM's server, for example get("/account"). */
    suspend fun get(path: String) = text(SITE + path)
    /** Sends JSON to SAM's server and returns the answer's text. Throws IOException with the status code as message. */
    suspend fun post(path: String, body: String, at: String = SITE): String = kotlinx.coroutines.suspendCancellableCoroutine { k ->
        // Giving up really ends the request: signing out must not hang on a dead connection.
        val call = http.newCall(postRequest(path, body, at)); k.invokeOnCancellation { call.cancel() }
        call.enqueue(object : okhttp3.Callback {
            override fun onFailure(call: okhttp3.Call, e: IOException) { if (k.isActive) k.resumeWith(Result.failure(e)) }
            override fun onResponse(call: okhttp3.Call, response: okhttp3.Response) { val r = runCatching { response.use { if (!it.isSuccessful) throw IOException("${it.code}"); it.body!!.string() } }; if (k.isActive) k.resumeWith(r) }
        })
    }
    /** For answers that arrive bit by bit (the AI). The server wants exactly this content type, without a charset. */
    fun postRequest(path: String, body: String, at: String = SITE): Request = Request.Builder().url(at + path).header("X-Desk", "guest").post(body.toByteArray().toRequestBody("application/json".toMediaType())).build()
    fun url(base: String, vararg args: Pair<String, String?>): String = base.toHttpUrl().newBuilder().apply { args.forEach { (k, v) -> if (v != null) addQueryParameter(k, v) } }.build().toString()

    /** Asks once and remembers a good answer for [fresh], or until SAM closes. Main thread only. Returns null when it fails. */
    @Suppress("UNCHECKED_CAST")
    suspend fun <T> once(key: String, good: (T) -> Boolean = { true }, fresh: Long = Long.MAX_VALUE, load: suspend () -> T): T? {
        val now = android.os.SystemClock.elapsedRealtime(); if (online && asked[key]?.isCompleted == true && now - (askedAt[key] ?: now) > fresh) asked.remove(key)
        val d = asked.getOrPut(key) { askedAt[key] = now; main.async { runCatching { load() }.onFailure { if (it !is kotlinx.coroutines.CancellationException && it !is java.io.IOException) Log.bad("Reading an answer failed", it) }.getOrNull()?.takeIf(good) } } as Deferred<T?>
        // The oldest answers go when there are many: every search and every page of it adds one.
        if (asked.size > 200) asked.entries.filter { it.key != key && it.value.isCompleted }.take(60).map { it.key }.forEach(::forget)
        val r = d.await(); if (r == null && asked[key] === d) asked.remove(key); return r
    }
    /**
     * Text that is worth keeping on the phone: younger than [fresh] it is used at once, older it is asked again,
     * and without internet the old one is still shown. [good] decides whether an answer is worth keeping.
     */
    suspend fun kept(url: String, fresh: Long = 6 * 3600_000L, good: (String) -> Boolean = { true }, load: suspend () -> String = { text(url) }): String = withContext(Dispatchers.IO) {
        val f = File(pages, java.security.MessageDigest.getInstance("SHA-1").digest(url.toByteArray()).joinToString("") { "%02x".format(it) })
        // A copy that is empty or broken is thrown away: before this, one such file could block a list for hours.
        val old = runCatching { f.takeIf { it.length() > 0 }?.readText()?.takeIf(good) }.getOrNull().also { if (it == null && f.exists()) f.delete() }
        if (old != null && System.currentTimeMillis() - f.lastModified() < fresh) return@withContext old
        val t = runCatching { load() }.getOrElse { e -> return@withContext old ?: throw e }
        if (good(t)) runCatching { f.writeSafely(t) } else if (old != null) return@withContext old
        t
    }
    private lateinit var pages: File
    /** Old answers go after a month. */
    private fun tidy() = io.launch { pages.listFiles()?.filter { System.currentTimeMillis() - it.lastModified() > 30 * 86400_000L }?.forEach { it.delete() } }
    /** What was already answered for [key], without waiting. */
    @Suppress("UNCHECKED_CAST", "OPT_IN_USAGE")
    fun <T> had(key: String): T? = asked[key]?.takeIf { it.isCompleted && !it.isCancelled }?.getCompleted() as T?
    fun forget(key: String) { asked.remove(key); askedAt.remove(key) }
}
