package com.emotiondiary.utils

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.widget.TextView

/**
 * MoodColorUtils — shared utility for applying mood chip colors.
 *
 * v2: Night-aware palette. Each mood has both a light and a dark variant.
 *  - Light: pastel bg + dark fg (high contrast on white/light surface)
 *  - Dark:  deeper tonal bg + lighter fg (high contrast on dark surface)
 *
 * Usage: always call getMoodDisplay(mood, context) when Context is available.
 */
object MoodColorUtils {

    data class MoodDisplay(
        val label: String,
        val bgHex: String,
        val fgHex: String,
        val emoji: String
    )

    // ──────────────────────────────────────────────────────────
    // Light-mode palette (pastel bg, dark fg)
    // ──────────────────────────────────────────────────────────
    private fun lightDisplay(mood: String?): MoodDisplay = when (mood) {
        "VUI"         -> MoodDisplay("Vui",            "#FFE7A8", "#604200", "😊")
        "BUON"        -> MoodDisplay("Buồn",           "#D7E2EC", "#394B59", "😢")
        "CANG_THANG"  -> MoodDisplay("Căng thẳng",    "#DDE0FF", "#27285F", "😰")
        "BINH_THUONG" -> MoodDisplay("Bình thường",    "#B9E9DF", "#063B36", "😐")
        "TUC_GIAN"    -> MoodDisplay("Tức giận",       "#FFD9C9", "#5C2414", "😠")
        "SO_HAI"      -> MoodDisplay("Sợ hãi",         "#E7DCFF", "#39206D", "😨")
        "KHAC"        -> MoodDisplay("Khác",            "#F2E6B9", "#594712", "😶")
        else          -> MoodDisplay("Chưa phân tích", "#EAF4EF", "#203431", "📔")
    }

    // ──────────────────────────────────────────────────────────
    // Dark-mode palette (deeper bg, bright fg — WCAG AA contrast)
    // ──────────────────────────────────────────────────────────
    private fun darkDisplay(mood: String?): MoodDisplay = when (mood) {
        "VUI"         -> MoodDisplay("Vui",            "#604500", "#FFE7A8", "😊")
        "BUON"        -> MoodDisplay("Buồn",           "#273D4B", "#B9D0DF", "😢")
        "CANG_THANG"  -> MoodDisplay("Căng thẳng",    "#42428A", "#E4E6FF", "😰")
        "BINH_THUONG" -> MoodDisplay("Bình thường",    "#155B55", "#C7F4EC", "😐")
        "TUC_GIAN"    -> MoodDisplay("Tức giận",       "#7C3823", "#FFD9C9", "😠")
        "SO_HAI"      -> MoodDisplay("Sợ hãi",         "#44307A", "#E7DCFF", "😨")
        "KHAC"        -> MoodDisplay("Khác",            "#4D3E11", "#F2E6B9", "😶")
        else          -> MoodDisplay("Chưa phân tích", "#1A2925", "#A9BDB7", "📔")
    }

    /**
     * Returns mood display data for the current theme (day/night).
     * Prefer this overload whenever a Context is available.
     */
    fun getMoodDisplay(mood: String?, context: Context): MoodDisplay {
        val isNight = (context.resources.configuration.uiMode and
                Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        return if (isNight) darkDisplay(mood) else lightDisplay(mood)
    }

    /**
     * Legacy overload — returns light-mode palette.
     * Only used where no Context is available (should be rare).
     */
    fun getMoodDisplay(mood: String?): MoodDisplay = lightDisplay(mood)

    /**
     * Applies a pill-shaped tonal background and text color to a TextView chip.
     * Automatically selects the correct palette based on current night mode.
     */
    fun applyMoodChip(chip: TextView, mood: String?, context: Context) {
        val display = getMoodDisplay(mood, context)
        chip.text = display.label
        chip.setTextColor(Color.parseColor(display.fgHex))
        val density = context.resources.displayMetrics.density
        val drawable = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 999f * density
            setColor(Color.parseColor(display.bgHex))
        }
        chip.background = drawable
        val hPad = (10 * density).toInt()
        val vPad = (3 * density).toInt()
        chip.setPaddingRelative(hPad, vPad, hPad, vPad)
    }

    /** Returns the emoji for a given mood. */
    fun moodEmoji(mood: String?): String = lightDisplay(mood).emoji

    /** Returns (emoji, label) pair — emoji is theme-neutral. */
    fun moodEmojiAndLabel(mood: String?): Pair<String, String> {
        val display = lightDisplay(mood)
        return Pair(display.emoji, display.label)
    }
}
