package com.example.core

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.nio.charset.StandardCharsets

/**
 * Pure-Kotlin compact QR Code encoder (Versions 1..4, Byte mode, ECC Level L, Mask 0)
 * using GF(256) Reed-Solomon error correction so campus collection tokens and UPI QRs
 * render crisply with zero external networking or libraries.
 */
object QrCodeEncoder {
    private val EXP = IntArray(512)
    private val LOG = IntArray(256)

    init {
        var x = 1
        for (i in 0 until 255) {
            EXP[i] = x
            LOG[x] = i
            x = x shl 1
            if (x and 0x100 != 0) x = x xor 0x11d
        }
        for (i in 255 until 512) {
            EXP[i] = EXP[i - 255]
        }
    }

    private fun gfMul(a: Int, b: Int): Int =
        if (a == 0 || b == 0) 0 else EXP[LOG[a] + LOG[b]]

    private fun rsGeneratorPoly(degree: Int): IntArray {
        var poly = intArrayOf(1)
        for (i in 0 until degree) {
            val next = IntArray(poly.size + 1)
            val root = EXP[i]
            for (j in poly.indices) {
                next[j] = next[j] xor poly[j]
                next[j + 1] = next[j + 1] xor gfMul(poly[j], root)
            }
            poly = next
        }
        return poly
    }

    private fun rsRemainder(data: IntArray, ecLen: Int): IntArray {
        val gen = rsGeneratorPoly(ecLen)
        val buf = IntArray(data.size + ecLen)
        data.copyInto(buf)
        for (i in data.indices) {
            val factor = buf[i]
            if (factor != 0) {
                for (j in gen.indices) {
                    buf[i + j] = buf[i + j] xor gfMul(gen[j], factor)
                }
            }
        }
        return buf.copyOfRange(data.size, buf.size)
    }

    private data class VersionSpec(
        val version: Int,
        val size: Int,
        val dataCodewords: Int,
        val ecCodewords: Int,
        val alignCenters: IntArray,
    )

    private val SPECS = listOf(
        VersionSpec(1, 21, 19, 7, intArrayOf()),
        VersionSpec(2, 25, 34, 10, intArrayOf(6, 18)),
        VersionSpec(3, 29, 55, 15, intArrayOf(6, 22)),
        VersionSpec(4, 33, 80, 20, intArrayOf(6, 26)),
    )

