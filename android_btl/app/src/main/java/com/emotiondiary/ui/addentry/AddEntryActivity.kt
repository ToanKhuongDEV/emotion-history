package com.emotiondiary.ui.addentry

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.content.Intent
import android.os.Bundle
import android.view.HapticFeedbackConstants
import android.view.MenuItem
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.inputmethod.InputMethodManager
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.lifecycle.ViewModelProvider
import com.emotiondiary.EmotionDiaryApp
import com.emotiondiary.R
import com.emotiondiary.ui.ViewModelFactory
import com.emotiondiary.ui.aiinsight.AIInsightActivity
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import java.time.LocalDate

/**
 * AddEntryActivity — shared Activity for creating and editing diary entries.
 *
 * Phase 2 redesign: DateSection, PromptChips, EditorToolbar (mood picker),
 * dual save buttons (direct save + AI analyze), SuggestionCard, GrowthCard.
 *
 * D-04: selectedMoodOverride stored in Activity (not ViewModel).
 * D-06: btn_save_direct validates content → saveDirectly() → finish().
 * D-07: btn_save_direct is GONE in edit mode (entryId > 0).
 */
class AddEntryActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_ENTRY_ID = "entry_id"
    }

    private lateinit var viewModel: AddEntryViewModel

    // Existing views
    private lateinit var tilContent: TextInputLayout
    private lateinit var etContent: TextInputEditText
    private lateinit var btnAnalyze: MaterialButton
    private lateinit var progressBar: ProgressBar
    private lateinit var tvError: TextView
    private lateinit var tvLoadingMessage: TextView

    // Phase 2 new views
    private lateinit var tvDateHeader: TextView
    private lateinit var chipPrompt1: Chip
    private lateinit var chipPrompt2: Chip
    private lateinit var chipPrompt3: Chip
    private lateinit var btnAttachment: TextView    // no-op placeholder
    private lateinit var btnEmojiPicker: TextView   // triggers mood picker (D-15)
    private lateinit var btnSaveDirect: MaterialButton // direct save (D-05, D-06, D-07)

    private var entryId: Int = 0

    /** Activity-level mood override, set by mood picker (D-04). */
    private var selectedMoodOverride: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add_entry)

        val toolbar = findViewById<Toolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        // Bind existing views
        tilContent = findViewById(R.id.til_content)
        etContent = findViewById(R.id.et_content)
        btnAnalyze = findViewById(R.id.btn_analyze)
        progressBar = findViewById(R.id.progress_bar)
        tvError = findViewById(R.id.tv_error)
        tvLoadingMessage = findViewById(R.id.tv_loading_message)

        // Bind Phase 2 new views
        tvDateHeader = findViewById(R.id.tv_date_header)
        chipPrompt1 = findViewById(R.id.chip_prompt_1)
        chipPrompt2 = findViewById(R.id.chip_prompt_2)
        chipPrompt3 = findViewById(R.id.chip_prompt_3)
        btnAttachment = findViewById(R.id.btn_attachment)
        btnEmojiPicker = findViewById(R.id.btn_emoji_picker)
        btnSaveDirect = findViewById(R.id.btn_save_direct)

        entryId = intent.getIntExtra(EXTRA_ENTRY_ID, 0)
        val isEditMode = entryId > 0

        // Toolbar title
        toolbar.title = if (isEditMode) {
            getString(R.string.title_edit_entry)
        } else {
            getString(R.string.title_add_entry)
        }

        // Set up ViewModel
        val app = application as EmotionDiaryApp
        val factory = ViewModelFactory(app.repository, app.aiService)
        viewModel = ViewModelProvider(this, factory)[AddEntryViewModel::class.java]

        // ADD-01: Date header
        setDateHeader()

        // ADD-02 / ADD-03: Prompt chips → append text to editor
        chipPrompt1.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
            etContent.append(getString(R.string.chip_prompt_smile))
        }
        chipPrompt2.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
            etContent.append(getString(R.string.chip_prompt_lesson))
        }
        chipPrompt3.setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
            etContent.append(getString(R.string.chip_prompt_peace))
        }

        // Staggered entrance animation for prompt chips
        animatePromptChips()

        // ADD-04 / ADD-05: Emoji picker trigger
        btnEmojiPicker.setOnClickListener { showMoodPicker() }

        // D-07: hide direct save button in edit mode
        btnSaveDirect.visibility = if (isEditMode) View.GONE else View.VISIBLE

        // D-06: direct save click — haptic + validation
        btnSaveDirect.setOnClickListener { view ->
            view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            val content = etContent.text?.toString()?.trim() ?: ""
            if (content.isBlank()) {
                tilContent.error = getString(R.string.error_content_empty)
                return@setOnClickListener
            }
            tilContent.error = null
            btnSaveDirect.isEnabled = false
            val mood = selectedMoodOverride ?: "BINH_THUONG"
            viewModel.saveDirectly(content, mood)
        }

        // Observe direct save completion — finish() only after coroutine completes (race condition fix)
        viewModel.savedDirect.observe(this) { saved ->
            if (saved) {
                viewModel.clearSavedDirect()
                finish()
            }
        }

        // Edit mode: load and pre-fill entry
        if (isEditMode) {
            viewModel.loadEntry(entryId)
        }

        viewModel.entry.observe(this) { entry ->
            entry?.let {
                if (etContent.text.isNullOrEmpty()) {
                    etContent.setText(it.content)
                }
            }
        }

        // "Phân tích bằng AI" button click
        btnAnalyze.setOnClickListener { view ->
            view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            val content = etContent.text?.toString()?.trim() ?: ""
            if (content.isBlank()) {
                tilContent.error = getString(R.string.error_content_empty)
                return@setOnClickListener
            }
            tilContent.error = null
            tvError.visibility = View.GONE
            viewModel.analyzeContent(content)
        }

        // Observe loading state
        viewModel.isLoading.observe(this) { loading ->
            btnAnalyze.isEnabled = !loading
            progressBar.visibility = if (loading) View.VISIBLE else View.GONE
        }

        // Observe loading message
        viewModel.loadingMessage.observe(this) { message ->
            if (message.isNullOrEmpty()) {
                tvLoadingMessage.visibility = View.GONE
                tvLoadingMessage.text = ""
            } else {
                tvLoadingMessage.visibility = View.VISIBLE
                tvLoadingMessage.text = message
            }
        }

        // Observe error
        viewModel.error.observe(this) { errorMsg ->
            if (errorMsg != null) {
                tvError.text = errorMsg
                tvError.visibility = View.VISIBLE
                Snackbar.make(
                    findViewById(android.R.id.content),
                    errorMsg,
                    Snackbar.LENGTH_LONG
                ).show()
            } else {
                tvError.visibility = View.GONE
            }
        }

        // Observe analysis result → navigate to AIInsight
        viewModel.analysisResult.observe(this) { result ->
            if (result != null) {
                val content = etContent.text?.toString()?.trim() ?: ""
                val intent = Intent(this, AIInsightActivity::class.java).apply {
                    putExtra(AIInsightActivity.EXTRA_CONTENT, content)
                    putExtra(AIInsightActivity.EXTRA_MOOD, result.mood)
                    putExtra(AIInsightActivity.EXTRA_SCORE, result.score)
                    putExtra(AIInsightActivity.EXTRA_SUMMARY, result.summary)
                    putExtra(AIInsightActivity.EXTRA_ADVICE, result.advice)
                    putExtra(AIInsightActivity.EXTRA_ENTRY_ID, entryId)
                }
                startActivity(intent)
                viewModel.clearAnalysisResult()
            }
        }
    }

    /** ADD-01: Sets the date header text using today's date (D-14). */
    private fun setDateHeader() {
        val today = LocalDate.now()
        tvDateHeader.text = getString(R.string.date_header_format, today.dayOfMonth, today.monthValue)
    }

    /**
     * Staggered slide-up + fade-in entrance for the 3 prompt chips.
     * Each chip starts 40px below with alpha=0 (set in XML) and reveals
     * with a 100ms cascade — chip1 first, chip2 after 100ms, chip3 after 200ms.
     */
    private fun animatePromptChips() {
        val chips = listOf(chipPrompt1, chipPrompt2, chipPrompt3)
        val interpolator = DecelerateInterpolator()
        val translationPx = 40f
        val durationMs = 400L

        chips.forEachIndexed { index, chip ->
            val startDelay = (index * 100L)
            val fadeIn = ObjectAnimator.ofFloat(chip, View.ALPHA, 0f, 1f)
            val slideUp = ObjectAnimator.ofFloat(chip, View.TRANSLATION_Y, translationPx, 0f)

            AnimatorSet().apply {
                playTogether(fadeIn, slideUp)
                duration = durationMs
                this.startDelay = startDelay
                this.interpolator = interpolator
                start()
            }
        }
    }

    /**
     * ADD-04 / ADD-05: Shows the mood picker BottomSheetDialog (D-01).
     * Each mood button sets selectedMoodOverride + updates btnEmojiPicker label (D-03).
     */
    private fun showMoodPicker() {
        val dialog = BottomSheetDialog(this)
        val sheetView = layoutInflater.inflate(R.layout.bottom_sheet_mood_picker, null)
        dialog.setContentView(sheetView)

        // Mood→(key, emoji, label) — matches moodEmoji() in DiaryAdapter.kt (D-02)
        // Note: CANG_THANG added to ensure picker consistency with display/AI analysis code.
        val moods = listOf(
            Triple("VUI",          "😊", "Vui"),
            Triple("BUON",         "😢", "Buồn"),
            Triple("BINH_THUONG",  "😐", "Bình thường"),
            Triple("TUC_GIAN",     "😠", "Tức giận"),
            Triple("SO_HAI",       "😨", "Sợ hãi"),
            Triple("CANG_THANG",   "😰", "Căng thẳng"),
            Triple("KHAC",         "😶", "Khác")
        )
        val buttonIds = listOf(
            R.id.mood_btn_vui,
            R.id.mood_btn_buon,
            R.id.mood_btn_binh_thuong,
            R.id.mood_btn_tuc_gian,
            R.id.mood_btn_so_hai,
            R.id.mood_btn_cang_thang,
            R.id.mood_btn_khac
        )

        moods.zip(buttonIds).forEach { (mood, btnId) ->
            val (key, emoji, label) = mood
            sheetView.findViewById<TextView>(btnId).setOnClickListener {
                selectedMoodOverride = key
                updateMoodButton(emoji, label)
                dialog.dismiss()
            }
        }

        dialog.show()
    }

    /**
     * D-03: Updates the emoji picker button label to show the selected mood emoji + label.
     * btnEmojiPicker is a TextView so text can be updated freely.
     */
    private fun updateMoodButton(emoji: String, label: String) {
        btnEmojiPicker.text = "$emoji $label"
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            android.R.id.home -> {
                finish()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    /**
     * Dismiss keyboard when user taps outside any EditText.
     */
    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_DOWN) {
            val focused = currentFocus
            if (focused is android.widget.EditText) {
                val rect = android.graphics.Rect()
                focused.getGlobalVisibleRect(rect)
                if (!rect.contains(event.rawX.toInt(), event.rawY.toInt())) {
                    focused.clearFocus()
                    val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
                    imm.hideSoftInputFromWindow(focused.windowToken, 0)
                }
            }
        }
        return super.dispatchTouchEvent(event)
    }
}
