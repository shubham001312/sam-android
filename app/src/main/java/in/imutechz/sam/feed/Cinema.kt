package `in`.imutechz.sam.feed

import `in`.imutechz.sam.me.Calm
import android.annotation.SuppressLint
import android.content.Context
import android.content.MutableContextWrapper
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.graphics.Color
import android.net.ConnectivityManager
import android.net.Uri
import android.os.PowerManager
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.OnBackPressedCallback
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import androidx.webkit.WebViewStartUpConfig
import `in`.imutechz.sam.Start
import `in`.imutechz.sam.core.Account
import `in`.imutechz.sam.core.J
import `in`.imutechz.sam.core.Net
import `in`.imutechz.sam.core.SITE
import `in`.imutechz.sam.core.io
import `in`.imutechz.sam.core.main
import `in`.imutechz.sam.music.num
import `in`.imutechz.sam.music.obj
import `in`.imutechz.sam.music.str
import `in`.imutechz.sam.play.Player
import `in`.imutechz.sam.start
import `in`.imutechz.sam.ui.Nav
import `in`.imutechz.sam.ui.Toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

/** What YouTube's player says about the video that was asked for. [now] comes about once a second; [round]: a Short was seen to its end and starts again. */
internal class Ear(val now: (state: Int?, t: Double?, d: Double?) -> Unit, val bad: (code: Int) -> Unit, val gone: () -> Unit, val round: () -> Unit = {})

/**
 * YouTube's own player for Shorts and lessons: one web view, lent to the box that asked last.
 * Together with the music player's (play/Tube.kt) there are never more than two. It goes a minute after nobody needs it.
 */
@SuppressLint("SetJavaScriptEnabled", "StaticFieldLeak")
internal object Cinema {
    /** The box that has the player now. */
    var owner by mutableStateOf<FrameLayout?>(null); private set
    private var id = ""; private var ear: Ear? = null; private var web: WebView? = null; private var wrap: MutableContextWrapper? = null
    private var up = false; private var waiting: String? = null; private var short = true; private var bye: Job? = null

    /** The web view is there, so a video starts without the pause of making one. */
    val made get() = web != null
    private var readied = false
    /** Lets Android load its web engine in the background, before the first video needs it. */
    @SuppressLint("UnsafeOptInUsageError")
    fun ready() {
        if (readied || web != null) return; readied = true
        main.launch { delay(1200); runCatching { WebViewCompat.startUpWebView(Taste.app, WebViewStartUpConfig.Builder { r -> io.launch { runCatching { r.run() } } }.setShouldRunUiThreadStartUpTasks(false).build()) {} } }
    }
    /** Makes the web view before a video is chosen. */
    fun warm(c: Context) { if (web == null && make(c) != null && owner == null) { wrap?.baseContext = c.applicationContext; leaveSoon() } }
    private fun leaveSoon() { bye?.cancel(); bye = main.launch { delay(60_000); if (owner == null) { web?.destroy(); web = null; up = false } } }
    fun has(box: FrameLayout, video: String) = owner === box && web != null && id == video
    /** Plays [video] inside [box]. The same video in the same box only goes on. */
    fun play(box: FrameLayout, video: String, from: Double, short: Boolean, sound: Boolean, ear: Ear) {
        bye?.cancel(); if (owner !== box) closeFull(); late = false
        val same = has(box, video); this.short = short; this.ear = ear; owner = box; id = video; if (!short) learnShape(video)
        val w = make(box.context) ?: return ear.gone()
        if (w.parent !== box) { (w.parent as? ViewGroup)?.removeView(w); box.addView(w, FrameLayout.LayoutParams(-1, -1)) }
        w.onResume(); w.keepScreenOn = true
        if (same) { sound(box, sound); resume(box); return }
        val js = "play(${JsonPrimitive(video)},$from,'${if (short) "short" else "long"}',${!sound},${short && !thrifty(box.context) && !Calm.on})"; if (up) run(js) else waiting = js
    }
    fun resume(box: FrameLayout) { if (owner !== box) return; web?.onResume(); web?.keepScreenOn = true; run("say('playVideo')") }
    fun pause(box: FrameLayout) { if (owner !== box) return; if (waiting != null) { waiting = null; id = "" }; web?.keepScreenOn = false; run("say('pauseVideo')") }
    /** SAM is left: the video stops, also one that was only about to start. */
    fun sleep(box: FrameLayout) { if (owner !== box) return; pause(box); web?.onPause() }
    fun wake(box: FrameLayout) { if (owner === box) web?.onResume() }
    fun sound(box: FrameLayout, on: Boolean) { if (owner === box) run("hush(${!on})") }
    /** The next [play] loads the video again. */
    fun again(box: FrameLayout) { if (owner === box) id = "" }
    fun release(box: FrameLayout) {
        if (owner !== box) return
        // Turning the phone for full screen can push the box off its page. The video goes on until full screen ends.
        if (full != null) { late = true; return }
        waiting = null; id = ""; ear = null; owner = null; web?.let { it.keepScreenOn = false; run("off()"); (it.parent as? ViewGroup)?.removeView(it); it.onPause() }
        wrap?.let { it.baseContext = it.baseContext.applicationContext }
        leaveSoon()
    }
    /** Battery saver, data saver or slow mobile data: the player keeps its plain size, so YouTube sends the lighter picture. */
    private fun thrifty(c: Context) = runCatching {
        val m = c.getSystemService(ConnectivityManager::class.java)
        c.getSystemService(PowerManager::class.java).isPowerSaveMode || m.isActiveNetworkMetered && (m.restrictBackgroundStatus == ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED || (m.getNetworkCapabilities(m.activeNetwork)?.linkDownstreamBandwidthKbps ?: 0) in 1..2499)
    }.getOrDefault(false)
    private fun run(js: String) { if (up) web?.evaluateJavascript(js, null) }

