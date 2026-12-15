"""Google Cloud reCAPTCHA Enterprise (v3 score-based) verification service.

Calls the official REST Assessment API directly with shared httpx.AsyncClient
and Google Service Account OAuth2 credentials (`google.auth`), avoiding any
extra third-party dependency while preserving connection pooling and lockfiles.

Essentials Tier (free up to 10,000 assessments/month, no billing required)
quantizes risk scores into 4 buckets: 0.1, 0.3, 0.7, 0.9.
Adaptive Risk Policy:
- score >= RECAPTCHA_ALLOW_THRESHOLD (default 0.7) -> "allow"
- RECAPTCHA_BLOCK_THRESHOLD (0.3) <= score < 0.7   -> "challenge"
- score < RECAPTCHA_BLOCK_THRESHOLD (0.3)          -> "block" (HTTP 403)
"""
from __future__ import annotations

import asyncio
import logging
import os
import weakref
from dataclasses import dataclass
from typing import Any

import google.auth
from google.auth.transport.requests import Request as GoogleAuthRequest
import httpx
from starlette.concurrency import run_in_threadpool

logger = logging.getLogger("uvicorn.error")

CLOUD_PLATFORM_SCOPE = "https://www.googleapis.com/auth/cloud-platform"
EXPECTED_ANDROID_PACKAGE = "com.example.footballbooking"
ASSESSMENT_URL_TEMPLATE = (
    "https://recaptchaenterprise.googleapis.com/v1/projects/{project_id}/assessments"
)

_http_clients: "weakref.WeakKeyDictionary[asyncio.AbstractEventLoop, httpx.AsyncClient]" = (
    weakref.WeakKeyDictionary()
)
_cached_credentials = None


class RecaptchaError(Exception):
    def __init__(self, message: str, status: int = 403):
        super().__init__(message)
        self.status = status


@dataclass(frozen=True)
class RecaptchaConfig:
    enabled: bool
    project_id: str
    site_key: str
    allow_threshold: float
    block_threshold: float
    expected_package: str = EXPECTED_ANDROID_PACKAGE

    @classmethod
    def load(cls) -> "RecaptchaConfig":
        env_flag = os.getenv("RECAPTCHA_ENABLED", "false").strip().lower()
        enabled = env_flag in {"1", "true", "yes"}
        project_id = os.getenv("RECAPTCHA_PROJECT_ID", "").strip()
        site_key = os.getenv("RECAPTCHA_ANDROID_SITE_KEY", "").strip()
        allow_th = float(os.getenv("RECAPTCHA_ALLOW_THRESHOLD", "0.7") or "0.7")
        block_th = float(os.getenv("RECAPTCHA_BLOCK_THRESHOLD", "0.3") or "0.3")
        expected_pkg = os.getenv("RECAPTCHA_ANDROID_PACKAGE", EXPECTED_ANDROID_PACKAGE).strip()
        return cls(
            enabled=enabled,
            project_id=project_id,
            site_key=site_key,
            allow_threshold=allow_th,
            block_threshold=block_th,
            expected_package=expected_pkg,
        )


@dataclass(frozen=True)
class AssessmentResult:
    valid: bool
    score: float
    action: str
    decision: str  # "allow" | "challenge" | "block" | "bypassed"
    reasons: list[str]


def _get_http_client() -> httpx.AsyncClient:
    loop = asyncio.get_running_loop()
    client = _http_clients.get(loop)
    if client is None or client.is_closed:
        client = httpx.AsyncClient(timeout=httpx.Timeout(10.0, connect=5.0))
        _http_clients[loop] = client
    return client


async def close_recaptcha_clients() -> None:
    """Close shared httpx client for the current event loop on shutdown."""
    client = _http_clients.pop(asyncio.get_running_loop(), None)
    if client is not None and not client.is_closed:
        await client.aclose()


def _get_oauth_access_token() -> str:
    """Obtain/refresh Google Cloud OAuth2 access token from Service Account."""
    global _cached_credentials
    if _cached_credentials is None:
        creds, _ = google.auth.default(scopes=[CLOUD_PLATFORM_SCOPE])
        _cached_credentials = creds
    if not _cached_credentials.valid or _cached_credentials.expired:
        _cached_credentials.refresh(GoogleAuthRequest())
    if not _cached_credentials.token:
        raise RecaptchaError("Không lấy được OAuth2 token cho reCAPTCHA Enterprise.", 503)
    return str(_cached_credentials.token)


