package `in`.imutechz.sam.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import `in`.imutechz.sam.R
import `in`.imutechz.sam.core.Store

/** The colours of one look. Same names as in app/public/style.css. */
@Immutable
data class Look(
    val name: String, val dark: Boolean, val main: Color, val page: Color, val mid: Color, val end: Color, val card: Color, val ink: Color,
    val muted: Color, val link: Color, val soft: Color, val soft2: Color, val mini: Color, val line: Color, val mark: Color, val pills: List<Color> = emptyList(),
) {
    /** Made once: a new brush at every drawing means a new picture on the graphics chip too. */
    val whole: Brush = if (page == mid && mid == end) SolidColor(page) else Brush.verticalGradient(0f to page, .48f to mid, 1f to end)
    val alert get() = if (dark) Color(0xFFFF9DBA) else Color(0xFFB3123F)
}
private fun c(h: String) = Color(android.graphics.Color.parseColor(h))
private fun world(name: String, dark: Boolean, v: String, pills: String): Look {
    val (main, page, mid, end, card) = v.split(" ").map(::c); val r = v.split(" ").drop(5).map(::c)
    return Look(name, dark, main, page, mid, end, card, r[0], r[1], r[2], r[3], r[4], r[5], if (dark) Color(0x1FFFFFFF) else Color(0x1A000000), r[2], pills.split(" ").map(::c))
}
/** Whole themes. Values are main page mid end card ink muted link soft soft2 mini. */
val worlds: Map<String, Look> = linkedMapOf(
    "sunset" to world("Sunset", true, "#c03f5c #4c1d3d #762a4a #963150 #3b142f #fff3ee #fbdcd5 #ffd3b5 #54213f #852e4e #2b0d22", "#ffbb94 #fb9590 #dc586d #a33757 #852e4e"),
    "forest" to world("Forest", true, "#2b7757 #051f20 #0e2f2b #235347 #0b2b26 #eefaf0 #a9cdb8 #a9dfbd #163832 #235347 #03171a", "#daf1de #8eb69b #235347 #163832 #0b2b26"),
    "royal" to world("Royal", true, "#8a4f95 #1d0f45 #3a0353 #5a2170 #2a0f45 #fff6ea #d9c3e6 #f8d299 #3d1c5a #6a3a78 #14082f", "#f8d299 #f59e51 #804a8a #5a2170 #3a0353"),
    "ocean" to world("Ocean", true, "#12709e #04202e #0a3c55 #0f5e83 #062b3e #eefaff #bfe0ee #ade5fc #0d3d55 #14587a #031822", "#a8e0f7 #4fb4de #1786b4 #0f5e83 #0a3c55"),
    "blossom" to world("Blossom", false, "#7a48b0 #d5d6f8 #ecc9e6 #f9d3cb #fffafd #2a1c3a #55465f #6a3aa0 #f3e8f9 #e3cff1 #3a2550", "#ece2f1 #f6bcba #e3aadd #c8a8e9 #c3c7f4"),
    "skyfall" to world("Skyfall", false, "#4a5e97 #ffd6d6 #dccbe0 #aebbdd #fff8f8 #1f2740 #394159 #31437a #f4e6ec #d5d9ec #2b3760", "#ffcdcd #e3bccb #b5a3bd #8089b0 #5c70a4"),
    "violet" to world("Violet", true, "#6a2fc8 #0b0720 #25134d #40208a #1a0e3a #f7f2ff #c9b8ea #d1b8ff #2c1a5c #4b2796 #070414", "#f2e9ff #d1b8ff #9d71e8 #6a2fc8 #25134d"),
    "luna" to world("Luna", true, "#26658c #011c40 #023859 #1d5577 #03284a #effcff #a9d6e2 #a7ebf2 #0a3a5e #1f5a80 #01142e", "#a7ebf2 #54acbf #26658c #023859 #011c40"),
    "lagoon" to world("Lagoon", true, "#a3211f #0e2931 #12484c #1f5f60 #0f353c #f3f6f5 #bfd7d5 #ffc4ba #17484c #7a1f20 #081c22", "#e2e2e0 #2b7574 #861211 #12484c #0e2931"),
    "ruby" to world("Ruby", true, "#b0203a #210207 #480415 #730c1e #2c0610 #fff1ef #eab8bb #ffb0b4 #4a0c1b #7c1328 #140f17", "#e77291 #ac1634 #730c1e #480415 #210207"),
    "berry" to world("Berry", true, "#c22c66 #3e0014 #5b002c #8a1048 #350018 #fff0f3 #f3bccd #ff9fc4 #5a0a30 #881144 #24000d", "#ffe4d8 #ff69b4 #c24366 #881144 #5b002c"),
    "dusk" to world("Dusk", true, "#8a4a99 #271539 #501f5a #7c4286 #2f1640 #fff3fa #e6cbe3 #f8c6e2 #4c2459 #7a3a83 #1a0d28", "#e783b5 #c2649b #915ba4 #501f5a #271539"),
    "coral" to world("Coral", true, "#c42a5f #142030 #1e3442 #5a2850 #1a2a3a #f6f8fa #a9c0cc #ff9db9 #2a3f50 #732553 #0d1622", "#ff5c8d #c24a78 #732553 #85a3b2 #1e3442"),
    "clay" to world("Clay", false, "#a2432d #fff4e6 #fae0cb #f0bfa0 #fffaf4 #3a1d14 #6b4537 #8a3622 #fbe9da #f5d2ba #4a2318", "#fff4e6 #fae8d6 #f2c4a8 #d98d6f #a2533d"),
    "velvet" to world("Velvet", false, "#7e3546 #f6ecee #ecd0d6 #d5a7b1 #fff9fa #2a0e16 #57343e #702b3c #f8e6ea #ecc8d0 #3a1420", "#f6ecee #d5a7b1 #a86475 #7e3546 #2a0e16"),
    // Not chosen but given: for three friends who came to SAM by the person's link (music/Perks.kt).
    "marigold" to world("Marigold", false, "#a34a10 #fff3d6 #ffe2a8 #ffcc80 #fffaf0 #33200c #5f4526 #8a3a0a #ffefcf #ffdda0 #43260d", "#fff3d6 #ffd27a #f7a63c #d9711f #8a3a0a"),
)
/** Accent colours for Light and Dark (`L.tint`). */
val tints: Map<String, Pair<String, Color>> = linkedMapOf("purple" to ("Purple" to c("#5b3fc4")), "blue" to ("Blue" to c("#2457c5")), "green" to ("Green" to c("#1c7348")), "pink" to ("Pink" to c("#bd2467")), "orange" to ("Orange" to c("#ad450d")))
fun plain(dark: Boolean, tint: String): Look {
    val m = (tints[tint] ?: tints.getValue("purple")).second
    return if (!dark) Look("Light", false, m, c("#eaf1fb"), c("#eaf1fb"), c("#eaf1fb"), Color.White, c("#1d1c22"), c("#4a4956"), m, lerp(Color.White, m, .09f), lerp(Color.White, m, .2f), c("#1d1c22"), c("#dbe2ef"), c("#6fa5da"))
    else Look("Dark", true, m, c("#121116"), c("#121116"), c("#121116"), c("#1f1d26"), c("#f4f2fa"), c("#b9b4c7"), lerp(Color.White, m, .42f), lerp(c("#292632"), m, .14f), lerp(c("#292632"), m, .45f), c("#292632"), Color(0x1CFFFFFF), c("#aecce8"))
}
/** The chosen look, for what is drawn before Compose is there. */
fun lookOf(c: android.content.Context): Look { val k = Store["look"] ?: "light"; return worlds[k] ?: plain(k == "dark" || k == "phone" && c.resources.configuration.uiMode and 0x30 == 0x20, Store["tint"] ?: "purple") }
@Composable fun lookNow(): Look {
    val k = Store["look"] ?: "light"; val phone = isSystemInDarkTheme()
    val l = worlds[k] ?: plain(k == "dark" || k == "phone" && phone, Store["tint"] ?: "purple")
    return if (Nav.here.path == "piku") `in`.imutechz.sam.piku.pikuLook(l.dark) else l   // PIKU has its own colours, light and dark
}
val LocalLook = staticCompositionLocalOf { plain(false, "purple") }
/** The colours in use: `look.card`, `look.ink`… */
val look: Look @Composable get() = LocalLook.current

