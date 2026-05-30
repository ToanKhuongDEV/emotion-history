package com.emotiondiary.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * DiaryEntry — single diary record stored in Room.
 * AI-analysis fields (mood, sentimentScore, summary, advice) are nullable
 * until Gemini analysis is completed in Phase 3.
 */
@Entity(tableName = "diary_entries")
data class DiaryEntry(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val date: Long,                     // epoch ms, non-null (D-07)
    val content: String,                // diary text, non-null (D-10)
    val mood: String? = null,           // "VUI"|"BUON"|"TUC_GIAN"|"SO_HAI"|"BINH_THUONG"|"KHAC" or null (D-08, D-10)
    val sentimentScore: Float? = null,  // -1.0 to 1.0 or null (D-09, D-10)
    val summary: String? = null,        // AI-generated summary or null (D-10)
    val advice: String? = null,         // AI-generated advice or null (D-10)
    val isPinned: Boolean = false       // Bookmark/pin flag — default false (added in DB v2)
)
