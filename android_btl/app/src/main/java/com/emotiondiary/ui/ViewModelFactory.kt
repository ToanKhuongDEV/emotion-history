package com.emotiondiary.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.emotiondiary.data.remote.OpenRouterService
import com.emotiondiary.data.repository.DiaryRepository
import com.emotiondiary.ui.addentry.AddEntryViewModel
import com.emotiondiary.ui.aiinsight.AIInsightViewModel
import com.emotiondiary.ui.detail.DetailViewModel
import com.emotiondiary.ui.home.HomeViewModel
import com.emotiondiary.ui.search.SearchViewModel
import com.emotiondiary.ui.settings.SettingsViewModel
import com.emotiondiary.ui.statistics.StatisticsViewModel

/**
 * ViewModelFactory — shared compile-time-safe factory for all ViewModels (D-12).
 *
 * Uses explicit when(modelClass) instead of reflection so:
 *  - Constructor changes are caught at compile time.
 *  - No ClassCastException at runtime from generic newInstance().
 *  - IDE navigation works correctly (no runtime-only references).
 *
 * Usage in Activity:
 *   val factory = ViewModelFactory(app.repository)                     // data-only VMs
 *   val factory = ViewModelFactory(app.repository, app.aiService)      // AI-enabled VMs
 */
class ViewModelFactory(
    private val repository: DiaryRepository,
    private val aiService: OpenRouterService? = null
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = when {
        modelClass.isAssignableFrom(HomeViewModel::class.java) ->
            HomeViewModel(repository) as T

        modelClass.isAssignableFrom(SearchViewModel::class.java) ->
            SearchViewModel(repository) as T

        modelClass.isAssignableFrom(StatisticsViewModel::class.java) ->
            StatisticsViewModel(repository, aiService) as T

        modelClass.isAssignableFrom(DetailViewModel::class.java) ->
            DetailViewModel(repository) as T

        modelClass.isAssignableFrom(AIInsightViewModel::class.java) ->
            AIInsightViewModel(repository) as T

        modelClass.isAssignableFrom(SettingsViewModel::class.java) ->
            SettingsViewModel(repository) as T

        modelClass.isAssignableFrom(AddEntryViewModel::class.java) ->
            AddEntryViewModel(
                repository,
                aiService ?: error("OpenRouterService required for AddEntryViewModel")
            ) as T

        else -> throw IllegalArgumentException(
            "Unknown ViewModel class: ${modelClass.name}. " +
            "Add it to the when block in ViewModelFactory."
        )
    }
}
