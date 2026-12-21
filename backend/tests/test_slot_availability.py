import unittest
from datetime import datetime
from unittest.mock import Mock, patch
from zoneinfo import ZoneInfo

from services import firestore_service as service
from tests.test_booking_policy import Snapshot


class AvailabilityTests(unittest.TestCase):
    def setUp(self):
        db = Mock()
        self.enterContext(patch.object(service, "get_db", return_value=db))
        clock = self.enterContext(patch.object(service, "datetime"))
        clock.now.return_value = datetime(2028, 3, 1, 9, 0, tzinfo=ZoneInfo("Asia/Ho_Chi_Minh"))
        pitches, bookings = Mock(), Mock()
        db.collection.side_effect = {"pitches": pitches, "bookings": bookings}.__getitem__
        pitch = pitches.document.return_value
        self.pitch = dict(status="available", bookingPolicyVersion=2, useDefaultSlots=True)
        pitch.get.return_value.to_dict.return_value = self.pitch
        self.schedule, availability = Mock(), Mock()
        pitch.collection.side_effect = {"timeSlots": self.schedule, "availability": availability}.__getitem__
        self.locks = {}
        availability.document.return_value.get.return_value.to_dict.return_value = {"slots": self.locks}
        self.existing = []
        bookings.where.return_value.where.return_value.stream.return_value = self.existing
        self.slot = dict(isActive=True, startTime="09:00", endTime="10:00")
        self.schedule.stream.return_value = [Snapshot("slots/a", self.slot)]

    def slots(self, day="2028-03-02"):
        return service.get_slots("p", day)

    def test_slot_closes_at_exact_start_time_in_vietnam(self):
        for day, expected in (("2028-02-29", False), ("2028-03-01", False), ("2028-03-02", True)):
            with self.subTest(day=day):
                self.assertEqual(expected, self.slots(day)[0]["available"])

    def test_unavailable_or_unmigrated_pitch(self):
        for change in (dict(status="closed"), dict(bookingPolicyVersion=1)):
            with self.subTest(change=change), patch.dict(self.pitch, change):
                self.assertFalse(self.slots()[0]["available"])

    def test_disabled_or_invalid_schedule_cannot_reactivate_defaults(self):
        for change in (dict(isActive=False), dict(endTime="09:29"), dict(endTime="13:01")):
            with self.subTest(change=change), patch.dict(self.slot, change):
                self.assertEqual([], self.slots())

    def test_empty_schedule_requires_opt_in_for_defaults(self):
        self.schedule.stream.return_value = []
        self.assertEqual("slot_1", self.slots()[0]["slotId"])
        self.pitch["useDefaultSlots"] = False
        self.assertEqual([], self.slots())

    def test_lock_status_controls_availability(self):
        for status in ("pending", "booked", "reserved", "unknown", "available"):
            with self.subTest(status=status):
                self.locks["a"] = dict(status=status)
                self.assertEqual(status == "available", self.slots()[0]["available"])

    def test_live_booking_blocks_by_id_or_original_start_time(self):
        for match in (dict(slotId="a"), dict(slotId="legacy", startTime="09:00")):
            for status in ("pending", "approved", "cancelled", "rejected"):
                with self.subTest(match=match, status=status):
                    self.existing[:] = [Snapshot("bookings/b", dict(match, bookingStatus=status))]
                    self.assertEqual(status in ("cancelled", "rejected"), self.slots()[0]["available"])

    def test_custom_schedule_sorted_with_explicit_zero_price(self):
        early = dict(self.slot, startTime="08:00", endTime="09:00", price=0)
        self.schedule.stream.return_value.append(Snapshot("slots/b", early))
        slots = self.slots()
        self.assertEqual(["b", "a"], [s["slotId"] for s in slots])
        self.assertEqual(0, slots[0]["price"])
