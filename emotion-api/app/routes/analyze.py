"""
routes/analyze.py — POST /analyze  (main endpoint)
"""
from fastapi import APIRouter, HTTPException
from app.ml import classifier
from app.schemas import AnalyzeRequest, EmotionAnalysisResponse, EmotionScore
from app.logic import build_prob_map, derive_mood_and_score
from app.config import EMOTION_VI

router = APIRouter()


@router.post(
    "/analyze",
    response_model=EmotionAnalysisResponse,
    summary="Phân tích cảm xúc nhật ký — trả JSON chuẩn cho Android + Gemini",
)
def analyze_emotion(body: AnalyzeRequest):
    """
    Pipeline v5:
    1. PhoBERT phân loại 7 nhãn cảm xúc (visolex/emotion-phobert-v1)
    2. Xây dựng bản đồ xác suất đầy đủ (build_prob_map)
    3. Suy diễn mood (7 trạng thái) + sentiment (derive_mood_and_score)
    4. Trả toàn bộ 7 nhãn kèm xác suất + debug fields

    Android dùng JSON này để gọi Gemini sinh summary + advice tiếng Việt.
    """
    if classifier is None:
        raise HTTPException(status_code=503, detail="PhoBERT chưa được tải thành công.")

    text = body.text.strip()
    if not text:
        raise HTTPException(status_code=422, detail="Trường 'text' không được để trống.")

    # Step 1: PhoBERT → toàn bộ 7 nhãn
    raw: list[dict] = classifier(text)[0]

    # Step 2: Chuyển sang dict emotion→prob
    probs = build_prob_map(raw)

    # Step 3: Suy diễn mood + sentiment
    derived = derive_mood_and_score(probs, text)

    emotion    = derived["top1_emotion"]
    confidence = derived["top1_confidence"]
    mood       = derived["mood"]
    score      = derived["score"]

    # Step 4: Danh sách đầy đủ 7 nhãn (sắp xếp giảm dần)
    all_emotions: list[EmotionScore] = sorted(
        [
            EmotionScore(
                emotion=emotion_name,
                emotion_vi=EMOTION_VI.get(emotion_name, "Khác"),
                score=round(prob, 6),
            )
            for emotion_name, prob in probs.items()
        ],
        key=lambda e: e.score,
        reverse=True,
    )

    return EmotionAnalysisResponse(
        emotion=emotion,
        emotion_vi=EMOTION_VI.get(emotion, "Khác"),
        mood=mood,
        score=score,
        confidence=confidence,
        all_emotions=all_emotions,
        input_text=text,
        top2_emotion=derived["top2_emotion"],
        top2_confidence=derived["top2_confidence"],
        margin=derived["margin"],
        tuc_gian_score=derived["tuc_gian_score"],
    )
