package `in`.imutechz.sam.play

import android.annotation.SuppressLint
import android.content.Context
import android.content.MutableContextWrapper
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import androidx.webkit.WebViewStartUpConfig
import `in`.imutechz.sam.BuildConfig
import `in`.imutechz.sam.core.J
import `in`.imutechz.sam.core.SITE
import `in`.imutechz.sam.core.io
import `in`.imutechz.sam.core.main
import `in`.imutechz.sam.music.num
import `in`.imutechz.sam.music.obj
import `in`.imutechz.sam.music.str
import `in`.imutechz.sam.ui.Toast
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

/**
 * YouTube's own player, the only part of SAM that is a web view: YouTube gives its songs no other way.
 * It lives as long as the app and waits behind the screens in [home]; the big player borrows it to show a video.
 */
@SuppressLint("SetJavaScriptEnabled", "StaticFieldLeak")
object Tube {
    /** The video that is loaded, or empty. */
    var id = ""; private set
    private var web: Awake? = null
    private lateinit var wrap: MutableContextWrapper
    /** Where it waits when no video is shown: a layer under the screens. */
    var home: FrameLayout? = null; private set
    /** Where a video is shown now. The player may be made after that place appeared. */
    private var shown: FrameLayout? = null
    private var vol = -1; private var leaveBy = 0L
    private var up = false; private var waiting: (() -> Unit)? = null

    /** Android tells a page that it is hidden when you leave the app or lock the phone, and its sound stops. While there is music, this page isn't told. */
    class Awake(c: Context) : WebView(c) {
        private var real = View.VISIBLE
        override fun onWindowVisibilityChanged(v: Int) { real = v; super.onWindowVisibilityChanged(if (Player.current?.isYt == true) View.VISIBLE else v) }
        fun truth() = super.onWindowVisibilityChanged(real)
    }

    fun start(c: Context) { if (!::wrap.isInitialized) wrap = MutableContextWrapper(c.applicationContext) }
    /** The activity gives it a place. */
    fun attach(box: FrameLayout) { home = box; wrap.baseContext = box.context; place() }
    fun detach(box: FrameLayout) { if (home !== box) return; shown = null; (web?.parent as? ViewGroup)?.removeView(web); home = null; wrap.baseContext = box.context.applicationContext }
    /** Shows the video inside [box]. */
    fun lend(box: FrameLayout) { shown = box; place() }
    fun back() { shown = null; place() }
    /** [box] goes away. When another place took the video over already, it stays there. */
    fun back(box: FrameLayout) { if (shown === box) back() }
    private fun place() { val w = web ?: return; val to = shown ?: home ?: return; if (w.parent === to) return; (w.parent as? ViewGroup)?.removeView(w); to.addView(w, FrameLayout.LayoutParams(-1, -1)) }

