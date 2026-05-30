package com.emotiondiary

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.emotiondiary.data.dao.DiaryEntryDao
import com.emotiondiary.data.db.AppDatabase
import com.emotiondiary.data.entity.DiaryEntry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Wave 0 test stubs for Phase 4 search DAO queries.
 * Covers DISC-01 (keyword search), DISC-02 (mood filter), DISC-03 (combined),
 * and D-08 (empty keyword returns all entries).
 *
 * NOTE: These tests will FAIL until searchEntries() is added to DiaryEntryDao
 * in Plan 04-02. That is expected — this file is the Wave 0 scaffold.
 */
@RunWith(AndroidJUnit4::class)
class SearchDaoTest {

    private lateinit var db: AppDatabase
    private lateinit var dao: DiaryEntryDao

    @Before
    fun setup() {
        val context: Context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.diaryEntryDao()
    }

    @After
    fun teardown() {
        db.close()
    }

    // DISC-01: keyword search returns only matching entries
    @Test
    fun searchByKeyword_returnsMatchingEntries() = runBlocking {
        dao.insert(DiaryEntry(date = 1L, content = "hôm nay trời đẹp", mood = "VUI"))
        dao.insert(DiaryEntry(date = 2L, content = "tôi rất buồn", mood = "BUON"))

        val results = dao.searchEntries(keyword = "đẹp", mood = null)
        assertEquals(1, results.size)
        assertEquals("hôm nay trời đẹp", results[0].content)
    }

    // DISC-02: mood filter returns only entries with given mood
    @Test
    fun searchByMood_returnsEntriesWithGivenMood() = runBlocking {
        dao.insert(DiaryEntry(date = 1L, content = "entry 1", mood = "VUI"))
        dao.insert(DiaryEntry(date = 2L, content = "entry 2", mood = "BUON"))
        dao.insert(DiaryEntry(date = 3L, content = "entry 3", mood = "VUI"))

        val results = dao.searchEntries(keyword = "", mood = "VUI")
        assertEquals(2, results.size)
        assertTrue(results.all { it.mood == "VUI" })
    }

    // DISC-03: combined keyword + mood filter returns correct subset
    @Test
    fun searchByKeywordAndMood_returnsCombinedSubset() = runBlocking {
        dao.insert(DiaryEntry(date = 1L, content = "vui vẻ hôm nay", mood = "VUI"))
        dao.insert(DiaryEntry(date = 2L, content = "hôm nay không vui", mood = "BUON"))
        dao.insert(DiaryEntry(date = 3L, content = "vui không có gì", mood = "VUI"))

        val results = dao.searchEntries(keyword = "vui", mood = "VUI")
        assertEquals(2, results.size)
        assertTrue(results.all { it.mood == "VUI" })
    }

    // D-08: empty keyword + null mood returns ALL entries ordered newest first
    @Test
    fun searchEmptyKeywordNullMood_returnsAllEntriesNewestFirst() = runBlocking {
        dao.insert(DiaryEntry(date = 1000L, content = "older entry", mood = "VUI"))
        dao.insert(DiaryEntry(date = 3000L, content = "newest entry", mood = "BUON"))
        dao.insert(DiaryEntry(date = 2000L, content = "middle entry", mood = "BINH_THUONG"))

        val results = dao.searchEntries(keyword = "", mood = null)
        assertEquals(3, results.size)
        assertEquals(3000L, results[0].date) // newest first
        assertEquals(2000L, results[1].date)
        assertEquals(1000L, results[2].date)
    }
}
