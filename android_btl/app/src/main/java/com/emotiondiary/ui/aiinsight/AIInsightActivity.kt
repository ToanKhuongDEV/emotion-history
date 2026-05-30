package com.emotiondiary.ui.aiinsight

import android.content.Intent
import android.os.Bundle
import android.view.MenuItem
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.lifecycle.ViewModelProvider
import com.emotiondiary.EmotionDiaryApp
import com.emotiondiary.R
import com.emotiondiary.ui.ViewModelFactory
import com.emotiondiary.ui.home.HomeActivity
import com.emotiondiary.utils.MoodColorUtils
import com.google.android.material.button.MaterialButton

/**
 * AIInsightActivity — review AI analysis results before saving.
 *
 * Phase 3 redesign: MoodHeroCard (emoji + label), ScoreCard (32sp number),
 * InsightQuoteCard (italic summary), AdviceCard — then original text, then buttons.
 *
 * Decision D-06: shows original text + all AI fields.
 * Decision D-08: two action buttons: save + retry.
 * Decision D-09: save navigates to Home with clear back stack.
 * Decision D-05: retry finish() → returns to AddEntry.
 */
class AIInsightActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_CONTENT = "content"
        const val EXTRA_MOOD = "mood"
        const val EXTRA_SCORE = "score"
        const val EXTRA_SUMMARY = "summary"
        const val EXTRA_ADVICE = "advice"
        const val EXTRA_ENTRY_ID = "entry_id"
    }

    private lateinit var viewModel: AIInsightViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_ai_insight)

        val toolbar = findViewById<Toolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        toolbar.title = getString(R.string.title_ai_insight)

        // Extract Intent extras
        val content = intent.getStringExtra(EXTRA_CONTENT) ?: ""
        val mood = intent.getStringExtra(EXTRA_MOOD) ?: "BINH_THUONG"
        val score = intent.getFloatExtra(EXTRA_SCORE, 0.0f)
        val summary = intent.getStringExtra(EXTRA_SUMMARY) ?: ""
        val advice = intent.getStringExtra(EXTRA_ADVICE) ?: ""
        val entryId = intent.getIntExtra(EXTRA_ENTRY_ID, 0)

        // Bind views
        val tvOriginalContent = findViewById<TextView>(R.id.tv_original_content)
        val tvMoodEmoji = findViewById<TextView>(R.id.tv_mood_emoji)
        val tvMoodLabel = findViewById<TextView>(R.id.tv_mood_label)
        val tvScoreValue = findViewById<TextView>(R.id.tv_score_value)
        val tvSummary = findViewById<TextView>(R.id.tv_summary)
        val tvAdvice = findViewById<TextView>(R.id.tv_advice)
        val btnSave = findViewById<MaterialButton>(R.id.btn_save)
        val btnRetry = findViewById<MaterialButton>(R.id.btn_retry)

        // Populate views
        tvOriginalContent.text = content

        // MoodHeroCard — emoji + label from shared utility (INS-01)
        val (emoji, label) = MoodColorUtils.moodEmojiAndLabel(mood)
        tvMoodEmoji.text = emoji
        tvMoodLabel.text = label

        // ScoreCard — formatted numeric score (INS-02)
        tvScoreValue.text = String.format("%.2f", score)

        // InsightQuoteCard — italic summary (INS-03)
        tvSummary.text = summary

        // AdviceCard — advice text (INS-04)
        tvAdvice.text = advice

        // Set up ViewModel — AIInsightViewModel only needs repository
        val app = application as EmotionDiaryApp
        val factory = ViewModelFactory(app.repository)
        viewModel = ViewModelProvider(this, factory)[AIInsightViewModel::class.java]

        // "Lưu nhật ký" → save to Room then navigate to Home
        btnSave.setOnClickListener {
            viewModel.saveEntry(entryId, content, mood, score, summary, advice)
        }

        // "Phân tích lại" → go back to AddEntry (finish removes this from stack)
        btnRetry.setOnClickListener {
            finish()
        }

        // Observe save completion → navigate to Home with clear back stack (D-09)
        // D-01: null-reset before navigation prevents re-navigation if Activity recreated
        viewModel.saved.observe(this) { saved ->
            if (saved) {
                viewModel.clearSaved() // D-01: reset before navigation to prevent re-trigger
                val intent = Intent(this, HomeActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
                }
                startActivity(intent)
                finish()
            }
        }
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

}