    private fun make(): Awake? = web ?: runCatching { Awake(wrap) }.getOrNull()?.also { w ->
        web = w; w.setBackgroundColor(Color.BLACK); w.settings.javaScriptEnabled = true; w.settings.domStorageEnabled = true; w.settings.mediaPlaybackRequiresUserGesture = false; w.settings.allowFileAccess = false; w.settings.allowContentAccess = false
        if (Build.VERSION.SDK_INT >= 26) w.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false)
        w.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(v: WebView, r: WebResourceRequest): WebResourceResponse? = if (r.isForMainFrame && r.url.toString().startsWith("$SITE/tube")) WebResourceResponse("text/html", "utf-8", 200, "OK", mapOf("Cache-Control" to "no-store", "Referrer-Policy" to "strict-origin-when-cross-origin"), PAGE.byteInputStream()) else null
            // Nothing leaves SAM from here: no page load, redirect, script or app link. What a finger touched is only asked about, see [away].
            override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest): Boolean {
                val u = r.url; if (if (r.isForMainFrame) u.toString().startsWith("$SITE/tube") else u.scheme == "https" || u.scheme == "about") return false
                val h = u.host ?: ""; if (r.hasGesture() && !r.isRedirect && (h == "youtu.be" || h == "youtube.com" || h.endsWith(".youtube.com"))) away(v.context)
                return true
            }
            override fun onRenderProcessGone(v: WebView, d: RenderProcessGoneDetail): Boolean { (v.parent as? ViewGroup)?.removeView(v); v.destroy(); web = null; up = false; id = ""; vol = -1; `in`.imutechz.sam.core.Log.bad("YouTube’s player was closed: ${if (Build.VERSION.SDK_INT >= 26 && d.didCrash()) "it crashed" else "the phone needed memory"}"); Player.tubeGone(); return true }
        }
        w.setOnLongClickListener { true }
        if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) WebViewCompat.addWebMessageListener(w, "sam", setOf(SITE)) { _, m, _, isMain, _ -> if (isMain) m.data?.let(::heard) }
        else w.addJavascriptInterface(object { @android.webkit.JavascriptInterface fun postMessage(s: String) { main.launch { heard(s) } } }, "sam")
        place(); w.loadUrl("$SITE/tube")
    }
    /** YouTube's logo or the video's name was touched, on a video that is really on the screen. Only a second touch within three seconds opens YouTube. */
    private fun away(c: Context) {
        if (shown == null || !Player.seen || id.isEmpty()) return; val n = SystemClock.elapsedRealtime()
        // Two very quick taps are one nervous finger, not a wish to leave.
        if (n < leaveBy - 2650) return
        if (n < leaveBy) { leaveBy = 0; Player.pause(); openOut(c, "https://www.youtube.com/watch?v=$id") } else { leaveBy = n + 3000; Toast.say("Tap again to open YouTube") }
    }
    private fun run(js: String) { web?.evaluateJavascript(js, null) }
    private fun say(f: String, vararg a: Any) = run("say(${JsonPrimitive(f)},[${a.joinToString(",") { if (it is String) JsonPrimitive(it).toString() else it.toString() }}])")
    private fun heard(s: String) {
        val m = runCatching { J.parseToJsonElement(s) }.getOrNull() ?: return
        val late = if (m.obj("at") == null) 0L else (System.currentTimeMillis() - m.num("at").toLong()).coerceIn(0, 8000)
        when (m.str("e")) {
            "up" -> { up = true; run("next(${JsonPrimitive(allowed)})"); waiting?.invoke(); waiting = null }
            "bad" -> Player.tubeFails(m.str("id"), m.num("code").toInt())
            "name" -> Player.tubeNames(m.str("id"), m.str("n"), m.str("b"))
            // The list went on by itself. An answer about a song that was left meanwhile doesn't count.
            "next" -> if (m.str("from") == id) { id = m.str("id"); Player.tubeRolls(id, late) }
            "now" -> { if (BuildConfig.DEBUG) stood(m.str("id"), m.obj("t")?.let { m.num("t") }, m.num("at") / 1000, late); Player.tubeSays(m.str("id"), (m.obj("s") as? JsonPrimitive)?.intOrNull, m.obj("t")?.let { m.num("t") }, m.obj("d")?.let { m.num("d") }, late) }
        }
    }
    // Only in test builds: the page's own clock against the song's. A difference that grows is a moment without sound.
    private var clock = 0.0; private var clockOf = ""
    private fun stood(of: String, t: Double?, at: Double, late: Long) { if (t == null || t < .3) return; val d = at - t; if (of == clockOf && d - clock > .12) android.util.Log.d("SAMstall", "stood %.2f s at %.1f".format(d - clock, t)); clock = d; clockOf = of; if (late > 250) android.util.Log.d("SAMstall", "heard $late ms late at %.1f".format(t)) }
    /** Loads the player quietly, so the first song starts sooner. Most of the work of a web view's first start happens away from the screen. */
    /** When a finger was last on the screen. */
    @Volatile var finger = 0L
    /** Making the player holds the screen for a moment, so never while a page moves. */
    private suspend fun rest() { while (SystemClock.uptimeMillis() - finger < 1500) kotlinx.coroutines.delay(300) }
    private var warming = false
    fun warm() { if (web != null || warming || !::wrap.isInitialized) return; warming = true; main.launch { try {
        val there = CompletableDeferred<Unit>()
        runCatching { WebViewCompat.startUpWebView(wrap.applicationContext, WebViewStartUpConfig.Builder { r -> io.launch { runCatching { r.run() } } }.setShouldRunUiThreadStartUpTasks(false).build()) { there.complete(Unit) } }
        withTimeoutOrNull(5000) { there.await() }; rest(); make()
    } finally { warming = false } } }
    /** [then]: the songs after it. YouTube's player loads the next one early and goes on without a gap, as long as it is the one [next] allows. */
    fun play(video: String, from: Double, then: List<String> = emptyList()) { id = video; val w = make(); if (w == null) { Player.tubeFails(video, 0); return }; w.onResume(); val go = { run("vol=${maxOf(0, vol)};play(${JsonPrimitive(video)},${from},[${then.joinToString(",") { JsonPrimitive(it).toString() }}])") }; if (up) go() else waiting = go }
    fun resume() { web?.onResume(); say("playVideo") }
    fun pause() { say("pauseVideo") }
    /** The old song is quiet at once, also while the new one is still being found. */
    fun hush() { waiting = null; if (id.isNotEmpty()) { id = ""; say("pauseVideo") } }
    fun stop() { waiting = null; id = ""; say("stopVideo"); web?.truth() }
    fun seek(t: Double) = run("seek($t)")
    private var allowed = ""
    /** The only song that may follow by itself, or empty: then SAM decides when this one ends. */
    fun next(v: String) { if (v == allowed) return; allowed = v; if (up) run("next(${JsonPrimitive(v)})") }
    fun speed(v: Float) = say("setPlaybackRate", v)

    /** 0..100, for a moment when another sound speaks over the music. */
    fun volume(v: Int) { if (v == vol) return; vol = v; if (id.isNotEmpty()) run("vol=$v;say('setVolume',[$v])") }

    // The page around YouTube's player. It passes on what the player says and nothing else.
    private val PAGE = """<!DOCTYPE html><meta name="viewport" content="width=device-width,initial-scale=1"><meta name="referrer" content="strict-origin-when-cross-origin"><style>html,body{margin:0;height:100%;background:#000;overflow:hidden}iframe{border:0;width:100%;height:100%;display:block}</style><body><script>
const host='https://www.youtube-nocookie.com';let f=null,ready=false,want=null,id='',born=0,named='',vol=100,last=0,len=0,list=[],nxt='',sure=false,mute=false,late=0,gone=0,live=false,err=false,pend=false,hold=0
// [at]: when it was said. A phone that hangs for a moment hears it late and still knows where the song is.
const tell=o=>{o.at=Date.now();sam.postMessage(JSON.stringify(o))},say=(func,args=[])=>f&&f.contentWindow.postMessage(JSON.stringify({event:'command',func,args}),host)
function loud(){if(mute){mute=false;say('setVolume',[vol])}}
function seek(t){gone=0;loud();say('seekTo',[t,true])}
function next(v){nxt=v;if(list[0]===nxt)loud()}
// The "no" for the video before can come after the next one was asked for. It is only believed when the new one stays silent too.
function no(code){if(live){live=false;err=true;return tell({e:'bad',id,code})}if(pend){pend=false;const was=id;hold=setTimeout(()=>{hold=0;if(id===was&&!live){err=true;tell({e:'bad',id,code})}},2500);return}clearTimeout(hold);hold=0;if(err)return;err=true;tell({e:'bad',id,code})}
function play(v,from,then=[]){if(v!==id){pend=!!id&&!live&&!err}live=err=false;clearTimeout(hold);hold=0;id=v;len=0;list=then;sure=mute=false;gone=0;clearTimeout(late);late=0;if(f&&ready){say('setVolume',[vol]);return then.length?say('loadPlaylist',[[v,...then],0,from]):say('loadVideoById',[v,from])};want=[v,from,then];if(f&&Date.now()-born<8000)return
 list=[]   // given a list while it comes up, the player stays silent: the first song has none
 if(f)f.remove();born=Date.now()   // without internet it never came up: try again
 f=document.createElement('iframe');f.allow='autoplay; encrypted-media; picture-in-picture; fullscreen';f.referrerPolicy='strict-origin-when-cross-origin'
 f.src=host+'/embed/'+v+'?'+new URLSearchParams({autoplay:1,controls:0,playsinline:1,rel:0,enablejsapi:1,iv_load_policy:3,start:Math.floor(from),origin:location.origin});f.onload=()=>f.contentWindow.postMessage(JSON.stringify({event:'listening',id:'sam'}),host);document.body.append(f)}
addEventListener('message',e=>{if(e.origin!==host||!f||e.source!==f.contentWindow)return
 let m;try{m=JSON.parse(e.data)}catch{return}
 if(m.event==='onReady'||m.event==='initialDelivery'){if(!ready){ready=true;say('setVolume',[vol]);const w=want;want=null;if(w&&w[0]!==f.src.match(/embed\/([\w-]+)/)[1])play(...w)}}
 const i=m.info;if(m.event==='onError')return no(i);if(!i||typeof i!=='object')return
 const v=i.videoData&&i.videoData.video_id
 if(v===id)sure=true
 else if(v){
  if(!sure||v!==list[0])return   // the song before still talks
  clearTimeout(late);late=gone=0;const from=id
  if(v===nxt){list=list.slice(1);id=v;len=0;tell({e:'next',from,id})}
  // SAM wants another song now: this one is never heard.
  else{list=[];sure=false;say('setVolume',[0]);say('pauseVideo');return tell({e:'now',id,s:0})}}
 if(i.videoData&&i.videoData.errorCode||i.videoData&&i.videoData.isPlayable===false&&i.playerState===-1&&i.duration)return no(150)
 if(i.playerState===1||i.currentTime>0&&sure)live=true
 if(i.videoData&&i.videoData.title&&named!==id){named=id;tell({e:'name',id,n:i.videoData.title,b:i.videoData.author||''})}
 const o={e:'now',id};if(typeof i.playerState==='number')o.s=i.playerState;if(typeof i.currentTime==='number')o.t=i.currentTime;if(i.duration&&i.duration!==len)o.d=len=i.duration
 // The end of a song in the list: the next one comes by itself, and what the player says in between is about neither. If it doesn't come, SAM is told.
 if(o.t>1)gone=o.t
 if(list[0]&&list[0]===nxt&&len&&gone>len-1.5&&('s' in o&&o.s!==1&&o.s!==2||o.t<1)){const was=id;if(!late)late=setTimeout(()=>{late=0;if(id===was){list=[];tell({e:'now',id,s:0})}},3000);return}
 // The next song of the list is no longer the right one: it must not be heard, not even for a moment.
 if(list[0]&&list[0]!==nxt&&!mute&&o.t&&len&&o.t>len-.6){mute=true;say('setVolume',[0])}
 // The time alone is told four times a second at most: each message wakes the app.
 const n=Date.now();if('s' in o||'d' in o||'t' in o&&n-last>=240){last=n;tell(o)}})
tell({e:'up'})
</script>"""
}
