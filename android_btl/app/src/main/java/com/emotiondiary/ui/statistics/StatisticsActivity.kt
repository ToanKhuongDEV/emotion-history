package com.emotiondiary.ui.statistics

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.content.Context
import android.graphics.Color
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.MenuItem
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import androidx.lifecycle.ViewModelProvider
import com.emotiondiary.EmotionDiaryApp
import com.emotiondiary.R
import com.emotiondiary.ui.BaseNavActivity
import com.emotiondiary.ui.ViewModelFactory
import com.github.mikephil.charting.animation.Easing
import com.github.mikephil.charting.charts.LineChart
import com.github.mikephil.charting.charts.PieChart
import com.github.mikephil.charting.components.Legend
import com.github.mikephil.charting.components.LimitLine
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.data.LineData
import com.github.mikephil.charting.data.LineDataSet
import com.github.mikephil.charting.data.PieData
import com.github.mikephil.charting.data.PieDataSet
import com.github.mikephil.charting.data.PieEntry
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton
import android.widget.GridLayout
import android.widget.ProgressBar
import java.util.Calendar

/**
 * StatisticsActivity — Phase 5 full implementation.
 *
 * Shows:
 *  - Mood Calendar: monthly grid, each day coloured by dominant mood
 *  - Weekly AI Summary: bottom sheet generated on demand
 *  - 7-day sentiment LineChart (cubic bezier, filled area)
 *  - All-time mood distribution PieChart (donut style)
 *  - Empty state when fewer than 2 AI-analyzed entries exist
 */
class StatisticsActivity : BaseNavActivity() {

    private lateinit var viewModel: StatisticsViewModel
    private lateinit var lineChart: LineChart
    private lateinit var pieChart: PieChart

    // Card views for entrance animation
    private lateinit var cardSummaryRow: View
    private lateinit var cardLineChart: View
    private lateinit var cardPieChart: View
    private lateinit var btnWeeklySummary: MaterialButton
    private var cardsAnimated = false

    // Calendar views
    private lateinit var tvCalendarMonth: TextView
    private lateinit var btnCalPrev: ImageButton
    private lateinit var btnCalNext: ImageButton
    private lateinit var gridCalendar: GridLayout

    /** Maps mood enum keys to display colors — soft, design-token-aligned palette */
    private val moodColors = mapOf(
        "VUI"          to Color.parseColor("#81C784"),  // soft green
        "BUON"         to Color.parseColor("#64B5F6"),  // soft blue (primary)
        "TUC_GIAN"     to Color.parseColor("#EF9A9A"),  // soft red
        "SO_HAI"       to Color.parseColor("#B39DDB"),  // soft purple (tertiary)
        "CANG_THANG"   to Color.parseColor("#9FA8DA"),  // soft indigo
        "BINH_THUONG"  to Color.parseColor("#90A4AE"),  // soft grey-blue
        "KHAC"         to Color.parseColor("#FFD54F")   // soft amber (secondary)
    )

    /** Maps mood enum keys to Vietnamese display labels */
    private val moodLabels = mapOf(
        "VUI"         to "Vui",
        "BUON"        to "Buồn",
        "TUC_GIAN"    to "Tức giận",
        "SO_HAI"      to "Sợ hãi",
        "CANG_THANG"  to "Căng thẳng",
        "BINH_THUONG" to "Bình thường",
        "KHAC"        to "Khác"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_statistics)

        val toolbar = findViewById<androidx.appcompat.widget.Toolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(false)
        supportActionBar?.title = getString(R.string.title_statistics)

        lineChart = findViewById(R.id.line_chart)
        pieChart  = findViewById(R.id.pie_chart)

        // Calendar views
        tvCalendarMonth = findViewById(R.id.tv_calendar_month_label)
        btnCalPrev      = findViewById(R.id.btn_cal_prev)
        btnCalNext      = findViewById(R.id.btn_cal_next)
        gridCalendar    = findViewById(R.id.grid_calendar)