private fun f(w: Int) = Font(R.font.round, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
val Round = FontFamily(f(400), f(500), f(600), f(700), f(800))
/** The five text sizes. Use these, with .copy(color = …) or weight when needed. */
object Type {
    val big = TextStyle(fontFamily = Round, fontWeight = FontWeight(750), fontSize = 34.sp, lineHeight = 38.sp, letterSpacing = (-.03).em)
    val title = TextStyle(fontFamily = Round, fontWeight = FontWeight(720), fontSize = 24.sp, lineHeight = 28.sp, letterSpacing = (-.02).em)
    val head = TextStyle(fontFamily = Round, fontWeight = FontWeight(700), fontSize = 19.sp, lineHeight = 24.sp, letterSpacing = (-.01).em)
    val body = TextStyle(fontFamily = Round, fontWeight = FontWeight(450), fontSize = 16.sp, lineHeight = 23.sp)
    val strong = body.copy(fontWeight = FontWeight(650))
    val small = TextStyle(fontFamily = Round, fontWeight = FontWeight(500), fontSize = 13.5.sp, lineHeight = 18.sp)
}
@Composable fun SamTheme(l: Look = lookNow(), content: @Composable () -> Unit) {
    val s = (if (l.dark) darkColorScheme() else lightColorScheme()).copy(primary = l.main, onPrimary = Color.White, background = l.page, onBackground = l.ink, surface = l.card, onSurface = l.ink, surfaceVariant = l.soft, onSurfaceVariant = l.muted, surfaceContainer = l.card, surfaceContainerHigh = l.card, surfaceContainerLow = l.card, secondaryContainer = l.soft2, onSecondaryContainer = l.ink, outline = l.muted, outlineVariant = l.line)
    MaterialTheme(colorScheme = s) { CompositionLocalProvider(LocalLook provides l, LocalContentColor provides l.ink, LocalTextStyle provides Type.body, content = content) }
}
