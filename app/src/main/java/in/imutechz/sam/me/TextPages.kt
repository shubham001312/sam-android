package `in`.imutechz.sam.me

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import `in`.imutechz.sam.core.Account
import `in`.imutechz.sam.ui.Art
import `in`.imutechz.sam.ui.Heading
import `in`.imutechz.sam.ui.Key
import `in`.imutechz.sam.ui.Line
import `in`.imutechz.sam.ui.Nav
import `in`.imutechz.sam.ui.Panel
import `in`.imutechz.sam.ui.Side
import `in`.imutechz.sam.ui.Toast
import `in`.imutechz.sam.ui.TopBar
import `in`.imutechz.sam.ui.Type
import `in`.imutechz.sam.ui.bottomRoom
import `in`.imutechz.sam.ui.look
import `in`.imutechz.sam.ui.tap

private const val MAIL = "support@example.com"
private fun mail(c: Context) { runCatching { c.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$MAIL")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.onFailure { Toast.say("No mail app here. Write to $MAIL") } }
/** The ImuTechz star. */
@Composable private fun Star(size: Dp) = Image(rememberVectorPainter(Art.mark("imu", look.ink)), null, Modifier.size(size))

@Composable fun CreatorPage() {
    val c = LocalContext.current
    @Composable fun out(name: String, line: String, url: String) = Line(name, Modifier.padding(horizontal = 11.dp, vertical = 3.dp), line) { Account.browse(c, url) }
    Column(Modifier.fillMaxSize()) {
        TopBar("Creator")
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = bottomRoom())) {
            item { Column(Modifier.fillMaxWidth().padding(horizontal = 34.dp, vertical = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Star(84.dp); Spacer(Modifier.height(12.dp)); Text("ImuTechz", Modifier.semantics { heading() }, style = Type.big.copy(fontSize = 32.sp)); Spacer(Modifier.height(6.dp))
                Text("Websites, apps and AI tools, made in Kolkata, India.", Modifier.widthIn(max = 290.dp), color = look.muted, textAlign = TextAlign.Center)
            } }
            item { Heading("The creator"); Panel(Modifier.padding(horizontal = Side)) { Row {
                Box(Modifier.size(58.dp).background(look.main, CircleShape).clearAndSetSemantics {}, Alignment.Center) { Text("S", style = Type.title.copy(fontSize = 26.sp), color = Color.White) }; Spacer(Modifier.width(15.dp))
                Column(Modifier.weight(1f)) { Text("Shubham Mallick", style = Type.head); Text("Founder of ImuTechz", style = Type.small, color = look.muted); Spacer(Modifier.height(9.dp)); Text("SAM is made and looked after by me: one app to learn, watch and listen, simple enough for everyone.") }
            } } }
            item { Spacer(Modifier.height(12.dp)); Heading("Say hello"); Group(Modifier.padding(horizontal = Side)) {
                Line("Email us", Modifier.padding(horizontal = 11.dp, vertical = 3.dp), MAIL) { mail(c) }
            } }
            item { Spacer(Modifier.height(12.dp)); Heading("The rules"); Group(Modifier.padding(horizontal = Side)) {
                Line("Terms", Modifier.padding(horizontal = 11.dp, vertical = 3.dp), "What you accept when you use SAM") { Nav.go("terms") }; Rule()
                Line("Privacy", Modifier.padding(horizontal = 11.dp, vertical = 3.dp), "What SAM keeps, and where") { Nav.go("privacy") }
            } }
        }
    }
}

@Composable private fun RulesPage(title: String, date: String, intro: String, list: List<Pair<String, String>>) {
    val c = LocalContext.current
    Column(Modifier.fillMaxSize()) {
        TopBar(title)
        SelectionContainer { LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = Side, end = Side, bottom = bottomRoom())) {
            item { Text("Updated $date", Modifier.padding(top = 4.dp, bottom = 9.dp), style = Type.small, color = look.muted); Text(intro, Modifier.widthIn(max = 640.dp)) }
            itemsIndexed(list) { _, (t, x) -> Text(t, Modifier.padding(top = 22.dp, bottom = 5.dp).semantics { heading() }, style = Type.head); Text(x, Modifier.widthIn(max = 640.dp)) }
            item { Spacer(Modifier.height(16.dp)); Key("Write to $MAIL", quiet = true) { mail(c) } }
        } }
    }
}
@Composable fun TermsPage() = RulesPage("Terms", "26 December 2026", "These are the terms for using SAM, made by ImuTechz (Shubham Mallick, Kolkata, India). You accept them when you continue as a guest or sign in. If you don’t agree, please don’t use SAM.", listOf(
    "Using SAM" to "SAM is free. Use it for yourself and within the law. Don’t try to break it, overload it, or get into other people’s data. If you are under 18, ask a parent or guardian first.",
    "Your name" to "SAM asks for your name on the first pages and needs it. SAM’s team sees it, with your SAM ID, in its list of users. Privacy says what else is kept.",
    "Music and videos" to "Songs, videos, radio and podcasts come from other services, such as YouTube, Audius and the Internet Archive. They belong to their owners, and each service’s own terms apply too. Something can stop working when its owner changes it. Downloads are only for songs and shows that allow it, and for your own listening.",
    "Your own files" to "Songs you add from your phone stay on your phone. Add only files you have a right to use.",
    "Study, exams and jobs" to "Dates, pay, vacancies and eligibility can change or be wrong. Always check the official notice before you apply or pay.",
    "AI answers" to "The AI can make mistakes. Check important things yourself. Don’t type passwords, bank details or other secrets.",
    "PIKU" to "Period dates are estimates. They are not medical advice, and not a way to avoid or plan a pregnancy. See a doctor if something worries you.",
    "No promises" to "SAM is given as it is. We try to keep it working, but can’t promise that it is always available or free of mistakes. As far as the law allows, ImuTechz isn’t responsible for losses from using it. Your rights under the law stay.",
    "Changes" to "We may change SAM or these terms. The date at the top shows the latest version.",
    "Contact" to "Questions? Write to us."))
