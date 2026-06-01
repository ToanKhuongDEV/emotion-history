package com.emotiondiary.ui.home

import android.content.Intent
import android.os.Bundle
import android.view.HapticFeedbackConstants
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.core.widget.NestedScrollView
import com.emotiondiary.ui.BaseNavActivity
import androidx.appcompat.widget.Toolbar
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.emotiondiary.BuildConfig
import com.emotiondiary.EmotionDiaryApp
import com.emotiondiary.R
import com.emotiondiary.ui.ViewModelFactory
import com.emotiondiary.ui.addentry.AddEntryActivity
import com.emotiondiary.ui.detail.DetailActivity
import com.emotiondiary.ui.search.SearchActivity
import com.google.android.material.card.MaterialCardView
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton
import com.emotiondiary.utils.SeedDataHelper
import com.google.android.material.snackbar.Snackbar
import java.util.Calendar

/**
 * HomeActivity — diary list screen.
 *
 * UX enhancements (v2):
 *  - ExtendedFAB: shows label at top, shrinks on scroll, hides when scrolling down
 *  - Swipe-to-delete on list items with Undo Snackbar
 *  - Haptic feedback on FAB tap, CTA tap, item swipe
 *  - Staggered entrance animation for list items (in DiaryAdapter)
 */
class HomeActivity : BaseNavActivity() {

    private lateinit var viewModel: HomeViewModel
    private lateinit var adapter: DiaryAdapter
    private lateinit var fab: ExtendedFloatingActionButton
    private lateinit var nestedScrollView: NestedScrollView

