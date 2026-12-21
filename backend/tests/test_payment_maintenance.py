import unittest
from datetime import datetime, timedelta, timezone
from unittest.mock import Mock, call, patch

from firebase_admin import firestore
from services import payment_maintenance as maintenance


class PaymentExpiryTests(unittest.TestCase):
    def setUp(self):
        self.now = datetime(2028, 3, 1, 2, tzinfo=timezone.utc)
        self.data = dict(paymentMethod="payos", bookingStatus="pending", paymentStatus="unpaid",
                         createdAt=self.now - timedelta(minutes=15), bookingDate="2028-03-01",
                         startTime="10:00", pitchId="p", slotId="s")
        db = Mock()
        self.enterContext(patch.object(maintenance, "get_db", return_value=db))
        self.enterContext(patch.object(firestore, "transactional", lambda fn: fn))
        self.tx = db.transaction.return_value
        self.booking, self.session, self.day = Mock(), Mock(), Mock()
        def collection(key, ref):
            return Mock(document=Mock(side_effect={key: ref}.__getitem__))

        pitch = Mock()
        pitch.collection.side_effect = {"availability": collection("2028-03-01", self.day)}.__getitem__
        db.collection.side_effect = {
            "bookings": collection("b", self.booking),
            "pitches": collection("p", pitch),
            "payment_sessions": collection("id", self.session),
        }.__getitem__
        self.booking.get.return_value.to_dict.return_value = self.data
        self.other = dict(bookingId="different", status="booked")
        self.lock = dict(bookingId="b", status="pending")
        self.day.get.return_value.to_dict.return_value = {"slots": {"s": self.lock, "t": self.other}}

    def assert_retained(self, now=None):
        self.assertFalse(maintenance.expire_online_booking("b", now or self.now))
        self.tx.update.assert_not_called()

    def test_deadline_capped_at_local_kickoff(self):
        self.data["startTime"] = "08:55"
        self.assertEqual(self.now - timedelta(minutes=5), maintenance.online_deadline(self.data))

    def test_one_second_before_expiry(self):
        self.assert_retained(self.now - timedelta(seconds=1))

    def test_ineligible_or_incomplete_bookings_are_untouched(self):
        for change in ({"paymentMethod": "cash"}, {"paymentStatus": "paid"},
                       {"bookingStatus": "cancelled"}, {"bookingStatus": "rejected"},
                       {"createdAt": None}, {"bookingDate": "invalid"}, {"startTime": None}):
            with self.subTest(change=change), patch.dict(self.data, change):
                self.assert_retained()

    def test_missing_booking(self):
        self.booking.get.return_value.to_dict.return_value = None
        self.assert_retained()

    def test_session_must_belong_to_booking_be_unpaid_and_expired(self):
        self.data["paymentSessionId"] = "id"
        for session in (None, dict(bookingId="other"), dict(bookingId="b", status="paid"),
                        dict(bookingId="b", status="pending", expiresAt=self.now + timedelta(seconds=1))):
            with self.subTest(session=session):
                self.session.get.return_value.to_dict.return_value = session
                self.assert_retained()

    def test_reassigned_or_unlocked_slot_is_never_released(self):
        for lock in ({}, self.other, dict(bookingId="b", status="available"),
                     dict(bookingId="b", status="reserved")):
            with self.subTest(lock=lock), patch.dict(self.lock, lock, clear=True):
                self.assert_retained()

    def assert_release(self, with_session):
        self.assertTrue(maintenance.expire_online_booking("b", self.now))
        expected = [
            call(self.day, {"slots": {"s": {"status": "available", "bookingId": None},
                                      "t": {"bookingId": "different", "status": "booked"}},
                            "lastSlotId": "s"}),
            call(self.booking, dict(bookingStatus="cancelled", expiryReason="online_payment_timeout",
                                    updatedAt=firestore.SERVER_TIMESTAMP)),
        ]
        if with_session:
            expected.append(call(self.session, dict(holdReleasedAt=firestore.SERVER_TIMESTAMP)))
        self.assertCountEqual(expected, self.tx.update.call_args_list)

    def test_exact_deadline_releases_only_matching_slot(self):
        self.assert_release(False)

    def test_approved_unpaid_booking_releases_expired_session(self):
        self.data.update(paymentSessionId="id", bookingStatus="approved")
        self.lock["status"] = "booked"
        self.session.get.return_value.to_dict.return_value = dict(
            bookingId="b", status="pending", expiresAt=self.now)
        self.assert_release(True)

    def test_expired_booking_is_not_cancelled_twice(self):
        self.assert_release(False)
        self.data.update(bookingStatus="cancelled")
        self.tx.reset_mock()
        self.assert_retained()

    def test_kickoff_caps_hold_across_vietnam_midnight(self):
        self.data.update(createdAt=datetime(2028, 2, 29, 16, 55, tzinfo=timezone.utc),
                         startTime="00:00")
        self.assertEqual(datetime(2028, 2, 29, 17, tzinfo=timezone.utc),
                         maintenance.online_deadline(self.data))

    def test_missing_session_expiry_does_not_abort_cleanup(self):
        self.data["paymentSessionId"] = "id"
        self.session.get.return_value.to_dict.return_value = dict(bookingId="b", status="pending")
        self.assert_retained()

    def test_invalid_session_expiry_never_releases_a_hold(self):
        self.data["paymentSessionId"] = "id"
        for expiry in (None, "2028-03-01", 0, self.now.replace(tzinfo=None)):
            with self.subTest(expiry=expiry):
                self.session.get.return_value.to_dict.return_value = dict(
                    bookingId="b", status="pending", expiresAt=expiry)
                self.assert_retained()