    private fun make(c: Context): WebView? {
        web?.let { wrap?.baseContext = c; return it }
        val m = MutableContextWrapper(c); val w = runCatching { WebView(m) }.getOrNull() ?: return null
        wrap = m; web = w; up = false; w.setBackgroundColor(Color.BLACK); w.isVerticalScrollBarEnabled = false; w.isHorizontalScrollBarEnabled = false; w.overScrollMode = View.OVER_SCROLL_NEVER
        // Holding a finger on a link or a word would offer ways out of SAM.
        w.isLongClickable = false; w.isHapticFeedbackEnabled = false; w.setOnLongClickListener { true }; w.setOnTouchListener { _, _ -> touched = SystemClock.elapsedRealtime(); false }
        w.settings.apply { javaScriptEnabled = true; domStorageEnabled = true; mediaPlaybackRequiresUserGesture = false; allowFileAccess = false; allowContentAccess = false }
        w.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(v: WebView, r: WebResourceRequest): WebResourceResponse? = if (r.isForMainFrame && r.url.toString() == HERE) WebResourceResponse("text/html", "utf-8", 200, "OK", mapOf("Cache-Control" to "no-store", "Referrer-Policy" to "strict-origin-when-cross-origin"), PAGE.byteInputStream()) else null
            // Nothing leaves SAM from here: every other address is refused. A touch on YouTube's own links is looked at in [leave].
            override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest): Boolean {
                if (!r.isForMainFrame) return r.url.scheme !in setOf("https", "about", "blob", "data")
                if (r.url.toString() == HERE) return false
                if (r.hasGesture() && !r.isRedirect) leave(r.url); return true
            }
            // Android doesn't ask about every kind of address. If one got through, SAM's page comes back.
            override fun onPageStarted(v: WebView, url: String?, i: Bitmap?) { if (v === web && url != null && url.startsWith("http") && url != HERE) { up = false; waiting = null; id = ""; v.stopLoading(); v.loadUrl(HERE); ear?.gone?.invoke() } }
            override fun onRenderProcessGone(v: WebView, d: RenderProcessGoneDetail): Boolean { if (v === web) { closeFull(); web = null; up = false; waiting = null; id = "" }; (v.parent as? ViewGroup)?.removeView(v); v.destroy(); ear?.gone?.invoke(); return true }
        }
        w.webChromeClient = object : WebChromeClient() {
            override fun onShowCustomView(v: View, back: CustomViewCallback) = openFull(v, back)
            override fun onHideCustomView() = closeFull()
        }
        if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) WebViewCompat.addWebMessageListener(w, "sam", setOf(SITE)) { v, m, _, isMain, _ -> if (isMain && v === web) m.data?.let(::heard) }
        else w.addJavascriptInterface(object { @android.webkit.JavascriptInterface fun postMessage(s: String) { main.launch { heard(s) } } }, "sam")
        w.loadUrl(HERE); return w
    }
    private fun heard(s: String) {
        val m = runCatching { J.parseToJsonElement(s) }.getOrNull() ?: return
        if (m.str("e") == "up") { up = true; waiting?.let(::run); waiting = null; return }
        if (id.isEmpty() || m.str("id") != id) return
        when (m.str("e")) {
            "round" -> ear?.round?.invoke()
            "bad" -> ear?.bad?.invoke(m.num("code").toInt())
            "now" -> ear?.now?.invoke((m.obj("s") as? JsonPrimitive)?.intOrNull, m.obj("t")?.let { m.num("t") }, m.obj("d")?.let { m.num("d") })
        }
    }

    // ---- The way out to YouTube
    private var touched = -9999L; private var out = -9999L
    /** YouTube's logo or title was touched. That happens by accident, so only a second touch soon after opens YouTube. */
    private fun leave(u: Uri) {
        val box = owner ?: return; val now = SystemClock.elapsedRealtime(); if (short || now - touched > 1500) return
        val h = u.host ?: ""; val to = if (u.scheme == "https" && (h == "youtu.be" || h == "youtube.com" || h.endsWith(".youtube.com"))) u.toString() else if (u.scheme == "intent" || u.scheme == "vnd.youtube") "https://youtu.be/$id" else return
        if (now - out > 3000) { out = now; val say = "Tap again to open YouTube"; if (full != null) android.widget.Toast.makeText(box.context, say, android.widget.Toast.LENGTH_SHORT).show() else Toast.say(say); return }
        // Two quick taps are YouTube's way to jump ten seconds.
        if (now - out < 350) return
        out = -9999L; closeFull(); Account.browse(box.context, to)
    }

    // ---- Full screen, asked for with YouTube's own button
    /** Holds YouTube's full screen and notices touches, which don't reach the web view then. */
    private class Stage(c: Context) : FrameLayout(c) { override fun dispatchTouchEvent(e: MotionEvent): Boolean { touched = SystemClock.elapsedRealtime(); return super.dispatchTouchEvent(e) } }
    private var full: Stage? = null; private var fullBack: WebChromeClient.CustomViewCallback? = null; private var backKey: OnBackPressedCallback? = null; private var on: Start? = null; private var late = false; private var guard: Job? = null
    /** Videos that are higher than wide. */
    private val upright = HashMap<String, Boolean>()
    /** YouTube has a tall picture only for upright videos. */
    private fun learnShape(v: String) {
        if (v in upright) return; if (Videos.isShort(v)) { upright[v] = true; return }
        main.launch {
            val code = withContext(Dispatchers.IO) { runCatching { Net.http.newCall(Request.Builder().url("https://i.ytimg.com/vi_webp/$v/oar2.webp").head().build()).execute().use { it.code } }.getOrNull() }
            if (code == 200 || code == 404) { upright[v] = code == 200; if (id == v) turn() }
        }
    }
    /** A wide video follows the phone to both sides, also when the phone's own turning is off. */
    private fun turn() {
        val a = on ?: return; val want = if (upright[id] == true) ActivityInfo.SCREEN_ORIENTATION_PORTRAIT else ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        if (full != null && a.requestedOrientation != want) a.requestedOrientation = want
    }
    private val life = LifecycleEventObserver { _, e -> when (e) {
        Lifecycle.Event.ON_STOP -> { run("say('pauseVideo')"); web?.onPause() }
        Lifecycle.Event.ON_START -> web?.onResume()
        Lifecycle.Event.ON_DESTROY -> closeFull()
        else -> {}
    } }
    private fun openFull(v: View, back: WebChromeClient.CustomViewCallback) {
        val a = owner?.context?.start(); if (a == null || a.isFinishing || full != null) return back.onCustomViewHidden()
        val s = Stage(a); s.setBackgroundColor(Color.BLACK); s.keepScreenOn = true; s.addView(v, FrameLayout.LayoutParams(-1, -1)); full = s; fullBack = back; on = a
        (a.window.decorView as ViewGroup).addView(s, FrameLayout.LayoutParams(-1, -1)); turn()
        WindowCompat.getInsetsController(a.window, s).apply { systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE; hide(WindowInsetsCompat.Type.systemBars()) }
        backKey = object : OnBackPressedCallback(true) { override fun handleOnBackPressed() = closeFull() }.also { a.onBackPressedDispatcher.addCallback(a, it) }
        a.lifecycle.addObserver(life); val place = Nav.here.id
        guard = main.launch {
            // YouTube's page can ask for a direction as well, a moment later. SAM's stays.
            launch { repeat(8) { delay(400); turn() } }
            // Another page, for example from a notification, or the music player: full screen ends.
            snapshotFlow { Nav.here.id != place || Player.open }.first { it }; closeFull()
        }
    }
    private fun closeFull() {
        val s = full ?: return; val a = on; val back = fullBack; full = null; fullBack = null; on = null; guard?.cancel(); guard = null
        backKey?.remove(); backKey = null; s.removeAllViews(); (s.parent as? ViewGroup)?.removeView(s)
        if (a != null) {
            a.lifecycle.removeObserver(life); free(a); WindowCompat.getInsetsController(a.window, a.window.decorView).show(WindowInsetsCompat.Type.systemBars())
            main.launch { delay(600); if (full == null) free(a) }
        }
        back?.onCustomViewHidden(); if (late) { late = false; owner?.let(::release) }
    }
    private fun free(a: Start) { if (!Player.wide) a.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }

    private const val HERE = "$SITE/tube/screen"
    // The page around YouTube's player. A Short is a little taller than the screen, so it fills it; it repeats from here, because YouTube's own repeat adds buttons.
    // YouTube chooses the sharpness by the player's size and the speed. On a phone's size it often stays at 480p with room to spare, so the player is laid out up to 1.7 times larger and shown smaller.
    // When it then picks more than 1080p, which a phone can't show, it goes back to the plain size. The last answer is kept.
    private val PAGE = """<!DOCTYPE html><meta name="viewport" content="width=device-width,initial-scale=1,minimum-scale=1,maximum-scale=1"><meta name="referrer" content="strict-origin-when-cross-origin"><link rel="preconnect" href="https://www.youtube-nocookie.com"><link rel="preconnect" href="https://i.ytimg.com"><style>html,body{margin:0;height:100%;background:#000;overflow:hidden}iframe{border:0;width:100%;height:100%;display:block}.short iframe{position:absolute;top:-110px;left:50%;width:calc(56.25vh * var(--k,1));height:calc((100vh + 220px) * var(--k,1));transform:translateX(-50%) scale(calc(1 / var(--k,1)));transform-origin:50% 0}</style><body><script>
const host='https://www.youtube-nocookie.com';let f=null,ready=false,id='',kind='',mine=false,end=0,turned=0,told=-9,quiet=true,next=null,born=0,may=false,cut=false,who='',large=localStorage.large!=='0'
const tell=o=>sam.postMessage(JSON.stringify(o)),say=(func,args=[])=>f&&f.contentWindow&&f.contentWindow.postMessage(JSON.stringify({event:'command',func,args}),host)
const hush=m=>{quiet=m;say(m?'mute':'unMute')},fit=()=>document.body.style.setProperty('--k',may&&large?Math.max(1,Math.min(1.7,2300/(document.documentElement.clientHeight*.5625*devicePixelRatio))):1)
const steps=['tiny','small','medium','large','hd720','hd1080'],over=q=>/^(hd1440|hd2|highres)/.test(q)
// Smaller at once, to spare the internet. Larger only from the next video on: YouTube's answers go up and down while a video starts.
function sharp(q,all){const n=steps.indexOf(q);if(over(q)){cut=true;if(large){large=false;fit()}}else if(!cut&&n>=0&&n<4&&all.some(x=>over(x)||steps.indexOf(x)>3))large=true;localStorage.large=large?1:0}
addEventListener('resize',fit)
// The internet went while YouTube's player was coming: it may never come, so the next video makes a new one.
addEventListener('offline',()=>{if(!ready)born=0})
// Nobody watches any more. A player that is still coming doesn't hear "stop" and would play on unseen, so it goes.
function off(){next=null;if(ready)say('stopVideo');else if(f){f.remove();f=null}}
function play(v,from,k,mute,big){const same=id===v;id=v;end=0;mine=false;told=-9;may=big;cut=false;fit();next=null
 if(f&&kind===k){hush(mute);if(ready)return say('loadVideoById',[v,from])
  // Swiped on while YouTube's player is still coming: it is not made again, it takes this video as soon as it is there. The same video asked twice means it didn't come.
  if(!same&&Date.now()-born<9000)return next=[v,from]}
 if(f)f.remove();kind=k;ready=false;who='';quiet=mute;born=Date.now();document.body.className=k
 const x=f=document.createElement('iframe');x.allow='autoplay; encrypted-media; picture-in-picture; fullscreen';x.allowFullscreen=true;x.referrerPolicy='strict-origin-when-cross-origin'
 x.src=host+'/embed/'+v+'?'+new URLSearchParams({autoplay:1,playsinline:1,rel:0,enablejsapi:1,mute:mute?1:0,start:Math.floor(from),origin:location.origin,...(k==='short'?{controls:0,fs:0,disablekb:1,iv_load_policy:3}:{})})
 x.onload=()=>x.contentWindow&&x.contentWindow.postMessage(JSON.stringify({event:'listening',id:'sam'}),host);document.body.append(x)}
addEventListener('message',e=>{if(e.origin!==host||!f||e.source!==f.contentWindow)return
 let m;try{m=JSON.parse(e.data)}catch{return}
 if(!ready&&(m.event==='onReady'||m.event==='initialDelivery')){ready=true;hush(quiet);if(next){who=m.info&&m.info.videoData&&m.info.videoData.video_id||'?';say('loadVideoById',next);next=null;return}}
 const i=m.info;if(m.event==='onError')return who&&who!==id||tell({e:'bad',id,code:i});if(!i||typeof i!=='object')return
 if(may&&i.playbackQuality)sharp(i.playbackQuality,i.availableQualityLevels||[])
 // An error says no name, so [who] keeps it: the last video's error must not hit the new one.
 const v=i.videoData;if(v&&v.video_id){who=v.video_id;if(v.video_id!==id)return;mine=true}
 // Until the new video answers, what comes in is still about the old one.
 if(i.playerState===-1||i.playerState===3)mine=true
 if(!mine)return
 if(v&&v.errorCode||v&&v.isPlayable===false&&i.playerState===-1&&i.duration)return tell({e:'bad',id,code:150})
 const d=i.duration||i.progressState&&i.progressState.duration;if(d)end=d
 if(kind==='short'&&(i.playerState===0||end>1&&i.currentTime>end-.35)){const far=Date.now()-turned>1000;if(i.playerState===0||far){if(far)tell({e:'round',id});turned=Date.now();told=-9;say('seekTo',[0,true]);say('playVideo')}return}
 const o={e:'now',id};if(typeof i.playerState==='number')o.s=i.playerState;if(typeof i.currentTime==='number')o.t=i.currentTime;if(end)o.d=end;
 // YouTube reports the time many times a second. Once is enough, and the phone has less to do.
 if('s' in o||'t' in o&&Math.abs(o.t-told)>=.9){if('t' in o)told=o.t;tell(o)}})
tell({e:'up'})
</script>"""
}
