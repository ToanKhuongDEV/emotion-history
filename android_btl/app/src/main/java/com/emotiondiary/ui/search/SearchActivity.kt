package com.emotiondiary.ui.search

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.HapticFeedbackConstants
import android.view.MenuItem
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.LinearLayout
import com.emotiondiary.ui.BaseNavActivity
import androidx.appcompat.widget.Toolbar
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.emotiondiary.EmotionDiaryApp
import com.emotiondiary.R
import com.emotiondiary.ui.ViewModelFactory
import com.emotiondiary.ui.detail.DetailActivity
import com.emotiondiary.ui.home.DiaryAdapter
import com.emotiondiary.utils.MoodColorUtils
import com.google.android.material.chip.Chip

/**
 * SearchActivity — combined keyword search + mood filter screen.
 * Decisions: D-05 (instant search / debounce in ViewModel), D-06 (HorizontalScrollView chips,
 * single-select, tap-to-deselect), D-07 (single screen), D-08 (show all on open),
 * D-09 (new Activity, result taps → DetailActivity).
 *
 * Debounce has been moved to SearchViewModel (coroutine-based), eliminating
 * the Handler and Runnable that previously lived in this Activity.
 */
class SearchActivity : BaseNavActivity() {

    private lateinit var viewModel: SearchViewModel
    private lateinit var adapter: DiaryAdapter

    // D-06: current selected mood; null = "Tất cả" = no mood filter
    private var currentMood: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_search)

        val toolbar = findViewById<Toolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(false)

        // Bottom navigation — wire up tab switching
        setupBottomNav(R.id.nav_search)

        val etSearch    = findViewById<EditText>(R.id.et_search)
        val rvResults   = findViewById<RecyclerView>(R.id.rv_search_results)
        val layoutEmpty = findViewById<LinearLayout>(R.id.layout_search_empty)

        val chipAll        = findViewById<Chip>(R.id.chip_all)
        val chipVui        = findViewById<Chip>(R.id.chip_vui)
        val chipBuon       = findViewById<Chip>(R.id.chip_buon)
        val chipTucGian    = findViewById<Chip>(R.id.chip_tuc_gian)
        val chipSoHai      = findViewById<Chip>(R.id.chip_so_hai)
        val chipCangThang  = findViewById<Chip>(R.id.chip_cang_thang)
        val chipBinhThuong = findViewById<Chip>(R.id.chip_binh_thuong)
        val chipKhac       = findViewById<Chip>(R.id.chip_khac)

        // Apply mood chip colors via MoodColorUtils (night-aware palette)
        applyMoodChipColor(chipAll,        null)
        applyMoodChipColor(chipVui,        "VUI")
        applyMoodChipColor(chipBuon,       "BUON")
        applyMoodChipColor(chipTucGian,    "TUC_GIAN")
        applyMoodChipColor(chipSoHai,      "SO_HAI")
        applyMoodChipColor(chipCangThang,  "CANG_THANG")
        applyMoodChipColor(chipBinhThuong, "BINH_THUONG")
        applyMoodChipColor(chipKhac,       "KHAC")

        // Map chips to their mood values (null = "Tất cả" = all moods)
        val moodChips = mapOf(
            chipAll        to null,
            chipVui        to "VUI",
            chipBuon       to "BUON",
            chipTucGian    to "TUC_GIAN",
            chipSoHai      to "SO_HAI",
            chipCangThang  to "CANG_THANG",
            chipBinhThuong to "BINH_THUONG",
            chipKhac       to "KHAC"
        )

        // ViewModel setup via shared ViewModelFactory
        val app = application as EmotionDiaryApp
        viewModel = ViewModelProvider(this, ViewModelFactory(app.repository))[SearchViewModel::class.java]

        // DiaryAdapter reuse from ui.home package
        adapter = DiaryAdapter { entry ->
            val intent = Intent(this, DetailActivity::class.java).apply {
                putExtra(DetailActivity.EXTRA_ENTRY_ID, entry.id)
            }
            startActivity(intent)
        }
        rvResults.adapter = adapter
        rvResults.layoutManager = LinearLayoutManager(this)

        // Observer registered exactly once in onCreate()
        viewModel.results.observe(this) { entries ->
            adapter.submitList(entries)
            if (entries.isEmpty()) {
                rvResults.visibility = View.GONE
                layoutEmpty.visibility = View.VISIBLE
            } else {
                rvResults.visibility = View.VISIBLE
                layoutEmpty.visibility = View.GONE
            }
        }

        // D-05: TextWatcher — debounce lives in ViewModel via coroutine Job.cancel()
        etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                viewModel.search(s?.toString() ?: "", currentMood, debounce = true)
            }
        })

        // D-06: Chip click handlers — single-select, tap active chip to deselect
        moodChips.forEach { (chip, mood) ->
            chip.setOnClickListener {
                chip.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                currentMood = if (currentMood == mood && mood != null) null else mood
                updateChipSelection(moodChips)
                viewModel.search(etSearch.text.toString(), currentMood, debounce = false)
            }
        }
        updateChipSelection(moodChips)

        // D-08: Show all entries immediately on open
        viewModel.search("", null, debounce = false)

        // Auto-focus search bar and open keyboard immediately
        etSearch.requestFocus()
        etSearch.postDelayed({
            val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
            imm.showSoftInput(etSearch, InputMethodManager.SHOW_IMPLICIT)
        }, 150)
    }

    // Refresh results on return from DetailActivity (entry may have been edited/deleted)
    override fun onResume() {
        super.onResume()
        if (::viewModel.isInitialized) {
            val etSearch = findViewById<EditText>(R.id.et_search)
            viewModel.search(etSearch?.text?.toString() ?: "", currentMood, debounce = false)
        }
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            android.R.id.home -> { finish(); true }
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun updateChipSelection(moodChips: Map<Chip, String?>) {
        moodChips.forEach { (chip, mood) ->
            chip.isChecked = (currentMood == mood)
        }
        val chipAll = moodChips.entries.first { it.value == null }.key
        chipAll.isChecked = (currentMood == null)
    }

    /**
     * Applies chip background/text color using night-aware MoodColorUtils palette.
     *
     * Critical: we only set COLOR, never text — chip labels are defined in XML/resources.
     * Using chipBackgroundColor (not chip.background) to properly target Material Chip rendering.
     */
    private fun applyMoodChipColor(chip: Chip, mood: String?) {
        val display = MoodColorUtils.getMoodDisplay(mood, this)
        chip.chipBackgroundColor = ColorStateList.valueOf(Color.parseColor(display.bgHex))
        chip.setTextColor(Color.parseColor(display.fgHex))
        chip.chipStrokeWidth = 0f
    }
}
