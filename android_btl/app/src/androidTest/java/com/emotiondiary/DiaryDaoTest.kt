package com.emotiondiary

import android.content.Context
import androidx.lifecycle.LiveData
import androidx.lifecycle.Observer
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.emotiondiary.data.dao.DiaryEntryDao
import com.emotiondiary.data.db.AppDatabase
import com.emotiondiary.data.entity.DiaryEntry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Wave 0 instrumented test — validates DiaryEntryDao on an in-memory Room database.
 * Covers DATA-01: local diary storage with correct schema.
 */
@RunWith(AndroidJUnit4::class)
class DiaryDaoTest {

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

    @Test
    fun insertAndRetrieveEntry() = runBlocking {
        val entry = DiaryEntry(
            date = 1_700_000_000_000L,
            content = "Test diary content"
        )
        dao.insert(entry)

        val entries = dao.getAllEntries().getOrAwaitValue()
        assertEquals(1, entries.size)
        assertEquals("Test diary content", entries[0].content)
        assertEquals(1_700_000_000_000L, entries[0].date)
        assertNull("mood should be null until AI analysis", entries[0].mood)
        assertNull("sentimentScore should be null until AI analysis", entries[0].sentimentScore)
    }

    @Test
    fun deleteEntry() = runBlocking {
        val entry = DiaryEntry(date = System.currentTimeMillis(), content = "To delete")
        val id = dao.insert(entry)
        val inserted = dao.getEntryById(id.toInt())
        assertNotNull(inserted)

        dao.delete(inserted!!)
        val afterDelete = dao.getEntryById(id.toInt())
        assertNull("Entry should be null after delete", afterDelete)
    }

    @Test
    fun deleteEntryById() = runBlocking {
        val entry = DiaryEntry(date = System.currentTimeMillis(), content = "To delete by id")
        val id = dao.insert(entry).toInt()

        val deletedRows = dao.deleteById(id)
        val afterDelete = dao.getEntryById(id)

        assertEquals(1, deletedRows)
        assertNull("Entry should be null after deleteById", afterDelete)
    }

    @Test
    fun updateEntry() = runBlocking {
        val entry = DiaryEntry(date = System.currentTimeMillis(), content = "Original")
        val id = dao.insert(entry)
        val inserted = dao.getEntryById(id.toInt())!!

        val updated = inserted.copy(content = "Updated content", mood = "VUI")
        dao.update(updated)

        val retrieved = dao.getEntryById(id.toInt())
        assertEquals("Updated content", retrieved?.content)
        assertEquals("VUI", retrieved?.mood)
    }

    // Helper extension to get LiveData value synchronously in tests
    private fun <T> LiveData<T>.getOrAwaitValue(timeout: Long = 2): T {
        var data: T? = null
        val latch = CountDownLatch(1)
        val observer = Observer<T> { value ->
            data = value
            latch.countDown()
        }
        observeForever(observer)
        latch.await(timeout, TimeUnit.SECONDS)
        removeObserver(observer)
        @Suppress("UNCHECKED_CAST")
        return data as T
    }
}
