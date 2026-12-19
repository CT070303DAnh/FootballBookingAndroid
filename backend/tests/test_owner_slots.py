import unittest
from types import SimpleNamespace
from unittest.mock import patch

from fastapi.testclient import TestClient

import main
from api import owner_slots
from services import rate_limit
from services.firestore_service import create_booking_transactionally


class _FakeSnap:
    def __init__(self, doc_id: str, data: dict | None):
        self.id = doc_id
        self.exists = data is not None
        self._data = data

    def to_dict(self):
        return dict(self._data) if self._data is not None else None


class _FakeQuery:
    def __init__(self, docs: list[_FakeSnap]):
        self._docs = docs

    def where(self, **_kw):
        return self

    def limit(self, _n: int):
        return self

    def stream(self):
        return iter(self._docs)


class _FakeTx:
    def __init__(self):
        self._max_attempts = 1
        self._read_only = False
        self._id = b"fake-tx"

    def _begin(self, retry_id=None): pass
    def _rollback(self): pass
    def _commit(self): return []
    def _clean_up(self): pass

    def get(self, target):
        if isinstance(target, _FakeSubCol):
            raise ValueError("CollectionReference is not a Query; call .limit() before tx.get()")
        if isinstance(target, _FakeQuery):
            return list(target.stream())
        return target.get()

    def set(self, ref, data, merge=False):
        ref.set(data, merge=merge)

    def update(self, ref, data):
        ref.update(data)

    def delete(self, ref):
        ref.delete()


class _FakeSubDocRef:
    def __init__(self, bucket: dict[str, dict], doc_id: str):
        self._bucket = bucket
        self.id = doc_id

    def get(self, transaction=None):
        return _FakeSnap(self.id, self._bucket.get(self.id))

    def set(self, data: dict, merge: bool = False):
        if merge and self.id in self._bucket:
            self._bucket[self.id].update(data)
        else:
            self._bucket[self.id] = dict(data)

    def delete(self):
        self._bucket.pop(self.id, None)


class _FakeSubCol:
    def __init__(self, bucket: dict[str, dict]):
        self._bucket = bucket

    def document(self, doc_id: str):
        return _FakeSubDocRef(self._bucket, doc_id)

    def limit(self, n: int):
        return _FakeQuery(self.stream()[:n])

    def stream(self):
        return [_FakeSnap(k, v) for k, v in self._bucket.items()]


class _FakePitchDocRef:
    def __init__(self, db, pitch_id: str):
        self._db = db
        self.id = pitch_id

    def get(self, transaction=None):
        return _FakeSnap(self.id, self._db.pitches.get(self.id))

    def update(self, data: dict):
        self._db.pitches[self.id].update(data)

    def collection(self, name: str):
        if name == "timeSlots":
            bucket = self._db.time_slots.setdefault(self.id, {})
            return _FakeSubCol(bucket)
        raise KeyError(name)


class _FakeDb:
    def __init__(self):
        self.pitches = {
            "p1": {
                "pitchId": "p1",
                "name": "Sân 1",
                "ownerId": "owner_1",
                "basePrice": 200000,
                "status": "available",
                "bookingPolicyVersion": 0,
                "useDefaultSlots": True,
            }
        }
        self.time_slots = {"p1": {}}
        self.bookings = {}

    def collection(self, name: str):
        db = self
        if name == "pitches":
            class _Pitches:
                def document(self, pitch_id: str):
                    return _FakePitchDocRef(db, pitch_id)
            return _Pitches()
        if name == "bookings":
            return _FakeQuery([_FakeSnap(k, v) for k, v in db.bookings.items()])
        raise KeyError(name)

    def transaction(self):
        return _FakeTx()


