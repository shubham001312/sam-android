package `in`.imutechz.sam.core

import java.io.OutputStream
import kotlin.math.sqrt

/**
 * Writes a moving picture that every chat app plays by itself (GIF). Only what changed since the picture before is written, so flat drawings stay small.
 * [colours]: 255 at most, see [Gif.colours]. [pause]: hundredths of a second for each picture. Not for the screen's thread.
 */
internal class Gif(private val w: Int, private val h: Int, private val out: OutputStream, private val colours: IntArray, private val pause: Int) {
    private val near = ShortArray(32768) { -1 }; private var before: ByteArray? = null
    private val keys = IntArray(8192); private val codes = ShortArray(8192); private val block = ByteArray(256); private var held = 0
    private fun two(v: Int) { out.write(v and 255); out.write(v shr 8 and 255) }
    init {
        out.write("GIF89a".toByteArray()); two(w); two(h); out.write(0xF7); out.write(0); out.write(0)
        for (k in 0..255) { val c = colours.getOrElse(k) { 0 }; out.write(c shr 16 and 255); out.write(c shr 8 and 255); out.write(c and 255) }
        out.write(byteArrayOf(0x21, 0xFF.toByte(), 11)); out.write("NETSCAPE2.0".toByteArray()); out.write(byteArrayOf(3, 1, 0, 0, 0))   // again and again
    }
    private fun index(c: Int): Byte { val b = bin(c); var k = near[b].toInt(); if (k < 0) { var best = Int.MAX_VALUE; val r = c shr 16 and 255; val g = c shr 8 and 255; val l = c and 255
        for (n in colours.indices) { val x = colours[n]; val dr = (x shr 16 and 255) - r; val dg = (x shr 8 and 255) - g; val db = (x and 255) - l; val d = 3 * dr * dr + 4 * dg * dg + 2 * db * db; if (d < best) { best = d; k = n } }; near[b] = k.toShort() }; return k.toByte() }
    fun add(px: IntArray) {
        val now = ByteArray(w * h) { index(px[it]) }; val old = before; var x0 = 0; var y0 = 0; var x1 = w - 1; var y1 = h - 1
        if (old != null) { x0 = w; y0 = h; x1 = -1; y1 = -1; for (y in 0 until h) for (x in 0 until w) if (now[y * w + x] != old[y * w + x]) { if (x < x0) x0 = x; if (x > x1) x1 = x; if (y < y0) y0 = y; if (y > y1) y1 = y }; if (x1 < 0) { x0 = 0; y0 = 0; x1 = 0; y1 = 0 } }
        val a = x1 - x0 + 1; val b = y1 - y0 + 1; val part = ByteArray(a * b); for (y in 0 until b) for (x in 0 until a) { val at = (y + y0) * w + x + x0; part[y * a + x] = if (old != null && now[at] == old[at]) CLEAR else now[at] }
        out.write(byteArrayOf(0x21, 0xF9.toByte(), 4, 5)); two(pause); out.write(byteArrayOf(CLEAR, 0)); out.write(0x2C); two(x0); two(y0); two(a); two(b); out.write(0); pack(part); before = now
    }
    fun end() { out.write(0x3B) }
    private fun byte(v: Int) { block[++held] = v.toByte(); if (held == 255) flush() }
    private fun flush() { if (held > 0) { block[0] = held.toByte(); out.write(block, 0, held + 1); held = 0 } }
    /** The packing every GIF uses (LZW). */
    private fun pack(px: ByteArray) {
        out.write(8); var size = 9; var next = 258; var buf = 0; var bits = 0
        fun put(code: Int) { buf = buf or (code shl bits); bits += size; while (bits >= 8) { byte(buf and 255); buf = buf ushr 8; bits -= 8 } }
        keys.fill(-1); put(256); var cur = px[0].toInt() and 255
        for (i in 1 until px.size) { val k = px[i].toInt() and 255; val key = cur shl 8 or k; var at = key * -0x61c88647 ushr 19
            while (true) { val q = keys[at]
                if (q == key) { cur = codes[at].toInt(); break }
                if (q == -1) { put(cur); if (next < 4096) { keys[at] = key; codes[at] = next.toShort(); if (next == 1 shl size && size < 12) size++; next++ } else { put(256); keys.fill(-1); next = 258; size = 9 }; cur = k; break }
                at = at + 1 and 8191 } }
        put(cur); put(257); if (bits > 0) byte(buf and 255); flush(); out.write(0)
    }

    companion object {
        /** The place in the table that means "as before". */
        private const val CLEAR: Byte = -1
        private fun bin(c: Int) = (c shr 9 and 0x7C00) or (c shr 6 and 0x3E0) or (c shr 3 and 0x1F)
        /** The 255 colours that serve these pictures best: the crowd of colours is cut in two again and again where it is widest. */
        fun colours(pictures: List<IntArray>): IntArray {
            val n = IntArray(32768); val sum = Array(3) { LongArray(32768) }
            for (p in pictures) for (c in p) { val b = bin(c); n[b]++; sum[0][b] += (c shr 16 and 255).toLong(); sum[1][b] += (c shr 8 and 255).toLong(); sum[2][b] += (c and 255).toLong() }
            fun mean(b: Int, k: Int) = (sum[k][b] / n[b]).toInt()
            class Box(val l: List<Int>) { val many = l.sumOf { n[it].toLong() }; val axis: Int; val wide: Int; init { val r = (0..2).map { k -> l.maxOf { mean(it, k) } - l.minOf { mean(it, k) } }; axis = r.indices.maxBy { r[it] }; wide = r[axis] }; val need = if (l.size < 2) 0.0 else wide * sqrt(many.toDouble()) }
            val boxes = ArrayList<Box>().apply { add(Box(n.indices.filter { n[it] > 0 })) }
            while (boxes.size < 255) { val b = boxes.maxBy { it.need }; if (b.need <= 0) break; val s = b.l.sortedBy { mean(it, b.axis) }; var left = 0L; var cut = 1; for (k in 0 until s.size - 1) { left += n[s[k]]; cut = k + 1; if (left * 2 >= b.many) break }; boxes -= b; boxes += Box(s.subList(0, cut)); boxes += Box(s.subList(cut, s.size)) }
            return IntArray(boxes.size) { k -> val b = boxes[k]; val of = { a: Int -> (b.l.sumOf { sum[a][it] } / b.many).toInt() }; (of(0) shl 16) or (of(1) shl 8) or of(2) }
        }
    }
}
