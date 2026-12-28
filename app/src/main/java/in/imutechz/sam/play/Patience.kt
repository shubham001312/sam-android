package `in`.imutechz.sam.play

/**
 * What to do while a song gives no sound although the internet works. Only the decision, so it can be tested; [Player] carries it out.
 * Asking softly costs nothing. Loading again throws away what a slow connection already brought, so that is rare.
 */
internal object Patience {
    enum class Do { ASK, RELOAD, STOP }
    /** Seconds until the next look: short at first, then longer. */
    fun pause(tries: Int) = when (tries) { 0, 1 -> 4; 2 -> 6; 3 -> 8; else -> 12 }
    /** [before] and [now]: seconds without sound at the last look and at this one. [began]: the song was already heard. */
    fun decide(before: Int, now: Int, began: Boolean): Do {
        fun passed(s: Int) = before < s && now >= s
        return if (began) when { now >= 120 -> Do.STOP; passed(40) || passed(80) -> Do.RELOAD; else -> Do.ASK }
        else when { now >= 70 -> Do.STOP; passed(20) || passed(45) -> Do.RELOAD; else -> Do.ASK }
    }
}
