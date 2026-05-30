package com.emotiondiary.data.remote

import android.util.Log
import com.emotiondiary.BuildConfig
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

/**
 * GeminiService — nhận kết quả PhoBERT rồi gọi Gemini để sinh summary + advice.
 *
 * Flow:
 *   1. PhoBertService.analyze(text) → PhoBertResult (emotion, mood, score, confidence, all_emotions)
 *   2. GeminiService.generateAdvice(phoBertResult) → EmotionAiResponse (mood, score, summary, advice)
 *
 * Gemini chỉ sinh summary + advice tiếng Việt. Mood + score lấy trực tiếp từ PhoBERT
 * để đảm bảo consistency — tránh Gemini tự map mood sai.
 *
 * Multi-key + multi-model fallback:
 *   For each API key → try each model in order.
 *   On 429/503/404 → switch to next (model, then next key).
 *   On hard error (auth, parse) → fail immediately.
 *
 * Config in local.properties:
 *   GEMINI_API_KEYS=key1,key2,key3   (comma-separated, no spaces)
 */
class GeminiService {

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val gson = Gson()

    companion object {
        private const val TAG = "AI_PROVIDER"
        private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models"

        // Models tried in order per key — mạnh nhất trước
        private val MODEL_FALLBACK_LIST = listOf(
            "gemini-2.5-flash",       // 🥇 mạnh nhất — để trước
            "gemini-2.5-flash-lite",  // 🥈 nhẹ hơn, fallback
            "gemini-2.0-flash-lite",  // 🥉 cũ nhất, dự phòng cuối
        )

        private val VALID_MOODS = setOf("VUI", "BUON", "TUC_GIAN", "SO_HAI", "CANG_THANG", "BINH_THUONG", "KHAC")

        /** Parse comma-separated keys from BuildConfig, trim whitespace. */
        private fun parseApiKeys(): List<String> =
            BuildConfig.GEMINI_API_KEYS
                .split(",")
                .map { it.trim() }
                .filter { it.isNotBlank() }
    }

    /**
     * Sinh summary + advice từ Gemini dựa trên kết quả PhoBERT.
     *
     * Mood và score được lấy trực tiếp từ PhoBERT (không để Gemini tự quyết định).
     * Gemini chỉ tập trung viết nội dung tiếng Việt — summary và advice.
     *
     * @param phoBertResult kết quả từ PhoBertService.analyze()
     * @return EmotionAiResponse đầy đủ (mood + score từ PhoBERT, summary + advice từ Gemini)
     */
    suspend fun generateAdvice(phoBertResult: PhoBertResult): EmotionAiResponse =
        withContext(Dispatchers.IO) {
            val apiKeys = parseApiKeys()
            if (apiKeys.isEmpty()) {
                throw IllegalStateException(
                    "Chưa cấu hình API key. Thêm GEMINI_API_KEYS=key1,key2 vào local.properties"
                )
            }

            val prompt = buildPromptFromPhoBert(phoBertResult)
            val bodyJson = buildRequestBody(prompt)
            var lastError = "Tất cả API key và model đều thất bại"

            Log.i(TAG, "┌─────────────────────────────────────────")
            Log.i(TAG, "│ [Gemini] generateAdvice — ${apiKeys.size} key × ${MODEL_FALLBACK_LIST.size} model")
            Log.i(TAG, "└─────────────────────────────────────────")

            for ((keyIndex, apiKey) in apiKeys.withIndex()) {
                for (model in MODEL_FALLBACK_LIST) {
                    Log.d(TAG, "  [key ${keyIndex + 1}/${apiKeys.size}] Thử model: $model")
                    try {
                        val (summary, advice) = callModel(apiKey, model, bodyJson)
                        Log.i(TAG, "  ✅ THÀNH CÔNG — Gemini model xử lý: $model (key ${keyIndex + 1})")
                        // Mood + score lấy chắc chắn từ PhoBERT, Gemini chỉ cung cấp text
                        return@withContext EmotionAiResponse(
                            mood = phoBertResult.mood,
                            score = phoBertResult.score,
                            summary = summary,
                            advice = advice
                        )
                    } catch (e: TransientException) {
                        lastError = e.message ?: lastError
                        Log.w(TAG, "  ❌ [$model] thất bại: ${e.message}")
                        continue
                    }
                }
            }

            throw Exception(lastError)
        }