    fun encode(content: String): Array<BooleanArray> {
        val bytes = content.toByteArray(StandardCharsets.UTF_8)
        val spec = SPECS.firstOrNull { bytes.size <= it.dataCodewords - 2 } ?: SPECS.last()
        val payload = if (bytes.size > spec.dataCodewords - 2) {
            bytes.copyOf(spec.dataCodewords - 2)
        } else bytes

        val bits = ArrayList<Int>(spec.dataCodewords * 8)
        fun pushBits(value: Int, count: Int) {
            for (i in count - 1 downTo 0) {
                bits.add((value ushr i) and 1)
            }
        }

        // Byte mode indicator (0100) + 8-bit length
        pushBits(0b0100, 4)
        pushBits(payload.size, 8)
        for (b in payload) pushBits(b.toInt() and 0xFF, 8)

        val maxBits = spec.dataCodewords * 8
        val terminator = minOf(4, maxBits - bits.size)
        pushBits(0, terminator)
        while (bits.size % 8 != 0) bits.add(0)

        val data = IntArray(spec.dataCodewords)
        var idx = 0
        var i = 0
        while (i < bits.size && idx < data.size) {
            var v = 0
            for (j in 0 until 8) {
                v = (v shl 1) or bits[i + j]
            }
            data[idx++] = v
            i += 8
        }
        val pad = intArrayOf(0xEC, 0x11)
        var p = 0
        while (idx < data.size) {
            data[idx++] = pad[p % 2]
            p++
        }

        val ec = rsRemainder(data, spec.ecCodewords)
        val stream = IntArray(data.size + ec.size)
        data.copyInto(stream)
        ec.copyInto(stream, data.size)

        val n = spec.size
        val modules = Array(n) { BooleanArray(n) }
        val reserved = Array(n) { BooleanArray(n) }

        fun setModule(r: Int, c: Int, dark: Boolean, reserve: Boolean = true) {
            if (r in 0 until n && c in 0 until n) {
                modules[r][c] = dark
                if (reserve) reserved[r][c] = true
            }
        }

        fun placeFinder(r0: Int, c0: Int) {
            for (dr in -1..7) {
                for (dc in -1..7) {
                    val r = r0 + dr
                    val c = c0 + dc
                    if (r !in 0 until n || c !in 0 until n) continue
                    val dark = dr in 0..6 && dc in 0..6 && (
                        dr == 0 || dr == 6 || dc == 0 || dc == 6 ||
                            (dr in 2..4 && dc in 2..4)
                        )
                    setModule(r, c, dark)
                }
            }
        }

        placeFinder(0, 0)
        placeFinder(0, n - 7)
        placeFinder(n - 7, 0)

        // Timing patterns
        for (t in 8 until n - 8) {
            val dark = t % 2 == 0
            setModule(6, t, dark)
            setModule(t, 6, dark)
        }

        // Alignment patterns
        for (ar in spec.alignCenters) {
            for (ac in spec.alignCenters) {
                if ((ar == 6 && ac == 6) ||
                    (ar == 6 && ac == n - 7) ||
                    (ar == n - 7 && ac == 6)
                ) continue
                for (dr in -2..2) {
                    for (dc in -2..2) {
                        val dark = maxOf(kotlin.math.abs(dr), kotlin.math.abs(dc)) != 1
                        setModule(ar + dr, ac + dc, dark)
                    }
                }
            }
        }

        // Reserve format info areas + dark module
        for (k in 0..8) {
            if (!reserved[8][k]) reserved[8][k] = true
            if (!reserved[k][8]) reserved[k][8] = true
        }
        for (k in n - 8 until n) {
            reserved[8][k] = true
            reserved[k][8] = true
        }
        setModule(n - 8, 8, true)

        // Place data bits (zigzag) with mask 0: (r + c) % 2 == 0
        val totalBits = stream.size * 8
        var bitPtr = 0
        var col = n - 1
        var upward = true
        while (col > 0) {
            if (col == 6) col--
            for (step in 0 until n) {
                val r = if (upward) n - 1 - step else step
                for (dc in 0..1) {
                    val c = col - dc
                    if (!reserved[r][c]) {
                        val rawBit = if (bitPtr < totalBits) {
                            (stream[bitPtr / 8] ushr (7 - (bitPtr % 8))) and 1
                        } else 0
                        bitPtr++
                        val masked = rawBit xor if ((r + c) % 2 == 0) 1 else 0
                        modules[r][c] = masked == 1
                    }
                }
            }
            col -= 2
            upward = !upward
        }

        // Format info for ECC Level L (01) + Mask 0 (000) => 0x77C4 (15 bits MSB-first)
        val formatBits = 0b111011111000100
        for (b in 0..14) {
            val dark = ((formatBits ushr (14 - b)) and 1) == 1
            // Top-left around finder
            when (b) {
                in 0..5 -> modules[8][b] = dark
                6 -> modules[8][7] = dark
                7 -> modules[8][8] = dark
                8 -> modules[7][8] = dark
                else -> modules[14 - b][8] = dark
            }
            // Bottom-left and top-right copies
            if (b < 7) {
                modules[n - 1 - b][8] = dark
            } else {
                modules[8][n - 15 + b] = dark
            }
        }

        return modules
    }
}

@Composable
fun QrCodeCardView(
    payload: String,
    contentDesc: String,
    modifier: Modifier = Modifier,
    size: Dp = 180.dp,
    foregroundColor: Color = Color(0xFF1A2B3C),
    backgroundColor: Color = Color.White,
) {
    val matrix = remember(payload) { QrCodeEncoder.encode(payload) }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(backgroundColor)
            .padding(12.dp)
            .semantics { contentDescription = contentDesc }
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val n = matrix.size
            val cellW = this.size.width / n
            val cellH = this.size.height / n
            for (r in 0 until n) {
                for (c in 0 until n) {
                    if (matrix[r][c]) {
                        drawRect(
                            color = foregroundColor,
                            topLeft = Offset(c * cellW, r * cellH),
                            size = Size(cellW + 0.5f, cellH + 0.5f)
                        )
                    }
                }
            }
        }
    }
}
