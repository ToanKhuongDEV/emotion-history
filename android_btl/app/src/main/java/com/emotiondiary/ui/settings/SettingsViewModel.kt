package com.emotiondiary.ui.settings

import android.content.Context
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.emotiondiary.data.repository.DiaryRepository
import com.emotiondiary.data.entity.DiaryEntry
import com.emotiondiary.utils.CsvExporter
import kotlinx.coroutines.launch
import java.util.Calendar

/**
 * SettingsViewModel — manages UI state for the Settings screen (Phase 5).
 *
 * Responsibilities:
 *  - Mirror reminder enabled/time state from SharedPreferences for UI reactivity
 *  - Hold CSV export result for one-shot Snackbar display
 *
 * Note: Actual WorkManager scheduling and SharedPreferences writes happen in
 * SettingsActivity. The ViewModel holds observable state, not persistence logic.
 */
class SettingsViewModel(private val repository: DiaryRepository) : ViewModel() {

    // Reminder enabled state
    private val _reminderEnabled = MutableLiveData<Boolean>(false)
    val reminderEnabled: LiveData<Boolean> = _reminderEnabled

    // Reminder hour (-1 = not set)
    private val _reminderHour = MutableLiveData<Int>(-1)
    val reminderHour: LiveData<Int> = _reminderHour

    // Reminder minute (-1 = not set)
    private val _reminderMinute = MutableLiveData<Int>(-1)
    val reminderMinute: LiveData<Int> = _reminderMinute

    // CSV export result: Pair<success, fileName> — null when no pending result
    private val _exportResult = MutableLiveData<Pair<Boolean, String>?>(null)
    val exportResult: LiveData<Pair<Boolean, String>?> = _exportResult

    /** Called during Activity.onCreate() to restore persisted reminder state. */
    fun loadFromPreferences(enabled: Boolean, hour: Int, minute: Int) {
        _reminderEnabled.value = enabled
        _reminderHour.value = hour
        _reminderMinute.value = minute
    }

    fun setReminderEnabled(enabled: Boolean) {
        _reminderEnabled.value = enabled
    }

    fun setReminderTime(hour: Int, minute: Int) {
        _reminderHour.value = hour
        _reminderMinute.value = minute
    }

    /** Called from SettingsActivity after CSV export completes (on IO thread via postValue). */
    fun postExportResult(success: Boolean, fileName: String) {
        _exportResult.postValue(Pair(success, fileName))
    }

    /** Clear result after displaying Snackbar to avoid re-showing on re-observe. */
    fun clearExportResult() {
        _exportResult.value = null
    }

    /**
     * Seed database with 20 realistic sample diary entries spread over the last 30 days.
     * Covers all 6 mood types with realistic sentiment scores, summaries, and advice.
     * Posts seedResult: true on success, false on failure.
     */
    private val _seedResult = MutableLiveData<Boolean?>(null)
    val seedResult: LiveData<Boolean?> = _seedResult

    fun clearSeedResult() { _seedResult.value = null }

