package com.example.beeswarmaimacro

import android.graphics.Bitmap
import android.graphics.Color

object ScreenFrameQuality {
    fun isLikelyBlack(luminanceSamples: IntArray): Boolean {
        if (luminanceSamples.isEmpty()) return false
        val darkSamples = luminanceSamples.count { it <= BLACK_PIXEL_THRESHOLD }
        return darkSamples * 100 >= luminanceSamples.size * MIN_DARK_PERCENT
    }

    fun sampleLuminance(bitmap: Bitmap): IntArray {
        val samples = IntArray(SAMPLE_GRID_SIZE * SAMPLE_GRID_SIZE)
        var index = 0
        for (row in 0 until SAMPLE_GRID_SIZE) {
            for (column in 0 until SAMPLE_GRID_SIZE) {
                val x = ((column + 0.5f) * bitmap.width / SAMPLE_GRID_SIZE)
                    .toInt()
                    .coerceIn(0, bitmap.width - 1)
                val y = ((row + 0.5f) * bitmap.height / SAMPLE_GRID_SIZE)
                    .toInt()
                    .coerceIn(0, bitmap.height - 1)
                val pixel = bitmap.getPixel(x, y)
                samples[index++] =
                    (Color.red(pixel) * 299 + Color.green(pixel) * 587 + Color.blue(pixel) * 114) / 1000
            }
        }
        return samples
    }

    private const val SAMPLE_GRID_SIZE = 8
    private const val BLACK_PIXEL_THRESHOLD = 14
    private const val MIN_DARK_PERCENT = 99
}
