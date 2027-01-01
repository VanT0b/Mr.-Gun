package com.example.mrgunbot

import android.graphics.Bitmap

/**
 * Finds the restart control by its bright rounded-square frame.
 * Coordinates are normalized because the game is displayed in portrait mode.
 */
object RestartIconDetector {
    fun findCenter(bitmap: Bitmap): Pair<Int, Int>? {
        val w = bitmap.width
        val h = bitmap.height
        if (w < 200 || h < 400) return null

        // The restart button is the large middle control near 78% of screen height.
        val left = (w * 0.382f).toInt()
        val right = (w * 0.618f).toInt()
        val top = (h * 0.729f).toInt()
        val bottom = (h * 0.834f).toInt()
        val bandX = maxOf(2, (w * 0.012f).toInt())
        val bandY = maxOf(2, (h * 0.006f).toInt())

        fun isWhite(x: Int, y: Int): Boolean {
            val pixel = bitmap.getPixel(x.coerceIn(0, w - 1), y.coerceIn(0, h - 1))
            val r = (pixel shr 16) and 0xff
            val g = (pixel shr 8) and 0xff
            val b = pixel and 0xff
            return r > 215 && g > 215 && b > 215
        }

        fun countHorizontal(y: Int): Int {
            var count = 0
            for (x in left..right step 2) if (isWhite(x, y)) count++
            return count
        }

        fun countVertical(x: Int): Int {
            var count = 0
            for (y in top..bottom step 2) if (isWhite(x, y)) count++
            return count
        }

        // Require all four sides of the distinctive square frame, not just a white object.
        val topCount = (top until top + bandY).sumOf { countHorizontal(it) }
        val bottomCount = (bottom - bandY until bottom).sumOf { countHorizontal(it) }
        val leftCount = (left until left + bandX).sumOf { countVertical(it) }
        val rightCount = (right - bandX until right).sumOf { countVertical(it) }

        if (topCount < 45 || bottomCount < 45 || leftCount < 45 || rightCount < 45) {
            return null
        }
        return (w / 2) to ((h * 0.781f).toInt())
    }
}
