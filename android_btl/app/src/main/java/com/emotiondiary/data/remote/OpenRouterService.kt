package com.emotiondiary.data.remote

import android.util.Log
import com.emotiondiary.BuildConfig
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * OpenRouterService — gọi OpenRouter (ưu tiên) với các free model, fallback sang Gemini.
 *
 * Chiến lược gọi model (2 phase để tối ưu thời gian):
 *   Phase 1 — RACE: gửi song song top [RACE_SIZE] model, lấy kết quả đầu tiên thành công,
 *             cancel các call còn lại. Dùng raceClient (timeout ngắn để fail-fast).
 *   Phase 2 — SEQUENTIAL: nếu cả race group đều thất bại, thử tuần tự các model còn lại.
 *   Phase 3 — FALLBACK: nếu tất cả OpenRouter thất bại → Gemini.
 *
 * Config trong local.properties:
 *   OPENROUTER_API_KEY=sk-or-v1-...
 *   GEMINI_API_KEYS=key1,key2      (dùng làm fallback)
 */
class OpenRouterService {

    /** Client cho race phase — timeout ngắn để fail-fast, không chờ model chậm. */
    private val raceClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .build()

    /** Client cho sequential fallback — timeout dài hơn cho các model ít phổ biến. */
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    private val gson = Gson()

    // GeminiService dùng làm fallback cuối cùng
    private val geminiService = GeminiService()

    companion object {
        private const val TAG = "AI_PROVIDER"
        private const val OPENROUTER_BASE_URL = "https://openrouter.ai/api/v1/chat/completions"

        /** Số model race song song ở phase 1. */
        private const val RACE_SIZE = 3

        /**
         * Danh sách free model thử theo thứ tự (xác minh sống tháng 4/2026).
         * Top [RACE_SIZE] được race song song; phần còn lại thử tuần tự làm fallback.
         */
        private val FREE_MODELS = listOf(
            // 🥇 TIER 1 — Race group: gửi song song, lấy ai trả lời trước
            "google/gemma-4-31b-it:free",                    // tiếng Việt tốt, ổn định
            "meta-llama/llama-3.3-70b-instruct:free",        // ổn định lâu dài
            "nvidia/nemotron-3-nano-30b-a3b:free",           // 30B, nhanh hơn 120B

            // 🥈 TIER 2 — Sequential fallback nếu race group thất bại
            "nvidia/nemotron-3-super-120b-a12b:free",        // 120B reasoning, chậm hơn
            "qwen/qwen3-coder:free",                         // hay kèm <think> dài
            "qwen/qwen3-next-80b-a3b-instruct:free",         // hay kèm <think> dài
            "google/gemma-4-26b-a4b-it:free",
            "minimax/minimax-m2.5:free",
            "nvidia/nemotron-nano-9b-v2:free",
            "nvidia/nemotron-nano-12b-v2-vl:free",
            "z-ai/glm-4.5-air:free",
            "arcee-ai/trinity-large-preview:free",
            "openrouter/elephant-alpha",
        )

        private val VALID_MOODS = setOf("VUI", "BUON", "TUC_GIAN", "SO_HAI", "CANG_THANG", "BINH_THUONG", "KHAC")
    }

    // ─── Public API ───────────────────────────────────────────────────────────

