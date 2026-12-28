package `in`.imutechz.sam

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import `in`.imutechz.sam.core.Account
import `in`.imutechz.sam.core.Entries
import `in`.imutechz.sam.core.Net
import `in`.imutechz.sam.core.News
import `in`.imutechz.sam.core.Store
import `in`.imutechz.sam.core.io
import `in`.imutechz.sam.core.main
import `in`.imutechz.sam.music.Saved
import `in`.imutechz.sam.play.Player
import `in`.imutechz.sam.play.Tube
import `in`.imutechz.sam.ui.Art

import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class App : Application(), SingletonImageLoader.Factory {
    private var up = false
    /** Reminders and news need only storage and the internet. */
    companion object { /** For notes from places that have no screen. */ var now: App? = null; private set }
    override fun onCreate() { super.onCreate(); now = this; `in`.imutechz.sam.core.Log.start(this); Net.start(this); Art.start(this); io.launch { Art.warm() }; Store.start(this)
        io.launch { runCatching { androidx.compose.ui.text.font.createFontFamilyResolver(this@App).preload(`in`.imutechz.sam.ui.Round) }; if (!Store.has("me")) runCatching { `in`.imutechz.sam.me.readyWelcome() } }
        `in`.imutechz.sam.core.Push.ready(this) }
    /** The player and the account start with the first screen, or when the notification brings the music back. */
    fun wake() {
        if (up) return; up = true
        Saved.start(this); Tube.start(this); Player.start(this); `in`.imutechz.sam.music.Reserve.start(); `in`.imutechz.sam.feed.Taste.start(this); Account.onNew = { `in`.imutechz.sam.me.Meet.signed(it) }; Account.start(); News.start(this); io.launch { delay(4000); `in`.imutechz.sam.core.Log.send() }; `in`.imutechz.sam.core.Push.start(this)
        Store.watchers += { k -> if (k == "entries" || k == "allow") Entries.plan(this) }
        if (Store.has("me")) Entries.plan(this)   // an update of the app forgets the alarms
    }
    override fun newImageLoader(context: PlatformContext) = ImageLoader.Builder(context).components { add(OkHttpNetworkFetcherFactory(callFactory = { Net.http.newBuilder().cache(null).build() })) }
        .memoryCache { MemoryCache.Builder().maxSizePercent(context, .2).build() }.diskCache { DiskCache.Builder().directory(cacheDir.resolve("covers")).maxSizeBytes(200L shl 20).build() }.crossfade(180).build()
}
