package com.emotiondiary

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.emotiondiary.data.db.AppDatabase
import com.emotiondiary.data.remote.OpenRouterService
import com.emotiondiary.data.repository.DiaryRepository
import com.emotiondiary.utils.ThemePreference

/**
 * EmotionDiaryApp — application-level DI container (D-11).
 * Holds singleton instances of AppDatabase and DiaryRepository.
 * All Activities access the repository via:
 *   (application as EmotionDiaryApp).repository
 *
 * No Hilt or other DI framework is used — manual DI only.
 */
class EmotionDiaryApp : Application() {

    /**
     * Lazily initialized Room database singleton.
     * `by lazy` is SYNCHRONIZED by default — thread-safe without additional locking.
     */
    val database: AppDatabase by lazy {
        AppDatabase.getInstance(this)
    }

    /**
     * Lazily initialized repository — wraps the database DAO.
     * All Activities use this instance; never instantiate DiaryRepository elsewhere.
     */
    val repository: DiaryRepository by lazy {
        DiaryRepository(database.diaryEntryDao())
    }

    /**
     * Lazily initialized OpenRouterService singleton for AI analysis.
     * Tries OpenRouter free models first, falls back to Gemini automatically.
     * All Activities access this via (application as EmotionDiaryApp).aiService
     */
    val aiService: OpenRouterService by lazy {
        OpenRouterService()
    }

    // Keep backward-compat alias so existing code referencing geminiService still compiles
    @Deprecated("Use aiService instead", ReplaceWith("aiService"))
    val geminiService get() = aiService

    override fun onCreate() {
        super.onCreate()
        ThemePreference.apply(this)
        createNotificationChannels()
    }

    /**
     * Creates notification channels required on Android 8+ (our minSdk=26 means always needed).
     * Must be called before any notification is posted.
     */
    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                "reminder_channel",
                getString(R.string.notification_channel_reminder),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = getString(R.string.notification_channel_reminder_desc)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }
}