    /**
     * Gửi một prompt tự do và trả về text thuần (dùng cho Weekly Summary).
     * Thử OpenRouter free models trước (race → sequential), fallback sang Gemini.
     */
    suspend fun analyzeWeekly(prompt: String): String =
        withContext(Dispatchers.IO) {
            val apiKey = BuildConfig.OPENROUTER_API_KEY.trim()
            if (apiKey.isNotBlank()) {
                Log.i(TAG, "┌─────────────────────────────────────────")
                Log.i(TAG, "│ [OpenRouter] analyzeWeekly — ⚡ race top $RACE_SIZE, fallback ${FREE_MODELS.size - RACE_SIZE} model")
                Log.i(TAG, "└─────────────────────────────────────────")

                // Phase 1: race
                val raceResult = raceFirstSuccess(FREE_MODELS.take(RACE_SIZE)) { model ->
                    Log.d(TAG, "  [race] 🚀 $model")
                    val bodyJson = buildOpenRouterBody(model, prompt, maxTokens = 800)
                    val result = executeOpenRouterCall(raceClient, apiKey, model, bodyJson)
                    val text = stripMarkdown(extractOpenRouterText(result, model))
                    Log.i(TAG, "  🏆 Race winner: $model | preview: ${text.take(60)}...")
                    text
                }
                if (raceResult != null) return@withContext raceResult

                // Phase 2: sequential fallback
                Log.w(TAG, "  ⚠️ Race group thất bại → sequential fallback")
                for ((index, model) in FREE_MODELS.drop(RACE_SIZE).withIndex()) {
                    Log.d(TAG, "  [fallback ${index + 1}/${FREE_MODELS.size - RACE_SIZE}] $model")
                    try {
                        val bodyJson = buildOpenRouterBody(model, prompt, maxTokens = 800)
                        val responseBody = executeOpenRouterCall(client, apiKey, model, bodyJson)
                        val result = stripMarkdown(extractOpenRouterText(responseBody, model))
                        Log.i(TAG, "  ✅ THÀNH CÔNG — $model")
                        return@withContext result
                    } catch (e: TransientException) {
                        Log.w(TAG, "  ❌ [$model] ${e.message}")
                        continue
                    }
                }
                Log.w(TAG, "  ⚠️ Tất cả OpenRouter model thất bại → fallback Gemini")
            } else {
                Log.w(TAG, "[OpenRouter] ❌ API key trống → fallback Gemini ngay")
            }
            Log.i(TAG, "[Gemini] 🔄 Fallback sang Gemini (analyzeWeekly)...")
            return@withContext stripMarkdown(geminiService.generatePlainText(prompt))
        }

    /**
     * Sinh summary + advice từ kết quả PhoBERT.
     * OpenRouter được thử trước (race → sequential), Gemini là fallback cuối.
     */
    suspend fun generateAdvice(phoBertResult: PhoBertResult): EmotionAiResponse =
        withContext(Dispatchers.IO) {
            val apiKey = BuildConfig.OPENROUTER_API_KEY.trim()
            if (apiKey.isNotBlank()) {
                Log.i(TAG, "┌─────────────────────────────────────────")
                Log.i(TAG, "│ [OpenRouter] generateAdvice — ⚡ race top $RACE_SIZE, fallback ${FREE_MODELS.size - RACE_SIZE} model")
                Log.i(TAG, "└─────────────────────────────────────────")
                val prompt = buildPromptFromPhoBert(phoBertResult)

                // Phase 1: race
                val raceResult = raceFirstSuccess(FREE_MODELS.take(RACE_SIZE)) { model ->
                    Log.d(TAG, "  [race] 🚀 $model")
                    val (summary, advice) = callOpenRouterSummaryAdvice(raceClient, apiKey, model, prompt)
                    Log.i(TAG, "  🏆 Race winner: $model")
                    EmotionAiResponse(phoBertResult.mood, phoBertResult.score, summary, advice)
                }
                if (raceResult != null) return@withContext raceResult

                // Phase 2: sequential fallback
                Log.w(TAG, "  ⚠️ Race group thất bại → sequential fallback")
                for ((index, model) in FREE_MODELS.drop(RACE_SIZE).withIndex()) {
                    Log.d(TAG, "  [fallback ${index + 1}/${FREE_MODELS.size - RACE_SIZE}] $model")
                    try {
                        val (summary, advice) = callOpenRouterSummaryAdvice(client, apiKey, model, prompt)
                        Log.i(TAG, "  ✅ THÀNH CÔNG — $model")
                        return@withContext EmotionAiResponse(phoBertResult.mood, phoBertResult.score, summary, advice)
                    } catch (e: TransientException) {
                        Log.w(TAG, "  ❌ [$model] ${e.message}")
                        continue
                    }
                }
                Log.w(TAG, "  ⚠️ Tất cả OpenRouter model thất bại → fallback Gemini")
            } else {
                Log.w(TAG, "[OpenRouter] ❌ API key trống → fallback Gemini ngay")
            }
            Log.i(TAG, "[Gemini] 🔄 Fallback sang Gemini (generateAdvice)...")
            return@withContext geminiService.generateAdvice(phoBertResult)
        }

