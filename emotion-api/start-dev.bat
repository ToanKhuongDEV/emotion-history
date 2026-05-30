@echo off
chcp 65001 >nul

echo ============================================
echo   Emotion Classification API - Dev Server
echo ============================================

if not exist ".venv" (
    echo [1/3] Creating virtual environment...
    python -m venv .venv
)

echo [2/3] Activating virtual environment...
call .venv\Scripts\activate.bat

echo [3/3] Installing dependencies...
pip install -r requirements.txt -q

echo.
echo [OK] Server running at http://localhost:8000
echo [OK] Swagger UI:   http://localhost:8000/docs
echo.
uvicorn main:app --host 0.0.0.0 --port 8000 --reload
