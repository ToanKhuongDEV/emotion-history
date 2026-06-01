package com.emotiondiary.ui.detail

import android.content.Intent
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.animation.AnimationUtils
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModelProvider
import com.emotiondiary.EmotionDiaryApp
import com.emotiondiary.R
import com.emotiondiary.ui.ViewModelFactory
import com.emotiondiary.ui.addentry.AddEntryActivity
import com.emotiondiary.utils.MoodColorUtils
import com.emotiondiary.utils.ScoreColorUtils
import com.google.android.material.card.MaterialCardView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * DetailActivity — full view of a single diary entry.
 * Provides:
 *  - Edit / Delete (existing)
 *  - Pin / Bookmark toggle (new)
 *  - Share entry text (new)
 */
class DetailActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_ENTRY_ID = "entry_id"
    }

    private lateinit var viewModel: DetailViewModel
    private var pinMenuItem: MenuItem? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_detail)

        val toolbar = findViewById<Toolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        toolbar.title = getString(R.string.title_detail)

        val tvDate = findViewById<TextView>(R.id.tv_detail_date)
        val chipMood = findViewById<TextView>(R.id.chip_detail_mood)
        val tvContent = findViewById<TextView>(R.id.tv_detail_content)

        val layoutAiEmpty = findViewById<LinearLayout>(R.id.layout_ai_empty)
        val layoutAiData = findViewById<LinearLayout>(R.id.layout_ai_data)
        val chipAiNull = findViewById<TextView>(R.id.chip_ai_null)
        val tvScoreValue = findViewById<TextView>(R.id.tv_detail_score_value)
        val progressScore = findViewById<ProgressBar>(R.id.progress_detail_score)
        val tvSummary = findViewById<TextView>(R.id.tv_detail_summary)
        val tvAdvice = findViewById<TextView>(R.id.tv_detail_advice)

        val cardDailyAdvice = findViewById<MaterialCardView>(R.id.card_daily_advice)
        val tvDailyAdvice = findViewById<TextView>(R.id.tv_detail_daily_advice)
        val cardMoodExercise = findViewById<MaterialCardView>(R.id.card_mood_exercise)
        val tvMoodExerciseTitle = findViewById<TextView>(R.id.tv_mood_exercise_title)
        val tvMoodExerciseBody = findViewById<TextView>(R.id.tv_mood_exercise_body)

        val app = application as EmotionDiaryApp
        val factory = ViewModelFactory(app.repository, app.aiService)
        viewModel = ViewModelProvider(this, factory)[DetailViewModel::class.java]

        val entryId = intent.getIntExtra(EXTRA_ENTRY_ID, 0)
        if (entryId > 0) viewModel.loadEntry(entryId)

        viewModel.entry.observe(this) { entry ->
            entry ?: return@observe
            val dateFormatter = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
            tvDate.text = dateFormatter.format(Date(entry.date))
            tvContent.text = entry.content
            applyMoodChip(chipMood, entry.mood)
            updateMoodExercise(
                entry.mood,
                cardMoodExercise,
                tvMoodExerciseTitle,
                tvMoodExerciseBody
            )

            val score = entry.sentimentScore
            val summary = entry.summary
            val advice = entry.advice

            if (score == null && summary == null && advice == null) {
                layoutAiData.visibility = View.GONE
                layoutAiEmpty.visibility = View.VISIBLE
                applyMoodChip(chipAiNull, null)
            } else {
                layoutAiEmpty.visibility = View.GONE
                layoutAiData.visibility = View.VISIBLE
                tvScoreValue.text = String.format("%.2f", score ?: 0f)
                progressScore.progress = (((score ?: 0f) + 1f) / 2f * 100f).toInt()
                applyScoreBarColor(progressScore, score ?: 0f)
                tvSummary.text = summary ?: ""
                tvAdvice.text = advice ?: ""
            }

            val adviceText = entry.advice
            if (!adviceText.isNullOrBlank()) {
                cardDailyAdvice.visibility = View.VISIBLE
                tvDailyAdvice.text = adviceText
            } else {
                cardDailyAdvice.visibility = View.GONE
            }

            // Update pin icon state in toolbar
            updatePinIcon(entry.isPinned)
        }

        viewModel.deleted.observe(this) { deleted ->
            if (deleted) {
                setResult(RESULT_OK)
                finish()
            }
        }

        // Entrance animation for main content
        animateDetailEntrance()
    }

    override fun onResume() {
        super.onResume()
        val entryId = intent.getIntExtra(EXTRA_ENTRY_ID, 0)
        if (entryId > 0) viewModel.loadEntry(entryId)
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.menu_detail, menu)
        pinMenuItem = menu.findItem(R.id.action_pin)
        // Sync icon after menu is inflated (entry may already be loaded)
        viewModel.entry.value?.let { updatePinIcon(it.isPinned) }
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            android.R.id.home -> {
                onBackPressedDispatcher.onBackPressed()
                true
            }

            R.id.action_pin -> {
                viewModel.togglePin()
                true
            }

            R.id.action_share -> {
                shareEntry()
                true
            }

            R.id.action_edit -> {
                val entry = viewModel.entry.value ?: return true
                val intent = Intent(this, AddEntryActivity::class.java).apply {
                    putExtra(AddEntryActivity.EXTRA_ENTRY_ID, entry.id)
                }
                startActivity(intent)
                true
            }

            R.id.action_delete -> {
                showDeleteConfirmation()
                true
            }

            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun updatePinIcon(isPinned: Boolean) {
        pinMenuItem?.setIcon(
            if (isPinned) R.drawable.ic_bookmark_filled else R.drawable.ic_bookmark
        )
        pinMenuItem?.title = getString(
            if (isPinned) R.string.action_unpin else R.string.action_pin
        )
    }

    private fun shareEntry() {
        val entry = viewModel.entry.value ?: return
        val dateFormatter = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
        val dateStr = dateFormatter.format(Date(entry.date))
        val mood = MoodColorUtils.getMoodDisplay(entry.mood).label
        val shareText = buildString {
            append(getString(R.string.share_entry_header, dateStr)).append('\n')
            append(getString(R.string.share_entry_mood, mood)).append("\n\n")
            append(entry.content)
            if (!entry.summary.isNullOrBlank()) {
                append("\n\n").append(getString(R.string.share_entry_summary, entry.summary))
            }
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        startActivity(Intent.createChooser(intent, getString(R.string.action_share)))
    }

    private fun showDeleteConfirmation() {
        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.dialog_delete_title))
            .setMessage(getString(R.string.dialog_delete_message))
            .setPositiveButton(getString(R.string.action_delete)) { _, _ -> viewModel.delete() }
            .setNegativeButton(getString(R.string.action_cancel), null)
            .show()
    }

    private fun applyMoodChip(chip: TextView, mood: String?) =
        MoodColorUtils.applyMoodChip(chip, mood, this)

    private fun applyScoreBarColor(progressBar: ProgressBar, score: Float) =
        ScoreColorUtils.applyScoreBarColor(progressBar, score)

    private fun updateMoodExercise(
        mood: String?,
        card: MaterialCardView,
        titleView: TextView,
        bodyView: TextView
    ) {
        val exercise = moodExercise(mood)
        if (exercise == null) {
            card.visibility = View.GONE
            return
        }
        card.visibility = View.VISIBLE
        titleView.text = exercise.first
        bodyView.text = exercise.second
    }

    private fun moodExercise(mood: String?): Pair<String, String>? = when (mood) {
        "VUI" -> Pair(
            "Bài tập giữ lại niềm vui",
            "Viết nhanh 3 điều đã làm hôm nay tốt hơn một chút. Chọn 1 điều nhỏ bạn muốn lặp lại vào ngày mai."
        )
        "BUON" -> Pair(
            "Bài tập dịu xuống",
            "Đặt tay lên ngực và thở chậm 5 nhịp. Sau đó viết một câu bắt đầu bằng: Lúc này mình cần..."
        )
        "TUC_GIAN" -> Pair(
            "Bài tập hạ nhiệt",
            "Tạm dừng 60 giây, thả lỏng vai và hàm. Viết ra điều làm bạn bực bằng câu: Mình khó chịu vì..."
        )
        "SO_HAI" -> Pair(
            "Bài tập neo lại hiện tại",
            "Nhìn quanh và gọi tên 5 thứ bạn thấy, 4 âm thanh bạn nghe, 3 điểm cơ thể đang chạm vào ghế hoặc sàn."
        )
        "CANG_THANG" -> Pair(
            "Bài tập xả căng",
            "Thử thở 4-4-6 trong 3 vòng: hít vào 4 giây, giữ 4 giây, thở ra 6 giây. Chọn một việc có thể hoãn lại hôm nay."
        )
        "BINH_THUONG" -> Pair(
            "Bài tập kiểm tra nhẹ",
            "Cho ngày hôm nay một điểm từ 1 đến 5. Viết thêm một việc nhỏ có thể khiến ngày mai dễ chịu hơn."
        )
        "KHAC" -> Pair(
            "Bài tập gọi tên cảm xúc",
            "Chọn 2 từ gần nhất với cảm giác hiện tại, rồi viết một câu: Cảm xúc này đang muốn nhắc mình rằng..."
        )
        else -> null
    }

    /**
     * Staggered entrance animation for the detail screen content sections.
     */
    private fun animateDetailEntrance() {
        val targets = listOf(
            R.id.tv_detail_date,
            R.id.tv_detail_content,
            R.id.card_daily_advice
        )
        val anim = AnimationUtils.loadAnimation(this, R.anim.slide_up_entry)
        targets.forEachIndexed { index, id ->
            val view = findViewById<View>(id) ?: return@forEachIndexed
            val a = AnimationUtils.loadAnimation(this, R.anim.slide_up_entry)
            a.startOffset = index * 80L
            view.startAnimation(a)
        }
    }
}
