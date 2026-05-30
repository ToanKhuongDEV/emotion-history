package com.emotiondiary.data.remote

/**
 * EmotionAiResponse — parsed result from Gemini emotion analysis.
 * Fields map directly to DiaryEntry AI columns.
 */
data class EmotionAiResponse(
    val mood: String,           // VUI, BUON, TUC_GIAN, SO_HAI, CANG_THANG, BINH_THUONG, KHAC
    val score: Float,           // -1.0 to 1.0
    val summary: String,        // Vietnamese summary
    val advice: String          // Vietnamese advice
)
