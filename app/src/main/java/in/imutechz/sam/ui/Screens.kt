package `in`.imutechz.sam.ui

import `in`.imutechz.sam.music.DuetsPage
import `in`.imutechz.sam.music.DuetPage
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import `in`.imutechz.sam.chat.*
import `in`.imutechz.sam.core.Me
import `in`.imutechz.sam.feed.*
import `in`.imutechz.sam.learn.*
import `in`.imutechz.sam.me.*
import `in`.imutechz.sam.music.*
import `in`.imutechz.sam.piku.PikuPage
import `in`.imutechz.sam.play.SoundPage

/** Which page belongs to a path. The same paths as the web version, so old links and notifications still work. */
@Composable fun Screen(path: String) {
    val p = path.split("/"); val n = p.getOrNull(1)?.toIntOrNull() ?: -1; val d = p.getOrNull(2)?.toIntOrNull() ?: -1
    if (Me.now == null && p[0] !in setOf("welcome", "alerts", "shared", "creator", "terms", "privacy")) return Else("welcome")
    when (p[0]) {
        "welcome" -> WelcomePage(p.getOrNull(1)?.toIntOrNull())             // "welcome/2" edits only that step, "welcome/0" all of them
        "allow" -> AllowPage()
        "music" -> when (p.getOrNull(1)) {
            null, "" -> MusicHome(); "search" -> ExplorePage(); "radio" -> RadioPage(); "library" -> LibraryPage(); "profile" -> ProfilePage(true)
            "open" -> if (p.getOrNull(2).isNullOrEmpty()) Else("music") else OpenPage(p[2], path.split("/", limit = 4).getOrNull(3)); "mine" -> if (p.getOrNull(2).isNullOrEmpty()) Else("music/library") else MinePage(p[2]); "shared" -> SharedListPage(p.getOrElse(2) { "" }); "duet" -> if (p.getOrNull(2).isNullOrEmpty()) DuetsPage() else DuetPage(p[2]); "stats" -> StatsPage(); "sound" -> SoundPage(); else -> Else("music")
        }
        "settings" -> ProfilePage(false); "theme" -> LooksPage(); "invite" -> `in`.imutechz.sam.music.InvitePage(); "storage" -> StoragePage(); "mydata" -> DataPage(); "youtube" -> TubePage(); "creator" -> CreatorPage(); "terms" -> TermsPage(); "privacy" -> PrivacyPage()
        "home" -> HomePage(); "careers" -> JobsPage(false); "saved" -> JobsPage(true); "role" -> if (n in Jobs.all.indices) RolePage(n) else Else("careers")
        "alerts" -> AlertsPage(); "saves" -> SavesPage(); "watched" -> WatchedPage(); "updates" -> UpdatesPage(); "edit" -> EditPage(n); "video" -> EntryVideoPage(n)
        "courses" -> LearnPage(); "course" -> if (n in Jobs.all.indices) CoursePage(n) else Else("courses"); "session" -> SessionPage(n, d, false); "review" -> SessionPage(n, d, true)
        "lesson" -> LessonPage(n); "watch" -> WatchPage(n); "clip" -> ClipPage(Uri.decode(p.getOrElse(1) { "" }))
        "feed" -> FeedPage(); "chat" -> ChatPage(); "shared" -> SharedPage(p.getOrElse(1) { "" }); "piku" -> if (Me.she) PikuPage() else Else("home")
        else -> Else("home")
    }
}
@Composable fun Else(path: String) = LaunchedEffect(path) { if (path in Nav.roots) Nav.root(path) else Nav.replace(path) }
