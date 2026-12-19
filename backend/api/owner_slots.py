"""Owner Pitch TimeSlot & Per-Slot Pricing Management API.

Security & Integrity Properties:
- Authenticated Firebase ID token verified with check_revoked=True; caller must
  be an active owner of the target pitch (or admin).
- Firestore `timeSlots` subcollection stays locked to Admin/Backend writes in
  `firestore.rules`, preventing clients from bypassing overlap or booking guards.
- Enforces non-overlapping slot intervals (30..240 minutes) and bounded prices.
- Protects active upcoming bookings: slots with pending/approved future bookings
  cannot change start/end times or be removed/disabled (only price/peak flag
  can be updated for future new bookings without affecting existing snapshots).
"""
from __future__ import annotations

import math
import re
from datetime import datetime
from typing import Any
from zoneinfo import ZoneInfo

from fastapi import APIRouter, Depends, Header, HTTPException
from fastapi.responses import JSONResponse
from firebase_admin import firestore
from google.cloud.firestore_v1.base_query import FieldFilter
from pydantic import BaseModel, ConfigDict, Field
from starlette.concurrency import run_in_threadpool

from services.firestore_service import DEFAULT_SLOTS, get_db, get_user, verify_firebase_token
from services.rate_limit import SECURITY_WRITE_BY_UID, auth_ip_guard

router = APIRouter(prefix="/owner/pitches", tags=["owner-slots"])

VIETNAM_TZ = ZoneInfo("Asia/Ho_Chi_Minh")
PITCH_ID_RE = re.compile(r"^[A-Za-z0-9_-]{1,128}$")
SLOT_ID_RE = re.compile(r"^[A-Za-z0-9_-]{1,40}$")
START_HHMM_RE = re.compile(r"^([01][0-9]|2[0-3]):([0-5][0-9])$")
END_HHMM_RE = re.compile(r"^(?:([01][0-9]|2[0-3]):([0-5][0-9])|24:00)$")

MIN_SLOT_MINUTES = 30
MAX_SLOT_MINUTES = 240
MAX_PRICE_VND = 10_000_000
MAX_SLOTS_PER_PITCH = 48
ACTIVE_BOOKING_STATUSES = {"pending", "approved"}


class SlotConfigItem(BaseModel):
    model_config = ConfigDict(extra="forbid")
    slotId: str = Field(min_length=1, max_length=40, pattern=r"^[A-Za-z0-9_-]+$")
    startTime: str = Field(min_length=5, max_length=5)
    endTime: str = Field(min_length=5, max_length=5)
    price: float = Field(ge=0, le=MAX_PRICE_VND)
    isPeakHour: bool = False
    isActive: bool = True


class UpdateTimeSlotsRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")
    slots: list[SlotConfigItem] = Field(min_length=1, max_length=MAX_SLOTS_PER_PITCH)


def _no_store(payload: dict[str, Any], status_code: int = 200) -> JSONResponse:
    return JSONResponse(payload, status_code=status_code, headers={"Cache-Control": "no-store"})


def owner_or_admin_user(
    _ip: None = Depends(auth_ip_guard),
    authorization: str | None = Header(default=None),
) -> dict[str, Any]:
    if not authorization or not authorization.startswith("Bearer "):
        raise HTTPException(401, "Thiếu Firebase ID token")
    try:
        claims = verify_firebase_token(authorization[7:], check_revoked=True)
        profile = get_user(claims["uid"])
    except Exception:
        raise HTTPException(401, "Phiên đăng nhập không hợp lệ") from None
    if profile.get("status", "active") != "active":
        raise HTTPException(403, "Tài khoản đang bị khóa")
    if profile.get("role") not in {"owner", "admin"}:
        raise HTTPException(403, "Chỉ chủ sân hoặc quản trị viên mới được chỉnh sửa lịch sân")
    return profile


def _validate_pitch_id(pitch_id: str) -> str:
    if not PITCH_ID_RE.fullmatch(pitch_id or ""):
        raise HTTPException(400, "Mã sân không hợp lệ")
    return pitch_id


def _parse_hhmm_minutes(value: str, label: str, *, allow_2400: bool = False) -> int:
    text = (value or "").strip()
    if allow_2400 and text == "24:00":
        return 1440
    match = START_HHMM_RE.fullmatch(text)
    if not match:
        limit_label = "00:00-24:00" if allow_2400 else "00:00-23:59"
        raise HTTPException(400, f"{label} không hợp lệ (định dạng HH:mm, {limit_label})")
    return int(match.group(1)) * 60 + int(match.group(2))


