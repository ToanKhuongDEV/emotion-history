package com.emotiondiary.ui.settings

import android.Manifest
import android.app.TimePickerDialog
import android.os.Build
import android.os.Bundle
import android.view.MenuItem
import android.view.View
import android.widget.RadioGroup
import android.widget.TextView
import com.emotiondiary.ui.BaseNavActivity
import androidx.appcompat.widget.SwitchCompat
import androidx.appcompat.widget.Toolbar
import androidx.lifecycle.ViewModelProvider
import androidx.preference.PreferenceManager
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.emotiondiary.BuildConfig
import com.emotiondiary.EmotionDiaryApp
import com.emotiondiary.R
import com.emotiondiary.ui.ViewModelFactory
import com.emotiondiary.utils.ThemePreference
import com.emotiondiary.worker.ReminderWorker
import com.google.android.material.card.MaterialCardView
import com.google.android.material.snackbar.Snackbar
import java.util.Calendar
import java.util.concurrent.TimeUnit

/**
 * SettingsActivity — Phase 5 Settings screen (WorkManager wired in Phase 05-03).
 *
 * UI sections:
 *  1. CSV Export — triggers CsvExporter via SettingsViewModel.triggerExport() (wired in 05-04)
 *  2. Daily Reminder — Switch + TimePickerDialog, persisted to SharedPreferences,
 *     WorkManager scheduling via PeriodicWorkRequest<ReminderWorker>
 *  3. Group Info — static project team information
 *  4. App Version — from BuildConfig.VERSION_NAME
 */
class SettingsActivity : BaseNavActivity() {

    companion object {
        const val PREF_REMINDER_ENABLED = "reminder_enabled"
        const val PREF_REMINDER_HOUR    = "reminder_hour"
        const val PREF_REMINDER_MINUTE  = "reminder_minute"
        private const val DEFAULT_HOUR   = -1
        private const val DEFAULT_MINUTE = -1
        private const val REQUEST_NOTIFICATION_PERMISSION = 1002
    }

    private lateinit var viewModel: SettingsViewModel
    private lateinit var switchReminder: SwitchCompat
    private lateinit var rowReminderTime: View
    private lateinit var tvReminderTime: TextView
    private lateinit var tvAppVersion: TextView
    private lateinit var cardExportCsv: MaterialCardView
    private lateinit var cardSeedData: MaterialCardView
    private lateinit var rgTheme: RadioGroup