    /**
     * Phân tích trực tiếp từ text thuần (không qua PhoBERT).
     * OpenRouter được thử trước (race → sequential), Gemini là fallback cuối.
     */
    suspend fun analyzeEmotion(diaryText: String): EmotionAiResponse =
        withContext(Dispatchers.IO) {
            val apiKey = BuildConfig.OPENROUTER_API_KEY.trim()
            if (apiKey.isNotBlank()) {
                Log.i(TAG, "┌─────────────────────────────────────────")
                Log.i(TAG, "│ [OpenRouter] analyzeEmotion — ⚡ race top $RACE_SIZE, fallback ${FREE_MODELS.size - RACE_SIZE} model")
                Log.i(TAG, "└─────────────────────────────────────────")
                val prompt = buildPromptFallback(diaryText)

                // Phase 1: race
                val raceResult = raceFirstSuccess(FREE_MODELS.take(RACE_SIZE)) { model ->
                    Log.d(TAG, "  [race] 🚀 $model")
                    val result = callOpenRouterFull(raceClient, apiKey, model, prompt)
                    Log.i(TAG, "  🏆 Race winner: $model | mood: ${result.mood} score: ${result.score}")
                    result
                }
                if (raceResult != null) return@withContext raceResult

                // Phase 2: sequential fallback
                Log.w(TAG, "  ⚠️ Race group thất bại → sequential fallback")
                for ((index, model) in FREE_MODELS.drop(RACE_SIZE).withIndex()) {
                    Log.d(TAG, "  [fallback ${index + 1}/${FREE_MODELS.size - RACE_SIZE}] $model")
                    try {
                        val result = callOpenRouterFull(client, apiKey, model, prompt)
                        Log.i(TAG, "  ✅ THÀNH CÔNG — $model | mood: ${result.mood}")
                        return@withContext result
                    } catch (e: TransientException) {
                        Log.w(TAG, "  ❌ [$model] ${e.message}")
                        continue
                    }
                }
                Log.w(TAG, "  ⚠️ Tất cả OpenRouter model thất bại → fallback Gemini")
            } else {
                Log.w(TAG, "[OpenRouter] ❌ API key trống → fallback Gemini ngay")
            }
            Log.i(TAG, "[Gemini] 🔄 Fallback sang Gemini (analyzeEmotion)...")
            return@withContext geminiService.analyzeEmotion(diaryText)
        }

    // ─── Race helper ──────────────────────────────────────────────────────────

    /**
     * Chạy [tasks] song song, trả về kết quả của task thành công đầu tiên.
     * Các task còn lại bị cancel ngay khi có winner.
     * Trả về null nếu tất cả đều thất bại.
     */
    private suspend fun <T : Any> raceFirstSuccess(
        models: List<String>,
        task: suspend (String) -> T
    ): T? = supervisorScope {
        val winner = CompletableDeferred<T?>()
        val failCount = AtomicInteger(0)
        val total = models.size

        models.forEach { model ->
            launch(Dispatchers.IO) {
                try {
                    val result = task(model)
                    winner.complete(result)       // first success wins
                } catch (e: Exception) {
                    if (failCount.incrementAndGet() == total) {
                        winner.complete(null)     // all failed
                    }
                }
            }
        }

        val result = winner.await()
        coroutineContext.cancelChildren()         // cancel remaining calls
        result
    }

    // ─── Private call helpers ─────────────────────────────────────────────────

    /**
     * Thực thi HTTP call tới OpenRouter, trả về response body string.
     * Ném TransientException cho các lỗi có thể retry, Exception cho lỗi nghiêm trọng.
     */
    private fun executeOpenRouterCall(
        httpClient: OkHttpClient,
        apiKey: String,
        model: String,
        bodyJson: String
    ): String {
        val body = bodyJson.toRequestBody("application/json".toMediaType())
        val request = Request.Builder()
            .url(OPENROUTER_BASE_URL)
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("HTTP-Referer", "https://github.com/emotiondiary")
            .addHeader("X-Title", "EmotionDiary")
            .post(body)
            .build()

        val response = httpClient.newCall(request).execute()
        val responseBody = response.body?.string()
            ?: throw TransientException("Phản hồi rỗng (model=$model)")

        return when (response.code) {
            in 200..299 -> responseBody
            400         -> throw TransientException("$model không hợp lệ (400)")
            402         -> throw TransientException("$model yêu cầu tín dụng (402)")
            404         -> throw TransientException("$model không tìm thấy (404)")
            429, 503    -> throw TransientException("$model quá tải (${response.code})")
            401, 403    -> throw Exception("API key không hợp lệ (${response.code})")
            else        -> throw TransientException("$model lỗi HTTP ${response.code}")
        }
    }