def validate_and_normalize_slots(slots: list[SlotConfigItem]) -> list[dict[str, Any]]:
    """Validate duration (30..240 min), price finiteness, unique IDs, and no overlaps."""
    seen_ids: set[str] = set()
    parsed_items: list[tuple[int, int, dict[str, Any]]] = []

    for item in slots:
        slot_id = item.slotId.strip()
        if not SLOT_ID_RE.fullmatch(slot_id):
            raise HTTPException(400, f"Mã khung giờ '{slot_id}' không hợp lệ")
        if slot_id in seen_ids:
            raise HTTPException(400, f"Trùng mã khung giờ '{slot_id}'")
        seen_ids.add(slot_id)

        start_str = item.startTime.strip()
        end_str = item.endTime.strip()
        start_min = _parse_hhmm_minutes(start_str, f"Giờ bắt đầu ({slot_id})", allow_2400=False)
        end_min = _parse_hhmm_minutes(end_str, f"Giờ kết thúc ({slot_id})", allow_2400=True)
        duration = end_min - start_min
        if duration < MIN_SLOT_MINUTES or duration > MAX_SLOT_MINUTES:
            raise HTTPException(
                400,
                f"Khung giờ {start_str}-{end_str} phải dài từ {MIN_SLOT_MINUTES} đến {MAX_SLOT_MINUTES} phút",
            )

        price = float(item.price)
        if not math.isfinite(price) or price < 0 or price > MAX_PRICE_VND:
            raise HTTPException(400, f"Giá khung giờ {start_str}-{end_str} không hợp lệ")

        parsed_items.append((
            start_min,
            end_min,
            {
                "slotId": slot_id,
                "startTime": start_str,
                "endTime": end_str,
                "durationMinutes": duration,
                "price": round(price, 2),
                "isPeakHour": bool(item.isPeakHour),
                "surcharge": 0.0,
                "isActive": bool(item.isActive),
            },
        ))

    parsed_items.sort(key=lambda entry: (entry[0], entry[1]))
    prev_end = -1
    prev_label = ""
    for start_min, end_min, payload in parsed_items:
        cur_label = f"{payload['startTime']}-{payload['endTime']}"
        if prev_end > start_min:
            raise HTTPException(
                400,
                f"Khung giờ {cur_label} bị chồng lấn thời gian với {prev_label}",
            )
        prev_end = end_min
        prev_label = cur_label

    return [entry[2] for entry in parsed_items]


def _future_active_slot_bookings(db, pitch_id: str) -> dict[str, dict[str, str]]:
    today = datetime.now(VIETNAM_TZ).date().isoformat()
    # Chỉ lọc theo 1 trường (pitchId) để không cần composite index mới trên Firestore,
    # sau đó lọc tiếp bookingDate >= today trong bộ nhớ.
    query = db.collection("bookings").where(filter=FieldFilter("pitchId", "==", pitch_id))
    locked: dict[str, dict[str, str]] = {}
    for doc in query.stream():
        data = doc.to_dict() or {}
        if data.get("bookingStatus") not in ACTIVE_BOOKING_STATUSES:
            continue
        booking_date = str(data.get("bookingDate") or "")
        if booking_date < today:
            continue
        slot_id = str(data.get("slotId") or "").strip()
        if slot_id and slot_id not in locked:
            locked[slot_id] = {
                "startTime": str(data.get("startTime") or ""),
                "endTime": str(data.get("endTime") or ""),
                "bookingDate": booking_date,
            }
    return locked


def _serialize_slot_for_owner(doc_id: str, data: dict[str, Any], base_price: float) -> dict[str, Any]:
    start_str = str(data.get("startTime") or "06:00")
    end_str = str(data.get("endTime") or "07:30")
    try:
        s_min = _parse_hhmm_minutes(start_str, "startTime", allow_2400=False)
        e_min = _parse_hhmm_minutes(end_str, "endTime", allow_2400=True)
        duration = max(MIN_SLOT_MINUTES, e_min - s_min)
    except HTTPException:
        duration = 90
    is_peak = bool(data.get("isPeakHour", False))
    if "price" in data and data.get("price") is not None:
        slot_price = float(data["price"])
    else:
        surcharge = float(data.get("surcharge", 0) or 0) if is_peak else 0.0
        slot_price = max(0.0, base_price + surcharge)
    return {
        "slotId": str(data.get("slotId") or doc_id),
        "startTime": start_str,
        "endTime": end_str,
        "durationMinutes": int(data.get("durationMinutes") or duration),
        "price": slot_price,
        "isPeakHour": is_peak,
        "isActive": bool(data.get("isActive", True)),
    }


