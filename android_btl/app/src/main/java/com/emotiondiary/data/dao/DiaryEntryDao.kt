package com.emotiondiary.data.dao

import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.emotiondiary.data.entity.DiaryEntry
import kotlinx.coroutines.flow.Flow

@Dao
interface DiaryEntryDao {

    /**
     * Insert a new diary entry. Returns the generated row ID.
     * REPLACE strategy handles upsert — safe for both new inserts and re-saves.
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: DiaryEntry): Long

    /**
     * Update an existing diary entry by its primary key.
     */
    @Update
    suspend fun update(entry: DiaryEntry)

    /**
     * Delete a specific diary entry by its object reference (matches on primary key).
     */
    @Delete
    suspend fun delete(entry: DiaryEntry)

    /**
     * Delete an entry by primary key. Returns the number of rows deleted.
     * This is safer for UI flows where only the id is guaranteed to be fresh.
     */
    @Query("DELETE FROM diary_entries WHERE id = :id")
    suspend fun deleteById(id: Int): Int

    /**
     * Returns all diary entries ordered newest first (DESC by date epoch ms).
     * LiveData — Room automatically queries on a background thread. (D-14)
     */
    @Query("SELECT * FROM diary_entries ORDER BY date DESC")
    fun getAllEntries(): LiveData<List<DiaryEntry>>

    /**
     * Returns all diary entries as a Kotlin Flow, ordered newest first.
     * Used by StatisticsViewModel to observe live changes reactively (Phase 5).
     */
    @Query("SELECT * FROM diary_entries ORDER BY date DESC")
    fun getAllEntriesFlow(): Flow<List<DiaryEntry>>

    /**
     * Returns all diary entries from a specific timestamp onwards, ordered by date ASC.
     * Used by StatisticsViewModel for the 7-day sentiment LineChart (Phase 5).
     */
    @Query("SELECT * FROM diary_entries WHERE date >= :fromTimestamp ORDER BY date ASC")
    suspend fun getEntriesFrom(fromTimestamp: Long): List<DiaryEntry>

    /**
     * Returns all diary entries as a one-shot list (not Flow/LiveData).
     * Used by CsvExporter for export — does not need live updates (Phase 5).
     */
    @Query("SELECT * FROM diary_entries ORDER BY date DESC")
    suspend fun getAllEntriesOnce(): List<DiaryEntry>

    /**
     * Returns a single diary entry by its ID, or null if not found.
     * Used for detail/edit screens in Phase 4.
     */
    @Query("SELECT * FROM diary_entries WHERE id = :id LIMIT 1")
    suspend fun getEntryById(id: Int): DiaryEntry?

    /**
     * Combined keyword + mood filter query.
     * Empty keyword matches all content. Null mood matches all moods.
     * Returns plain List (not LiveData) — ViewModel controls re-query on user input.
     *
     * Handles all 4 combinations:
     *   searchEntries("", null)        → all entries (D-08)
     *   searchEntries("keyword", null) → content match only (DISC-01)
     *   searchEntries("", "VUI")       → mood match only (DISC-02)
     *   searchEntries("keyword","VUI") → combined (DISC-03)
     *
     * IMPORTANT: Use '%' || :keyword || '%' — NOT Kotlin string interpolation
     * inside the @Query annotation (Room processes @Query at compile time).
     */
    @Query("""
        SELECT * FROM diary_entries
        WHERE (:keyword = '' OR content LIKE '%' || :keyword || '%')
        AND (:mood IS NULL OR mood = :mood)
        ORDER BY date DESC
    """)
    suspend fun searchEntries(keyword: String, mood: String?): List<DiaryEntry>

    /**
     * Returns all entries within a date range [fromMs, toMs] inclusive.
     * Used by Mood Calendar to colour calendar cells by mood.
     */
    @Query("SELECT * FROM diary_entries WHERE date >= :fromMs AND date <= :toMs ORDER BY date ASC")
    suspend fun getEntriesInRange(fromMs: Long, toMs: Long): List<DiaryEntry>

    /**
     * Delete all entries — useful for testing only.
     */
    @Query("DELETE FROM diary_entries")
    suspend fun deleteAll()

    /**
     * Toggle the isPinned flag of a specific entry.
     * Used by DetailActivity bookmark button.
     */
    @Query("UPDATE diary_entries SET isPinned = CASE WHEN isPinned = 1 THEN 0 ELSE 1 END WHERE id = :id")
    suspend fun togglePin(id: Int)

    /**
     * Returns all pinned entries, newest first.
     * Used by HomeViewModel to show pinned section.
     */
    @Query("SELECT * FROM diary_entries WHERE isPinned = 1 ORDER BY date DESC")
    fun getPinnedEntries(): LiveData<List<DiaryEntry>>
}