    /**
     * [Backward compat] Phân tích trực tiếp từ text thuần (không qua PhoBERT).
     * Dùng khi PhoBERT server không chạy được.
     */
    suspend fun analyzeEmotion(diaryText: String): EmotionAiResponse =
        withContext(Dispatchers.IO) {
            val apiKeys = parseApiKeys()
            if (apiKeys.isEmpty()) {
                throw IllegalStateException(
                    "Chưa cấu hình API key. Thêm GEMINI_API_KEYS=key1,key2 vào local.properties"
                )
            }

            val prompt = buildPromptFallback(diaryText)
            val bodyJson = buildRequestBody(prompt)
            var lastError = "Tất cả API key và model đều thất bại"

            Log.i(TAG, "┌─────────────────────────────────────────")
            Log.i(TAG, "│ [Gemini] analyzeEmotion — ${apiKeys.size} key × ${MODEL_FALLBACK_LIST.size} model")
            Log.i(TAG, "└─────────────────────────────────────────")

            for ((keyIndex, apiKey) in apiKeys.withIndex()) {
                for (model in MODEL_FALLBACK_LIST) {
                    Log.d(TAG, "  [key ${keyIndex + 1}/${apiKeys.size}] Thử model: $model")
                    try {
                        val result = callModelFull(apiKey, model, bodyJson)
                        Log.i(TAG, "  ✅ THÀNH CÔNG — Gemini model xử lý: $model (key ${keyIndex + 1})")
                        Log.i(TAG, "  🎭 Mood: ${result.mood} | Score: ${result.score}")
                        return@withContext result
                    } catch (e: TransientException) {
                        lastError = e.message ?: lastError
                        Log.w(TAG, "  ❌ [$model] thất bại: ${e.message}")
                        continue
                    }
                }
            }

            throw Exception(lastError)
        }

    /**
     * Gửi một prompt tự do và trả về text thuần.
     * Dùng làm fallback cho Weekly Summary khi OpenRouter thất bại.
     */
    suspend fun generatePlainText(prompt: String): String =
        withContext(Dispatchers.IO) {
            val apiKeys = parseApiKeys()
            if (apiKeys.isEmpty()) throw IllegalStateException("Chưa cấu hình GEMINI_API_KEYS")
            val bodyJson = buildRequestBody(prompt)

            Log.i(TAG, "┌─────────────────────────────────────────")
            Log.i(TAG, "│ [Gemini] generatePlainText — ${apiKeys.size} key × ${MODEL_FALLBACK_LIST.size} model")
            Log.i(TAG, "└─────────────────────────────────────────")

            for ((keyIndex, apiKey) in apiKeys.withIndex()) {
                for (model in MODEL_FALLBACK_LIST) {
                    Log.d(TAG, "  [key ${keyIndex + 1}/${apiKeys.size}] Thử model: $model")
                    try {
                        val url = "$BASE_URL/$model:generateContent?key=$apiKey"
                        val body = bodyJson.toRequestBody("application/json".toMediaType())
                        val request = Request.Builder().url(url).post(body).build()
                        val response = client.newCall(request).execute()
                        val responseBody = response.body?.string()
                        if (responseBody == null) {
                            Log.w(TAG, "  ❌ [$model] phản hồi rỗng, thử tiếp...")
                            continue
                        }
                        if (response.code in 200..299) {
                            val result = extractGeminiText(responseBody)
                            Log.i(TAG, "  ✅ THÀNH CÔNG — Gemini model xử lý: $model (key ${keyIndex + 1})")
                            Log.i(TAG, "  📝 Tóm tắt tuần: ${result.take(80)}...")
                            return@withContext result
                        } else {
                            Log.w(TAG, "  ❌ [$model] HTTP ${response.code}, thử tiếp...")
                            continue
                        }
                    } catch (e: Exception) {
                        Log.w(TAG, "  ❌ [$model] thất bại: ${e.message}")
                        continue
                    }
                }
            }
            Log.e(TAG, "  ⚠️ Tất cả Gemini key + model đều thất bại cho weekly summary")
            throw Exception("Tất cả Gemini key + model đều thất bại cho weekly summary")
        }

    // ─── Private helpers ──────────────────────────────────────────────────────

