package `in`.imutechz.sam.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import kotlin.math.abs
import kotlin.random.Random

class GifTest {
    /** Reads a GIF the way the format is described: every picture as it stands on the screen. */
    private fun read(b: ByteArray): List<IntArray> {
        var p = 0
        fun one() = b[p++].toInt() and 255
        fun two() = one() or (one() shl 8)
        fun skip() { while (true) { val n = one(); if (n == 0) return; p += n } }
        p = 6; val w = two(); val h = two(); p += 3; val table = IntArray(256) { (one() shl 16) or (one() shl 8) or one() }; val all = IntArray(w * h); val out = ArrayList<IntArray>(); var clear = -1
        while (true) when (val kind = one()) {
            0x3B -> return out
            0x21 -> if (one() == 0xF9) { one(); val flags = one(); two(); clear = if (flags and 1 == 1) one() else { one(); -1 }; one() } else skip()
            0x2C -> { val x0 = two(); val y0 = two(); val a = two(); val z = two(); one(); val low = one(); val data = ByteArrayOutputStream(); while (true) { val n = one(); if (n == 0) break; data.write(b, p, n); p += n }
                val px = unpack(data.toByteArray(), low); assertEquals(a * z, px.size); for (i in px.indices) if (px[i] != clear) all[(y0 + i / a) * w + x0 + i % a] = table[px[i]]; out += all.copyOf() }
            else -> error("a sign that doesn't belong here: $kind at $p") }
    }
    private fun unpack(d: ByteArray, low: Int): IntArray { val end = (1 shl low) + 1; var words = ArrayList<IntArray>(); var size = low + 1; var bit = 0; val out = ArrayList<Int>(); var last: IntArray? = null
        fun fresh() { words = ArrayList((0..end).map { intArrayOf(it) }); size = low + 1; last = null }; fresh()
        while (true) { var c = 0; for (k in 0 until size) { c = c or ((d[bit shr 3].toInt() shr (bit and 7) and 1) shl k); bit++ }
            if (c == end) return out.toIntArray(); if (c == end - 1) { fresh(); continue }
            val l = last; val word = if (c < words.size) words[c] else l!! + l[0]; assertTrue(c <= words.size); word.forEach { out += it }; if (l != null && words.size < 4096) words.add(l + word[0]); if (words.size == 1 shl size && size < 12) size++; last = word }
    }

    /** Every picture comes back as it was, also after the table of the packing was full many times. */
    @Test fun everyPictureComesBack() { val w = 211; val h = 173; val by = Random(4)
        val ground = IntArray(w * h) { val x = it % w; ((x * 255 / w) shl 16) or ((it / w * 255 / h) shl 8) or by.nextInt(256) }
        val l = List(6) { k -> ground.copyOf().also { p -> for (y in 20 + k * 9 until 60 + k * 9) for (x in 30 + k * 11 until 90 + k * 11) p[y * w + x] = 0xFFFFFF } } + listOf(ground, ground)
        val out = ByteArrayOutputStream(); val g = Gif(w, h, out, Gif.colours(l), 8); l.forEach { g.add(it) }; g.end(); val back = read(out.toByteArray()); assertEquals(l.size, back.size)
        var far = 0L; for (k in l.indices) for (i in l[k].indices) for (s in intArrayOf(0, 8, 16)) far += abs((l[k][i] shr s and 255) - (back[k][i] shr s and 255)); val mean = far.toDouble() / (l.size * w * h * 3); assertTrue("off by $mean", mean < 24)
        for (k in 0..5) { val p = back[k][(40 + k * 9) * w + 60 + k * 11]; assertTrue((p and 255) > 240 && (p shr 8 and 255) > 240) } }
    /** What stands still costs nearly nothing. */
    @Test fun onlyWhatMovesIsWritten() { val p = IntArray(480 * 600) { (it * 7919) and 0xFFFFFF }; val table = Gif.colours(listOf(p)); fun size(n: Int): Int { val o = ByteArrayOutputStream(); val g = Gif(480, 600, o, table, 8); repeat(n) { g.add(p) }; g.end(); return o.size() }; assertTrue(size(20) - size(1) < 20 * 40) }
}
