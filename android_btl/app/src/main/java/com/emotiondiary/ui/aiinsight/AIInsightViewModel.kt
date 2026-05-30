package com.emotiondiary.ui.aiinsight

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.emotiondiary.data.entity.DiaryEntry
import com.emotiondiary.data.repository.DiaryRepository
import kotlinx.coroutines.launch

/**
 * AIInsightViewModel — handles saving diary entry with AI analysis results.
 *
 * Decision D-09: "Lưu nhật ký" inserts or updates via Room.
 * Decision D-10: entryId > 0 → update; entryId == 0 → insert.
 */
class AIInsightViewModel(private val repository: DiaryRepository) : ViewModel() {

    private val _saved = MutableLiveData<Boolean>()
    /** Emits true once the entry has been successfully saved. */
    val saved: LiveData<Boolean> = _saved

    /**
     * Save diary entry with AI analysis results to Room.
     * If entryId > 0: update existing entry (edit flow).
     * If entryId == 0: insert new entry.
     */
    fun saveEntry(
        entryId: Int,
        content: String,
        mood: String,
        score: Float,
        summary: String,
        advice: String
    ) {
        viewModelScope.launch {
            if (entryId > 0) {
                // Edit mode: load existing entry and update all fields
                val existing = repository.getEntryById(entryId)
                if (existing != null) {
                    repository.update(
                        existing.copy(
                            content = content,
                            mood = mood,
                            sentimentScore = score,
                            summary = summary,
                            advice = advice
                        )
                    )
                }
            } else {
                // Add mode: insert new entry with AI data
                val entry = DiaryEntry(
                    date = System.currentTimeMillis(),
                    content = content,
                    mood = mood,
                    sentimentScore = score,
                    summary = summary,
                    advice = advice
                )
                repository.insert(entry)
            }
            _saved.value = true
        }
    }

    /**
     * Reset saved to false after navigation to prevent re-navigation on rotation (D-01).
     * Call this inside the saved observer before startActivity().
     */
    fun clearSaved() {
        _saved.value = false
    }
}