    // Pending schedule fields: used when POST_NOTIFICATIONS permission is requested mid-flow
    private var pendingScheduleHour   = -1
    private var pendingScheduleMinute = -1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)

        val toolbar = findViewById<Toolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(false)
        supportActionBar?.title = getString(R.string.title_settings)

        // Bottom navigation — wire up tab switching
        setupBottomNav(R.id.nav_settings)

        switchReminder  = findViewById(R.id.switch_reminder)
        rowReminderTime = findViewById(R.id.row_reminder_time)
        tvReminderTime  = findViewById(R.id.tv_reminder_time)
        tvAppVersion    = findViewById(R.id.tv_app_version)
        cardExportCsv   = findViewById(R.id.card_export_csv)
        cardSeedData    = findViewById(R.id.card_seed_data)

        val repository = (application as EmotionDiaryApp).repository
        viewModel = ViewModelProvider(this, ViewModelFactory(repository))[SettingsViewModel::class.java]

        // --- Dark/Light Mode ---
        rgTheme = findViewById(R.id.rg_theme)
        // Restore persisted selection
        when (ThemePreference.isDark(this)) {
            false -> rgTheme.check(R.id.rb_theme_light)
            true  -> rgTheme.check(R.id.rb_theme_dark)
            null  -> rgTheme.check(R.id.rb_theme_system)
        }
        rgTheme.setOnCheckedChangeListener { _, checkedId ->
            val isDark: Boolean? = when (checkedId) {
                R.id.rb_theme_light  -> false
                R.id.rb_theme_dark   -> true
                else                 -> null  // system
            }
            ThemePreference.set(this, isDark)
        }
        // ---

        // Restore persisted preferences into ViewModel
        val prefs = PreferenceManager.getDefaultSharedPreferences(this)
        viewModel.loadFromPreferences(
            prefs.getBoolean(PREF_REMINDER_ENABLED, false),
            prefs.getInt(PREF_REMINDER_HOUR, DEFAULT_HOUR),
            prefs.getInt(PREF_REMINDER_MINUTE, DEFAULT_MINUTE)
        )

        // App version display
        tvAppVersion.text = "v${BuildConfig.VERSION_NAME}"

        setupObservers()
        setupListeners()
    }

    private fun setupObservers() {
        viewModel.reminderEnabled.observe(this) { enabled ->
            // Update switch without triggering the change listener (avoid feedback loop)
            switchReminder.setOnCheckedChangeListener(null)
            switchReminder.isChecked = enabled
            switchReminder.setOnCheckedChangeListener { _, isChecked -> onReminderToggled(isChecked) }
            rowReminderTime.isEnabled = enabled
            rowReminderTime.alpha = if (enabled) 1.0f else 0.4f
        }

        viewModel.reminderHour.observe(this) { hour ->
            val minute = viewModel.reminderMinute.value ?: DEFAULT_MINUTE
            updateReminderTimeDisplay(hour, minute)
        }

        viewModel.reminderMinute.observe(this) { minute ->
            val hour = viewModel.reminderHour.value ?: DEFAULT_HOUR
            updateReminderTimeDisplay(hour, minute)
        }

        viewModel.exportResult.observe(this) { result ->
            result ?: return@observe
            val message = if (result.first) {
                getString(R.string.msg_export_success, result.second)
            } else {
                getString(R.string.msg_export_failed)
            }
            Snackbar.make(findViewById(android.R.id.content), message, Snackbar.LENGTH_LONG).show()
            viewModel.clearExportResult()
        }

        viewModel.seedResult.observe(this) { result ->
            result ?: return@observe
            val message = if (result) getString(R.string.msg_seed_success) else getString(R.string.msg_seed_failed)
            Snackbar.make(findViewById(android.R.id.content), message, Snackbar.LENGTH_LONG).show()
            viewModel.clearSeedResult()
        }
    }

    private fun setupListeners() {
        switchReminder.setOnCheckedChangeListener { _, isChecked -> onReminderToggled(isChecked) }

        rowReminderTime.setOnClickListener {
            if (viewModel.reminderEnabled.value == true) {
                showTimePicker()
            }
        }

        cardExportCsv.setOnClickListener {
            viewModel.triggerExport(applicationContext)
        }

        cardSeedData.setOnClickListener {
            viewModel.seedSampleData()
        }
    }

    private fun onReminderToggled(enabled: Boolean) {
        if (enabled) {
            showTimePicker(
                onCancel = {
                    // User cancelled TimePickerDialog — revert switch to OFF
                    viewModel.setReminderEnabled(false)
                    saveReminderPreference(false, DEFAULT_HOUR, DEFAULT_MINUTE)
                },
                onTimeSet = { hour, minute ->
                    viewModel.setReminderEnabled(true)
                    viewModel.setReminderTime(hour, minute)
                    saveReminderPreference(true, hour, minute)
                    scheduleReminderIfNeeded(hour, minute)
                }
            )
        } else {
            viewModel.setReminderEnabled(false)
            viewModel.setReminderTime(DEFAULT_HOUR, DEFAULT_MINUTE)
            saveReminderPreference(false, DEFAULT_HOUR, DEFAULT_MINUTE)
            cancelReminder()
        }
    }

    private fun showTimePicker(
        onCancel: (() -> Unit)? = null,
        onTimeSet: ((Int, Int) -> Unit)? = null
    ) {
        val currentHour   = viewModel.reminderHour.value?.takeIf { it >= 0 } ?: 21
        val currentMinute = viewModel.reminderMinute.value?.takeIf { it >= 0 } ?: 0
        var picked = false
        val dialog = TimePickerDialog(this, { _, hourOfDay, minute ->
            picked = true
            onTimeSet?.invoke(hourOfDay, minute)
        }, currentHour, currentMinute, true) // true = 24-hour format
        dialog.setOnDismissListener { if (!picked) onCancel?.invoke() }
        dialog.show()
    }

    private fun updateReminderTimeDisplay(hour: Int, minute: Int) {
        if (hour < 0 || minute < 0) {
            tvReminderTime.text = getString(R.string.settings_reminder_not_set)
        } else {
            tvReminderTime.text = getString(
                R.string.settings_reminder_time_format,
                hour.toString().padStart(2, '0'),
                minute.toString().padStart(2, '0')
            )
        }
    }

    private fun saveReminderPreference(enabled: Boolean, hour: Int, minute: Int) {
        PreferenceManager.getDefaultSharedPreferences(this).edit()
            .putBoolean(PREF_REMINDER_ENABLED, enabled)
            .putInt(PREF_REMINDER_HOUR, hour)
            .putInt(PREF_REMINDER_MINUTE, minute)
            .apply()
    }

    // ─── WorkManager Scheduling (Plan 05-03) ──────────────────────────────────

    private fun scheduleReminderIfNeeded(hour: Int, minute: Int) {
        // Android 13+ (TIRAMISU) requires runtime POST_NOTIFICATIONS permission
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
                android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                requestPermissions(
                    arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                    REQUEST_NOTIFICATION_PERMISSION
                )
                // Scheduling will be retried in onRequestPermissionsResult
                pendingScheduleHour   = hour
                pendingScheduleMinute = minute
                return
            }
        }
        scheduleReminder(hour, minute)
    }

    private fun scheduleReminder(hour: Int, minute: Int) {
        val initialDelay = calculateDelayToNextOccurrence(hour, minute)
        val reminderRequest = PeriodicWorkRequestBuilder<ReminderWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(initialDelay, TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "daily_reminder",
            ExistingPeriodicWorkPolicy.UPDATE,
            reminderRequest
        )
    }

    private fun calculateDelayToNextOccurrence(hour: Int, minute: Int): Long {
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        // If target time already passed today, schedule for tomorrow
        if (target.timeInMillis <= now.timeInMillis) {
            target.add(Calendar.DAY_OF_YEAR, 1)
        }
        return target.timeInMillis - now.timeInMillis
    }

    private fun cancelReminder() {
        WorkManager.getInstance(this).cancelUniqueWork("daily_reminder")
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_NOTIFICATION_PERMISSION) {
            if (grantResults.isNotEmpty() &&
                grantResults[0] == android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                // Permission granted — proceed with pending schedule
                if (pendingScheduleHour >= 0 && pendingScheduleMinute >= 0) {
                    scheduleReminder(pendingScheduleHour, pendingScheduleMinute)
                }
            } else {
                // Permission denied — revert switch to OFF and reset time display
                viewModel.setReminderEnabled(false)
                viewModel.setReminderTime(DEFAULT_HOUR, DEFAULT_MINUTE)
                saveReminderPreference(false, DEFAULT_HOUR, DEFAULT_MINUTE)
            }
            pendingScheduleHour   = -1
            pendingScheduleMinute = -1
        }
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            android.R.id.home -> { finish(); true }
            else -> super.onOptionsItemSelected(item)
        }
    }
}