    /** Gọi OpenRouter → parse Pair(summary, advice). */
    private fun callOpenRouterSummaryAdvice(
        httpClient: OkHttpClient,
        apiKey: String,
        model: String,
        prompt: String
    ): Pair<String, String> {
        val bodyJson = buildOpenRouterBody(model, prompt)
        val responseBody = executeOpenRouterCall(httpClient, apiKey, model, bodyJson)
        return parseSummaryAdvice(responseBody, model)
    }

    /** Gọi OpenRouter → parse EmotionAiResponse đầy đủ. */
    private fun callOpenRouterFull(
        httpClient: OkHttpClient,
        apiKey: String,
        model: String,
        prompt: String
    ): EmotionAiResponse {
        val bodyJson = buildOpenRouterBody(model, prompt)
        val responseBody = executeOpenRouterCall(httpClient, apiKey, model, bodyJson)
        return parseFullResponse(responseBody, model)
    }

    // ─── Build / Parse helpers ────────────────────────────────────────────────

    private fun buildOpenRouterBody(model: String, prompt: String, maxTokens: Int = 512): String {
        // Tách system instruction khỏi user content để model không echo prompt
        val systemMsg = JsonObject().apply {
            addProperty("role", "system")
            addProperty("content", "Bạn là trợ lý AI chuyên phân tích cảm xúc nhật ký tiếng Việt. " +
                "TOÀN BỘ câu trả lời phải bằng tiếng Việt. " +
                "KHÔNG BAO GIỜ viết tiếng Anh, KHÔNG lặp lại prompt, KHÔNG giải thích quá trình suy nghĩ, " +
                "KHÔNG dùng thẻ <think>, KHÔNG đếm từ, KHÔNG viết 'Let\\'s', 'We need', 'Word count', 'Paragraph:'. " +
                "Trả lời NGAY bằng nội dung chính bằng tiếng Việt.")
        }
        val userMsg = JsonObject().apply {
            addProperty("role", "user")
            addProperty("content", prompt)
        }
        val requestJson = JsonObject().apply {
            addProperty("model", model)
            add("messages", gson.toJsonTree(listOf(systemMsg, userMsg)))
            addProperty("temperature", 0.7)
            addProperty("max_tokens", maxTokens)
            // Yêu cầu provider tắt thinking mode cho các model hỗ trợ (qwen3, etc.)
            val providerObj = JsonObject().apply {
                addProperty("require_parameters", true)
            }
            add("provider", providerObj)
        }
        // Thêm reasoning.effort = "none" nếu model hỗ trợ (giúp qwen3 không output <think>)
        if (model.contains("qwen") || model.contains("nemotron")) {
            val reasoningObj = JsonObject().apply {
                addProperty("effort", "none")
            }
            requestJson.add("reasoning", reasoningObj)
        }
        return gson.toJson(requestJson)
    }

    private fun extractOpenRouterText(responseBody: String, model: String): String {
        return try {
            val root = JsonParser.parseString(responseBody).asJsonObject
            val choices = root.getAsJsonArray("choices")
                ?: throw Exception("Không có 'choices' (model=$model)")
            val message = choices[0].asJsonObject.getAsJsonObject("message")
            message.get("content").asString
        } catch (e: Exception) {
            throw Exception("Parse response thất bại (model=$model): ${e.message}")
        }
    }

    private fun parseSummaryAdvice(responseBody: String, model: String): Pair<String, String> {
        val text = extractOpenRouterText(responseBody, model)
        val jsonText = extractJson(text, model)
        val parsed = JsonParser.parseString(jsonText).asJsonObject
        val summary = parsed.get("summary")?.asString?.trim() ?: "Cảm ơn bạn đã chia sẻ nhật ký hôm nay."
        val advice  = parsed.get("advice")?.asString?.trim()  ?: "Hãy tiếp tục viết nhật ký mỗi ngày."
        return Pair(summary, advice)
    }