    fun seedSampleData() {
        viewModelScope.launch {
            try {
                val now = System.currentTimeMillis()
                val day = 24 * 60 * 60 * 1000L

                val samples = listOf(
                    // Day -0 (today)
                    DiaryEntry(date = now, mood = "VUI", sentimentScore = 0.82f,
                        content = "Hôm nay mình nhận được kết quả thi tốt, cả nhóm cũng ăn mừng cùng nhau. Cảm giác thật tuyệt vời!",
                        summary = "Bạn đang trải qua niềm vui và sự hài lòng sau một kết quả tốt.",
                        advice = "Hãy tận hưởng khoảnh khắc này và ghi nhớ cảm giác tích cực để làm động lực tiếp theo."),
                    // Day -1
                    DiaryEntry(date = now - day, mood = "BINH_THUONG", sentimentScore = 0.05f,
                        content = "Ngày bình thường, làm việc xong rồi về nhà. Không có gì đặc biệt nhưng cũng không có gì tệ.",
                        summary = "Một ngày bình thản, cảm xúc phẳng lặng và ổn định.",
                        advice = "Những ngày bình yên như thế này cũng rất quý giá. Hãy nghỉ ngơi thật tốt."),
                    // Day -2
                    DiaryEntry(date = now - 2 * day, mood = "SO_HAI", sentimentScore = -0.55f,
                        content = "Sắp đến deadline nộp đồ án mà mình vẫn chưa xong. Lo lắng không ngủ được, cứ nghĩ đến là tim đập nhanh.",
                        summary = "Bạn đang chịu áp lực lớn từ deadline và cảm thấy lo lắng, căng thẳng.",
                        advice = "Hãy chia nhỏ công việc thành từng bước nhỏ và xử lý từng phần một để giảm áp lực."),
                    // Day -3
                    DiaryEntry(date = now - 3 * day, mood = "TUC_GIAN", sentimentScore = -0.68f,
                        content = "Hôm nay bị người trong nhóm đổ lỗi cho mình dù mình không làm sai. Tức lắm, không biết phải làm sao.",
                        summary = "Bạn đang cảm thấy tức giận và bất công sau một tình huống bị đổ lỗi oan.",
                        advice = "Hít thở sâu và tìm cách trò chuyện thẳng thắn với người liên quan khi cả hai đều bình tĩnh hơn."),
                    // Day -4
                    DiaryEntry(date = now - 4 * day, mood = "VUI", sentimentScore = 0.71f,
                        content = "Đi cà phê với bạn thân sau bao lâu không gặp. Nói chuyện cả buổi chiều, vui lắm.",
                        summary = "Buổi gặp gỡ với bạn thân mang lại cho bạn nhiều niềm vui và sự kết nối.",
                        advice = "Duy trì những mối quan hệ quan trọng như thế này — chúng là nguồn năng lượng tích cực tuyệt vời."),
                    // Day -5
                    DiaryEntry(date = now - 5 * day, mood = "BUON", sentimentScore = -0.45f,
                        content = "Nhớ nhà quá. Gọi điện cho mẹ mà nghe giọng mẹ lại càng thấy nhớ hơn.",
                        summary = "Bạn đang trải qua nỗi nhớ nhà, cảm giác cô đơn và muốn được ở bên gia đình.",
                        advice = "Nỗi nhớ nhà cho thấy bạn trân trọng gia đình. Hãy lên kế hoạch về thăm nhà khi có dịp."),
                    // Day -6
                    DiaryEntry(date = now - 6 * day, mood = "KHAC", sentimentScore = -0.15f,
                        content = "Hôm nay vừa vui vì được nhận lời khen, vừa lo vì trách nhiệm mới. Không biết mình có làm được không.",
                        summary = "Bạn đang có cảm xúc hỗn hợp — vui mừng xen lẫn lo lắng về trách nhiệm mới.",
                        advice = "Tin tưởng vào bản thân. Bạn được giao nhiệm vụ này vì người khác thấy tiềm năng ở bạn."),
                    // Day -8
                    DiaryEntry(date = now - 8 * day, mood = "VUI", sentimentScore = 0.90f,
                        content = "Sinh nhật mình hôm nay! Mọi người bất ngờ tổ chức tiệc, xúc động thật sự. Cảm ơn tất cả mọi người.",
                        summary = "Bạn đang tràn ngập hạnh phúc và cảm kích trước tình cảm của mọi người.",
                        advice = "Khoảnh khắc đáng nhớ như thế này xứng đáng được lưu giữ mãi. Hãy chụp ảnh và ghi lại ký ức."),
                    // Day -9
                    DiaryEntry(date = now - 9 * day, mood = "SO_HAI", sentimentScore = -0.48f,
                        content = "Phải thuyết trình trước cả lớp vào tuần tới. Mình rất sợ nói trước đám đông, luyện mãi vẫn run.",
                        summary = "Bạn đang lo lắng về bài thuyết trình sắp tới và sợ thất bại trước mọi người.",
                        advice = "Luyện tập thường xuyên trước gương hoặc trước bạn bè để xây dựng sự tự tin dần dần."),
                    // Day -10
                    DiaryEntry(date = now - 10 * day, mood = "BINH_THUONG", sentimentScore = 0.12f,
                        content = "Đọc sách cả buổi chiều, nấu cơm ăn rồi xem phim. Ngày nghỉ ngơi thoải mái.",
                        summary = "Một ngày nghỉ ngơi nhẹ nhàng, bạn cảm thấy thư giãn và thoải mái.",
                        advice = "Những ngày như này rất cần thiết để tái tạo năng lượng. Đừng cảm thấy có lỗi khi nghỉ ngơi."),
                    // Day -12
                    DiaryEntry(date = now - 12 * day, mood = "BUON", sentimentScore = -0.60f,
                        content = "Nghe tin người bạn cũ chuyển đi xa. Mình biết đây là cơ hội tốt cho bạn ấy nhưng vẫn buồn.",
                        summary = "Bạn cảm thấy buồn khi phải chia xa người bạn thân, dù hiểu đây là điều tốt cho họ.",
                        advice = "Hãy chia sẻ cảm xúc này với bạn ấy. Khoảng cách địa lý không làm mất đi tình bạn chân thành."),
                    // Day -13
                    DiaryEntry(date = now - 13 * day, mood = "VUI", sentimentScore = 0.65f,
                        content = "Lần đầu tiên tự nấu được món bún bò ngon. Cả phòng khen hết lời, tự hào lắm.",
                        summary = "Bạn đang trải qua niềm tự hào và vui sướng sau khi chinh phục được một kỹ năng mới.",
                        advice = "Tiếp tục khám phá và học hỏi những điều mới — mỗi thành công nhỏ đều đáng được ăn mừng."),
                    // Day -15
                    DiaryEntry(date = now - 15 * day, mood = "TUC_GIAN", sentimentScore = -0.72f,
                        content = "Bị kẹt xe 2 tiếng, trễ họp quan trọng. Cảm giác bất lực và bực bội không tả được.",
                        summary = "Bạn đang tức giận và bất lực vì những tình huống ngoài tầm kiểm soát.",
                        advice = "Những tình huống như này nhắc chúng ta chuẩn bị sớm hơn. Hãy xả cơn bực bội qua thể dục nhẹ."),
                    // Day -16
                    DiaryEntry(date = now - 16 * day, mood = "BINH_THUONG", sentimentScore = -0.08f,
                        content = "Học bài cả ngày, không ra ngoài. Hơi nhàm chán nhưng cũng không sao.",
                        summary = "Ngày học tập đều đặn, cảm xúc không có gì nổi bật.",
                        advice = "Hãy thêm một chút vận động nhẹ vào ngày dài học tập để duy trì sự tập trung."),
                    // Day -18
                    DiaryEntry(date = now - 18 * day, mood = "SO_HAI", sentimentScore = -0.42f,
                        content = "Lo lắng về tương lai quá. Không biết sau khi ra trường sẽ làm gì, liệu mình có đủ năng lực không.",
                        summary = "Bạn đang băn khoăn và lo lắng về tương lai và khả năng của bản thân.",
                        advice = "Tập trung vào từng bước nhỏ trước mắt thay vì lo xa. Mỗi ngày học được một điều mới là thành công."),
                    // Day -19
                    DiaryEntry(date = now - 19 * day, mood = "VUI", sentimentScore = 0.78f,
                        content = "Đội bóng của mình thắng giải hôm nay! Tập luyện bao lâu cuối cùng cũng được đền đáp.",
                        summary = "Chiến thắng sau quá trình cố gắng dài đang mang lại cho bạn niềm vui và sự thỏa mãn lớn.",
                        advice = "Kết quả này là minh chứng rõ ràng nhất cho sự kiên trì của bạn. Hãy tự hào về điều đó."),
                    // Day -21
                    DiaryEntry(date = now - 21 * day, mood = "KHAC", sentimentScore = -0.20f,
                        content = "Hôm nay ngồi nghĩ về mối quan hệ với một người bạn. Vừa muốn gần lại vừa sợ bị tổn thương.",
                        summary = "Bạn đang có cảm xúc phức tạp trong một mối quan hệ, dao động giữa mong muốn và lo sợ.",
                        advice = "Hãy lắng nghe cảm xúc của bản thân và dành thời gian để hiểu rõ bạn thực sự muốn gì."),
                    // Day -23
                    DiaryEntry(date = now - 23 * day, mood = "BUON", sentimentScore = -0.38f,
                        content = "Xem lại ảnh cũ, nhớ những ngày còn học cấp 3. Thời gian qua nhanh quá.",
                        summary = "Bạn đang hoài niệm về quá khứ và cảm thấy một nỗi buồn nhẹ nhàng về thời gian trôi qua.",
                        advice = "Hoài niệm là dấu hiệu bạn đã có những kỷ niệm đẹp. Hãy tạo thêm những kỷ niệm mới từ hôm nay."),
                    // Day -25
                    DiaryEntry(date = now - 25 * day, mood = "VUI", sentimentScore = 0.58f,
                        content = "Đọc xong một cuốn sách hay, cảm thấy đầu óc thêm rộng mở. Thích lắm.",
                        summary = "Bạn đang cảm thấy hứng khởi và được truyền cảm hứng sau khi đọc một cuốn sách hay.",
                        advice = "Duy trì thói quen đọc sách — đây là khoản đầu tư tuyệt vời nhất cho bản thân bạn."),
                    // Day -28
                    DiaryEntry(date = now - 28 * day, mood = "TUC_GIAN", sentimentScore = -0.58f,
                        content = "Mình đã nỗ lực rất nhiều nhưng kết quả lại không được công nhận. Cảm giác thật bất công.",
                        summary = "Bạn đang cảm thấy thất vọng và tức giận khi nỗ lực không được ghi nhận xứng đáng.",
                        advice = "Hãy nói chuyện trực tiếp với người có liên quan để làm rõ vấn đề một cách xây dựng.")
                )

                samples.forEach { repository.insert(it) }
                _seedResult.postValue(true)
            } catch (e: Exception) {
                _seedResult.postValue(false)
            }
        }
    }
    fun triggerExport(context: Context) {
        viewModelScope.launch {
            val entries = repository.getAllEntriesOnce()
            val (success, fileName) = CsvExporter.export(context, entries)
            postExportResult(success, fileName)
        }
    }
}
