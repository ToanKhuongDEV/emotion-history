"""
ml.py — Tải và giữ PhoBERT classifier singleton.
Import `classifier` từ module này ở bất kỳ đâu cần dùng.
"""
import torch
from transformers import pipeline
from app.config import MODEL_NAME

print("=" * 50)
print(f"  Đang tải model {MODEL_NAME} ...")
print("=" * 50)

try:
    classifier = pipeline(
        task="text-classification",
        model=MODEL_NAME,
        device=0 if torch.cuda.is_available() else -1,
        top_k=None,   # trả toàn bộ 7 nhãn
    )
    print("✓ PhoBERT sẵn sàng!\n")
except Exception as e:
    print(f"✗ Lỗi tải PhoBERT: {e}\n")
    classifier = None