    private fun parseFullResponse(responseBody: String, model: String): EmotionAiResponse {
        val text = extractOpenRouterText(responseBody, model)
        val jsonText = extractJson(text, model)
        val parsed = JsonParser.parseString(jsonText).asJsonObject
        val mood    = parsed.get("mood")?.asString ?: "BINH_THUONG"
        val score   = parsed.get("score")?.asFloat ?: 0.0f
        val summary = parsed.get("summary")?.asString ?: "Không thể phân tích"
        val advice  = parsed.get("advice")?.asString  ?: "Hãy tiếp tục viết nhật ký"
        return EmotionAiResponse(
            if (mood in VALID_MOODS) mood else "BINH_THUONG",
            score.coerceIn(-1.0f, 1.0f),
            summary, advice
        )
    }

    private fun buildPromptFromPhoBert(r: PhoBertResult): String {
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

    private fun buildPromptFallback(diaryText: String): String {
        return """
Bạn là trợ lý phân tích cảm xúc cho ứng dụng nhật ký tiếng Việt.
Đọc đoạn nhật ký bên dưới và trả về DUY NHẤT một JSON object hợp lệ.

Quy tắc chọn "mood" — chọn ĐÚNG MỘT giá trị phù hợp nhất:
- VUI:         Vui vẻ, hạnh phúc, phấn khích, hài lòng, được khen, thành công
- BUON:        Buồn bã, thất vọng, đau lòng, mất mát, cô đơn, chán nản, khóc
- TUC_GIAN:    Tức giận, bực bội, khó chịu, cáu kỉnh, bất công, bị phản bội
- SO_HAI:      Lo lắng, sợ hãi, hồi hộp, bất an, không dám, sợ điều sắp xảy ra
               ⚠️ Phân biệt SO_HAI vs BUON: SO_HAI hướng về tương lai (sợ điều sắp xảy ra),
               BUON hướng về quá khứ/hiện tại (đau vì điều đã xảy ra)
- CANG_THANG:  Căng thẳng, stress, áp lực, quá tải, deadline, kiệt sức, không kịp,
               bị nhiều việc dồn cùng lúc nhưng không nhất thiết là sợ hãi rõ ràng
- BINH_THUONG: Ngày bình thường, không có sự kiện đặc biệt, cảm xúc phẳng lặng, đều đều
               ⚠️ Phân biệt BINH_THUONG vs KHAC: BINH_THUONG = không cảm xúc gì rõ rệt,
               KHAC = có nhiều cảm xúc MẠNH xung đột nhau cùng lúc
- KHAC:        Cảm xúc mâu thuẫn, chồng chéo — vừa vui vừa buồn, vừa thương vừa giận,
               không biết mình đang cảm thấy gì vì có quá nhiều cảm xúc cùng lúc

Quy tắc "score":
- Số thực từ -1.0 đến 1.0
- VUI → 0.5 đến 1.0 | BUON/TUC_GIAN/SO_HAI/CANG_THANG → -1.0 đến -0.3 | BINH_THUONG → -0.2 đến 0.2 | KHAC → -0.3 đến 0.3

Chỉ trả về JSON, KHÔNG giải thích, KHÔNG markdown, KHÔNG code block:
{"mood": "...", "score": ..., "summary": "...", "advice": "..."}

Nhật ký:
"$diaryText"
        """.trimIndent()
    }

    private fun extractJson(text: String, model: String): String {
        val trimmed = text.trim()
        val start = trimmed.indexOf('{')
        val end   = trimmed.lastIndexOf('}')
        if (start != -1 && end != -1 && end > start) return trimmed.substring(start, end + 1)
        throw Exception("Không trích xuất được JSON (model=$model): $text")
    }

    /** Thrown for transient failures — skip to next model. */
    private class TransientException(message: String) : Exception(message)

    private fun stripMarkdown(text: String): String {
        var cleaned = text
            // 1. Xóa mọi block <think>...</think>, <reasoning>...</reasoning>
            .replace(Regex("<think>.*?</think>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), "")
            .replace(Regex("<reasoning>.*?</reasoning>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), "")
            .replace(Regex("</?think>|</?reasoning>|<\\|/?think\\|>", RegexOption.IGNORE_CASE), "")

            // 2. Xóa meta-commentary tiếng Anh — mở rộng pattern bắt nhiều trường hợp hơn
            .replace(Regex(
                "(?i)^(word count|we need to|we must|let's (craft|draft|count|write|check|produce|ensure)" +
                "|check no|count (approximate|words|roughly)|draft:?|note:|okay,?|alright,?" +
                "|here is|here's|sure,?|certainly|i'll|i will|below is|the (summary|paragraph)" +
                "|now (count|let's|we)|paragraph:?|no (bullet|markdown|json|explanation)" +
                "|must be|roughly within|just the paragraph" +
                "|including|summarizing week)[^\n]*\n?",
                RegexOption.MULTILINE
            ), "")

            // 3. Xóa prompt echo — các dòng bắt đầu bằng keyword của prompt gốc
            .replace(Regex("(?i)^(NHIỆM VỤ:|QUY TẮC|Bạn là trợ lý|Người dùng đã viết|Dữ liệu từng ngày:|KHÔNG dùng|Bắt đầu NGAY|Chỉ trả về)[^\n]*\n?", RegexOption.MULTILINE), "")

            // 4. Xóa dòng dữ liệu entry bị echo (format: "- dd/MM: ...")
            .replace(Regex("^- \\d{2}/\\d{2}: .+\n?", RegexOption.MULTILINE), "")

            // 5. Xóa dòng "điểm cảm xúc trung bình" bị echo
            .replace(Regex("(?i)^.*điểm cảm xúc trung bình.*\n?", RegexOption.MULTILINE), "")

            // 6. Xóa string bọc ngoặc kép
            .replace(Regex("^\"(.+)\"$", setOf(RegexOption.MULTILINE, RegexOption.DOT_MATCHES_ALL))) { it.groupValues[1] }

            // 7. Xóa markdown formatting
            .replace(Regex("```.*?```", setOf(RegexOption.DOT_MATCHES_ALL)), "")
            .replace(Regex("#{1,6}\\s*"), "")
            .replace(Regex("\\*\\*(.*?)\\*\\*"), "$1")
            .replace(Regex("\\*(.*?)\\*"), "$1")
            .replace(Regex("^[-*]\\s+", RegexOption.MULTILINE), "• ")

            // 8. Dọn dẹp whitespace thừa
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()

        // 9. Heuristic cuối: tách paragraph, chỉ giữ đoạn tiếng Việt
        cleaned = extractVietnameseContent(cleaned)

        return cleaned
    }

    /**
     * Tách các paragraph, loại bỏ paragraph thuần tiếng Anh (reasoning/meta).
     * Giữ lại paragraph có chứa ký tự tiếng Việt (dấu) hoặc không thuần ASCII.
     */
    private fun extractVietnameseContent(text: String): String {
        val paragraphs = text.split(Regex("\n{2,}")).map { it.trim() }.filter { it.isNotBlank() }
        if (paragraphs.size <= 1) return text

        // Regex phát hiện ký tự có dấu tiếng Việt
        val vietnameseCharPattern = Regex("[àáảãạăắằẳẵặâấầẩẫậèéẻẽẹêếềểễệìíỉĩịòóỏõọôốồổỗộơớờởỡợùúủũụưứừửữựỳýỷỹỵđ]", RegexOption.IGNORE_CASE)
        // Regex phát hiện đoạn giống reasoning tiếng Anh
        val englishReasoningPattern = Regex("^(we |i |let|the |now |must|should|need|this |it |check|draft|note|okay|sure|here|paragraph|word|count|no |just)", RegexOption.IGNORE_CASE)

        val vietnameseParagraphs = paragraphs.filter { para ->
            val hasVietnamese = vietnameseCharPattern.containsMatchIn(para)
            val looksLikeEnglishReasoning = englishReasoningPattern.containsMatchIn(para) && !hasVietnamese
            hasVietnamese || !looksLikeEnglishReasoning
        }

        return if (vietnameseParagraphs.isNotEmpty()) {
            vietnameseParagraphs.joinToString("\n\n")
        } else {
            text // fallback: trả nguyên nếu không phân biệt được
        }
    }
}
