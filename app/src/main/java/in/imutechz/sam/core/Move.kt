package `in`.imutechz.sam.core

import kotlinx.coroutines.launch
import android.annotation.SuppressLint
import android.content.Context
import android.util.Base64
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import `in`.imutechz.sam.music.Saved
import `in`.imutechz.sam.music.num
import `in`.imutechz.sam.music.obj
import `in`.imutechz.sam.music.str
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * SAM 1 and 2 kept everything in a web view. The first start of this app reads it from there, once:
 * a small page of our own at SAM's address (never fetched) hands over the saved values and the songs.
 * The old copy is left where it is.
 */
object Move {
    /** True when an older SAM was on this phone and hasn't been read yet, or the reading was cut off. That is tried once more, never for ever. */
    fun needed(c: Context) = File(c.applicationInfo.dataDir, "app_webview").exists() && Store["moved"].let { it == "begun" || it == null && !Store.has("me") }
    /** When the last piece arrived. */
    @Volatile private var piece = 0L
    private fun came() { piece = android.os.SystemClock.elapsedRealtime() }

    @SuppressLint("SetJavaScriptEnabled")
    suspend fun run(c: Context) {
        Store["moved"] = if (Store["moved"] == "begun") "begun2" else "begun"; Store.flush(); came(); var whole = false
        val done = CompletableDeferred<Boolean>(); var w: WebView? = null; val part = ByteArrayOutputStream()
        try {
            w = WebView(c.applicationContext); w.settings.javaScriptEnabled = true; w.settings.domStorageEnabled = true
            w.addJavascriptInterface(object {
                @android.webkit.JavascriptInterface fun values(s: String) { came(); runCatching { J.decodeFromString<Map<String, String>>(s) }.onSuccess { m -> android.os.Handler(android.os.Looper.getMainLooper()).post { Store.takeAll(plainKeys(m)) } } }
                @android.webkit.JavascriptInterface fun bytes(s: String) { came(); part.write(Base64.decode(s, Base64.DEFAULT)) }
                @android.webkit.JavascriptInterface fun song(s: String) { came(); runCatching { val m = J.parseToJsonElement(s); val x = J.decodeFromJsonElement<Item>(m.obj("song")!!); if (part.size() > 0) Saved.take(x, m.str("own") == "1", part.toByteArray(), m.num("at").toLong()) }; part.reset() }
                @android.webkit.JavascriptInterface fun end() { done.complete(true) }
            }, "old")
            w.webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(v: WebView, r: WebResourceRequest): WebResourceResponse = WebResourceResponse("text/html", "utf-8", 200, "OK", mapOf("Cache-Control" to "no-store"), (if (r.isForMainFrame) PAGE else "").byteInputStream())
                override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest) = true
            }
            w.loadUrl("$SITE/move")
            // A minute without any new piece, not a minute for everything: many songs take longer.
            while (!whole && android.os.SystemClock.elapsedRealtime() - piece < 60_000) whole = withTimeoutOrNull(2000) { done.await() } == true
            if (Store.has("me")) session()
        } catch (e: RuntimeException) { /* no web view on this phone: nothing to read */ } finally { w?.destroy() }
        Store["moved"] = if (whole) "yes" else "tried"
        Store.flush()
    }
    /** The first SAM wrote "guest:" before every name. A newer value without it wins, as on the web. */
    private fun plainKeys(m: Map<String, String>) = (m.filterKeys { it.startsWith("guest:") }.mapKeys { it.key.removePrefix("guest:") } + m.filterKeys { !it.startsWith("guest:") }) - setOf("appSign", "inApp", "swapTo", "swapFull")
    /** Who was signed in stays signed in, so the account copy goes on. */
    private fun session() {
        if (Net.session != null) return
        val all = runCatching { android.webkit.CookieManager.getInstance().getCookie(SITE) }.getOrNull() ?: return
        Net.session = Regex("(?:^|;\\s*)__Host-sam=([a-f0-9-]{36})").find(all)?.groupValues?.get(1) ?: return
        main.launch { Account.look() }
    }
    // Songs are handed over in pieces, so a long podcast never fills the memory at once.
    private const val PAGE = """<!DOCTYPE html><script>(async()=>{
 try{old.values(JSON.stringify(Object.fromEntries(Object.keys(localStorage).map(k=>[k,localStorage[k]]))))}catch{}
 try{
  const known=!indexedDB.databases||(await indexedDB.databases()).some(d=>d.name==='sam-songs')
  if(known){
   const db=await new Promise((ok,no)=>{const r=indexedDB.open('sam-songs');r.onsuccess=()=>ok(r.result);r.onerror=no;r.onupgradeneeded=()=>{r.transaction.abort();no()}})
   const ask=f=>new Promise((ok,no)=>{const r=f(db.transaction('files').objectStore('files'));r.onsuccess=()=>ok(r.result);r.onerror=no})
   for(const key of await ask(s=>s.getAllKeys())){
    try{
     const x=await ask(s=>s.get(key)),b=x.blob,own=!x.song;if(!b||b.size>200e6)continue
     for(let i=0;i<b.size;i+=786432)old.bytes(await new Promise(ok=>{const r=new FileReader();r.onload=()=>ok(r.result.slice(r.result.indexOf(',')+1));r.readAsDataURL(b.slice(i,i+786432))}))
     const s=x.song||{src:'file',id:x.id,title:x.name||'Song',by:'On this phone',art:'/art-files.jpg',d:x.d||0}
     old.song(JSON.stringify({song:s,own:own?'1':'0',at:x.when||Date.now()}))
    }catch{}
   }
  }
 }catch{}
 old.end()
})()</script>"""
}
