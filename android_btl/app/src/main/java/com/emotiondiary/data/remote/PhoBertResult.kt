package com.emotiondiary.data.remote

/**
 * PhoBertResult — kết quả JSON từ Python API /analyze (visolex/emotion-phobert-v1).
 *
 * Format JSON từ server:
 * {
 *   "emotion": "Sadness",
 *   "emotion_vi": "Buồn bã",
 *   "mood": "BUON",
 *   "score": -0.89,
 *   "confidence": 0.89,
 *   "all_emotions": [
 *     { "emotion": "Sadness", "emotion_vi": "Buồn bã", "score": 0.891234 },
 *     ...
 *   ],
 *   "input_text": "..."
 * }
 */
data class PhoBertResult(
    val emotion: String,          // Nhãn cảm xúc có confidence cao nhất (tiếng Anh)
    val emotion_vi: String,       // Nhãn cảm xúc (tiếng Việt)
    val mood: String,             // VUI | BUON | TUC_GIAN | SO_HAI | CANG_THANG | BINH_THUONG | KHAC
    val score: Float,             // Sentiment score [-1.0, 1.0]
    val confidence: Float,        // Xác suất của nhãn cao nhất [0.0, 1.0]
    val all_emotions: List<EmotionScore>,  // Tất cả 7 nhãn từ PhoBERT
    val input_text: String        // Văn bản gốc
)

/** Một nhãn cảm xúc kèm xác suất từ PhoBERT. */
data class EmotionScore(
    val emotion: String,     // Tên tiếng Anh
    val emotion_vi: String,  // Tên tiếng Việt
    val score: Float         // Xác suất 0.0 ~ 1.0
)
