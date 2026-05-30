package com.emotiondiary.ui.home

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.map
import androidx.lifecycle.viewModelScope
import com.emotiondiary.data.entity.DiaryEntry
import com.emotiondiary.data.repository.DiaryRepository
import com.emotiondiary.utils.StreakUtils
import kotlinx.coroutines.launch

/**
 * HomeViewModel — holds the diary list LiveData for HomeActivity.
 * Delegates directly to repository.allEntries which Room updates automatically.
 *
 * Also exposes:
 *  - pinnedEntries: pinned/bookmarked entries (newest first)
 *  - streakInfo: current/longest streak + total days, recomputed on each emission
 *  - deleteEntry / restoreEntry: swipe-to-delete with undo support
 */
class HomeViewModel(private val repository: DiaryRepository) : ViewModel() {

    /** All diary entries ordered newest first. */
    val entries: LiveData<List<DiaryEntry>> = repository.allEntries

    /** Pinned/bookmarked entries, newest first. */
    val pinnedEntries: LiveData<List<DiaryEntry>> = repository.pinnedEntries

    /** Streak info derived from all entries. Recomputed whenever entries change. */
    val streakInfo: LiveData<StreakUtils.StreakInfo> = entries.map { list ->
        StreakUtils.compute(list)
    }

    /**
     * Deletes an entry — called on swipe gesture.
     * The caller is responsible for offering Undo via Snackbar.
     */
    fun deleteEntry(entry: DiaryEntry) = viewModelScope.launch {
        repository.delete(entry)
    }

    /**
     * Restores a previously deleted entry — called on Undo action.
     */
    fun restoreEntry(entry: DiaryEntry) = viewModelScope.launch {
        repository.insert(entry)
    }
}
