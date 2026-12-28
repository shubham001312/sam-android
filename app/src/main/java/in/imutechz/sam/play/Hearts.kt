package `in`.imutechz.sam.play

import `in`.imutechz.sam.core.Item
import `in`.imutechz.sam.core.Store
import `in`.imutechz.sam.music.Lists

/** Is this song liked? The long list of liked songs is read once after each change, not at every question. Safe to read in a composable. */
internal object Hearts {
    private var from: String? = null; private var keys = emptySet<String>()
    fun has(s: Item?): Boolean { val now = Store["likedSongs"]; if (now !== from) { from = now; keys = Lists.liked.mapTo(HashSet()) { it.key } }; return s != null && s.key in keys }
}
