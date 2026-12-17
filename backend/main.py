import os
from contextlib import asynccontextmanager
from pathlib import Path

from dotenv import load_dotenv
from fastapi import FastAPI, Request

load_dotenv(Path(__file__).parent / ".env")

from api.payos import router as payos_router
from api.reviews import router as reviews_router
from api.cash import router as cash_router
from api.admin_users import router as admin_users_router
from api.security import router as security_router
from api.owner_slots import router as owner_slots_router
from services.payos_service import PaymentError, Settings as PayOSSettings, close_payos_clients
from services.recaptcha_service import close_recaptcha_clients
from services.runtime_tuning import configure_anyio_threadpool


@asynccontextmanager
async def lifespan(_app: FastAPI):
    configure_anyio_threadpool()
    yield
    # Đóng các httpx client dùng chung khi server tắt.
    await close_payos_clients()
    await close_recaptcha_clients()


_is_prod = os.getenv("APP_ENV", "development").strip().lower() == "production"
app = FastAPI(
    title="Football Booking Backend",
    version="0.2.0",
    lifespan=lifespan,
    docs_url=None if _is_prod else "/docs",
    redoc_url=None if _is_prod else "/redoc",
    openapi_url=None if _is_prod else "/openapi.json",
)


@app.middleware("http")
async def security_headers_middleware(request: Request, call_next):
    response = await call_next(request)
    response.headers.setdefault("X-Content-Type-Options", "nosniff")
    response.headers.setdefault("X-Frame-Options", "DENY")
    response.headers.setdefault("Referrer-Policy", "no-referrer")
    return response


app.include_router(payos_router)
app.include_router(reviews_router)
app.include_router(cash_router)
app.include_router(admin_users_router)
app.include_router(security_router)
app.include_router(owner_slots_router)


@app.get("/health")
def health() -> dict[str, str | bool]:
    try:
        PayOSSettings.load()
        payment_configured = True
    except PaymentError:
        payment_configured = False
    return {
        "ok": True,
        "ready": payment_configured,
        "provider": "Firebase/PayOS",
        "paymentConfigured": payment_configured,
    }