    /**
     * Build prompt giàu thông tin từ kết quả PhoBERT.
     * Gemini biết chính xác cảm xúc (và độ tin cậy) → sinh summary/advice sắc bén hơn.
     * Yêu cầu Gemini chỉ trả JSON {"summary": "...", "advice": "..."}.
     */
    private fun buildPromptFromPhoBert(r: PhoBertResult): String {
        // Top 3 cảm xúc theo độ tin cậy
        val top3 = r.all_emotions.take(3).joinToString(", ") {
            "${it.emotion_vi} (${(it.score * 100).toInt()}%)"
        }

        val moodVi = when (r.mood) {
            "VUI"         -> "Vui vẻ / Hạnh phúc"
            "BUON"        -> "Buồn bã / Chán nản"
            "TUC_GIAN"    -> "Tức giận / Khó chịu"
            "SO_HAI"      -> "Sợ hãi / Lo lắng"
            "CANG_THANG"  -> "Căng thẳng / Áp lực"
            "BINH_THUONG" -> "Bình thường / Trung tính"
            "KHAC"        -> "Cảm xúc hỗn hợp / Khó xác định"
            else          -> r.mood
        }

        return """
Bạn là trợ lý tâm lý đồng cảm, chuyên hỗ trợ người dùng qua nhật ký cảm xúc.

Mô hình AI đã phân tích nhật ký và cho kết quả:
- Cảm xúc chính: ${r.emotion_vi} (${r.emotion}) — độ tin cậy ${(r.confidence * 100).toInt()}%
- Tâm trạng: $moodVi
- Điểm cảm xúc: ${r.score} (thang từ -1.0 rất tiêu cực đến +1.0 rất tích cực)
- Top 3 cảm xúc phát hiện: $top3

Nội dung nhật ký người dùng:
"${r.input_text}"

Hãy viết ĐÚNG 2 trường theo JSON sau:
- "summary": tóm tắt tâm trạng người dùng (1-2 câu tiếng Việt, đồng cảm, không lặp lại nguyên văn)
- "advice": lời khuyên thực tế, tích cực, ngắn gọn (1-2 câu tiếng Việt)

Chỉ trả về JSON hợp lệ, KHÔNG giải thích, KHÔNG markdown, KHÔNG code block:
{"summary": "...", "advice": "..."}
        """.trimIndent()
    }

    /**
     * Fallback prompt khi không có PhoBERT — Gemini tự phân tích toàn bộ.
     */
    private fun buildPromptFallback(diaryText: String): String {
        return """
You are an emotion analysis assistant for a Vietnamese diary app.
Analyze the diary entry below and return ONLY a valid JSON object:

{
  "mood": "one of: VUI, BUON, TUC_GIAN, SO_HAI, CANG_THANG, BINH_THUONG, KHAC",
  "score": a float between -1.0 and 1.0,
  "summary": "brief Vietnamese summary (1-2 sentences)",
  "advice": "short supportive advice in Vietnamese (1-2 sentences)"
}

Mood rules (choose the BEST match):
- VUI:         Happy, joyful, excited, content
- BUON:        Sad, depressed, grieving, disappointed
- TUC_GIAN:    Angry, frustrated, annoyed, disgusted
- SO_HAI:      Fearful, anxious, worried, scared
- CANG_THANG:  Stressed, pressured, overloaded, deadline pressure, burned out
- BINH_THUONG: Neutral, mixed, surprised but calm
- KHAC:        Cannot clearly determine the emotion
- score MUST be a number between -1.0 and 1.0 (positive=good, negative=bad)
- summary and advice MUST be in Vietnamese
- Return ONLY the JSON object, no markdown, no explanation

Diary entry:
"$diaryText"
        """.trimIndent()
    }

    private fun buildRequestBody(prompt: String): String {
        val partObj = JsonObject().apply { addProperty("text", prompt) }
        val contentObj = JsonObject().apply {
            add("parts", gson.toJsonTree(listOf(partObj)))
        }
        val requestJson = JsonObject().apply {
            add("contents", gson.toJsonTree(listOf(contentObj)))
        }
        return gson.toJson(requestJson)
    }

    /**
     * Gọi Gemini và chỉ parse {summary, advice} — mood/score đã có từ PhoBERT.
     * @return Pair(summary, advice)
     * @throws TransientException nếu 429/503/404
     * @throws Exception nếu lỗi nghiêm trọng
     */
    private fun callModel(
        apiKey: String,
        model: String,
        bodyJson: String
    ): Pair<String, String> {
        val url = "$BASE_URL/$model:generateContent?key=$apiKey"
        val body = bodyJson.toRequestBody("application/json".toMediaType())
        val request = Request.Builder().url(url).post(body).build()

        val response = client.newCall(request).execute()
        val responseBody = response.body?.string()
            ?: throw Exception("Phản hồi rỗng từ Gemini (key=...${apiKey.takeLast(4)}, model=$model)")

        return when (response.code) {
            in 200..299 -> parseSummaryAdvice(responseBody)
            429, 503    -> throw TransientException(
                "Key ...${apiKey.takeLast(4)} + $model bị quá tải (${response.code}), thử tiếp..."
            )
            404         -> throw TransientException(
                "Model $model không tìm thấy với key ...${apiKey.takeLast(4)}, thử tiếp..."
            )
            401, 403    -> throw Exception(
                "API key ...${apiKey.takeLast(4)} không hợp lệ (${response.code})"
            )
            else        -> throw Exception(
                "Gemini API lỗi ${response.code} (key=...${apiKey.takeLast(4)}, model=$model): $responseBody"
            )
        }
    }

