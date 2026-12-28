package `in`.imutechz.sam.music

import `in`.imutechz.sam.core.Account
import `in`.imutechz.sam.core.Store
import `in`.imutechz.sam.ui.Toast
import androidx.compose.ui.graphics.Color

/** A small thank-you for friends who came to SAM by somebody's own link. The server counts them (cloud/friends.js), each new person once. */
internal object Perks {
    /** So many friends until the wire is golden, and until the look nobody else has. */
    const val WIRE = 1; const val LOOK = 3
    /** The look that is given, not chosen: see Theme.kt. */
    const val GIFT = "marigold"
    private const val KEPT = "brought"
    val friends: Int get() { val (who, n) = Store[KEPT]?.split('/')?.takeIf { it.size == 2 } ?: return 0; return if (who == Account.user?.id) n.toIntOrNull() ?: 0 else 0 }
    val gold get() = friends >= WIRE
    val wire get() = if (gold) AppCard.Gold else Color.White
    /** Who wears the look already keeps it. */
    fun has(look: String) = look != GIFT || friends >= LOOK || Store["look"] == GIFT
    fun take(n: Int) { val id = Account.user?.id ?: return; val was = friends; if (n == was) return; Store[KEPT] = "$id/$n"
        if (was < LOOK && n >= LOOK) Toast.say("Three friends came by your link. The Marigold look is yours.") else if (was < WIRE && n >= WIRE) Toast.say("A friend came by your link. Your wire is golden now.") }
}
