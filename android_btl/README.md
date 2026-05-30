# EmotionDiary — Nhật Ký Cảm Xúc

Ứng dụng Android ghi nhật ký cảm xúc cá nhân, tích hợp AI phân tích tâm lý qua Gemini, OpenRouter và PhoBERT.

---

## Yêu cầu môi trường

| Công cụ | Phiên bản tối thiểu |
|---------|---------------------|
| Android Studio | Hedgehog (2023.1.1) trở lên |
| JDK | 11 |
| Android SDK | API 35 (compileSdk) |
| Android thiết bị / máy ảo | API 26 (Android 8.0) trở lên |
| Gradle | Tự động tải qua Gradle Wrapper |

---

## Cấu hình API Keys (`local.properties`)

File `local.properties` nằm ở thư mục gốc dự án. Mở file và điền các giá trị sau:

```properties
# Đường dẫn Android SDK (Android Studio tự tạo)
sdk.dir=C\:\\Users\\<TenCuaBan>\\AppData\\Local\\Android\\Sdk

# Gemini API Keys (có thể dùng nhiều key, cách nhau bằng dấu phẩy)
GEMINI_API_KEYS=<key1>,<key2>

# OpenRouter API Key (nhà cung cấp AI thay thế, dùng model miễn phí)
OPENROUTER_API_KEY=<openrouter_key>

# PhoBERT server (server Python chạy local — chỉ cần nếu dùng tính năng PhoBERT)
# Máy ảo (emulator): dùng 10.0.2.2
# Thiết bị thật (WiFi): dùng IP LAN của máy tính, ví dụ 192.168.1.10
PHOBERT_API_HOST=10.0.2.2
PHOBERT_API_PORT=8000
```

> **Lưu ý:** File `local.properties` không được commit lên Git (đã có trong `.gitignore`). Mỗi thành viên phải tự tạo/điền file này.

### Lấy API Key

- **Gemini:** Truy cập [https://aistudio.google.com/app/apikey](https://aistudio.google.com/app/apikey) → tạo key mới (miễn phí)
- **OpenRouter:** Đăng ký tại [https://openrouter.ai](https://openrouter.ai) → Dashboard → API Keys → tạo key mới

---

## Các bước chạy dự án

### 1. Clone / mở dự án

```bash
git clone <url-repo>
cd android_btl
```

Hoặc trong Android Studio: **File → Open** → chọn thư mục `android_btl`.

### 2. Đồng bộ Gradle

Android Studio sẽ tự hỏi sync khi mở project. Nếu không, nhấn:

```
File → Sync Project with Gradle Files
```

hoặc nhấn biểu tượng voi (🐘) ở toolbar.

> Lần đầu sync sẽ tải xuống các dependency (~300–500 MB). Cần có kết nối internet.

### 3. Cấu hình thiết bị chạy

**Máy ảo (Emulator):**
1. Vào **Device Manager** (thanh công cụ bên phải)
2. Tạo AVD mới với API level >= 26 (khuyến nghị Pixel 6, API 33+)
3. Khởi động AVD

**Thiết bị thật:**
1. Bật **Developer Options** trên điện thoại
2. Bật **USB Debugging**
3. Kết nối điện thoại bằng cáp USB
4. Cập nhật `PHOBERT_API_HOST` trong `local.properties` thành IP LAN của máy tính nếu dùng PhoBERT

### 4. Build và chạy ứng dụng

Nhấn nút **Run ▶** (Shift+F10) hoặc:

```
Run → Run 'app'
```

Chọn thiết bị → ứng dụng sẽ được cài và khởi chạy tự động.

---

## Chạy PhoBERT server (tuỳ chọn)

PhoBERT là model NLP tiếng Việt chạy local. Chỉ cần thiết nếu muốn dùng tính năng phân tích cảm xúc bằng PhoBERT.

### Yêu cầu

- Python 3.8+
- pip

### Khởi động server

```bash
# Cài đặt thư viện (chỉ lần đầu)
pip install -r requirements.txt

# Chạy server
python server.py
```

Server chạy mặc định trên cổng `8000`. Xác nhận bằng cách truy cập `http://localhost:8000`.

> Nếu chạy trên máy ảo Android, ứng dụng sẽ tự gọi tới `10.0.2.2:8000` (địa chỉ máy host của emulator).

---

## Cấu trúc dự án

```
android_btl/
├── app/
│   └── src/main/java/com/emotiondiary/
│       ├── data/          # Room DB, DAO, entity, API services
│       ├── ui/            # Activities + ViewModels cho từng màn hình
│       ├── utils/         # Tiện ích: CSV, màu sắc, định dạng ngày
│       └── worker/        # WorkManager (nhắc nhở hàng ngày)
├── build.gradle.kts       # Dependencies toàn dự án
├── settings.gradle.kts    # Cấu hình module và repository
├── gradle/libs.versions.toml
└── local.properties       # API keys (KHÔNG commit)
```

---

## Các màn hình của ứng dụng

| Màn hình | Mô tả |
|----------|-------|
| Splash | Màn hình chào, tự chuyển sau 2 giây |
| Home | Danh sách nhật ký, streak, điều hướng chính |
| Add Entry | Viết nhật ký mới, gửi lên AI phân tích |
| AI Insight | Xem kết quả phân tích cảm xúc, xác nhận lưu |
| Detail | Xem, chỉnh sửa, xoá một bản ghi |
| Search | Tìm kiếm theo từ khoá và/hoặc lọc theo tâm trạng |
| Statistics | Biểu đồ xu hướng cảm xúc 7 ngày + phân bố tâm trạng |
| Settings | Cài giờ nhắc nhở, xuất CSV, chuyển theme |

---

## Chạy tests

```bash
# Unit tests
./gradlew test

# Instrumented tests (cần thiết bị / máy ảo)
./gradlew connectedAndroidTest
```

---

## Xử lý lỗi thường gặp

**`GEMINI_API_KEY` trống / API không hoạt động**
- Kiểm tra `local.properties` đã có `GEMINI_API_KEYS`
- Rebuild project: **Build → Clean Project** → **Build → Rebuild Project**

**Gradle sync thất bại**
- Kiểm tra kết nối internet
- Vào **File → Invalidate Caches → Invalidate and Restart**

**Ứng dụng không kết nối được PhoBERT**
- Đảm bảo server Python đang chạy
- Nếu dùng thiết bị thật: kiểm tra `PHOBERT_API_HOST` là IP LAN đúng, cả hai cùng mạng WiFi

**`minSdk` không tương thích**
- Dự án yêu cầu Android 8.0 (API 26) trở lên
- Cập nhật máy ảo hoặc dùng thiết bị thật mới hơn

---

## Created by

GitHub: [@wangnguen](https://github.com/wangnguen)
