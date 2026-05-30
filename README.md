# EmotionDiary — Hướng dẫn chạy dự án

Dự án gồm **hai thành phần** hoạt động song song:

| Thành phần | Thư mục | Mô tả |
|------------|---------|-------|
| Android App | `android_btl/` | Ứng dụng nhật ký cảm xúc (Kotlin + MVVM) |
| Emotion API | `emotion-api/` | Server Python phân tích cảm xúc bằng PhoBERT |

---

## Tổng quan kiến trúc

```
[Android App]
     │
     ├── POST /analyze ──► [Emotion API :8000]  (PhoBERT — phân tích cảm xúc)
     │                          │
     │                     trả về: mood, score, emotion
     │
     ├── POST Gemini API ──► [Google Gemini]     (tóm tắt + lời khuyên)
     │
     └── POST OpenRouter ──► [OpenRouter AI]     (nhà cung cấp AI thay thế)
```

---

## 1. Chạy Emotion API (Python)

### Yêu cầu

- Python 3.9+
- RAM tối thiểu 4 GB (8 GB khuyến nghị)
- Dung lượng ổ đĩa ~2 GB (cache model PhoBERT)
- Kết nối Internet (lần đầu tải model từ HuggingFace)

### Khởi động nhanh (Windows)

```bat
cd emotion-api
start-dev.bat
```

Script tự động: tạo virtual environment → cài dependencies → khởi động server.

### Khởi động thủ công

```powershell
cd emotion-api

# Tạo và kích hoạt virtual environment
python -m venv .venv
.venv\Scripts\activate

# Cài thư viện
pip install -r requirements.txt

# Chạy server
uvicorn main:app --host 0.0.0.0 --port 8000 --reload
```

### Kiểm tra server

Sau khi server khởi động (log hiện `✓ PhoBERT sẵn sàng!`):

- Health check: http://localhost:8000/health
- Swagger UI: http://localhost:8000/docs

> **Lần đầu chạy** sẽ mất 1–5 phút tải model PhoBERT (~400 MB). Từ lần sau model được cache, khởi động nhanh hơn.

---

## 2. Chạy Android App

### Yêu cầu

- Android Studio Hedgehog (2023.1.1) trở lên
- JDK 11
- Android SDK API 35
- Thiết bị / máy ảo Android API 26+ (Android 8.0+)

### Bước 1 — Cấu hình `local.properties`

Mở file `android_btl/local.properties` và điền thông tin:

```properties
# Android SDK path (Android Studio tự điền)
sdk.dir=C\:\\Users\\<TenCuaBan>\\AppData\\Local\\Android\\Sdk

# Gemini API Keys — lấy tại https://aistudio.google.com/app/apikey
# Có thể dùng nhiều key cách nhau bằng dấu phẩy
GEMINI_API_KEYS=<key1>,<key2>

# OpenRouter API Key — đăng ký tại https://openrouter.ai
OPENROUTER_API_KEY=<openrouter_key>

# Địa chỉ server Emotion API
# - Máy ảo (emulator): dùng 10.0.2.2
# - Điện thoại thật: dùng IP LAN của máy tính (vd: 192.168.1.10)
PHOBERT_API_HOST=10.0.2.2
PHOBERT_API_PORT=8000
```

### Bước 2 — Mở dự án và sync Gradle

1. Android Studio → **File → Open** → chọn thư mục `android_btl`
2. Đợi Gradle sync tự động (hoặc **File → Sync Project with Gradle Files**)

> Lần đầu sync tải ~300–500 MB dependencies, cần có Internet.

### Bước 3 — Chọn thiết bị

**Máy ảo:** Device Manager → tạo AVD với API >= 26 → khởi động

**Điện thoại thật:**
1. Bật **Developer Options** → bật **USB Debugging**
2. Kết nối USB
3. Cập nhật `PHOBERT_API_HOST` thành IP LAN của máy tính

### Bước 4 — Chạy ứng dụng

Nhấn **Run ▶** (Shift+F10) → chọn thiết bị.

---

## Thứ tự khởi động

Khi muốn dùng đầy đủ tính năng AI:

```
1. Khởi động Emotion API server trước
2. Đợi log hiện "✓ PhoBERT sẵn sàng!"
3. Mở ứng dụng Android
```

> Nếu không cần tính năng PhoBERT, có thể bỏ qua bước 1 — app vẫn hoạt động với Gemini và OpenRouter.

---

## Xử lý lỗi thường gặp

### Emotion API

| Lỗi | Nguyên nhân | Cách sửa |
|-----|-------------|----------|
| `address already in use` | Cổng 8000 đang bị chiếm | `netstat -ano \| findstr :8000` → `taskkill /PID <pid> /F` |
| `✗ Lỗi tải PhoBERT` | Không có Internet hoặc thiếu RAM | Kiểm tra kết nối, tăng RAM hoặc đóng bớt app |
| `503 Service Unavailable` | Model chưa tải xong | Chờ log `✓ PhoBERT sẵn sàng!` rồi thử lại |

### Android App

| Lỗi | Nguyên nhân | Cách sửa |
|-----|-------------|----------|
| API key trống / AI không hoạt động | `local.properties` thiếu key | Điền key → **Build → Clean → Rebuild** |
| Gradle sync thất bại | Mất kết nối Internet | Kiểm tra mạng → **File → Invalidate Caches** |
| App không kết nối Emotion API | Sai host/port hoặc server chưa chạy | Kiểm tra `PHOBERT_API_HOST`, đảm bảo server đang chạy |
| `minSdk` không tương thích | Thiết bị Android cũ hơn 8.0 | Dùng thiết bị / máy ảo API >= 26 |

---

## Cấu trúc thư mục

```
android-project/
├── android_btl/               # Android App (Kotlin)
│   ├── app/src/main/java/com/emotiondiary/
│   │   ├── data/              # Room DB, DAO, API services
│   │   ├── ui/                # Activities + ViewModels
│   │   ├── utils/             # Tiện ích
│   │   └── worker/            # WorkManager (nhắc nhở)
│   ├── local.properties       # API keys (KHÔNG commit)
│   └── README.md              # Hướng dẫn chi tiết Android
│
└── emotion-api/               # Python API Server
    ├── app/
    │   ├── config.py          # Thresholds, label mapping
    │   ├── logic.py           # Thuật toán suy diễn mood
    │   ├── ml.py              # Quản lý model PhoBERT
    │   ├── schemas.py         # Pydantic models
    │   └── routes/            # /analyze, /health, /predict
    ├── main.py                # Entry point uvicorn
    ├── requirements.txt       # Python dependencies
    ├── start-dev.bat          # Khởi động nhanh (Windows)
    └── README.md              # Hướng dẫn chi tiết API
```

---

Xem thêm hướng dẫn chi tiết từng thành phần:
- Android: [android_btl/README.md](android_btl/README.md)
- Emotion API: [emotion-api/README.md](emotion-api/README.md)

---

## Created by

GitHub: [@wangnguen](https://github.com/wangnguen)
