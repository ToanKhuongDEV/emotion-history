package com.emotiondiary.utils

import android.content.res.ColorStateList
import android.graphics.Color
import android.widget.ProgressBar

/**
 * ScoreColorUtils — shared utility for coloring sentiment score progress bars.
 * Eliminates code duplication between DetailActivity and AIInsightActivity.
 */
object ScoreColorUtils {

    /**
     * Apply color tint to a ProgressBar based on the sentiment score value.
     *
     * Score ranges:
     *   < -0.3 → Red   (negative)
     *   > +0.3 → Green (positive)
     *   else   → Amber (neutral)
     *
     * @param progressBar the bar to tint
     * @param score       the sentiment score in range [-1.0, 1.0]
     */
    fun applyScoreBarColor(progressBar: ProgressBar, score: Float) {
        val color = when {
            score < -0.3f -> Color.parseColor("#EF5350")  // Red
            score > 0.3f  -> Color.parseColor("#66BB6A")  // Green
            else          -> Color.parseColor("#FFA726")  // Amber
        }
        progressBar.progressTintList = ColorStateList.valueOf(color)
    }
}