@Composable fun PrivacyPage() = RulesPage("Privacy", "26 December 2026", "SAM keeps as little as it can. This is what happens with your data.", listOf(
    "On your phone" to "Your name, goals, fields, courses, notes, reminders, music lists, downloads and what the feed learns from the videos you finish or skip are kept on your phone. What goes to SAM’s server is written below. Gender and period dates never leave it.",
    "Songs you heard" to "Songs and podcasts that don’t come from YouTube are kept on your phone for a while after you play them, so they start at once and use no data the next time. The oldest go by themselves. You can clear them in Profile, Storage.",
    "If you sign in with Google" to "We keep your name, email address and picture from Google, and a copy of: your goals and fields, music languages, liked songs, playlists and library, the songs you played or skipped and how often, how long you listened each day, songs that wouldn’t play, blocked artists, hidden songs, saved videos, your watch history, the video you haven’t finished, your recent music searches, your last queue, what the feed learns from the videos you finish or skip, saved jobs, job guides you watched, course progress, and your look, sound, sleep timer, radio, feed and job notice settings. They come back on another phone and shape what SAM suggests to you there. Notes and reminders are in the copy only if you say yes to that. Switch it off in Settings, Your data, and they are deleted from it. The copy is not locked with a key of your own, so don’t write passwords in your notes. Chats, files, gender, period dates and PIKU’s reminders are never in the copy. You sign in in your phone’s browser. SAM never sees your Google password.",
    "Connecting YouTube" to "Only if you choose it. SAM no longer asks for permission to your YouTube account. You can choose a file from Google Takeout with your watch history and the channels you follow. The file is read on your phone and not uploaded. SAM keeps the names and addresses of the channels, and the title, artist and address of the songs, on this phone. Signed in, you can switch on “Keep my YouTube list in my account” in Profile, Your data: then this list, not the file, is in your account copy too, until you switch it off. They choose your Shorts and your music. They stay until you take them out: Profile, Your YouTube, Remove YouTube from SAM. If you connected your Google account with an older SAM, do the same there and take the permission back on Google’s security page.",
    "Friends in SAM" to "If you are signed in and open “With friends”, SAM’s server keeps your name from your profile and your SAM ID, who your friends are and who asked whom. People can find you by name only after you turn on “Friends can find me”; with your whole SAM ID they always can. Whoever opens your friend link is your friend at once; “Make a new link” ends the old one. When somebody new to SAM comes by your link, SAM counts it: you see a number, never who, and the number unlocks small thank-yous in the app. They see your name and your SAM ID, never your email address, your picture or what you listen to. A call into a room is deleted after ten minutes, an unanswered request after 30 days. Removing a friend deletes it on both sides, and deleting your account deletes all of it.",
    "Listening with friends" to "When you make a room or join one, your first name, the song that plays, the second it is at, songs you ask for and the hearts you send go through SAM’s server to the people in that room. When you are signed in, the others also see your SAM ID, so they can ask to be friends. The host chooses who can come in: everybody with the code, only friends, or each one by hand. No sound goes through it and nothing is kept: the room is deleted when the host closes it, two minutes after the host is gone, and after twelve hours at the latest. A duet invite holds your first name and up to 50 songs you like. Anyone with the link can see them, until nobody has opened it for six months. Songs from your YouTube file are not in it.",
    "When you chat" to "Your message, goals and fields go to an AI service run by Cloudflare or NVIDIA, which writes the answer. A chat you share by link can be read by anyone with the link, for about six months. A playlist you share by link shows its name and songs the same way, until nobody has opened it for six months.",
    "Other services" to "Your phone asks for music, videos, pictures, radio and lyrics by itself. When you open a list, play or search, YouTube, Apple’s music search, Audius, the Internet Archive, radio stations and their directory, podcast hosts and the lyrics service receive the request and your network address, as with any website. YouTube’s songs and videos play in YouTube’s own player. Their own privacy rules apply. SAM’s own server runs on Cloudflare.",
    "Notifications" to "Reminders are kept and rung by your phone itself. News from SAM is looked for when it opens and every few hours, and may also arrive through Google’s message service, which gives your phone a code for it. If you are signed in, SAM keeps that code with your account until you sign out. Job notices work by topics: from your saved jobs, courses, goals and fields, your phone works out which exams fit, and tells Google’s message service the names of those topics, such as SSC CGL. So Google knows which exam topics this phone wants. SAM’s server is not told which ones. The phone leaves the topics when you take the jobs off, sign out, or switch job notices off in Settings. If you only delete the account copy, your saved jobs stay on the phone, and their notices too. You can turn notifications off in your phone’s settings.",
    "When something goes wrong" to "If SAM crashes, freezes or a song won’t start, it sends a short report: what failed, where in SAM’s code, the kinds of pages opened before it, the phone model, and the Android and SAM version. Your name, account, songs, searches, chats and period dates are not in it. It also notes pages that did not move smoothly. When you write to us under Report a problem, your words are sent with it. It is kept until the problem has been quiet for 90 days. You can turn this off in Profile, Your data.",
    "Keeping SAM safe" to "To stop misuse, SAM’s server counts requests with a scrambled code made from your network address. It is used for a short time only.",
    "Your ID" to "SAM gives everybody an ID, shown in Profile, so we can help when you write to us. Signed in, it belongs to your account. If you are not signed in, it is a random number made on this phone. SAM’s server then keeps this number, when it first and last opened SAM, and the SAM version, until 90 days after the last visit. The name you typed is kept with it too, so SAM’s team knows who its users are. Songs, chats and period dates are not kept with it. Erase everything on this phone, and the server deletes both; the phone gets a new ID.",
    "What the owner sees" to "The owner of SAM can see the account details and IDs above, count how often SAM is opened and downloaded, close an account that misuses SAM, and send notifications.",
    "No selling" to "SAM has no tracking tools, and we don’t sell your data. SAM may show ads. They are chosen by the owner, marked “Ad”, the same for everyone, and counted only as numbers, with no name. Videos from YouTube can show YouTube’s ads.",
    "Deleting it" to "Signed in: Profile, Your data, Delete my account copy. That deletes it on SAM’s server at once and signs you out on every phone. On the phone: Profile, Your data, Erase everything on this phone, or remove the app.",
    "Contact" to "Questions, or want something removed? Write to us."))

/** The small line "Crafted by ImuTechz" at the end of a page; it opens the creator page. */
@Composable fun MadeBy() = Box(Modifier.fillMaxWidth().padding(top = 18.dp), Alignment.Center) {
    Row(Modifier.heightIn(min = 44.dp).tap(shape = RoundedCornerShape(22.dp)) { Nav.go("creator") }.padding(horizontal = 14.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) { Text("Crafted by", style = Type.small, color = look.muted); Star(21.dp); Text("ImuTechz", style = Type.small.copy(fontWeight = FontWeight(650))) }
}