    // Track scroll direction for FAB show/hide
    private var lastScrollY = 0
    private var isScrollingDown = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_home)

        val toolbar = findViewById<Toolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)

        // DEBUG ONLY: LongPress toolbar to seed demo data
        if (BuildConfig.DEBUG) {
            toolbar.setOnLongClickListener {
                val app = application as EmotionDiaryApp
                SeedDataHelper.seedDemoData(app.repository, lifecycleScope)
                Toast.makeText(this, getString(R.string.msg_demo_seeded), Toast.LENGTH_SHORT).show()
                true
            }
        }

        val recyclerView = findViewById<RecyclerView>(R.id.rv_diary_list)
        val emptyStateLayout = findViewById<View>(R.id.layout_empty_state)
        fab = findViewById(R.id.fab_add_entry)
        nestedScrollView = findViewById(R.id.nested_scroll_home)
        val btnEmptyCta = emptyStateLayout.findViewById<Button>(R.id.btn_empty_cta)

        // Streak card views
        val streakCard = findViewById<View>(R.id.streak_card)
        val tvStreakCurrent = streakCard.findViewById<TextView>(R.id.tv_streak_current)
        val tvStreakLongest = streakCard.findViewById<TextView>(R.id.tv_streak_longest)
        val tvStreakTotal   = streakCard.findViewById<TextView>(R.id.tv_streak_total)

        // Set up adapter with item click callback
        adapter = DiaryAdapter { entry ->
            val intent = Intent(this, DetailActivity::class.java).apply {
                putExtra(DetailActivity.EXTRA_ENTRY_ID, entry.id)
            }
            startActivity(intent)
            transitionOpen(R.anim.fade_in, R.anim.slide_fade_exit)
        }
        recyclerView.adapter = adapter
        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.setHasFixedSize(false)

        // ── Swipe-to-delete ──────────────────────────────────────────────────────
        val swipeCallback = object : ItemTouchHelper.SimpleCallback(
            0, ItemTouchHelper.LEFT or ItemTouchHelper.RIGHT
        ) {
            override fun onMove(rv: RecyclerView, vh: RecyclerView.ViewHolder,
                                target: RecyclerView.ViewHolder) = false

            override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {
                val position = viewHolder.bindingAdapterPosition
                if (position == RecyclerView.NO_POSITION || position >= adapter.currentList.size) {
                    val fallbackPosition = viewHolder.absoluteAdapterPosition
                    if (fallbackPosition != RecyclerView.NO_POSITION) {
                        adapter.notifyItemChanged(fallbackPosition)
                    }
                    return
                }
                val deletedEntry = adapter.currentList[position]

                // Haptic feedback for swipe
                viewHolder.itemView.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)

                viewModel.deleteEntry(deletedEntry)

                Snackbar.make(
                    findViewById(android.R.id.content),
                    getString(R.string.msg_entry_deleted),
                    Snackbar.LENGTH_LONG
                ).setAction(getString(R.string.action_undo)) {
                    viewModel.restoreEntry(deletedEntry)
                }.setAnchorView(fab).show()
            }
        }
        ItemTouchHelper(swipeCallback).attachToRecyclerView(recyclerView)

        // ── ViewModel ─────────────────────────────────────────────────────────────
        val app = application as EmotionDiaryApp
        val factory = ViewModelFactory(app.repository, app.aiService)
        viewModel = ViewModelProvider(this, factory)[HomeViewModel::class.java]

        viewModel.entries.observe(this) { entries ->
            adapter.submitList(entries)
            if (entries.isEmpty()) {
                recyclerView.visibility = View.GONE
                emptyStateLayout.visibility = View.VISIBLE
                streakCard.visibility = View.GONE
            } else {
                recyclerView.visibility = View.VISIBLE
                emptyStateLayout.visibility = View.GONE
                streakCard.visibility = View.VISIBLE
            }
        }

        viewModel.streakInfo.observe(this) { info ->
            tvStreakCurrent.text = info.currentStreak.toString()
            tvStreakLongest.text = info.longestStreak.toString()
            tvStreakTotal.text   = info.totalDays.toString()
        }

        // ── FAB ──────────────────────────────────────────────────────────────────
        fab.setOnClickListener { view ->
            view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            startActivity(Intent(this, AddEntryActivity::class.java))
            transitionOpen(R.anim.slide_up_entry, R.anim.slide_down_exit)
        }

        btnEmptyCta.setOnClickListener { view ->
            view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            startActivity(Intent(this, AddEntryActivity::class.java))
            transitionOpen(R.anim.slide_up_entry, R.anim.slide_down_exit)
        }

        // ── FAB auto-hide on scroll ───────────────────────────────────────────────
        nestedScrollView.setOnScrollChangeListener(
            NestedScrollView.OnScrollChangeListener { _, _, scrollY, _, oldScrollY ->
                val delta = scrollY - oldScrollY
                when {
                    delta > 12 && !isScrollingDown -> {
                        // Scrolling down → shrink then hide FAB
                        isScrollingDown = true
                        fab.shrink()
                        fab.hide()
                    }
                    delta < -12 && isScrollingDown -> {
                        // Scrolling up → show and extend FAB
                        isScrollingDown = false
                        fab.show()
                        fab.extend()
                    }
                    scrollY == 0 -> {
                        // At top → always extended
                        isScrollingDown = false
                        fab.show()
                        fab.extend()
                    }
                }
                lastScrollY = scrollY
            }
        )

        // ── Bottom Navigation ─────────────────────────────────────────────────────
        setupBottomNav(R.id.nav_home)

        // ── Search shortcut ───────────────────────────────────────────────────────
        val cardSearchShortcut = findViewById<MaterialCardView>(R.id.card_search_shortcut)
        cardSearchShortcut.setOnClickListener { view ->
            view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
            startActivity(Intent(this, SearchActivity::class.java))
            transitionOpen(R.anim.fade_in, R.anim.slide_fade_exit)
        }

        // HOME-01: Time-based greeting
        updateGreeting()
    }

    override fun onResume() {
        super.onResume()
        updateGreeting()
        animateEntrance(R.id.tv_greeting)
        // Ensure FAB is shown and extended when returning to Home
        fab.show()
        fab.extend()
        isScrollingDown = false
    }

    private fun updateGreeting() {
        val tvGreeting = findViewById<TextView>(R.id.tv_greeting)
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        tvGreeting.text = when (hour) {
            in 6..11  -> getString(R.string.greeting_morning)
            in 12..17 -> getString(R.string.greeting_afternoon)
            else      -> getString(R.string.greeting_evening)
        }
    }
}
