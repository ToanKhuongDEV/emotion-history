"""
app/main.py — FastAPI app factory.
Tạo app, gắn middleware, đăng ký routers.
"""
from fastapi import FastAPI
from fastapi.middleware.cors import CORSMiddleware
from app.config import API_TITLE, API_DESCRIPTION, API_VERSION
from app.routes import analyze, predict, health


def create_app() -> FastAPI:
    app = FastAPI(
        title=API_TITLE,
        description=API_DESCRIPTION,
        version=API_VERSION,
    )

    app.add_middleware(
        CORSMiddleware,
        allow_origins=["*"],
        allow_methods=["*"],
        allow_headers=["*"],
    )

    app.include_router(analyze.router)
    app.include_router(predict.router)
    app.include_router(health.router)

    return app
