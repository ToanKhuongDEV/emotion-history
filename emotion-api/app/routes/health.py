"""
routes/health.py - GET /health
"""
import torch
from fastapi import APIRouter
from app.ml import classifier

router = APIRouter()


@router.get("/health", summary="Kiem tra trang thai server")
async def health():
    """Tra ve trang thai PhoBERT va thong tin cau hinh."""
    return {
        "status": "ok",
        "version": "5.0.0",
        "phobert_loaded": classifier is not None,
        "device": "cuda" if (classifier is not None and torch.cuda.is_available()) else "cpu",
        "moods": ["VUI", "BUON", "TUC_GIAN", "SO_HAI", "CANG_THANG", "BINH_THUONG", "KHAC"],
        "note": "v5: 7 trang thai tam trang, CANG_THANG suy dien tu ap luc/stress + Fear/Sadness/Anger.",
    }
