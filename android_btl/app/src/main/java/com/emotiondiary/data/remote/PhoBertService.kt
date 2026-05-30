package com.emotiondiary.data.remote

import android.util.Log
import com.emotiondiary.BuildConfig
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

/**
 * PhoBertService — gọi Python API /analyze để lấy kết quả PhoBERT.
 *
 * URL được cấu hình qua local.properties:
 *   PHOBERT_API_HOST=10.0.2.2   ← emulator (trỏ về localhost máy tính)
 *   PHOBERT_API_PORT=8000
 *
 * Khi test trên device thật qua WiFi:
 *   Đổi PHOBERT_API_HOST thành IP máy tính (vd: 192.168.1.5)
 *   Sau đó Sync Project → Rebuild.
 */
class PhoBertService {

    companion object {
        private const val TAG = "AI_PROVIDER"
        /** URL base của Python API, đọc từ BuildConfig (local.properties). */
        private val BASE_URL
            get() = "http://${BuildConfig.PHOBERT_API_HOST}:${BuildConfig.PHOBERT_API_PORT}"
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    private val gson = Gson()

    /**
     * Gọi Python API /analyze → lấy kết quả PhoBERT đầy đủ.
     *
     * @param diaryText nội dung nhật ký cần phân tích
     * @return PhoBertResult chứa emotion, mood, score, confidence, all_emotions
     * @throws Exception nếu server không khởi động hoặc JSON không hợp lệ
     */
    suspend fun analyze(diaryText: String): PhoBertResult = withContext(Dispatchers.IO) {
        Log.i(TAG, "┌─────────────────────────────────────────")
        Log.i(TAG, "│ [PhoBERT] analyze — gửi request tới $BASE_URL/analyze")
        Log.i(TAG, "└─────────────────────────────────────────")

        val requestBody = gson.toJson(mapOf("text" to diaryText))
            .toRequestBody("application/json".toMediaType())

        val request = Request.Builder()
            .url("$BASE_URL/analyze")
            .post(requestBody)
            .build()

        val response = client.newCall(request).execute()
        val body = response.body?.string()
            ?: throw Exception("PhoBERT API trả về phản hồi rỗng")

        if (!response.isSuccessful) {
            Log.e(TAG, "  ❌ [PhoBERT] lỗi HTTP ${response.code}: $body")
            throw Exception("PhoBERT API lỗi ${response.code}: $body")
        }

        val result = gson.fromJson(body, PhoBertResult::class.java)
            ?: throw Exception("Không thể parse JSON từ PhoBERT API: $body")

        Log.i(TAG, "  ✅ [PhoBERT] THÀNH CÔNG")
        Log.i(TAG, "  🧠 Emotion: ${result.emotion_vi} (${result.emotion}) — confidence ${(result.confidence * 100).toInt()}%")
        Log.i(TAG, "  🎭 Mood: ${result.mood} | Score: ${result.score}")

        result
    }

    /**
     * Kiểm tra server có đang chạy không.
     * @return true nếu /health trả về thành công
     */
    suspend fun isAlive(): Boolean = withContext(Dispatchers.IO) {
        try {
            Log.d(TAG, "  [PhoBERT] health check → $BASE_URL/health")
            val request = Request.Builder().url("$BASE_URL/health").get().build()
            val response = client.newCall(request).execute()
            val alive = response.isSuccessful
            if (alive) Log.i(TAG, "  [PhoBERT] ✅ server đang chạy")
            else Log.w(TAG, "  [PhoBERT] ❌ server trả về HTTP ${response.code}")
            alive
        } catch (e: Exception) {
            Log.w(TAG, "  [PhoBERT] ❌ không kết nối được server: ${e.message}")
            false
        }
    }
}
