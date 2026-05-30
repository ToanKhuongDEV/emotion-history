"""
schemas.py — Tất cả Pydantic models dùng cho request/response.
"""
from pydantic import BaseModel


class AnalyzeRequest(BaseModel):
    text: str


class EmotionScore(BaseModel):
    """Một nhãn cảm xúc kèm xác suất từ PhoBERT."""
    emotion: str        # tên tiếng Anh (Enjoyment, Sadness, ...)
    emotion_vi: str     # tên tiếng Việt (Vui vẻ, Buồn bã, ...)
    score: float        # xác suất 0.0 ~ 1.0


class EmotionAnalysisResponse(BaseModel):
    """
    JSON trả về cho Android.
    Android dùng dữ liệu này để build prompt cho Gemini.
    """
    # ── Kết quả chính ─────────────────────────────────────────────
    emotion: str        # nhãn top-1 của PhoBERT (tiếng Anh)
    emotion_vi: str     # nhãn top-1 của PhoBERT (tiếng Việt)
    mood: str           # VUI | BUON | TUC_GIAN | SO_HAI | CANG_THANG | BINH_THUONG | KHAC
    score: float        # sentiment score blended [-1.0, +1.0]
    confidence: float   # xác suất PhoBERT của nhãn top-1 [0.0, 1.0]

    # ── Tất cả 7 nhãn để Gemini có đủ context ─────────────────────
    all_emotions: list[EmotionScore]

    # ── Văn bản gốc ────────────────────────────────────────────────
    input_text: str

    # ── Debug fields ───────────────────────────────────────────────
    top2_emotion: str
    top2_confidence: float
    margin: float
    tuc_gian_score: float


class RawEmotionScore(BaseModel):
    label: str
    score: float


class PredictResponse(BaseModel):
    text: str
    emotions: list[RawEmotionScore]
