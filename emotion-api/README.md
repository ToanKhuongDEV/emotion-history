# 🧠 Emotion AI API — Hướng dẫn sử dụng

> **Phân tích cảm xúc nhật ký tiếng Việt** bằng mô hình PhoBERT `visolex/emotion-phobert-v1`  
> API được thiết kế để tích hợp với ứng dụng Android **Emotion Diary**.
>
> **v5.0.0** — 6 trạng thái tâm trạng: suy diễn từ phân phối xác suất PhoBERT với nhiều rule bảo vệ (bias correction, mixed emotion detection).

---

## 📋 Mục lục

1. [Yêu cầu hệ thống](#-yêu-cầu-hệ-thống)
2. [Cài đặt & Khởi động](#-cài-đặt--khởi-động)
3. [Các Endpoint](#-các-endpoint)
4. [Ví dụ Request / Response](#-ví-dụ-request--response)
5. [Cấu trúc dữ liệu trả về](#-cấu-trúc-dữ-liệu-trả-về)
6. [Logic suy diễn Mood (v5)](#-logic-suy-diễn-mood-v5)
7. [Tích hợp Android](#-tích-hợp-android)
8. [Xử lý lỗi thường gặp](#-xử-lý-lỗi-thường-gặp)
9. [Cấu trúc Project](#-cấu-trúc-project)
10. [Changelog](#-changelog)

---

## 💻 Yêu cầu hệ thống

| Thành phần | Phiên bản tối thiểu |
|---|---|
| Python | 3.9+ |
| RAM | 4 GB (8 GB khuyến nghị) |
| Disk | ~2 GB (lưu model PhoBERT) |
| GPU | Tùy chọn — CPU cũng chạy được |
| OS | Windows / macOS / Linux |

---

## 🚀 Cài đặt & Khởi động

### Cách 1: Chạy nhanh bằng file `.bat` (Windows)

```bat
start-dev.bat
```

File này tự động:
1. Tạo virtual environment `.venv` nếu chưa có
2. Kích hoạt `.venv`
3. Cài đặt tất cả dependencies từ `requirements.txt`
4. Khởi động server tại `http://localhost:8000`

---

### Cách 2: Chạy thủ công

```powershell
# Bước 1: Tạo virtual environment
python -m venv .venv

# Bước 2: Kích hoạt (Windows)
.venv\Scripts\activate

# Bước 3: Cài đặt thư viện
pip install -r requirements.txt

# Bước 4: Khởi động server
uvicorn main:app --host 0.0.0.0 --port 8000 --reload
```

---

### ✅ Kiểm tra server đã chạy

Mở trình duyệt và truy cập:

- **Swagger UI (tài liệu API tương tác):** http://localhost:8000/docs
- **Health check:** http://localhost:8000/health

> ⚠️ **Lần đầu khởi động** sẽ mất từ 1–5 phút để tải model PhoBERT (~400MB) từ HuggingFace.  
> Từ lần thứ hai trở đi, model được cache lại và khởi động nhanh hơn nhiều.

---

## 🔌 Các Endpoint

| Method | Endpoint | Mô tả |
|---|---|---|
| `GET` | `/health` | Kiểm tra trạng thái server & model |
| `POST` | `/analyze` | **Phân tích cảm xúc** — trả JSON chuẩn cho Android + Gemini |
| `POST` | `/predict` | Raw PhoBERT scores (dùng cho backward compatibility) |

---

## 📝 Ví dụ Request / Response

### `GET /health`

**Response:**
```json
{
  "status": "ok",
  "version": "5.0.0",
  "phobert_loaded": true,
  "device": "cpu",
  "moods": ["VUI", "BUON", "TUC_GIAN", "SO_HAI", "BINH_THUONG", "KHAC"],
  "note": "v5: 6 trạng thái tâm trạng — suy diễn từ phân phối PhoBERT với bias correction & mixed detection."
}
```

---

### `POST /analyze` — Phân tích cảm xúc chính

**Request:**
```json
{
  "text": "Hôm nay tôi rất vui vì được gặp lại bạn cũ sau nhiều năm xa cách."
}
```

**Response:**
```json
{
  "emotion": "Enjoyment",
  "emotion_vi": "Vui vẻ",
  "mood": "VUI",
  "score": 0.9636,
  "confidence": 0.9823,
  "all_emotions": [
    { "emotion": "Enjoyment", "emotion_vi": "Vui vẻ",    "score": 0.9823 },
    { "emotion": "Surprise",  "emotion_vi": "Ngạc nhiên", "score": 0.0081 },
    { "emotion": "Sadness",   "emotion_vi": "Buồn bã",   "score": 0.0043 },
    { "emotion": "Other",     "emotion_vi": "Khác",      "score": 0.0021 },
    { "emotion": "Anger",     "emotion_vi": "Tức giận",  "score": 0.0018 },
    { "emotion": "Fear",      "emotion_vi": "Sợ hãi",    "score": 0.0009 },
    { "emotion": "Disgust",   "emotion_vi": "Ghê tởm",   "score": 0.0005 }
  ],
  "input_text": "Hôm nay tôi rất vui vì được gặp lại bạn cũ sau nhiều năm xa cách.",
  "top2_emotion": "Surprise",
  "top2_confidence": 0.008100,
  "margin": 0.974200,
  "tuc_gian_score": 0.001825
}
```

> 💡 **Ghi chú:** `score` là sentiment blended từ toàn bộ phân phối (xem công thức bên dưới).  
> `tuc_gian_score = Anger + 0.45 × Disgust` dùng để gom nhóm cảm xúc tức giận.

---

### `POST /predict` — Raw scores (backward compatibility)

**Request:**
```json
{
  "text": "Tôi cảm thấy rất tức giận và mệt mỏi."
}
```

**Response:**
```json
{
  "text": "Tôi cảm thấy rất tức giận và mệt mỏi.",
  "emotions": [
    { "label": "LABEL_2", "score": 0.8712 },
    { "label": "LABEL_1", "score": 0.0723 }
  ]
}
```

---

## 📦 Cấu trúc dữ liệu trả về

### `EmotionAnalysisResponse` (từ `/analyze`)

| Field | Kiểu | Mô tả |
|---|---|---|
| `emotion` | `string` | Nhãn top-1 của PhoBERT (tiếng Anh): `Enjoyment`, `Sadness`, … |
| `emotion_vi` | `string` | Nhãn top-1 của PhoBERT (tiếng Việt): `Vui vẻ`, `Buồn bã`, … |
| `mood` | `string` | Tâm trạng suy diễn: `VUI`, `BUON`, `TUC_GIAN`, `SO_HAI`, `BINH_THUONG`, `KHAC` |
| `score` | `float` | Sentiment blended **-1.0** → **+1.0** (xem công thức bên dưới) |
| `confidence` | `float` | Xác suất PhoBERT của nhãn top-1: `0.0` → `1.0` |
| `all_emotions` | `array` | Danh sách đầy đủ 7 cảm xúc kèm xác suất |
| `input_text` | `string` | Văn bản gốc |
| `top2_emotion` | `string` | Nhãn có xác suất cao thứ 2 |
| `top2_confidence` | `float` | Xác suất nhãn thứ 2 |
| `margin` | `float` | Khoảng cách `top1 − top2` (nhỏ → model không chắc) |
| `tuc_gian_score` | `float` | Điểm tức giận tổng hợp = `Anger + 0.45 × Disgust` |

---

## 🧠 Logic suy diễn Mood (v5)

> Logic nằm trong `app/logic.py` và `app/config.py`.  
> Thay đổi thresholds chỉ cần sửa `config.py` mà không cần đụng logic.

### Nhãn PhoBERT → Cảm xúc

| LABEL | Tiếng Anh | Tiếng Việt |
|---|---|---|
| LABEL_0 | Enjoyment | Vui vẻ |
| LABEL_1 | Sadness | Buồn bã |
| LABEL_2 | Anger | Tức giận |
| LABEL_3 | Fear | Sợ hãi |
| LABEL_4 | Disgust | Ghê tởm |
| LABEL_5 | Surprise | Ngạc nhiên |
| LABEL_6 | Other | Khác |

---

### Điểm nhóm cảm xúc (Group Scores)

Trước khi suy diễn mood, 7 nhãn PhoBERT được gộp thành 4 nhóm cảm xúc chính:

```
tuc_gian_score = Anger + 0.45 × Disgust
so_hai_score   = Fear  + 0.35 × Disgust

group_scores:
  VUI      = Enjoyment + 0.15 × Surprise
  BUON     = Sadness
  TUC_GIAN = tuc_gian_score
  SO_HAI   = so_hai_score
```

---

### Sentiment Score (blended)

```
base_sentiment = +1.00 × Enjoyment
                 − 0.95 × Sadness
                 − 0.85 × Anger
                 − 0.70 × Fear
                 − 0.55 × Disgust
                 + 0.00 × Surprise
                 − 0.10 × Other

Clamp vào [-1.0, +1.0]
```

Score cuối trả về được điều chỉnh theo mood (xem bước 4 bên dưới).

---

### Thứ tự suy diễn Mood (từ trên xuống)

```
Bước 1 — Kiểm tra độ tự tin (low_confidence):
  KHAC + score × 0.25  nếu:
    Other   >= 0.35   ← model phân vân, không xác định được
    top1    <  0.42   ← không có nhãn nào nổi bật
    margin  <  0.08   ← top-1 và top-2 quá sát nhau

Bước 2 — Phát hiện PhoBERT bias (suspiciously_clean_positive):
  BINH_THUONG + score × 0.30  nếu:
    Enjoyment >= 0.90 AND (Sadness + Anger + Fear + Disgust) < 0.06
  → PhoBERT hay gán Enjoyment ≈ 1.0 cho text trung tính/liệt kê.
    Text vui thật sự luôn có một chút âm tính và Surprise.

Bước 3 — Phát hiện cảm xúc hỗn hợp:
  KHAC + score × 0.25  nếu:
    (a) top-1 = Sadness AND Enjoyment >= 0.12   ← buồn nhưng có vui lẫn lộn
    (b) Văn bản chứa từ khóa hỗn hợp (xem danh sách bên dưới)

Bước 4 — Chọn mood tốt nhất từ group_scores:
    Nếu top-1 = Surprise VÀ max(Enjoyment, Sadness, tuc_gian_score, so_hai_score) < 0.28
      → BINH_THUONG  (ngạc nhiên nhẹ, không có cảm xúc mạnh nào)
    Nếu top-1 = Other
      → KHAC
    Còn lại:
      → mood = argmax{VUI, BUON, TUC_GIAN, SO_HAI}

  Điều chỉnh score cuối theo mood:
    VUI         → score = max(base_sentiment, +0.20)
    BUON, SO_HAI, TUC_GIAN → score = min(base_sentiment, -0.20)
    BINH_THUONG → score = base_sentiment × 0.35
    KHAC        → score = base_sentiment × 0.25
```

---

### Ngưỡng phân loại (config.py)

| Hằng số | Giá trị | Ý nghĩa |
|---|---|---|
| `CONFIDENCE_THRESHOLD` | `0.42` | top1 < 0.42 → low_confidence |
| `MARGIN_THRESHOLD` | `0.08` | margin < 0.08 → low_confidence |
| `OTHER_THRESHOLD` | `0.35` | Other >= 0.35 → low_confidence |
| `CLEAN_POSITIVE_MIN` | `0.90` | Enjoyment >= 0.90 → kiểm tra bias |
| `CLEAN_NEGATIVE_MAX` | `0.06` | tổng âm tính < 0.06 → text trung tính |
| `MIXED_SAD_JOY_MIN` | `0.12` | Enjoyment >= 0.12 khi Sadness top-1 → KHAC |

---

### Từ khóa cảm xúc hỗn hợp (config.py)

Nếu văn bản chứa bất kỳ từ nào sau đây → mood = **KHAC**:

`không biết mình đang cảm thấy gì` · `vừa vui vừa buồn` · `vừa tức vừa` · `cảm xúc lộn xộn` · `lộn xộn` · `hỗn hợp` · `khó đặt tên` · `không hẳn là buồn` · `không hẳn là vui` · `cay đắng` · `xao xuyến` · `mâu thuẫn` · `vừa mừng vừa lo` · `vừa sợ vừa` · `vừa buồn vừa` · `cảm giác kỳ lạ` · `không rõ cảm xúc` · `lẫn lộn` · `chưa quyết định`

---

### Ví dụ debug cases

| Case | Phân phối PhoBERT | Mood | Lý do |
|---|---|---|---|
| Model không chắc | top1=Any 0.35, margin=0.05 | `KHAC` | low_confidence (top1 < 0.42) |
| Text liệt kê trung tính | Enjoyment=0.96, tổng âm=0.02 | `BINH_THUONG` | suspiciously_clean_positive |
| Buồn nhưng có vui | top1=Sadness, Enjoyment=0.15 | `KHAC` | mixed_sad_joy |
| "vừa mừng vừa lo" | top1=Any | `KHAC` | has_mixed_keywords |
| Ngạc nhiên nhẹ | top1=Surprise, max_non_neutral=0.22 | `BINH_THUONG` | Surprise + không có cảm xúc mạnh |
| Vui rõ ràng | Enjoyment=0.91, Surprise=0.05, tổng âm=0.04 | `VUI` | vượt clean_positive (có Surprise) |
| Tức giận | Anger=0.65, Disgust=0.20 | `TUC_GIAN` | tuc_gian=0.65+0.09=0.74 cao nhất |
| Sợ hãi | Fear=0.70, Disgust=0.15 | `SO_HAI` | so_hai=0.70+0.05=0.75 cao nhất |

---

## 📱 Tích hợp Android

### Luồng hoạt động

```
[Android App]
     │
     │  POST /analyze  {"text": "nội dung nhật ký..."}
     ▼
[Emotion API - localhost:8000]
     │
     │  Trả về: emotion, mood, score, all_emotions, ...
     ▼
[Android App]
     │
     │  Dùng dữ liệu trên để build prompt
     ▼
[Gemini API]
     │
     │  Trả về: summary + advice (tiếng Việt)
     ▼
[Hiển thị cho người dùng]
```

### Cấu hình host trong Android (`local.properties`)

```properties
EMOTION_API_HOST=10.0.2.2   # Emulator → localhost máy tính
# EMOTION_API_HOST=192.168.x.x  # Thiết bị thật → IP máy tính
EMOTION_API_PORT=8000
```

> 💡 **Lưu ý IP:**  
> - **Máy ảo Android (Emulator):** dùng `10.0.2.2` thay cho `localhost`  
> - **Điện thoại thật:** dùng IP LAN của máy tính (ví dụ `192.168.1.5`), đảm bảo cùng mạng WiFi

### Ví dụ gọi API từ Android (Kotlin)

```kotlin
// Retrofit interface
interface EmotionApiService {
    @POST("analyze")
    suspend fun analyze(@Body request: AnalyzeRequest): Response<EmotionAnalysisResponse>

    @GET("health")
    suspend fun health(): Response<HealthResponse>
}

// Gọi API
val response = emotionApiService.analyze(AnalyzeRequest(text = diaryContent))
if (response.isSuccessful) {
    val result = response.body()!!
    // Kết quả chính
    val mood       = result.mood        // VUI | BUON | TUC_GIAN | SO_HAI | BINH_THUONG | KHAC
    val score      = result.score       // sentiment blended [-1.0, +1.0]
    val emotion    = result.emotion     // nhãn top-1 PhoBERT (tiếng Anh)
    val confidence = result.confidence  // xác suất top-1

    // Debug fields — giúp kiểm tra case bị suy diễn sai
    val top2         = result.top2Emotion
    val margin       = result.margin        // nhỏ → model không chắc
    val tucGianScore = result.tucGianScore  // Anger + 0.45×Disgust
}
```

---

## 🔧 Xử lý lỗi thường gặp

### ❌ Server không khởi động được

```
Error: address already in use
```
**Giải pháp:** Cổng 8000 đang bị chiếm. Chạy lệnh sau để giải phóng:
```powershell
netstat -ano | findstr :8000
taskkill /PID <PID_number> /F
```

---

### ❌ Model PhoBERT không tải được

```
✗ Lỗi tải PhoBERT: ...
```
**Nguyên nhân có thể:** Không có kết nối Internet, HuggingFace bị chặn, hoặc thiếu bộ nhớ.

**Giải pháp:**
1. Đảm bảo có Internet và có thể truy cập `huggingface.co`
2. Thử dùng VPN nếu bị block
3. Tăng RAM hoặc đóng bớt ứng dụng đang chạy

---

### ❌ Android không kết nối được API

**Kiểm tra lần lượt:**

1. Server đã chạy chưa? → Truy cập http://localhost:8000/health trên trình duyệt máy tính
2. Đúng IP chưa? → Emulator dùng `10.0.2.2`, điện thoại thật dùng IP LAN
3. Cùng mạng WiFi chưa? (nếu dùng điện thoại thật)
4. Tường lửa Windows có đang chặn không? → Thêm exception cho Python trong Windows Firewall

---

### ❌ Lỗi 503 Service Unavailable

```json
{"detail": "PhoBERT chưa được tải thành công."}
```
**Giải pháp:** Khởi động lại server và chờ model tải xong (xem log có dòng `✓ PhoBERT sẵn sàng!`)

---

## 📁 Cấu trúc Project

```
emotion-api/
├── main.py                  # Entry point: uvicorn main:app
├── requirements.txt         # Danh sách thư viện Python cần cài
├── start-dev.bat            # Script khởi động nhanh (Windows)
├── README.md                # File hướng dẫn này
├── test.md                  # Test cases cho 6 trạng thái cảm xúc
└── app/
    ├── __init__.py
    ├── main.py              # FastAPI app factory (tạo app, đăng ký routers)
    ├── config.py            # Hằng số, thresholds, label mappings, từ khóa
    ├── logic.py             # Core logic: build_prob_map(), derive_mood_and_score()
    ├── ml.py                # Tải & quản lý model PhoBERT
    ├── schemas.py           # Pydantic models (request/response)
    └── routes/
        ├── analyze.py       # POST /analyze
        ├── health.py        # GET /health
        └── predict.py       # POST /predict
```

---

## 🛠️ Dependencies

```
fastapi>=0.115.0       # Web framework
uvicorn[standard]      # ASGI server
pydantic>=2.7.0        # Data validation
transformers>=4.40.0   # HuggingFace (PhoBERT)
torch>=2.2.0           # PyTorch (chạy model)
sentencepiece>=0.2.0   # Tokenizer cho PhoBERT
accelerate>=0.26.0     # Tăng tốc inference
```

---

## 📋 Changelog

### v5.0.0 — Advanced Mood Derivation

- **Thay** `CANG_THANG` bằng 3 trạng thái mới: `TUC_GIAN`, `SO_HAI`, `KHAC`
- **Tách biệt** logic và config: `app/config.py` chứa toàn bộ thresholds & từ khóa, `app/logic.py` chứa thuật toán
- **Thêm rule** `suspiciously_clean_positive`: bắt PhoBERT bias (gán Enjoyment≈1.0 cho text trung tính liệt kê hành động) → trả về `BINH_THUONG`
- **Thêm rule** `mixed_sad_joy`: Sadness top-1 nhưng có Enjoyment≥0.12 → `KHAC`
- **Thêm** `has_mixed_keywords`: danh sách từ khóa cảm xúc hỗn hợp → `KHAC`
- **Group scores** mềm hơn: `tuc_gian = Anger + 0.45×Disgust`, `so_hai = Fear + 0.35×Disgust`
- **Sentiment weights** cập nhật: `−0.95×Sadness, −0.85×Anger, −0.70×Fear, −0.55×Disgust, −0.10×Other`
- **Bỏ** `contains_stress_keyword()` và `stress_score`
- **Ngưỡng**: `OTHER≥0.35`, `CONFIDENCE<0.42`, `MARGIN<0.08`

### v4.0.0 — Probabilistic Mood Derivation

- **Bỏ** `EMOTION_TO_MOOD` dict (mapping cứng top-1 → mood)
- **Thêm** `build_prob_map()` — chuyển output PhoBERT thành `dict[emotion → prob]`
- **Thêm** `derive_mood_and_score()` — suy diễn mood + sentiment từ toàn bộ phân phối
- **Thêm** 4 debug fields: `top2_emotion`, `top2_confidence`, `margin`, `stress_score`

### v3.0.0 — Remove Ollama

- Loại bỏ Ollama hoàn toàn. Android tự gọi Gemini với JSON từ `/analyze`.
- Thêm endpoint `/predict` cho backward compatibility.

---

*Made with ❤️ — Emotion Diary Android Project*
