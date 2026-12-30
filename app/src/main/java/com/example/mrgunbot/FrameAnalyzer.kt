package com.example.mrgunbot

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.max
import kotlin.math.min

data class TargetCandidate(val centerX: Int, val topY: Int, val bottomY: Int, val leftX: Int, val rightX: Int, val score: Float)
data class FrameAnalysis(val width: Int, val height: Int, val likelyGameScreen: Boolean, val candidates: List<TargetCandidate>, val note: String)

/** Experimental colour-region proposal only; it does not identify heads. */
object FrameAnalyzer {
    private data class Component(var minX: Int, var minY: Int, var maxX: Int, var maxY: Int, var count: Int) {
        fun add(x: Int, y: Int) { minX = min(minX, x); minY = min(minY, y); maxX = max(maxX, x); maxY = max(maxY, y); count++ }
    }

    fun inspect(bitmap: Bitmap): FrameAnalysis {
        val w = bitmap.width
        val h = bitmap.height
        if (w < 100 || h < 200) return FrameAnalysis(w, h, false, emptyList(), "Frame too small")
        if (w.toFloat() / h.toFloat() !in 0.35f..0.65f) return FrameAnalysis(w, h, false, emptyList(), "Not a portrait game frame")
        val step = 4
        val sw = w / step
        val sh = h / step
        val mask = BooleanArray(sw * sh)
        for (gy in (sh * 0.20f).toInt() until (sh * 0.88f).toInt()) {
            for (gx in 2 until sw - 2) {
                val c = bitmap.getPixel(gx * step, gy * step)
                val r = Color.red(c); val g = Color.green(c); val b = Color.blue(c)
                val hi = max(r, max(g, b))
                val vivid = hi - min(r, min(g, b)) > 65 && hi > 135
                val warm = r > 145 && r > g * 1.18 && g > b * 1.10
                val green = g > 145 && g > r * 1.20 && g > b * 1.08
                val pink = r > 145 && b > 105 && r > g * 1.15 && b > g * 1.08
                val cyan = g > 145 && b > 145 && g > r * 1.15
                if (vivid && (warm || green || pink || cyan)) mask[gy * sw + gx] = true
            }
        }
        val seen = BooleanArray(mask.size)
        val components = ArrayList<Component>()
        val queue = IntArray(mask.size)
        for (i in mask.indices) {
            if (!mask[i] || seen[i]) continue
            var head = 0; var tail = 0
            queue[tail++] = i; seen[i] = true
            val x0 = i % sw; val y0 = i / sw
            val comp = Component(x0, y0, x0, y0, 0)
            while (head < tail) {
                val p = queue[head++]; val x = p % sw; val y = p / sw
                comp.add(x, y)
                for (dy in -1..1) for (dx in -1..1) {
                    if (dx == 0 && dy == 0) continue
                    val nx = x + dx; val ny = y + dy
                    if (nx !in 0 until sw || ny !in 0 until sh) continue
                    val ni = ny * sw + nx
                    if (mask[ni] && !seen[ni]) { seen[ni] = true; queue[tail++] = ni }
                }
            }
            val bw = comp.maxX - comp.minX + 1
            val bh = comp.maxY - comp.minY + 1
            if (comp.count >= 5 && bw in 2..32 && bh in 2..38 && comp.count <= 500) components.add(comp)
        }
        val merged = ArrayList<Component>()
        for (c in components.sortedBy { it.minY }) {
            val match = merged.firstOrNull { m ->
                val xGap = max(0, max(m.minX - c.maxX, c.minX - m.maxX))
                val yGap = max(0, max(m.minY - c.maxY, c.minY - m.maxY))
                xGap <= 13 && yGap <= 16
            }
            if (match == null) merged.add(c) else {
                match.minX = min(match.minX, c.minX); match.maxX = max(match.maxX, c.maxX)
                match.minY = min(match.minY, c.minY); match.maxY = max(match.maxY, c.maxY)
                match.count += c.count
            }
        }
        val candidates = merged.mapNotNull { c ->
            val bw = c.maxX - c.minX + 1; val bh = c.maxY - c.minY + 1
            if (bw !in 5..55 || bh !in 6..65 || c.count < 12) return@mapNotNull null
            val ratio = bw.toFloat() / bh
            if (ratio !in 0.30f..2.8f) return@mapNotNull null
            val score = (c.count / 100f).coerceIn(0f, 1f) * (1f - kotlin.math.abs(1f - ratio).coerceAtMost(1f) * 0.25f)
            TargetCandidate((c.minX + c.maxX) * step / 2, c.minY * step, c.maxY * step, c.minX * step, c.maxX * step, score)
        }.sortedByDescending { it.score }.take(8)
        return FrameAnalysis(w, h, true, candidates, "Colour regions only; head positions unverified")
    }
}
