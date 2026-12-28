package `in`.imutechz.sam.chat

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import `in`.imutechz.sam.ui.Toast

/** True when it worked. New phones show their own "copied" message. */
fun copyText(c: Context, text: String, html: String? = null): Boolean = runCatching {
    c.getSystemService(ClipboardManager::class.java).setPrimaryClip(if (html != null) ClipData.newHtmlText("SAM", text, html) else ClipData.newPlainText("SAM", text))
}.isSuccess.also { ok -> if (!ok) Toast.say("Couldn’t copy. Press and hold the text instead.") else if (Build.VERSION.SDK_INT < 33) Toast.say("Copied") }
fun copyAnswer(c: Context, text: String) = copyText(c, bareText(text), htmlText(text))
fun sendText(c: Context, text: String) { runCatching { c.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.onFailure { Toast.say("Couldn’t open the share menu.") } }
