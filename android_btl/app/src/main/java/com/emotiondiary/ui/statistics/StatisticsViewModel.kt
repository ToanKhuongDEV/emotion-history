package com.emotiondiary.ui.statistics

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.asLiveData
import androidx.lifecycle.map
import androidx.lifecycle.viewModelScope
import com.emotiondiary.data.entity.DiaryEntry
import com.emotiondiary.data.remote.OpenRouterService
import com.emotiondiary.data.repository.DiaryRepository
import com.github.mikephil.charting.data.Entry
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * StatisticsViewModel — data transformation for Phase 5 statistics screen.
 *
 * Responsibilities:
 *  - Observe all entries via Flow → hasEnoughData gate (min 2 AI-analyzed entries)
 *  - Derive PieChart data: count per mood across ALL entries
 *  - Derive LineChart data: average sentimentScore per day for last 7 calendar days
 *  - Derive Mood Calendar data: dominant mood per day for a selected month
 *  - Generate Weekly AI Summary on demand via OpenRouterService
 */
class StatisticsViewModel(
    private val repository: DiaryRepository,
    private val aiService: OpenRouterService? = null
) : ViewModel() {

    // Raw all-entries stream (Flow → LiveData via asLiveData())
    val allEntries: LiveData<List<DiaryEntry>> = repository.getAllEntriesFlow().asLiveData()

    /**
     * True when at least 2 entries have a non-null sentimentScore.
     * Controls empty-state vs chart visibility.
     */
    val hasEnoughData: LiveData<Boolean> = allEntries.map { list ->
        list.count { it.sentimentScore != null } >= 2
    }

    /**
     * Total count of ALL diary entries (for the "Nhật ký" summary card).
     */
    val totalEntries: LiveData<Int> = allEntries.map { it.size }

    /**
     * Average sentimentScore across all entries that have been AI-analyzed.
     * Returns null when no entries have a score yet.
     */
    val averageScore: LiveData<Float?> = allEntries.map { list ->
        val scored = list.mapNotNull { it.sentimentScore }
        if (scored.isEmpty()) null else scored.average().toFloat()
    }

    /**
     * Count of each mood across ALL entries (for PieChart).
     * Only entries with a non-null mood are counted.
     */
    val moodCounts: LiveData<Map<String, Int>> = allEntries.map { list ->
        val counts = mutableMapOf<String, Int>()
        for (entry in list) {
            val mood = entry.mood ?: continue
            counts[mood] = (counts[mood] ?: 0) + 1
        }
        counts
    }

    /**
     * LineChart data for the last 7 calendar days.
     * Pair(entries, labels):
     *   - entries: MPAndroidChart Entry list (index = day offset 0..6, value = avg score)
     *   - labels: 7 X-axis labels ["dd/MM", ..., "dd/MM"] oldest → newest
     */
    private val _lineChartData = MutableLiveData<Pair<List<Entry>, List<String>>>()
    val lineChartData: LiveData<Pair<List<Entry>, List<String>>> = _lineChartData

    private val _isLoading = MutableLiveData(false)
    /** True while 7-day chart data is being fetched from Room (UX-01). */
    val isLoading: LiveData<Boolean> = _isLoading

    // ── Mood Calendar ─────────────────────────────────────────────────────────

    /**
     * Currently displayed calendar month (year * 100 + month, e.g. 202504 = April 2025).
     * Used by StatisticsActivity to render the month label.
     */
    private val _calendarYearMonth = MutableLiveData<Pair<Int, Int>>()  // (year, month 0-based)
    val calendarYearMonth: LiveData<Pair<Int, Int>> = _calendarYearMonth

    /**
     * Map of dayOfMonth → dominant mood string for the currently displayed month.
     * Only days that have at least one entry with a mood are included.
     */
    private val _calendarMoodMap = MutableLiveData<Map<Int, String>>()
    val calendarMoodMap: LiveData<Map<Int, String>> = _calendarMoodMap

    // ── Weekly AI Summary ─────────────────────────────────────────────────────

    sealed class WeeklySummaryState {
        object Idle : WeeklySummaryState()
        object Loading : WeeklySummaryState()
        data class Success(val text: String) : WeeklySummaryState()
        data class Error(val message: String) : WeeklySummaryState()
    }

    private val _weeklySummaryState = MutableLiveData<WeeklySummaryState>(WeeklySummaryState.Idle)
    val weeklySummaryState: LiveData<WeeklySummaryState> = _weeklySummaryState

    // ─────────────────────────────────────────────────────────────────────────

    init {
        // Default calendar = current month
        val now = Calendar.getInstance()
        _calendarYearMonth.value = Pair(now.get(Calendar.YEAR), now.get(Calendar.MONTH))
        loadCalendarMonth(now.get(Calendar.YEAR), now.get(Calendar.MONTH))
    }

    /**
     * Load 7-day data from repository and post to lineChartData.
     * Called once in StatisticsActivity.onCreate() and re-called when allEntries changes.
     */
    fun loadLineChartData() {
        _isLoading.value = true
        viewModelScope.launch {
            try {
                val sevenDaysAgo = Calendar.getInstance().apply {
                    add(Calendar.DAY_OF_YEAR, -6)
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis

                val recentEntries = repository.getEntriesFrom(sevenDaysAgo)
                val labelFmt = SimpleDateFormat("dd/MM", Locale.getDefault())
                val dayKeyFmt = SimpleDateFormat("yyyyMMdd", Locale.getDefault())

                // Group by day key → list of sentimentScores
                val dayScores = mutableMapOf<String, MutableList<Float>>()
                for (entry in recentEntries) {
                    val score = entry.sentimentScore ?: continue
                    val key = dayKeyFmt.format(Date(entry.date))
                    dayScores.getOrPut(key) { mutableListOf() }.add(score)
                }

                // Build labels (oldest to newest) and chart entries (only days with data)
                val labels = mutableListOf<String>()
                val chartEntries = mutableListOf<Entry>()

                for (i in 6 downTo 0) {
                    val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -i) }
                    labels.add(labelFmt.format(cal.time))
                    val dayKey = dayKeyFmt.format(cal.time)
                    val scores = dayScores[dayKey]
                    if (scores != null) {
                        val avg = scores.average().toFloat()
                        chartEntries.add(Entry((6 - i).toFloat(), avg))
                    }
                }

                _lineChartData.postValue(Pair(chartEntries, labels))
            } finally {
                _isLoading.postValue(false)
            }
        }
    }

    /**
     * Load mood data for the given year/month and update calendarMoodMap.
     * month is 0-based (Calendar.MONTH convention).
     */
    fun loadCalendarMonth(year: Int, month: Int) {
        _calendarYearMonth.value = Pair(year, month)
        viewModelScope.launch {
            val cal = Calendar.getInstance().apply {
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, month)
                set(Calendar.DAY_OF_MONTH, 1)
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }
            val fromMs = cal.timeInMillis
            cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH))
            cal.set(Calendar.HOUR_OF_DAY, 23); cal.set(Calendar.MINUTE, 59)
            cal.set(Calendar.SECOND, 59); cal.set(Calendar.MILLISECOND, 999)
            val toMs = cal.timeInMillis

            val entries = repository.getEntriesInRange(fromMs, toMs)

            // For each day, find dominant mood (most frequent, or last entry's mood)
            val dayMoodCounts = mutableMapOf<Int, MutableMap<String, Int>>()
            for (entry in entries) {
                val mood = entry.mood ?: continue
                val day = Calendar.getInstance().apply { timeInMillis = entry.date }
                    .get(Calendar.DAY_OF_MONTH)
                val moodMap = dayMoodCounts.getOrPut(day) { mutableMapOf() }
                moodMap[mood] = (moodMap[mood] ?: 0) + 1
            }
            val result = dayMoodCounts.mapValues { (_, moodMap) ->
                moodMap.maxByOrNull { it.value }?.key ?: "BINH_THUONG"
            }
            _calendarMoodMap.postValue(result)
        }
    }

    /** Navigate calendar to previous month. */
    fun calendarPrevMonth() {
        val (year, month) = _calendarYearMonth.value ?: return
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year); set(Calendar.MONTH, month)
            add(Calendar.MONTH, -1)
        }
        loadCalendarMonth(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH))
    }

    /** Navigate calendar to next month (capped at current month). */
    fun calendarNextMonth() {
        val (year, month) = _calendarYearMonth.value ?: return
        val now = Calendar.getInstance()
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year); set(Calendar.MONTH, month)
            add(Calendar.MONTH, 1)
        }
        // Don't navigate past current month
        if (cal.get(Calendar.YEAR) > now.get(Calendar.YEAR) ||
            (cal.get(Calendar.YEAR) == now.get(Calendar.YEAR) &&
             cal.get(Calendar.MONTH) > now.get(Calendar.MONTH))) return
        loadCalendarMonth(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH))
    }

    /**
     * Generate a weekly AI summary for the last 7 days.
     * Posts to weeklySummaryState.
     */
    fun generateWeeklySummary() {
        val service = aiService ?: run {
            _weeklySummaryState.value = WeeklySummaryState.Error("AI service chưa sẵn sàng")
            return
        }
        _weeklySummaryState.value = WeeklySummaryState.Loading
        viewModelScope.launch {
            try {
                val sevenDaysAgo = Calendar.getInstance().apply {
                    add(Calendar.DAY_OF_YEAR, -6)
                    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                val entries = repository.getEntriesFrom(sevenDaysAgo)
                if (entries.isEmpty()) {
                    _weeklySummaryState.postValue(
                        WeeklySummaryState.Error("Không có nhật ký nào trong 7 ngày qua")
                    )
                    return@launch
                }

                val dateFmt = SimpleDateFormat("dd/MM", Locale.getDefault())
                val entriesSummary = entries.joinToString("\n") { e ->
                    val dateStr = dateFmt.format(Date(e.date))
                    val moodVi = moodToVietnamese(e.mood)
                    val score = e.sentimentScore?.let { String.format("%.2f", it) } ?: "N/A"
                    "- $dateStr: $moodVi (điểm $score) — ${e.content.take(80)}"
                }

                val avgScore = entries.mapNotNull { it.sentimentScore }
                    .takeIf { it.isNotEmpty() }
                    ?.average()?.let { String.format("%.2f", it) } ?: "N/A"

                val prompt = buildWeeklySummaryPrompt(entriesSummary, avgScore, entries.size)
                val result = service.analyzeWeekly(prompt)
                _weeklySummaryState.postValue(WeeklySummaryState.Success(result))
            } catch (e: Exception) {
                _weeklySummaryState.postValue(
                    WeeklySummaryState.Error("Không thể tạo tóm tắt: ${e.message}")
                )
            }
        }
    }

    fun resetWeeklySummary() {
        _weeklySummaryState.value = WeeklySummaryState.Idle
    }

    private fun buildWeeklySummaryPrompt(entriesSummary: String, avgScore: String, count: Int): String =
        """
Bạn là chuyên gia tâm lý thấu cảm, có nhiều năm kinh nghiệm phân tích nhật ký cảm xúc và tư vấn sức khoẻ tinh thần.

Người dùng đã ghi lại $count nhật ký trong 7 ngày qua. Điểm cảm xúc trung bình của tuần: $avgScore/1.0 (thang điểm -1.0 rất tiêu cực đến 1.0 rất tích cực).
Dữ liệu chi tiết từng ngày:
$entriesSummary

NHIỆM VỤ: Viết một bản phân tích tâm lý tuần đầy đủ, sâu sắc bằng tiếng Việt, theo đúng 4 phần dưới đây. Mỗi phần phải dài và chi tiết.

━━━━━━━━━━━━━━━━━━━━━━━━
✨ TỔNG QUAN TUẦN
━━━━━━━━━━━━━━━━━━━━━━━━
Viết 4-5 câu mô tả bức tranh tổng thể của tuần. Bao gồm: xu hướng cảm xúc chủ đạo (đi lên, đi xuống hay dao động), so sánh điểm cảm xúc với thang điểm, và nhận định chung về trạng thái tinh thần của người dùng trong tuần này. Dùng emoji phù hợp xuyên suốt (😊 🌟 💙 😔 💪 🌈 🔥 😤 😰 🌻 🫂 💫 ⚡ 🌊).

━━━━━━━━━━━━━━━━━━━━━━━━
📅 ĐIỂM NỔI BẬT TRONG TUẦN
━━━━━━━━━━━━━━━━━━━━━━━━
Phân tích chi tiết ít nhất 3 ngày đáng chú ý: ngày cảm xúc tích cực nhất, ngày khó khăn nhất, và một ngày có sự chuyển biến đáng kể. Với mỗi ngày, hãy giải thích nguyên nhân có thể, cảm xúc được thể hiện ra sao, và người dùng đã phản ứng như thế nào. Viết khoảng 2-3 câu cho mỗi ngày nổi bật.

━━━━━━━━━━━━━━━━━━━━━━━━
🔍 PHÂN TÍCH PATTERN CẢM XÚC
━━━━━━━━━━━━━━━━━━━━━━━━
Dựa vào toàn bộ dữ liệu 7 ngày, hãy chỉ ra các quy luật (pattern) cảm xúc nổi bật. Ví dụ: cảm xúc có xu hướng xấu đi vào cuối tuần không? Có mối liên hệ giữa nội dung nhật ký và điểm cảm xúc không? Người dùng có thường xuyên rơi vào trạng thái cụ thể nào không? Viết 4-5 câu phân tích sâu, mang tính tâm lý học, chỉ ra điều người dùng có thể chưa nhận ra về bản thân mình.

━━━━━━━━━━━━━━━━━━━━━━━━
💡 LỜI KHUYÊN CHO TUẦN TỚI
━━━━━━━━━━━━━━━━━━━━━━━━
Đưa ra 4-5 lời khuyên cụ thể, thiết thực, được cá nhân hóa dựa trực tiếp vào dữ liệu tuần này. Mỗi lời khuyên bắt đầu bằng emoji phù hợp và được viết thành 2 câu: câu đầu nêu hành động cụ thể, câu sau giải thích lý do tại sao điều này quan trọng với người dùng dựa trên những gì đã ghi lại. Ví dụ emoji: 🧘 🏃 📖 🌿 💬 🎯 🛌 🤝 🎨 🍃 ☀️ 🌙.

QUY TẮC BẮT BUỘC:
- TOÀN BỘ câu trả lời phải bằng tiếng Việt, KHÔNG ĐƯỢC viết bất kỳ từ tiếng Anh nào
- KHÔNG giải thích quá trình suy nghĩ, KHÔNG đếm từ, KHÔNG nhận xét về câu trả lời
- KHÔNG dùng JSON, KHÔNG dùng markdown code block, KHÔNG dùng thẻ HTML
- KHÔNG viết "Let's", "We need", "Word count", "Paragraph:", hay bất kỳ meta-commentary nào
- KHÔNG viết lại tiêu đề phần như "TỔNG QUAN TUẦN" hay "PHÂN TÍCH PATTERN" vào câu trả lời — chỉ viết nội dung
- KHÔNG dùng dấu ━ hay ký tự phân cách — chỉ viết văn xuôi thuần túy với emoji và xuống dòng
- Bắt đầu NGAY bằng nội dung tiếng Việt có emoji, câu đầu tiên phải là tiếng Việt
- Mỗi phần cách nhau bằng một dòng trống
        """.trimIndent()

    private fun moodToVietnamese(mood: String?) = when (mood) {
        "VUI"         -> "Vui vẻ"
        "BUON"        -> "Buồn bã"
        "TUC_GIAN"    -> "Tức giận"
        "SO_HAI"      -> "Lo lắng"
        "CANG_THANG"  -> "Căng thẳng"
        "BINH_THUONG" -> "Bình thường"
        "KHAC"        -> "Hỗn hợp"
        else          -> "Không rõ"
    }
}
