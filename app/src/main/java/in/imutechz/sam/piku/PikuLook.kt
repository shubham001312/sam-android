package `in`.imutechz.sam.piku

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import `in`.imutechz.sam.ui.Look
import `in`.imutechz.sam.ui.look

private val day = Look("PIKU", false, Color(0xFFCF2467), Color(0xFFFFEEF4), Color(0xFFFFECE9), Color(0xFFF1E0FF), Color.White, Color(0xFF2A1420), Color(0xFF6B4556), Color(0xFFB81F5F), Color(0xFFFFE6F0), Color(0xFFFFD3E4), Color(0xFF3A1426), Color(0x1ACF2467), Color(0xFFE0457B))
private val night = Look("PIKU", true, Color(0xFFC92A68), Color(0xFF1B0F16), Color(0xFF21111A), Color(0xFF24132C), Color(0xFF2D1B26), Color(0xFFFBEFF4), Color(0xFFD5B6C4), Color(0xFFFF9AC2), Color(0xFF43253A), Color(0xFF5C2D48), Color(0xFF3D2132), Color(0x1FFFFFFF), Color(0xFFFF8AB8))
/** PIKU's own colours. They follow whether the person's look is light or dark. */
fun pikuLook(dark: Boolean): Look = if (dark) night else day

/** The three kinds of days: [ink] for words and icons, [soft] behind them, [fill] for a chosen button, [dot] for small marks. */
class Tone(val ink: Color, val soft: Color, val fill: Color, val dot: Color)
@Composable fun toneOf(k: Kind): Tone { val d = look.dark; return when (k) {
    Kind.Fertile -> if (d) Tone(Color(0xFFD9B3FF), Color(0xFF45285F), Color(0xFF8A30CC), Color(0xFFC58BFF)) else Tone(Color(0xFF7A25B8), Color(0xFFECD9FF), Color(0xFF8A30CC), Color(0xFFA24BE0))
    Kind.Pms -> if (d) Tone(Color(0xFFFFB890), Color(0xFF52301F), Color(0xFFB84A12), Color(0xFFFF9C66)) else Tone(Color(0xFF99400F), Color(0xFFFFE2D0), Color(0xFFB84A12), Color(0xFFE8743B))
    else -> if (d) Tone(Color(0xFFFF9AC2), Color(0xFF4A2539), Color(0xFFCF2467), Color(0xFFFF8AB8)) else Tone(Color(0xFFB81F5F), Color(0xFFFFE1EE), Color(0xFFCF2467), Color(0xFFD3246F))
} }
