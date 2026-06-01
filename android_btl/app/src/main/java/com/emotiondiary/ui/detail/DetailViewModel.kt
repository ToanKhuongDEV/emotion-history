package com.emotiondiary.ui.detail

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.emotiondiary.data.entity.DiaryEntry
import com.emotiondiary.data.repository.DiaryRepository
import kotlinx.coroutines.launch

/**
 * DetailViewModel — loads a single diary entry by ID, handles deletion and pin toggle.
 */
class DetailViewModel(private val repository: DiaryRepository) : ViewModel() {

    private val _entry = MutableLiveData<DiaryEntry?>()
    val entry: LiveData<DiaryEntry?> = _entry

    private val _deleted = MutableLiveData<Boolean>()
    val deleted: LiveData<Boolean> = _deleted

    private var loadedEntryId: Int = 0

    fun loadEntry(id: Int) {
        loadedEntryId = id
        viewModelScope.launch {
            _entry.value = repository.getEntryById(id)
        }
    }

    fun delete() {
        viewModelScope.launch {
            val id = _entry.value?.id ?: loadedEntryId
            if (id > 0) {
                repository.deleteById(id)
                _deleted.value = true
            }
        }
    }

    /**
     * Toggle pin state and reload the entry so the UI reflects the new isPinned value.
     */
    fun togglePin() {
        viewModelScope.launch {
            val entry = _entry.value ?: return@launch
            repository.togglePin(entry.id)
            _entry.value = repository.getEntryById(entry.id)
        }
    }
}