def _load_pitch_slots(user: dict[str, Any], pitch_id: str) -> dict[str, Any]:
    db = get_db()
    pitch_ref = db.collection("pitches").document(pitch_id)
    pitch_snap = pitch_ref.get()
    if not pitch_snap.exists:
        raise HTTPException(404, "Không tìm thấy sân bóng")
    pitch = pitch_snap.to_dict() or {}
    if user.get("role") != "admin" and pitch.get("ownerId") != user["uid"]:
        raise HTTPException(403, "Bạn không có quyền xem hoặc sửa lịch sân này")

    base_price = float(pitch.get("basePrice") or 0)
    use_default = bool(pitch.get("useDefaultSlots", False))
    configured_docs = list(pitch_ref.collection("timeSlots").stream())
    if configured_docs:
        slots = [
            _serialize_slot_for_owner(doc.id, doc.to_dict() or {}, base_price)
            for doc in configured_docs
        ]
    elif use_default or int(pitch.get("bookingPolicyVersion") or 0) == 0:
        slots = [_serialize_slot_for_owner(item["slotId"], item, base_price) for item in DEFAULT_SLOTS]
    else:
        slots = []

    slots.sort(key=lambda item: item["startTime"])
    locked = _future_active_slot_bookings(db, pitch_id)
    return {
        "ok": True,
        "pitchId": pitch_id,
        "pitchName": str(pitch.get("name") or ""),
        "pitchBasePrice": base_price,
        "useDefaultSlots": use_default,
        "slots": slots,
        "lockedSlotIds": sorted(locked.keys()),
    }


def _save_pitch_slots(user: dict[str, Any], pitch_id: str, normalized_slots: list[dict[str, Any]]) -> dict[str, Any]:
    db = get_db()
    pitch_ref = db.collection("pitches").document(pitch_id)
    locked = _future_active_slot_bookings(db, pitch_id)
    new_by_id = {item["slotId"]: item for item in normalized_slots}

    for locked_id, info in locked.items():
        candidate = new_by_id.get(locked_id)
        if candidate is None or not candidate["isActive"]:
            raise HTTPException(
                409,
                f"Khung giờ {info['startTime']}-{info['endTime']} ({locked_id}) đang có đơn đặt từ ngày {info['bookingDate']}, không thể xóa hoặc tắt.",
            )
        if candidate["startTime"] != info["startTime"] or candidate["endTime"] != info["endTime"]:
            raise HTTPException(
                409,
                f"Khung giờ {info['startTime']}-{info['endTime']} ({locked_id}) đang có đơn đặt sắp tới, chỉ có thể đổi giá tiền, không thể đổi giờ.",
            )

    @firestore.transactional
    def commit(tx):
        pitch_snap = pitch_ref.get(transaction=tx)
        if not pitch_snap.exists:
            raise HTTPException(404, "Không tìm thấy sân bóng")
        pitch = pitch_snap.to_dict() or {}
        if user.get("role") != "admin" and pitch.get("ownerId") != user["uid"]:
            raise HTTPException(403, "Bạn không có quyền chỉnh sửa lịch sân này")

        existing_docs = list(tx.get(pitch_ref.collection("timeSlots").limit(500)))
        for doc in existing_docs:
            if doc.id not in new_by_id:
                tx.delete(pitch_ref.collection("timeSlots").document(doc.id))

        for item in normalized_slots:
            tx.set(
                pitch_ref.collection("timeSlots").document(item["slotId"]),
                {**item, "updatedAt": firestore.SERVER_TIMESTAMP},
            )

        tx.update(pitch_ref, {
            "useDefaultSlots": False,
            "bookingPolicyVersion": 2,
            "updatedAt": firestore.SERVER_TIMESTAMP,
        })

    commit(db.transaction())
    return {
        "ok": True,
        "pitchId": pitch_id,
        "count": len(normalized_slots),
        "slots": normalized_slots,
        "message": f"Đã lưu {len(normalized_slots)} khung giờ cho sân.",
    }


@router.get("/{pitch_id}/time-slots")
async def get_owner_pitch_time_slots(
    pitch_id: str,
    user: dict[str, Any] = Depends(owner_or_admin_user),
):
    pid = _validate_pitch_id(pitch_id)
    result = await run_in_threadpool(_load_pitch_slots, user, pid)
    return _no_store(result)


@router.put("/{pitch_id}/time-slots")
async def update_owner_pitch_time_slots(
    pitch_id: str,
    payload: UpdateTimeSlotsRequest,
    user: dict[str, Any] = Depends(owner_or_admin_user),
):
    pid = _validate_pitch_id(pitch_id)
    SECURITY_WRITE_BY_UID.check(user["uid"])
    normalized = validate_and_normalize_slots(payload.slots)
    result = await run_in_threadpool(_save_pitch_slots, user, pid, normalized)
    return _no_store(result)