    /**
     * Gọi Gemini và parse toàn bộ {mood, score, summary, advice} — fallback mode.
     */
    private fun callModelFull(
        apiKey: String,
        model: String,
        bodyJson: String
    ): EmotionAiResponse {
        val url = "$BASE_URL/$model:generateContent?key=$apiKey"
        val body = bodyJson.toRequestBody("application/json".toMediaType())
        val request = Request.Builder().url(url).post(body).build()

        val response = client.newCall(request).execute()
        val responseBody = response.body?.string()
            ?: throw Exception("Phản hồi rỗng từ Gemini (key=...${apiKey.takeLast(4)}, model=$model)")

        return when (response.code) {
            in 200..299 -> parseFullResponse(responseBody)
            429, 503    -> throw TransientException(
                "Key ...${apiKey.takeLast(4)} + $model bị quá tải (${response.code}), thử tiếp..."
            )
            404         -> throw TransientException(
                "Model $model không tìm thấy với key ...${apiKey.takeLast(4)}, thử tiếp..."
            )
            401, 403    -> throw Exception(
                "API key ...${apiKey.takeLast(4)} không hợp lệ (${response.code})"
            )
            else        -> throw Exception(
                "Gemini API lỗi ${response.code} (key=...${apiKey.takeLast(4)}, model=$model): $responseBody"
            )
        }
    }

    /** Parse chỉ summary + advice từ JSON Gemini trả về. */
    private fun parseSummaryAdvice(responseBody: String): Pair<String, String> {
        val text = extractGeminiText(responseBody)
        val jsonText = extractJson(text)
        val parsed = JsonParser.parseString(jsonText).asJsonObject

        val summary = parsed.get("summary")?.asString?.trim() ?: "Cảm ơn bạn đã chia sẻ nhật ký hôm nay."
        val advice  = parsed.get("advice")?.asString?.trim()  ?: "Hãy tiếp tục viết nhật ký mỗi ngày để theo dõi cảm xúc của bạn."

        return Pair(summary, advice)
    }

    /** Parse toàn bộ fields từ Gemini (fallback mode). */
    private fun parseFullResponse(responseBody: String): EmotionAiResponse {
        val text = extractGeminiText(responseBody)
        val jsonText = extractJson(text)
        val parsed = JsonParser.parseString(jsonText).asJsonObject

        val mood    = parsed.get("mood")?.asString    ?: "BINH_THUONG"
        val score   = parsed.get("score")?.asFloat    ?: 0.0f
        val summary = parsed.get("summary")?.asString ?: "Không thể phân tích"
        val advice  = parsed.get("advice")?.asString  ?: "Hãy tiếp tục viết nhật ký"

        val validatedMood  = if (mood in VALID_MOODS) mood else "BINH_THUONG"
        val clampedScore   = score.coerceIn(-1.0f, 1.0f)

        return EmotionAiResponse(validatedMood, clampedScore, summary, advice)
    }

    /** Trích xuất text content từ Gemini REST response JSON. */
    private fun extractGeminiText(responseBody: String): String {
        val root       = JsonParser.parseString(responseBody).asJsonObject
        val candidates = root.getAsJsonArray("candidates")
            ?: throw Exception("Phản hồi từ Gemini không có candidates")
        val content    = candidates[0].asJsonObject.getAsJsonObject("content")
        val parts      = content.getAsJsonArray("parts")
        return parts[0].asJsonObject.get("text").asString
    }

    /**
     * Trích xuất JSON object đầu tiên từ chuỗi text.
     * Hỗ trợ cả bare JSON và markdown code blocks.
     */
    private fun extractJson(text: String): String {
        val trimmed = text.trim()
        val start   = trimmed.indexOf('{')
        val end     = trimmed.lastIndexOf('}')
        if (start != -1 && end != -1 && end > start) {
            return trimmed.substring(start, end + 1)
        }
        throw Exception("Không thể trích xuất JSON từ phản hồi Gemini: $text")
    }

    /** Thrown for transient failures (rate limit, overload, model not found) — triggers fallback. */
    private class TransientException(message: String) : Exception(message)
}
