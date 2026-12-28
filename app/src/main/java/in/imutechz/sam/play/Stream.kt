package `in`.imutechz.sam.play

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheWriter
import androidx.media3.datasource.cache.ContentMetadata
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import `in`.imutechz.sam.core.Item
import `in`.imutechz.sam.core.Net
import `in`.imutechz.sam.core.io
import `in`.imutechz.sam.music.Saved
import `in`.imutechz.sam.music.Tunes
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

/**
 * Streamed songs stay on the phone after they were heard: the second time they start at once and use no data.
 * The oldest go when [ROOM] is full. YouTube songs are not here: YouTube's own player keeps its own.
 */
@UnstableApi object Stream {
    private const val ROOM = 512L shl 20
    private lateinit var cache: SimpleCache; private lateinit var store: File
    private lateinit var plain: DataSource.Factory
    private lateinit var keeping: CacheDataSource.Factory
    private val here by lazy { DefaultMediaSourceFactory(plain) }; private val far by lazy { DefaultMediaSourceFactory(keeping) }
    private var early: Job? = null; private var writer: CacheWriter? = null; private var coming = ""

    fun start(c: Context) {
        store = c.cacheDir; cache = SimpleCache(File(c.cacheDir, "heard"), LeastRecentlyUsedCacheEvictor(ROOM), StandaloneDatabaseProvider(c))
        plain = DefaultDataSource.Factory(c, OkHttpDataSource.Factory(Net.http.newBuilder().cache(null).build()).setUserAgent("SAM"))
        keeping = CacheDataSource.Factory().setCache(cache).setUpstreamDataSourceFactory(plain).setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }
    fun source(s: Item): MediaSource {
        val f = Saved.fileOf(s); val m = MediaItem.Builder().setMediaId(s.key).setUri(if (f != null) Uri.fromFile(f) else Uri.parse(Tunes.url(s)))
        return (if (f != null || s.live) here else far).createMediaSource((if (f == null && !s.live) m.setCustomCacheKey(s.key) else m).build())
    }
    /** The whole song is here. */
    fun whole(s: Item): Boolean = ::cache.isInitialized && !s.isYt && !s.live && ContentMetadata.getContentLength(cache.getContentMetadata(s.key)).let { it > 0 && cache.isCached(s.key, 0, it) }
    /**
     * Fetches a coming song while the current one plays, so it starts without waiting.
     * On mobile data it waits 20 seconds first: the current song loads before it, and skipping through a list costs nothing.
     */
    fun ready(s: Item) {
        if (s.isYt || s.live || s.src == "file" || s.d > 1200 || !Net.online || Saved.fileOf(s) != null) return
        if (coming == s.key && early?.isActive == true) return
        writer?.cancel(); early?.cancel(); coming = s.key
        // Also the question whether it is here already: the store of heard songs may be busy writing, and the screen must not wait for it.
        early = io.launch { if (whole(s)) return@launch; if (Net.metered) delay(20_000); runCatching { CacheWriter(keeping.createDataSource(), DataSpec.Builder().setUri(Tunes.url(s)).setKey(s.key).build(), null, null).also { writer = it }.cache() } }
    }
    /** Fetches a whole song for [in.imutechz.sam.music.Reserve]. Stops at once when it is no longer wanted. Only songs that may be kept. */
    suspend fun keep(s: Item): Boolean = Tunes.maySave(s) && try { kotlinx.coroutines.runInterruptible(kotlinx.coroutines.Dispatchers.IO) { CacheWriter(keeping.createDataSource(), DataSpec.Builder().setUri(Tunes.url(s)).setKey(s.key).build(), null, null).cache() }; whole(s) }
        catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { false }
    /** A phone that is nearly full is left alone. */
    fun roomy() = ::store.isInitialized && store.usableSpace > 1L shl 30
    val size: Long get() = if (::cache.isInitialized) cache.cacheSpace else 0
    /** Forgets every heard song. Downloads stay. */
    fun clear() { io.launch { cache.keys.toList().forEach { cache.removeResource(it) } } }
}
