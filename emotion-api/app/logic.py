"""
logic.py — Hàm xử lý cốt lõi:
  • build_prob_map()       : PhoBERT raw → dict[emotion, prob]
  • derive_mood_and_score(): prob map + text → mood + score + debug info
"""
from typing import Dict
from app.config import (
    LABEL_TO_EMOTION,
    MIXED_KEYWORDS,
    STRESS_KEYWORDS,
    CONFIDENCE_THRESHOLD,
    MARGIN_THRESHOLD,
    OTHER_THRESHOLD,
    CLEAN_POSITIVE_MIN,
    CLEAN_NEGATIVE_MAX,
    MIXED_SAD_JOY_MIN,
)


def build_prob_map(raw: list[dict]) -> Dict[str, float]:
    """Chuyển output PhoBERT (list[{label, score}]) thành dict emotion→prob."""
    probs: Dict[str, float] = {
        "Enjoyment": 0.0,
        "Sadness":   0.0,
        "Anger":     0.0,
        "Fear":      0.0,
        "Disgust":   0.0,
        "Surprise":  0.0,
        "Other":     0.0,
    }
    for r in raw:
        emotion = LABEL_TO_EMOTION.get(r["label"], "Other")
        probs[emotion] = float(r["score"])
    return probs


def derive_mood_and_score(probs: Dict[str, float], text: str = "") -> dict:
    """
    Suy diễn mood (7 trạng thái) + sentiment score từ phân phối xác suất PhoBERT.

    Thứ tự ưu tiên:
    1. low_confidence              → KHAC  (model không tự tin)
    2. suspiciously_clean_positive → BINH_THUONG (không có cảm xúc âm nào → text trung tính)
    3. has_stress_keywords / has_stress_distribution → CANG_THANG
    4. mixed_sad_joy / has_mixed_keywords → KHAC (cảm xúc hỗn hợp)
    5. group_scores                → chọn mood tốt nhất từ phân phối
    """
    enjoyment = probs["Enjoyment"]
    sadness   = probs["Sadness"]
    anger     = probs["Anger"]
    fear      = probs["Fear"]
    disgust   = probs["Disgust"]
    surprise  = probs["Surprise"]
    other     = probs["Other"]

    sorted_items = sorted(probs.items(), key=lambda x: x[1], reverse=True)
    top1_emotion, top1_prob = sorted_items[0]
    top2_emotion, top2_prob = sorted_items[1]
    margin = top1_prob - top2_prob

    # ── Gom nhóm mềm hơn ──────────────────────────────────────────────
    tuc_gian_score   = anger + 0.45 * disgust
    so_hai_score     = fear  + 0.35 * disgust
    cang_thang_score = 0.55 * fear + 0.25 * sadness + 0.20 * anger + 0.15 * disgust

    # ── Sentiment base ─────────────────────────────────────────────────
    base_sentiment = (
        1.00 * enjoyment
        - 0.95 * sadness
        - 0.85 * anger
        - 0.70 * fear
        - 0.55 * disgust
        + 0.00 * surprise
        - 0.10 * other
    )
    base_sentiment = max(-1.0, min(1.0, base_sentiment))

    # ── Rule 0: Độ chắc chắn thấp ─────────────────────────────────────
    low_confidence = (
        other     >= OTHER_THRESHOLD or
        top1_prob <  CONFIDENCE_THRESHOLD or
        margin    <  MARGIN_THRESHOLD
    )

    # ── Rule 1: Enjoyment cực cao nhưng không có cảm xúc âm nào ────────
    # PhoBERT hay gán Enjoyment ≈ 1.0 cho text trung tính
    suspiciously_clean_positive = (
        enjoyment >= CLEAN_POSITIVE_MIN and
        (sadness + anger + fear + disgust) < CLEAN_NEGATIVE_MAX
    )

    # ── Rule 2: Sadness top-1 nhưng có tín hiệu tích cực đáng kể ───────
    mixed_sad_joy = (
        top1_emotion == "Sadness" and
        enjoyment >= MIXED_SAD_JOY_MIN
    )

    # ── Rule 3: Từ khóa hỗn hợp rõ ràng trong text ──────────────────────
    _text_lower = text.lower()
    has_mixed_keywords = any(kw in _text_lower for kw in MIXED_KEYWORDS)
    has_stress_keywords = any(kw in _text_lower for kw in STRESS_KEYWORDS)

    # PhoBERT không có nhãn Stress riêng. CANG_THANG được suy diễn khi nội dung
    # nói rõ về áp lực/quá tải, hoặc khi Fear đi kèm Sadness/Anger ở mức đáng kể.
    has_stress_distribution = (
        cang_thang_score >= 0.30 and
        fear >= 0.14 and
        (sadness + anger + disgust) >= 0.18
    )

    # ── Quyết định mood ───────────────────────────────────────────────────
    if has_stress_keywords and (fear + sadness + anger + disgust) >= 0.16:
        mood = "CANG_THANG"
        score = round(min(base_sentiment, -0.25), 4)

    elif low_confidence:
        mood = "KHAC"
        score = round(base_sentiment * 0.25, 4)

    elif suspiciously_clean_positive:
        mood = "BINH_THUONG"
        score = round(base_sentiment * 0.30, 4)

    elif has_stress_distribution:
        mood = "CANG_THANG"
        score = round(min(base_sentiment, -0.20), 4)

    elif mixed_sad_joy or has_mixed_keywords:
        mood = "KHAC"
        score = round(base_sentiment * 0.25, 4)

    else:
        group_scores = {
            "VUI":      enjoyment + 0.15 * surprise,
            "BUON":     sadness,
            "TUC_GIAN": tuc_gian_score,
            "SO_HAI":   so_hai_score,
            "CANG_THANG": cang_thang_score,
        }

        strongest_non_neutral = max(enjoyment, sadness, tuc_gian_score, so_hai_score, cang_thang_score)

        if top1_emotion == "Surprise" and strongest_non_neutral < 0.28:
            mood = "BINH_THUONG"
        elif top1_emotion == "Other":
            mood = "KHAC"
        else:
            mood = max(group_scores, key=group_scores.get)

        score = base_sentiment
        if mood == "VUI":
            score = max(score, 0.20)
        elif mood in ("BUON", "SO_HAI", "TUC_GIAN", "CANG_THANG"):
            score = min(score, -0.20)
        elif mood == "BINH_THUONG":
            score = score * 0.35
        elif mood == "KHAC":
            score = score * 0.25

        score = round(max(-1.0, min(1.0, score)), 4)

    return {
        "top1_emotion":    top1_emotion,
        "top1_confidence": round(top1_prob, 6),
        "mood":            mood,
        "score":           score,
        "tuc_gian_score":  round(tuc_gian_score, 6),
        "cang_thang_score": round(cang_thang_score, 6),
        "top2_emotion":    top2_emotion,
        "top2_confidence": round(top2_prob, 6),
        "margin":          round(margin, 6),
    }