        // Card views
        cardSummaryRow  = findViewById(R.id.card_summary_row)
        cardLineChart   = findViewById(R.id.card_line_chart)
        cardPieChart    = findViewById(R.id.card_pie_chart)
        btnWeeklySummary = findViewById(R.id.btn_weekly_summary)

        val app = application as EmotionDiaryApp
        val factory = ViewModelFactory(app.repository, app.aiService)
        viewModel = ViewModelProvider(this, factory)[StatisticsViewModel::class.java]

        setupBottomNav(R.id.nav_statistics)
        setupCalendarNav()
        setupCalendarLegend()
        setupWeeklySummaryButton()
        observeViewModel()

        // Load chart once on start, then auto-reload whenever entries change
        viewModel.loadLineChartData()
        viewModel.allEntries.observe(this) { viewModel.loadLineChartData() }
    }

    private fun setupCalendarNav() {
        btnCalPrev.setOnClickListener { viewModel.calendarPrevMonth() }
        btnCalNext.setOnClickListener { viewModel.calendarNextMonth() }
    }

    private fun setupCalendarLegend() {
        // Map legend view IDs → mood keys in the same order as layout_mood_calendar.xml
        val legendItems = listOf(
            R.id.legend_vui         to "VUI",
            R.id.legend_buon        to "BUON",
            R.id.legend_tuc_gian    to "TUC_GIAN",
            R.id.legend_so_hai      to "SO_HAI",
            R.id.legend_cang_thang  to "CANG_THANG",
            R.id.legend_binh_thuong to "BINH_THUONG",
            R.id.legend_khac        to "KHAC"
        )
        for ((viewId, mood) in legendItems) {
            val container = findViewById<android.view.ViewGroup>(viewId)
            val dot   = container.findViewById<android.view.View>(R.id.v_legend_dot)
            val label = container.findViewById<android.widget.TextView>(R.id.tv_legend_label)
            dot.background.setTint(moodColors[mood] ?: android.graphics.Color.GRAY)
            label.text = moodLabels[mood] ?: mood
        }
    }

    private fun setupWeeklySummaryButton() {
        btnWeeklySummary.setOnClickListener {
            showWeeklySummarySheet()
            viewModel.generateWeeklySummary()
        }
    }

    private fun showWeeklySummarySheet() {
        val sheet = BottomSheetDialog(this)
        val view = layoutInflater.inflate(R.layout.bottom_sheet_weekly_summary, null)
        sheet.setContentView(view)

        val layoutLoading = view.findViewById<LinearLayout>(R.id.layout_weekly_loading)
        val layoutSuccess = view.findViewById<androidx.core.widget.NestedScrollView>(R.id.layout_weekly_success)
        val tvSummary     = view.findViewById<TextView>(R.id.tv_weekly_summary)
        val tvError       = view.findViewById<TextView>(R.id.tv_weekly_error)
        val btnClose      = view.findViewById<ImageButton>(R.id.btn_weekly_close)

        btnClose.setOnClickListener {
            sheet.dismiss()
            viewModel.resetWeeklySummary()
        }
        sheet.setOnDismissListener { viewModel.resetWeeklySummary() }

        viewModel.weeklySummaryState.observe(this) { state ->
            when (state) {
                is StatisticsViewModel.WeeklySummaryState.Idle -> {
                    layoutLoading.visibility = View.VISIBLE
                    layoutSuccess.visibility = View.GONE
                    tvError.visibility       = View.GONE
                }
                is StatisticsViewModel.WeeklySummaryState.Loading -> {
                    layoutLoading.visibility = View.VISIBLE
                    layoutSuccess.visibility = View.GONE
                    tvError.visibility       = View.GONE
                }
                is StatisticsViewModel.WeeklySummaryState.Success -> {
                    layoutLoading.visibility = View.GONE
                    layoutSuccess.visibility = View.VISIBLE
                    tvError.visibility       = View.GONE
                    tvSummary.text = state.text
                    // Fade-in khi nội dung xuất hiện
                    tvSummary.alpha = 0f
                    tvSummary.animate()
                        .alpha(1f)
                        .setDuration(400)
                        .setInterpolator(DecelerateInterpolator())
                        .start()
                }
                is StatisticsViewModel.WeeklySummaryState.Error -> {
                    layoutLoading.visibility = View.GONE
                    layoutSuccess.visibility = View.GONE
                    tvError.visibility       = View.VISIBLE
                    tvError.text             = state.message
                }
            }
        }

        sheet.show()
    }

    private fun observeViewModel() {
        val tvEmpty     = findViewById<TextView>(R.id.tv_empty_state)
        val scrollCharts: View = findViewById(R.id.scroll_charts)
        val progressBar = findViewById<ProgressBar>(R.id.progress_bar_statistics)
        val tvTotal     = findViewById<TextView>(R.id.tv_stat_total)
        val tvAvgScore  = findViewById<TextView>(R.id.tv_stat_avg_score)
        val tvMoodEmoji = findViewById<TextView>(R.id.tv_stat_mood_emoji)

        viewModel.isLoading.observe(this) { loading ->
            progressBar.visibility = if (loading) View.VISIBLE else View.GONE
        }

        viewModel.hasEnoughData.observe(this) { sufficient ->
            if (sufficient) {
                tvEmpty.visibility      = View.GONE
                scrollCharts.visibility = View.VISIBLE
                if (!cardsAnimated) {
                    cardsAnimated = true
                    animateCardsEntrance()
                }
            } else {
                tvEmpty.visibility      = View.VISIBLE
                scrollCharts.visibility = View.GONE
            }
        }

        viewModel.totalEntries.observe(this) { count ->
            tvTotal.text = count.toString()
        }

        viewModel.averageScore.observe(this) { avg ->
            tvAvgScore.text = if (avg == null) "--" else String.format("%.2f", avg)
        }

        viewModel.lineChartData.observe(this) { (entries, labels) ->
            setupLineChart(entries, labels)
        }

        viewModel.moodCounts.observe(this) { counts ->
            setupPieChart(counts)
            val dominantMood = counts.maxByOrNull { it.value }?.key
            tvMoodEmoji.text = when (dominantMood) {
                "VUI"         -> "😊"
                "BUON"        -> "😢"
                "TUC_GIAN"    -> "😠"
                "SO_HAI"      -> "😨"
                "CANG_THANG"  -> "😰"
                "BINH_THUONG" -> "😐"
                "KHAC"        -> "🤔"
                else           -> "😐"
            }
        }

        // ── Calendar observers ──────────────────────────────────────────────────
        viewModel.calendarYearMonth.observe(this) { (year, month) ->
            val monthNames = listOf("01","02","03","04","05","06","07","08","09","10","11","12")
            tvCalendarMonth.text = "${monthNames[month]}/$year"
            // Disable next button if already at current month
            val now = Calendar.getInstance()
            btnCalNext.isEnabled = !(year == now.get(Calendar.YEAR) && month == now.get(Calendar.MONTH))
            btnCalNext.alpha = if (btnCalNext.isEnabled) 1f else 0.3f
        }

        viewModel.calendarMoodMap.observe(this) { moodMap ->
            val (year, month) = viewModel.calendarYearMonth.value ?: return@observe
            renderCalendar(year, month, moodMap)
        }
    }

    private fun renderCalendar(year: Int, month: Int, moodMap: Map<Int, String>) {
        gridCalendar.removeAllViews()

        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val firstDayOfWeek = cal.get(Calendar.DAY_OF_WEEK) - 1  // 0=Sun .. 6=Sat
        val daysInMonth    = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val today          = Calendar.getInstance()
        val isCurrentMonth = (year == today.get(Calendar.YEAR) && month == today.get(Calendar.MONTH))
        val todayDay       = today.get(Calendar.DAY_OF_MONTH)

        // Tính cellWidth = chiều rộng grid chia đều 7 cột (không dùng fixed dp)
        // Dùng columnSpec weight để ô thẳng hàng với header
        val totalCols = 7

        // Empty cells before day 1
        repeat(firstDayOfWeek) { col ->
            gridCalendar.addView(makeEmptyCell(col % totalCols))
        }

        // Day cells
        var currentIndex = firstDayOfWeek
        for (day in 1..daysInMonth) {
            val mood = moodMap[day]
            val isFuture = isCurrentMonth && day > todayDay
            gridCalendar.addView(makeDayCell(day, mood, isFuture, currentIndex % totalCols))
            currentIndex++
        }
    }

    private fun makeEmptyCell(col: Int): View {
        return View(this).apply {
            layoutParams = GridLayout.LayoutParams(
                GridLayout.spec(GridLayout.UNDEFINED, 1f),
                GridLayout.spec(col, 1f)
            ).apply {
                width  = 0
                height = (40 * resources.displayMetrics.density).toInt()
                setMargins(2, 2, 2, 2)
            }
        }
    }

    private fun makeDayCell(day: Int, mood: String?, isFuture: Boolean, col: Int): FrameLayout {
        val cellH = (40 * resources.displayMetrics.density).toInt()
        return FrameLayout(this).apply {
            layoutParams = GridLayout.LayoutParams(
                GridLayout.spec(GridLayout.UNDEFINED, 1f),
                GridLayout.spec(col, 1f)
            ).apply {
                width  = 0
                height = cellH
                setMargins(2, 2, 2, 2)
            }

            // Coloured circle background — padded inward so circle doesn't touch edges
            val padPx = (3 * resources.displayMetrics.density).toInt()
            val circle = View(context).apply {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                ).apply { setMargins(padPx, padPx, padPx, padPx) }
                background = androidx.core.content.ContextCompat.getDrawable(
                    context, R.drawable.bg_calendar_day
                )
                if (mood != null && !isFuture) {
                    val color = moodColors[mood] ?: Color.parseColor("#90A4AE")
                    background.setTint(color)
                    alpha = 0.9f
                } else {
                    background.setTint(resolveAttrColor(com.google.android.material.R.attr.colorSurfaceContainerHigh))
                    alpha = if (isFuture) 0.25f else 0.55f
                }
            }
            addView(circle)

            // Day number
            val tv = TextView(context).apply {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
                gravity = Gravity.CENTER
                text    = day.toString()
                textSize = 11f
                setTextColor(
                    if (mood != null && !isFuture)
                        Color.WHITE
                    else
                        resolveAttrColor(com.google.android.material.R.attr.colorOnSurfaceVariant)
                )
            }
            addView(tv)
        }
    }

    private fun setupLineChart(entries: List<Entry>, labels: List<String>) {
        if (entries.isEmpty()) {
            lineChart.clear()
            lineChart.setNoDataText("Không có dữ liệu trong 7 ngày qua")
            lineChart.setNoDataTextColor(resolveAttrColor(android.R.attr.textColorPrimary))
            return
        }

        val primaryColor  = resolveAttrColor(com.google.android.material.R.attr.colorPrimary)
        val onSurface     = resolveAttrColor(com.google.android.material.R.attr.colorOnSurface)
        val surfaceVar    = resolveAttrColor(com.google.android.material.R.attr.colorOnSurfaceVariant)
        val primaryCont   = resolveAttrColor(com.google.android.material.R.attr.colorPrimaryContainer)

        val dataSet = LineDataSet(entries, "Diểm cảm xúc").apply {
            color        = primaryColor
            lineWidth    = 2f
            circleRadius = 4f
            setCircleColor(primaryColor)
            valueTextSize  = 9f
            valueTextColor = onSurface
            mode = LineDataSet.Mode.CUBIC_BEZIER
            setDrawFilled(true)
            fillColor = primaryCont
            fillAlpha = 80
        }

        lineChart.apply {
            data = LineData(dataSet)
            xAxis.apply {
                valueFormatter  = IndexAxisValueFormatter(labels)
                position        = XAxis.XAxisPosition.BOTTOM
                granularity     = 1f
                labelCount      = 7
                setDrawGridLines(false)
                textColor       = surfaceVar
                textSize        = 10f
            }
            axisLeft.apply {
                axisMinimum = -1f
                axisMaximum =  1f
                textColor   = surfaceVar
                textSize    = 10f
                addLimitLine(
                    LimitLine(0f, "").apply {
                        lineColor = surfaceVar
                        lineWidth = 1f
                    }
                )
            }
            axisRight.isEnabled    = false
            description.isEnabled  = false
            legend.apply {
                isEnabled = true
                textColor = onSurface
                textSize  = 11f
            }
            setBackgroundColor(Color.TRANSPARENT)
            setTouchEnabled(true)
            setPinchZoom(false)
            // Vẽ trục Y (chiều cao) trước, rồi vẽ đường X — cảm giác "mọc lên" từ baseline
            animateXY(1200, 600, Easing.EaseInOutCubic, Easing.EaseOutQuart)
            invalidate()
        }
    }

    private fun setupPieChart(counts: Map<String, Int>) {
        if (counts.isEmpty()) return

        val onSurface = resolveAttrColor(com.google.android.material.R.attr.colorOnSurface)
        val holeColor = resolveAttrColor(com.google.android.material.R.attr.colorSurfaceContainerLowest)

        val filtered   = counts.filter { it.value > 0 }
        val pieEntries = filtered.map { (mood, count) ->
            PieEntry(count.toFloat(), moodLabels[mood] ?: mood)
        }
        val colors = filtered.map { (mood, _) ->
            moodColors[mood] ?: Color.GRAY
        }

        val dataSet = PieDataSet(pieEntries, "").apply {
            this.colors    = colors
            valueTextSize  = 12f
            valueTextColor = onSurface
            sliceSpace     = 2f
        }

        pieChart.apply {
            data = PieData(dataSet)
            description.isEnabled = false
            isDrawHoleEnabled     = true
            holeRadius            = 38f
            setHoleColor(holeColor)
            setTransparentCircleAlpha(0)
            legend.apply {
                isEnabled           = true
                orientation         = Legend.LegendOrientation.VERTICAL
                horizontalAlignment = Legend.LegendHorizontalAlignment.RIGHT
                verticalAlignment   = Legend.LegendVerticalAlignment.CENTER
                textSize            = 12f
                textColor           = onSurface
            }
            setEntryLabelColor(onSurface)
            setEntryLabelTextSize(11f)
            setBackgroundColor(Color.TRANSPARENT)
            animateY(1000, Easing.EaseInOutQuart)
            invalidate()
        }
    }

    /**
     * Slide-up + fade-in cho từng card với stagger delay:
     *   card 1 → 0ms, card 2 → 120ms, card 3 → 240ms, nút → 360ms
     */
    private fun animateCardsEntrance() {
        val views = listOf(cardSummaryRow, btnWeeklySummary, cardLineChart, cardPieChart)
        val translateY = 80f  // bắt đầu thấp hơn 80dp
        val stagger = 120L

        views.forEachIndexed { index, view ->
            view.alpha = 0f
            view.translationY = translateY

            val delay = index * stagger
            val fadeIn = ObjectAnimator.ofFloat(view, "alpha", 0f, 1f).apply {
                duration = 450
                interpolator = DecelerateInterpolator()
            }
            val slideUp = ObjectAnimator.ofFloat(view, "translationY", translateY, 0f).apply {
                duration = 500
                interpolator = DecelerateInterpolator(2f)
            }
            AnimatorSet().apply {
                playTogether(fadeIn, slideUp)
                startDelay = delay
                start()
            }
        }
    }

    private fun resolveAttrColor(attr: Int): Int {
        val tv = TypedValue()
        theme.resolveAttribute(attr, tv, true)
        return if (tv.resourceId != 0) getColor(tv.resourceId) else tv.data
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            android.R.id.home -> { finish(); true }
            else -> super.onOptionsItemSelected(item)
        }
    }
}
