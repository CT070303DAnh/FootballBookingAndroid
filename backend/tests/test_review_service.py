import unittest
from datetime import datetime
from unittest.mock import Mock, call, patch

from firebase_admin import firestore
from services import review_service as reviews


class ReviewTests(unittest.TestCase):
    def setUp(self):
        db = Mock()
        self.enterContext(patch.object(reviews, "get_db", return_value=db))
        self.enterContext(patch.object(firestore, "transactional", lambda fn: fn))
        clock = self.enterContext(patch.object(reviews, "datetime"))
        clock.now.return_value = datetime(2028, 3, 1, tzinfo=reviews.VIETNAM_TZ)
        self.tx = db.transaction.return_value
        collections = {key: Mock() for key in ("bookings", "reviews", "pitches")}
        db.collection.side_effect = collections.__getitem__
        self.query = collections["reviews"].where.return_value.limit.return_value
        self.query.stream.return_value = []
        self.booking, self.review, self.pitch = [
            collection.document.return_value for collection in collections.values()
        ]
        for name, key in (("bookings", "b"), ("reviews", "b"), ("pitches", "p")):
            document = collections[name].document
            document.side_effect = {key: document.return_value}.__getitem__
        self.data = dict(customerId="u", bookingStatus="approved", paymentStatus="paid",
                         bookingDate="2028-02-29", endTime="24:00", pitchId="p")
        self.booking.get.return_value.exists = True
        self.booking.get.return_value.to_dict.return_value = self.data
        self.review.get.return_value.exists = False
        self.pitch.get.return_value.exists = True
        self.pitch.get.return_value.to_dict.return_value = {}

    def reject(self, status, **changes):
        args = dict(uid="u", booking_id="b", rating=5, comment="OK")
        with self.assertRaises(reviews.ReviewError) as error:
            reviews.create_review(**(args | changes))
        self.assertEqual(status, error.exception.status)
        self.tx.set.assert_not_called()
        self.tx.update.assert_not_called()

    def test_invalid_inputs_stop_before_database(self):
        for change in ({"booking_id": ""}, {"booking_id": "x" * 129},
                       {"rating": 0}, {"rating": 5.01}, {"rating": float("nan")},
                       {"comment": "a" * 1001}):
            with self.subTest(change=change):
                self.reject(400, **change)
        reviews.get_db.assert_not_called()

    def test_missing_booking(self):
        self.booking.get.return_value.exists = False
        self.reject(404)

    def test_wrong_customer(self):
        self.reject(403, uid="other")

    def test_ineligible_booking(self):
        for change in ({"bookingStatus": "pending"}, {"bookingStatus": "cancelled"},
                       {"paymentStatus": "unpaid"}, {"pitchId": None},
                       {"endTime": None}, {"endTime": "25:00"},
                       {"bookingDate": "2028-03-01", "endTime": "00:01"}):
            with self.subTest(change=change), patch.dict(self.data, change):
                self.reject(400)

    def test_missing_pitch(self):
        self.pitch.get.return_value.exists = False
        self.reject(404)

    def test_legacy_duplicate(self):
        self.query.stream.return_value = [Mock()]
        self.reject(409)
        self.booking.get.assert_not_called()

    def test_duplicate_detected_inside_transaction(self):
        self.review.get.return_value.exists = True
        self.reject(409)
        self.review.get.assert_called_once_with(transaction=self.tx)

    def test_first_review_at_exact_midnight_finishes_match(self):
        result = reviews.create_review("u", "b", 1, "  Sân đẹp  ")
        self.assertEqual(dict(reviewId="b", pitchId="p", rating=1, totalReviews=1), result)
        self.tx.set.assert_called_once_with(self.review, dict(
            reviewId="b", bookingId="b", customerId="u", customerName="Người dùng",
            customerAvatar="", pitchId="p", rating=1, comment="Sân đẹp",
            imageUrls=[], createdAt=firestore.SERVER_TIMESTAMP))
        self.tx.update.assert_has_calls([
            call(self.booking, dict(matchStatus="finished", updatedAt=firestore.SERVER_TIMESTAMP)),
            call(self.pitch, dict(rating=1, totalReviews=1, updatedAt=firestore.SERVER_TIMESTAMP)),
        ], any_order=True)

    def test_weighted_average_without_refinishing_match(self):
        self.data["matchStatus"] = "finished"
        self.pitch.get.return_value.to_dict.return_value = dict(rating=3, totalReviews=3)
        result = reviews.create_review("u", "b", 5, "a" * 1000)
        self.assertEqual(3.5, result["rating"])
        self.tx.update.assert_called_once_with(
            self.pitch, dict(rating=3.5, totalReviews=4, updatedAt=firestore.SERVER_TIMESTAMP))

    def test_review_at_end_of_year_rolls_over_to_next_day(self):
        self.data.update(bookingDate="2027-12-31", endTime="24:00")
        self.assertEqual(datetime(2028, 1, 1, tzinfo=reviews.VIETNAM_TZ),
                         reviews._booking_end_time(self.data))

    def test_invalid_leap_day_cannot_be_reviewed(self):
        self.data.update(bookingDate="2027-02-29")
        self.reject(400)

    def test_negative_historical_count_starts_new_average(self):
        self.pitch.get.return_value.to_dict.return_value = dict(rating=4, totalReviews=-2)
        result = reviews.create_review("u", "b", 2, "OK")
        self.assertEqual((2, 1), (result["rating"], result["totalReviews"]))
