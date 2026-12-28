package `in`.imutechz.sam.play

import `in`.imutechz.sam.core.Item

/** Tells a music video from a plain song, and whether two results are the same song. Only names are compared here. */
internal object Clips {
    private val word = Regex("\\bvideo\\b|\\bteaser\\b|\\btrailer\\b|\\bpromo\\b", RegexOption.IGNORE_CASE)
    private val art = Regex("//i\\d?\\.ytimg\\.com/")
    /** The YouTube songs right after [at] that may follow by themselves: up to the first one that needs SAM's help. */
    fun coming(queue: List<Item>, at: Int, most: Int = 25, ready: (Item) -> Boolean): List<String> = queue.asSequence().drop(at + 1).take(most).takeWhile { it.isYt && it.id.length == 11 && !it.id.startsWith("apple-") && ready(it) }.map { it.id }.toList()
    val and = Regex(", | & ")
    fun isClip(s: Item) = s.v != 0 || word.containsMatchIn(s.title) || art.containsMatchIn(s.art)
    fun alike(x: Item, s: Item, bare: String) = bare.isNotEmpty() && (x.title.lowercase().trim() == bare || x.title.lowercase().contains(bare) && (s.d == 0.0 || x.d == 0.0 || kotlin.math.abs(x.d - s.d) < 60))
    /** "Tere Vaaste | Full Video | Zara Hatke": the name without what stands around it. */
    fun bare(s: Item): String { val t = s.title.replace(Regex("\\s*[(\\[].*?[)\\]]"), "").split(Regex("\\s*[|｜]\\s*"))[0].trim(); return t.replace(Regex("\\s*[-–:]?\\s*\\b(?:(?:full|official|lyrical?|music|hd|4k)\\s+)*(?:video|audio|song|lyrics?|teaser|trailer|promo)(?:\\s+song)?\\b\\s*$", RegexOption.IGNORE_CASE), "").trim().ifEmpty { t }.lowercase() }
}
