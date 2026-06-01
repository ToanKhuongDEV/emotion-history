package com.emotiondiary.data.repository

import androidx.lifecycle.LiveData
import com.emotiondiary.data.dao.DiaryEntryDao
import com.emotiondiary.data.entity.DiaryEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

/**
 * DiaryRepository — single boundary between the UI/ViewModel layer and Room.
 * No Activity or ViewModel ever accesses DiaryEntryDao directly.
 * All suspend functions are dispatched to Dispatchers.IO per D-13.
 */
class DiaryRepository(private val dao: DiaryEntryDao) {

    /**
     * Live list of all diary entries, newest first.
     * Exposed as LiveData directly from the DAO — Room handles background thread.
     */
    val allEntries: LiveData<List<DiaryEntry>> = dao.getAllEntries()

    /**
     * Insert a new diary entry. Returns the generated row ID.
     */
    suspend fun insert(entry: DiaryEntry): Long =
        withContext(Dispatchers.IO) {
            dao.insert(entry)
        }

    /**
     * Update an existing diary entry.
     */
    suspend fun update(entry: DiaryEntry) =
        withContext(Dispatchers.IO) {
            dao.update(entry)
        }

    /**
     * Delete a diary entry.
     */
    suspend fun delete(entry: DiaryEntry) =
        withContext(Dispatchers.IO) {
            if (entry.id > 0) {
                dao.deleteById(entry.id)
            } else {
                dao.delete(entry)
            }
        }

    /**
     * Delete a diary entry by id. Returns true when a row was removed.
     */
    suspend fun deleteById(id: Int): Boolean =
        withContext(Dispatchers.IO) {
            id > 0 && dao.deleteById(id) > 0
        }

    /**
     * Retrieve a single diary entry by ID. Returns null if not found.
     */
    suspend fun getEntryById(id: Int): DiaryEntry? =
        withContext(Dispatchers.IO) {
            dao.getEntryById(id)
        }

    /**
     * Search entries by keyword and optional mood filter.
     * Dispatched to Dispatchers.IO consistent with all other repository methods.
     */
    suspend fun searchEntries(keyword: String, mood: String?): List<DiaryEntry> =
        withContext(Dispatchers.IO) {
            dao.searchEntries(keyword, mood)
        }

    /**
     * Returns all diary entries as a Kotlin Flow — used by StatisticsViewModel (Phase 5).
     * Room handles background threading; no explicit Dispatchers.IO needed.
     */
    fun getAllEntriesFlow(): Flow<List<DiaryEntry>> = dao.getAllEntriesFlow()

    /**
     * Fetches entries from a given timestamp onwards — for the 7-day LineChart (Phase 5).
     */
    suspend fun getEntriesFrom(fromTimestamp: Long): List<DiaryEntry> =
        withContext(Dispatchers.IO) {
            dao.getEntriesFrom(fromTimestamp)
        }

    /**
     * Fetches all entries as a one-shot list — for CSV export (Phase 5).
     */
    suspend fun getAllEntriesOnce(): List<DiaryEntry> =
        withContext(Dispatchers.IO) {
            dao.getAllEntriesOnce()
        }

    /**
     * Fetches entries within [fromMs, toMs] — for Mood Calendar monthly view.
     */
    suspend fun getEntriesInRange(fromMs: Long, toMs: Long): List<DiaryEntry> =
        withContext(Dispatchers.IO) {
            dao.getEntriesInRange(fromMs, toMs)
        }

    /**
     * Toggle pin/bookmark state of an entry.
     */
    suspend fun togglePin(id: Int) =
        withContext(Dispatchers.IO) {
            dao.togglePin(id)
        }

    /**
     * All pinned entries, newest first — LiveData for HomeActivity pinned section.
     */
    val pinnedEntries: LiveData<List<DiaryEntry>> = dao.getPinnedEntries()
}
