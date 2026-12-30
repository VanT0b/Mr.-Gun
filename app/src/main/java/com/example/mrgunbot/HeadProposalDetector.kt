package com.example.mrgunbot

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.max
import kotlin.math.min

/**
 * Finds white, roughly rectangular head-like regions in Mr Gun frames.
 * This is a proposal generator, not a validated enemy/head classifier.
 * It deliberately does not trigger any input.
 */
object HeadProposalDetector {
    data class Proposal(
        val centerX: Int,
        val centerY: Int,
        val left: Int,
        val top: Int,
        val right: Int,
        val bottom: Int,
        val width: Int,
        val height: Int,
        val torsoEvidence: Int,
        val score: Float
    )

    data class Result(
        val proposals: List<Proposal>,
        val note: String
    )

    private data class Component(
        var minX: Int, var minY: Int, var maxX: Int, var maxY: Int,
        var pixels: Int = 0
    ) {
        fun add(x: Int, y: Int) {
            minX = min(minX, x); minY = min(minY, y)
            maxX = max(maxX, x); maxY = max(maxY, y)
            pixels++
        }
    }

    fun inspect(bitmap: Bitmap): Result {
        val w = bitmap.width
        val h = bitmap.height
        if (w < 200 || h < 400) return Result(emptyList(), "Frame too small")
        val step = 2
        val sw = w / step
        val sh = h / step
        val mask = BooleanArray(sw * sh)

        // Ignore the top HUD and bottom controls; head candidates are expected in the playfield.
        val yStart = (sh * 0.16f).toInt()
        val yEnd = (sh * 0.88f).toInt()
        for (y in yStart until yEnd) {
            for (x in 2 until sw - 2) {
                val c = bitmap.getPixel(x * step, y * step)
                val r = Color.red(c); val g = Color.green(c); val b = Color.blue(c)
                // Near-white neutral pixels; tolerate mild compression and lighting variation.
                if (r >= 205 && g >= 205 && b >= 205 &&
                    max(r, max(g, b)) - min(r, min(g, b)) <= 32) {
                    mask[y * sw + x] = true
                }
            }
        }

        val seen = BooleanArray(mask.size)
        val queue = IntArray(mask.size)
        val proposals = ArrayList<Proposal>()
        for (start in mask.indices) {
            if (!mask[start] || seen[start]) continue
            var head = 0; var tail = 0
            queue[tail++] = start
            seen[start] = true
            val sx = start % sw; val sy = start / sw
            val c = Component(sx, sy, sx, sy)
            while (head < tail) {
                val p = queue[head++]
                val x = p % sw; val y = p / sw
                c.add(x, y)
                for (dy in -1..1) for (dx in -1..1) {
                    if (dx == 0 && dy == 0) continue
                    val nx = x + dx; val ny = y + dy
                    if (nx !in 0 until sw || ny !in yStart until yEnd) continue
                    val ni = ny * sw + nx
                    if (mask[ni] && !seen[ni]) {
                        seen[ni] = true
                        queue[tail++] = ni
                    }
                }
            }

            val bw = c.maxX - c.minX + 1
            val bh = c.maxY - c.minY + 1
            val ratio = bw.toFloat() / bh.toFloat()
            val minPixels = 14
            // Reject tiny specks, long text strokes, and very elongated white objects.
            if (c.pixels < minPixels || bw !in 7..64 || bh !in 6..48 || ratio !in 0.45f..2.5f) continue

            val left = c.minX * step
            val top = c.minY * step
            val right = min(w - 1, (c.maxX + 1) * step - 1)
            val bottom = min(h - 1, (c.maxY + 1) * step - 1)
            val cx = (left + right) / 2
            val cy = (top + bottom) / 2

            // Count non-background, non-white pixels immediately below the candidate.
            // This is only supporting evidence that a body may be attached below it.
            var torsoEvidence = 0
            val roiTop = min(h - 1, bottom + 2)
            val roiBottom = min(h - 1, bottom + max(24, bh * step * 3))
            val halfWidth = max(8, bw * step)
            val x0 = max(0, cx - halfWidth)
            val x1 = min(w - 1, cx + halfWidth)
            for (yy in roiTop..roiBottom step 3) {
                for (xx in x0..x1 step 3) {
                    val px = bitmap.getPixel(xx, yy)
                    val pr = Color.red(px); val pg = Color.green(px); val pb = Color.blue(px)
                    if (min(pr, min(pg, pb)) < 185 && max(pr, max(pg, pb)) - min(pr, min(pg, pb)) > 22) {
                        torsoEvidence++
                    }
                }
            }
            val shapeScore = 1f - min(1f, kotlin.math.abs(1.35f - ratio) / 1.35f)
            val evidenceScore = (torsoEvidence / 45f).coerceIn(0f, 1f)
            val score = 0.65f * shapeScore + 0.35f * evidenceScore
            proposals.add(Proposal(cx, cy, left, top, right, bottom, right - left + 1,
                bottom - top + 1, torsoEvidence, score))
        }

        return Result(
            proposals.sortedByDescending { it.score }.take(12),
            "White head-like regions only; enemy type and alive/dead state are not validated"
        )
    }
}
