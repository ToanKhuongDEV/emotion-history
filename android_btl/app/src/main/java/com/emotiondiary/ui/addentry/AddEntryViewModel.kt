package com.emotiondiary.ui.addentry

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.emotiondiary.data.entity.DiaryEntry
import com.emotiondiary.data.remote.EmotionAiResponse
import com.emotiondiary.data.remote.OpenRouterService
import com.emotiondiary.data.remote.PhoBertService
import com.emotiondiary.data.repository.DiaryRepository
import kotlinx.coroutines.launch

/**
 * AddEntryViewModel — handles content editing và phân tích cảm xúc 2 bước:
 *
 * Flow phân tích:
 *   1. PhoBertService.analyze(text) → PhoBertResult (emotion, mood, score, confidence)
 *   2. OpenRouterService.generateAdvice(phoBertResult) → EmotionAiResponse (summary, advice)
 *
 * Fallback: nếu PhoBERT server không chạy → gọi thẳng OpenRouterService (analyzeEmotion).
 * OpenRouterService tự động fallback sang Gemini nếu OpenRouter thất bại.
 *
 * Decision D-01: only "Phân tích bằng AI" button, no direct save.
 * Decision D-02: validate content, analyze, navigate on success.
 */
class AddEntryViewModel(
    private val repository: DiaryRepository,
    private val geminiService: OpenRouterService
) : ViewModel() {

    private val phoBertService: PhoBertService = PhoBertService()

    private val _entry = MutableLiveData<DiaryEntry?>()
    /** Emits the loaded entry in edit mode. Null in add mode. */
    val entry: LiveData<DiaryEntry?> = _entry

    private val _isLoading = MutableLiveData(false)
    /** True while analysis is in progress. */
    val isLoading: LiveData<Boolean> = _isLoading

    private val _loadingMessage = MutableLiveData<String>()
    /** Trạng thái loading chi tiết để hiển thị cho user. */
    val loadingMessage: LiveData<String> = _loadingMessage

    private val _analysisResult = MutableLiveData<EmotionAiResponse?>()
    /** Emits the final analysis result on success. Null until analysis completes. */
    val analysisResult: LiveData<EmotionAiResponse?> = _analysisResult

    private val _error = MutableLiveData<String?>()
    /** Emits error message on failure. Null on success. */
    val error: LiveData<String?> = _error

    /** Loads an existing entry by id for edit mode. */
    fun loadEntry(id: Int) {
        viewModelScope.launch {
            _entry.value = repository.getEntryById(id)
        }
    }

    /**
     * Phân tích cảm xúc nhật ký theo flow 2 bước: PhoBERT → Gemini.
     *
     * Bước 1: Gọi PhoBERT API để lấy emotion, mood, score, confidence.
     * Bước 2: Gọi Gemini với context PhoBERT để sinh summary + advice chuẩn xác.
     * Fallback: nếu PhoBERT không khởi động → Gemini tự phân tích toàn bộ.
     *
     * @param content trimmed diary text (validated non-blank before calling)
     */
    fun analyzeContent(content: String) {
        _isLoading.value = true
        _error.value = null
        _analysisResult.value = null

        viewModelScope.launch {
            try {
                // ── Bước 1: Kiểm tra PhoBERT có khởi động không ─────────────
                _loadingMessage.value = "Đang phân tích cảm xúc..."
                val phoBertAlive = phoBertService.isAlive()

                if (phoBertAlive) {
                    // ── Bước 2a: PhoBERT → kết quả cảm xúc ─────────────────
                    val phoBertResult = phoBertService.analyze(content)

                    // ── Bước 3: OpenRouter/Gemini nhận context PhoBERT → summary + advice
                    _loadingMessage.value = "Đang tạo lời khuyên từ AI..."
                    val result = geminiService.generateAdvice(phoBertResult)
                    _analysisResult.value = result

                } else {
                    // ── Fallback: AI tự phân tích (không có PhoBERT) ─────────────────
                    _loadingMessage.value = "Đang phân tích bằng AI..."
                    val result = geminiService.analyzeEmotion(content)
                    _analysisResult.value = result
                }

            } catch (e: Exception) {
                _error.value = e.message ?: "Phân tích thất bại. Vui lòng thử lại."
            } finally {
                _isLoading.value = false
                _loadingMessage.value = ""
            }
        }
    }

    /**
     * Reset analysisResult to null after navigation to prevent re-triggering
     * on rotation or Activity re-creation (null-reset pattern, D-01).
     */
    fun clearAnalysisResult() {
        _analysisResult.value = null
    }

    /**
     * Saves entry directly without AI analysis. (ADD-06, D-08)
     * Mood defaults to BINH_THUONG if not set by user.
     * Emits savedDirect=true after insert completes — Activity observes this to call finish().
     */
    private val _savedDirect = MutableLiveData<Boolean>(false)
    /** Emits true once direct save (no AI) has completed successfully. */
    val savedDirect: LiveData<Boolean> = _savedDirect

    fun saveDirectly(content: String, mood: String) {
        viewModelScope.launch {
            repository.insert(
                DiaryEntry(
                    date = System.currentTimeMillis(),
                    content = content,
                    mood = mood
                )
            )
            _savedDirect.value = true
        }
    }

    /** Reset after Activity finishes to prevent re-trigger on rotation. */
    fun clearSavedDirect() {
        _savedDirect.value = false
    }
}
