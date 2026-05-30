"""
routes/predict.py — POST /predict  (backward-compat, raw PhoBERT scores)
"""
from fastapi import APIRouter, HTTPException
from app.ml import classifier
from app.schemas import AnalyzeRequest, PredictResponse, RawEmotionScore

router = APIRouter()


@router.post("/predict", response_model=PredictResponse, summary="Raw PhoBERT scores (backward compat)")
def predict_emotion_raw(body: AnalyzeRequest):
    """Trả toàn bộ 7 nhãn cảm xúc từ PhoBERT, sắp xếp theo score giảm dần."""
    if classifier is None:
        raise HTTPException(status_code=503, detail="PhoBERT chưa được tải thành công.")

    text = body.text.strip()
    if not text:
        raise HTTPException(status_code=422, detail="Trường 'text' không được để trống.")

    raw: list[dict] = classifier(text)[0]
    emotions = sorted(
        [RawEmotionScore(label=r["label"], score=round(r["score"], 6)) for r in raw],
        key=lambda e: e.score,
        reverse=True,
    )
    return PredictResponse(text=text, emotions=emotions)
