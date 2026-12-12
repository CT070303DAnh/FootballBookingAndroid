import os
from contextlib import asynccontextmanager
from pathlib import Path

from dotenv import load_dotenv
from fastapi import FastAPI

load_dotenv(Path(__file__).parent / ".env")

from api.payos import router as payos_router
from api.reviews import router as reviews_router
from api.cash import router as cash_router
from api.admin_users import router as admin_users_router
from services.payos_service import PaymentError, Settings as PayOSSettings, close_payos_clients
from services.rate_limit import configure_redis_limiters
from services.runtime_tuning import configure_anyio_threadpool


@asynccontextmanager
async def lifespan(_app: FastAPI):
    configure_anyio_threadpool()
    configure_redis_limiters(from_env=True)
    yield
    # Đóng httpx client dùng chung của PayOS khi server tắt.
    await close_payos_clients()


app = FastAPI(title="Football Booking Backend", version="0.1.0", lifespan=lifespan)
app.include_router(payos_router)
app.include_router(reviews_router)
app.include_router(cash_router)
app.include_router(admin_users_router)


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