class OwnerSlotsApiTest(unittest.TestCase):
    def setUp(self):
        rate_limit.reset_all()
        self.db = _FakeDb()
        self.client = TestClient(main.app)
        self.owner_profile = {"uid": "owner_1", "role": "owner", "status": "active"}

    def tearDown(self):
        rate_limit.reset_all()

    def test_owner_can_customize_duration_hours_and_per_slot_price(self):
        with patch.object(owner_slots, "get_db", lambda: self.db), \
                patch.object(owner_slots, "get_user", lambda uid: self.owner_profile), \
                patch.object(owner_slots, "verify_firebase_token", lambda tok, check_revoked=False: {"uid": "owner_1"}), \
                patch.object(owner_slots.firestore, "transactional", side_effect=lambda fn: fn):

            r_get = self.client.get(
                "/owner/pitches/p1/time-slots",
                headers={"Authorization": "Bearer ok-token"},
            )
            self.assertEqual(r_get.status_code, 200)
            self.assertEqual(len(r_get.json()["slots"]), 9)

            payload = {
                "slots": [
                    {
                        "slotId": "custom_1",
                        "startTime": "06:00",
                        "endTime": "07:00",  # 60 minutes
                        "price": 150000,     # cheaper than basePrice=200000
                        "isPeakHour": False,
                        "isActive": True,
                    },
                    {
                        "slotId": "custom_2",
                        "startTime": "18:00",
                        "endTime": "20:00",  # 120 minutes
                        "price": 420000,
                        "isPeakHour": True,
                        "isActive": True,
                    },
                ]
            }
            r_put = self.client.put(
                "/owner/pitches/p1/time-slots",
                headers={"Authorization": "Bearer ok-token"},
                json=payload,
            )
            self.assertEqual(r_put.status_code, 200)
            self.assertEqual(r_put.json()["count"], 2)
            self.assertFalse(self.db.pitches["p1"]["useDefaultSlots"])
            self.assertEqual(self.db.pitches["p1"]["bookingPolicyVersion"], 2)
            self.assertEqual(self.db.time_slots["p1"]["custom_1"]["durationMinutes"], 60)
            self.assertEqual(self.db.time_slots["p1"]["custom_1"]["price"], 150000)
            self.assertEqual(self.db.time_slots["p1"]["custom_2"]["durationMinutes"], 120)
            self.assertEqual(self.db.time_slots["p1"]["custom_2"]["price"], 420000)

    def test_rejects_overlapping_slots_and_invalid_duration(self):
        with patch.object(owner_slots, "get_db", lambda: self.db), \
                patch.object(owner_slots, "get_user", lambda uid: self.owner_profile), \
                patch.object(owner_slots, "verify_firebase_token", lambda tok, check_revoked=False: {"uid": "owner_1"}):

            r_overlap = self.client.put(
                "/owner/pitches/p1/time-slots",
                headers={"Authorization": "Bearer ok-token"},
                json={
                    "slots": [
                        {"slotId": "s1", "startTime": "17:00", "endTime": "18:30", "price": 250000, "isPeakHour": False, "isActive": True},
                        {"slotId": "s2", "startTime": "18:00", "endTime": "19:30", "price": 300000, "isPeakHour": True, "isActive": True},
                    ]
                },
            )
            self.assertEqual(r_overlap.status_code, 400)

            r_short = self.client.put(
                "/owner/pitches/p1/time-slots",
                headers={"Authorization": "Bearer ok-token"},
                json={
                    "slots": [
                        {"slotId": "s1", "startTime": "17:00", "endTime": "17:15", "price": 100000, "isPeakHour": False, "isActive": True},
                    ]
                },
            )
            self.assertEqual(r_short.status_code, 400)

    def test_blocks_time_change_or_delete_when_future_booking_exists_but_allows_price_update(self):
        self.db.bookings["b1"] = {
            "pitchId": "p1",
            "slotId": "s1",
            "bookingDate": "2099-01-01",
            "startTime": "06:00",
            "endTime": "07:00",
            "bookingStatus": "approved",
        }
        with patch.object(owner_slots, "get_db", lambda: self.db), \
                patch.object(owner_slots, "get_user", lambda uid: self.owner_profile), \
                patch.object(owner_slots, "verify_firebase_token", lambda tok, check_revoked=False: {"uid": "owner_1"}), \
                patch.object(owner_slots.firestore, "transactional", side_effect=lambda fn: fn):

            r_change_time = self.client.put(
                "/owner/pitches/p1/time-slots",
                headers={"Authorization": "Bearer ok-token"},
                json={
                    "slots": [
                        {"slotId": "s1", "startTime": "06:30", "endTime": "07:30", "price": 180000, "isPeakHour": False, "isActive": True},
                    ]
                },
            )
            self.assertEqual(r_change_time.status_code, 409)

            r_change_price = self.client.put(
                "/owner/pitches/p1/time-slots",
                headers={"Authorization": "Bearer ok-token"},
                json={
                    "slots": [
                        {"slotId": "s1", "startTime": "06:00", "endTime": "07:00", "price": 220000, "isPeakHour": False, "isActive": True},
                    ]
                },
            )
            self.assertEqual(r_change_price.status_code, 200)
            self.assertEqual(self.db.time_slots["p1"]["s1"]["price"], 220000)

    def test_non_owner_rejected_with_403(self):
        other_owner = {"uid": "owner_other", "role": "owner", "status": "active"}
        with patch.object(owner_slots, "get_db", lambda: self.db), \
                patch.object(owner_slots, "get_user", lambda uid: other_owner), \
                patch.object(owner_slots, "verify_firebase_token", lambda tok, check_revoked=False: {"uid": "owner_other"}):

            r = self.client.put(
                "/owner/pitches/p1/time-slots",
                headers={"Authorization": "Bearer ok-token"},
                json={
                    "slots": [
                        {"slotId": "s1", "startTime": "06:00", "endTime": "07:00", "price": 150000, "isPeakHour": False, "isActive": True},
                    ]
                },
            )
            self.assertEqual(r.status_code, 403)

    def test_supports_24h_full_day_with_2400_end_and_48_slots(self):
        from services.firestore_service import parse_booking_end_datetime
        from zoneinfo import ZoneInfo

        slots_48 = [
            {
                "slotId": f"s_{i}",
                "startTime": f"{(i * 30) // 60:02d}:{(i * 30) % 60:02d}",
                "endTime": "24:00" if i == 47 else f"{((i + 1) * 30) // 60:02d}:{((i + 1) * 30) % 60:02d}",
                "price": 120000,
                "isPeakHour": False,
                "isActive": True,
            }
            for i in range(48)
        ]
        with patch.object(owner_slots, "get_db", lambda: self.db), \
                patch.object(owner_slots, "get_user", lambda uid: self.owner_profile), \
                patch.object(owner_slots, "verify_firebase_token", lambda tok, check_revoked=False: {"uid": "owner_1"}), \
                patch.object(owner_slots.firestore, "transactional", side_effect=lambda fn: fn):
            r = self.client.put(
                "/owner/pitches/p1/time-slots",
                headers={"Authorization": "Bearer ok-token"},
                json={"slots": slots_48},
            )
            self.assertEqual(r.status_code, 200)
            self.assertEqual(r.json()["count"], 48)
            self.assertEqual(self.db.time_slots["p1"]["s_47"]["endTime"], "24:00")
            self.assertEqual(self.db.time_slots["p1"]["s_47"]["durationMinutes"], 30)

        end_dt = parse_booking_end_datetime("2026-12-19", "24:00", ZoneInfo("Asia/Ho_Chi_Minh"))
        self.assertEqual(end_dt.strftime("%Y-%m-%d %H:%M"), "2026-12-20 00:00")


class CustomSlotBookingTransactionTest(unittest.TestCase):
    def test_create_booking_accepts_custom_duration_and_custom_slot_price(self):
        from tests.test_booking_policy import FakeDb

        db = FakeDb()
        db.docs["pitches/p"]["useDefaultSlots"] = False
        db.docs["pitches/p/timeSlots/custom_60"] = {
            "slotId": "custom_60",
            "startTime": "08:00",
            "endTime": "09:00",
            "price": 165000,
            "isPeakHour": False,
            "isActive": True,
        }
        pending = {
            "pitchId": "p",
            "slotId": "custom_60",
            "date": "2099-01-01",
            "startTime": "08:00",
            "endTime": "09:00",
            "services": [],
            "totalAmount": 165000,
        }
        with patch("services.firestore_service.get_db", return_value=db), \
                patch("services.firestore_service.firestore.transactional", side_effect=lambda f: f):
            created = create_booking_transactionally("customer", pending)
        self.assertEqual(created["basePrice"], 165000.0)
        self.assertEqual(created["surcharge"], 0.0)
        self.assertEqual(created["totalAmount"], 165000.0)


if __name__ == "__main__":
    unittest.main()
