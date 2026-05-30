package com.emotiondiary.ui.search

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.emotiondiary.data.entity.DiaryEntry
import com.emotiondiary.data.repository.DiaryRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * SearchViewModel — holds the current search state and drives result updates.
 * Debounce is handled here via coroutine cancellation instead of Handler in Activity,
 * which is cleaner and avoids potential memory leaks.
 */
class SearchViewModel(private val repository: DiaryRepository) : ViewModel() {

    private val _results = MutableLiveData<List<DiaryEntry>>()
    val results: LiveData<List<DiaryEntry>> = _results

    private var searchJob: Job? = null

    /**
     * Run the combined search with optional debounce.
     * Cancels any in-flight search before starting a new one.
     *
     * @param keyword bare text (no % delimiters). Empty string = match all.
     * @param mood exact mood value or null = match all moods.
     * @param debounce true = wait 300ms before querying (for keyboard input),
     *                 false = query immediately (for chip taps / initial load).
     */
    fun search(keyword: String, mood: String?, debounce: Boolean = false) {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            if (debounce) delay(300L)
            val entries = repository.searchEntries(keyword.trim(), mood)
            _results.postValue(entries)
        }
    }
}
