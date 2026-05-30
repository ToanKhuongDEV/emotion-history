package com.emotiondiary.utils

import com.emotiondiary.data.entity.DiaryEntry
import com.emotiondiary.data.repository.DiaryRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Calendar

/**
 * SeedDataHelper — DEBUG ONLY.
 *
 * Inserts a set of realistic Vietnamese diary entries covering 7 days,
 * all 4 mood categories (VUI, BUON, CANG_THANG, BINH_THUONG), and one entry
 * with no AI data (null fields) to test empty-state and resilience paths.
 * Used to quickly populate the app for demo/QA purposes.
 *
 * NEVER called in production — always gated by BuildConfig.DEBUG in callers.
 * Decision D-11/D-12/D-13 from Phase 6 CONTEXT.md.
 */
object SeedDataHelper {

    /**
     * Insert demo entries into the repository on an IO coroutine.
     *
     * @param repository The app's DiaryRepository singleton.
     * @param scope A CoroutineScope with lifecycle (e.g. lifecycleScope from Activity).
     */
    fun seedDemoData(repository: DiaryRepository, scope: CoroutineScope) {
        scope.launch(Dispatchers.IO) {
            val now = Calendar.getInstance()
            buildSeedEntries(now).forEach { repository.insert(it) }
        }
    }

    private fun buildSeedEntries(now: Calendar): List<DiaryEntry> = listOf(
        // Day -6: VUI — high positive score
        DiaryEntry(
            date = daysAgo(now, 6),
            content = "Hôm nay tôi cảm thấy rất vui vì dự án của nhóm được thầy khen ngợi. Chúng tôi đã làm việc rất chăm chỉ và cuối cùng cũng được ghi nhận.",
            mood = "VUI",
            sentimentScore = 0.85f,
            summary = "Ngày vui vẻ với thành công học tập",
            advice = "Hãy duy trì tinh thần tích cực và tiếp tục cố gắng!"
        ),
        // Day -5: BUON — negative score
        DiaryEntry(
            date = daysAgo(now, 5),
            content = "Hôm nay tôi cảm thấy buồn vì nhớ nhà. Đã lâu rồi chưa về thăm gia đình. Cuộc sống xa nhà thật sự không dễ dàng chút nào.",
            mood = "BUON",
            sentimentScore = -0.72f,
            summary = "Nỗi nhớ nhà da diết",
            advice = "Hãy gọi điện cho gia đình để cảm thấy gần hơn nhé."
        ),
        // Day -4: CANG_THANG — moderate negative score
        DiaryEntry(
            date = daysAgo(now, 4),
            content = "Deadline đang đến gần mà còn rất nhiều việc chưa hoàn thành. Tôi cảm thấy áp lực và lo lắng không biết có kịp tiến độ không.",
            mood = "CANG_THANG",
            sentimentScore = -0.45f,
            summary = "Áp lực deadline và khối lượng công việc",
            advice = "Hãy chia nhỏ công việc và tập trung từng bước một."
        ),
        // Day -3: BINH_THUONG — near-neutral score
        DiaryEntry(
            date = daysAgo(now, 3),
            content = "Một ngày bình thường trôi qua. Học bài, ăn uống, nghỉ ngơi. Không có gì đặc biệt xảy ra hôm nay nhưng cũng không có gì tệ.",
            mood = "BINH_THUONG",
            sentimentScore = 0.05f,
            summary = "Ngày bình lặng không có gì nổi bật",
            advice = "Những ngày bình yên cũng là điều quý giá trong cuộc sống."
        ),
        // Day -2: VUI — very high positive score
        DiaryEntry(
            date = daysAgo(now, 2),
            content = "Tôi đã hoàn thành xong bài tập lớn môn Android! Cảm giác nhẹ nhõm và tự hào vô cùng. Xứng đáng được nghỉ ngơi và tự thưởng cho bản thân.",
            mood = "VUI",
            sentimentScore = 0.92f,
            summary = "Hoàn thành đồ án Android thành công",
            advice = "Tự thưởng cho bản thân sau những nỗ lực xứng đáng!"
        ),
        // Day -1: entry WITHOUT AI data — tests empty-state and resilience paths (D-13)
        DiaryEntry(
            date = daysAgo(now, 1),
            content = "Hôm qua có nhiều chuyện xảy ra nhưng tôi chưa kịp phân tích cảm xúc. Ngày mai sẽ dành thời gian suy nghĩ kỹ hơn về những điều đã xảy ra.",
            mood = null,
            sentimentScore = null,
            summary = null,
            advice = null
        ),
        // Day 0 (today): BINH_THUONG — mild positive score
        DiaryEntry(
            date = daysAgo(now, 0),
            content = "Hôm nay tôi thử nghiệm ứng dụng nhật ký cảm xúc. Ứng dụng hoạt động tốt và giao diện khá thân thiện. Tôi hài lòng với những gì nhóm đã xây dựng.",
            mood = "BINH_THUONG",
            sentimentScore = 0.30f,
            summary = "Kiểm thử ứng dụng nhật ký cảm xúc",
            advice = "Tiếp tục theo dõi cảm xúc mỗi ngày để hiểu rõ bản thân hơn."
        )
    )

    /** Returns epoch millis for [days] days before [base], at 20:00 local time. */
    private fun daysAgo(base: Calendar, days: Int): Long {
        val cal = base.clone() as Calendar
        cal.set(Calendar.HOUR_OF_DAY, 20)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        cal.add(Calendar.DAY_OF_YEAR, -days)
        return cal.timeInMillis
    }
}
