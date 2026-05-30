"""
config.py — Hằng số, mapping nhãn, danh sách từ khóa hỗn hợp.
Thay đổi logic ở đây mà không cần đụng vào file khác.
"""

# ─── Label mappings ─────────────────────────────────────────────────────────────
# Model card: Enjoyment(0), Sadness(1), Anger(2), Fear(3), Disgust(4), Surprise(5), Other(6)

LABEL_TO_EMOTION: dict[str, str] = {
    "LABEL_0": "Enjoyment",
    "LABEL_1": "Sadness",
    "LABEL_2": "Anger",
    "LABEL_3": "Fear",
    "LABEL_4": "Disgust",
    "LABEL_5": "Surprise",
    "LABEL_6": "Other",
    # Fallback nếu model trả tên thật thay vì LABEL_X
    "Enjoyment": "Enjoyment",
    "Sadness":   "Sadness",
    "Anger":     "Anger",
    "Fear":      "Fear",
    "Disgust":   "Disgust",
    "Surprise":  "Surprise",
    "Other":     "Other",
}

# Tên tiếng Việt cho từng cảm xúc
EMOTION_VI: dict[str, str] = {
    "Enjoyment": "Vui vẻ",
    "Sadness":   "Buồn bã",
    "Anger":     "Tức giận",
    "Fear":      "Sợ hãi",
    "Disgust":   "Ghê tởm",
    "Surprise":  "Ngạc nhiên",
    "Other":     "Khác",
}

# ─── Ngưỡng phân loại ────────────────────────────────────────────────────────────
CONFIDENCE_THRESHOLD  = 0.42   # top1 < ngưỡng này → low_confidence
MARGIN_THRESHOLD      = 0.08   # margin < ngưỡng này → low_confidence
OTHER_THRESHOLD       = 0.35   # Other >= ngưỡng này → low_confidence

CLEAN_POSITIVE_MIN    = 0.90   # Enjoyment >= này + không âm → BINH_THUONG
CLEAN_NEGATIVE_MAX    = 0.06   # tổng cảm xúc âm < này → "suspiciously clean"
MIXED_SAD_JOY_MIN     = 0.12   # Enjoyment >= này khi Sadness là top-1 → KHAC

# ─── Từ khóa cảm xúc hỗn hợp ────────────────────────────────────────────────────
MIXED_KEYWORDS: list[str] = [
    "không biết mình đang cảm thấy gì",
    "không biết cảm thấy gì",
    "vừa vui vừa buồn",
    "vừa tức vừa",
    "cảm xúc lộn xộn",
    "lộn xộn",
    "hỗn hợp",
    "khó đặt tên",
    "không hẳn là buồn",
    "không hẳn là vui",
    "cay đắng",
    "xao xuyến",
    "mâu thuẫn",
    "vừa mừng vừa lo",
    "vừa sợ vừa",
    "vừa buồn vừa",
    "cảm giác kỳ lạ",
    "không rõ cảm xúc",
    "lẫn lộn",
    "chưa quyết định",
]

# ─── Từ khóa căng thẳng / áp lực ────────────────────────────────────────────────
STRESS_KEYWORDS: list[str] = [
    "căng thẳng",
    "stress",
    "áp lực",
    "quá tải",
    "kiệt sức",
    "đuối sức",
    "mệt mỏi",
    "ngộp thở",
    "ngợp",
    "bế tắc",
    "deadline",
    "hạn chót",
    "chạy deadline",
    "không kịp",
    "không thở nổi",
    "burnout",
]

# ─── Tên và version API ──────────────────────────────────────────────────────────
API_TITLE       = "Emotion AI API"
API_DESCRIPTION = "Phân tích cảm xúc nhật ký tiếng Việt — visolex/emotion-phobert-v1"
API_VERSION     = "5.0.0"
MODEL_NAME      = "visolex/emotion-phobert-v1"