def evaluate_assessment_response(
    data: dict[str, Any],
    *,
    expected_action: str,
    config: RecaptchaConfig,
) -> AssessmentResult:
    """Apply strict 4-point validation & adaptive risk policy to Google response."""
    token_props = data.get("tokenProperties") or {}
    if not token_props.get("valid", False):
        reason = token_props.get("invalidReason", "UNKNOWN")
        logger.warning("reCAPTCHA token invalid: reason=%s action=%s", reason, expected_action)
        raise RecaptchaError(f"Xác thực reCAPTCHA không hợp lệ ({reason}).", 403)

    actual_action = str(token_props.get("action") or "").strip()
    if actual_action.lower() != expected_action.strip().lower():
        logger.warning(
            "reCAPTCHA action mismatch: expected=%s actual=%s",
            expected_action,
            actual_action,
        )
        raise RecaptchaError("Hành động reCAPTCHA không khớp yêu cầu.", 403)

    # Verify Android package binding when present (defeats cross-app token theft).
    pkg = str(token_props.get("androidPackageName") or "").strip()
    if pkg and config.expected_package and pkg != config.expected_package:
        logger.warning("reCAPTCHA package mismatch: expected=%s actual=%s", config.expected_package, pkg)
        raise RecaptchaError("Token reCAPTCHA không thuộc ứng dụng hợp lệ.", 403)

    risk = data.get("riskAnalysis") or {}
    score = float(risk.get("score", 0.0))
    reasons = [str(r) for r in (risk.get("reasons") or [])]

    if score >= config.allow_threshold:
        decision = "allow"
    elif score >= config.block_threshold:
        decision = "challenge"
    else:
        decision = "block"

    return AssessmentResult(
        valid=True,
        score=score,
        action=actual_action,
        decision=decision,
        reasons=reasons,
    )


async def verify_recaptcha_token(
    token: str | None,
    *,
    expected_action: str,
    require_allow: bool = False,
    config: RecaptchaConfig | None = None,
) -> AssessmentResult:
    """Verify an Android reCAPTCHA Enterprise token against Google Cloud API."""
    cfg = config if config is not None else RecaptchaConfig.load()
    if not cfg.enabled:
        return AssessmentResult(
            valid=True,
            score=1.0,
            action=expected_action,
            decision="bypassed",
            reasons=[],
        )

    if not cfg.project_id or not cfg.site_key:
        raise RecaptchaError("reCAPTCHA Enterprise chưa được cấu hình đầy đủ trên máy chủ.", 503)

    if not token or not token.strip():
        raise RecaptchaError("Thiếu token xác thực reCAPTCHA.", 403)

    access_token = await run_in_threadpool(_get_oauth_access_token)
    url = ASSESSMENT_URL_TEMPLATE.format(project_id=cfg.project_id)
    body = {
        "event": {
            "token": token.strip(),
            "siteKey": cfg.site_key,
            "expectedAction": expected_action,
        }
    }

    try:
        resp = await _get_http_client().post(
            url,
            json=body,
            headers={"Authorization": f"Bearer {access_token}"},
        )
    except httpx.HTTPError as exc:
        logger.exception("reCAPTCHA API network failure: %s", type(exc).__name__)
        raise RecaptchaError("Không kết nối được dịch vụ reCAPTCHA.", 503) from exc

    if resp.status_code == 429:
        logger.warning("reCAPTCHA Essentials monthly quota exceeded (HTTP 429)")
        raise RecaptchaError("Hệ thống đang quá tải xác thực bot. Vui lòng thử lại sau.", 429)
    if resp.status_code >= 400:
        logger.warning("reCAPTCHA API error HTTP %d: %s", resp.status_code, resp.text[:200])
        raise RecaptchaError("Không thể xác minh reCAPTCHA trên máy chủ.", 503)

    result = evaluate_assessment_response(
        resp.json(), expected_action=expected_action, config=cfg
    )
    logging.getLogger("uvicorn.error").info(
        "reCAPTCHA assessment: action=%s score=%.2f decision=%s reasons=%s",
        result.action, result.score, result.decision, result.reasons,
    )
    if result.decision == "block":
        logger.warning(
            "reCAPTCHA blocked request: action=%s score=%.2f reasons=%s",
            expected_action, result.score, result.reasons,
        )
        raise RecaptchaError("Phát hiện truy cập bất thường (reCAPTCHA). Yêu cầu bị từ chối.", 403)
    if require_allow and result.decision != "allow":
        logger.warning(
            "reCAPTCHA challenge rejected on strict action=%s score=%.2f",
            expected_action, result.score,
        )
        raise RecaptchaError(
            "Mức độ tin cậy thấp (reCAPTCHA). Vui lòng xác thực bổ sung hoặc thử lại.", 403
        )
    return result
