import asyncio
import threading
import unittest
from datetime import datetime, timedelta, timezone
from types import SimpleNamespace
from unittest.mock import patch

from services import payos_service
from services.payos_service import PaymentError

SETTINGS = payos_service.Settings("id", "key", "checksum", "https://x/return",
                                  "https://x/cancel", "https://x/webhook")


def session(is_paid=False):
    now = datetime.now(timezone.utc)
    return {"bookingId": "b1", "customerId": "c1", "paymentRef": "a" * 32,
            "payosOrderCode": 77, "amountVnd": 200000,
            "status": "paid" if is_paid else "pending",
            "createdAt": now, "expiresAt": now + timedelta(minutes=15)}


BOOKING = {"bookingStatus": "pending", "paymentStatus": "unpaid"}


class FakePayOS:
    created = 0

    def __init__(self, fail=False, **_):
        FakePayOS.created += 1
        self.fail = fail
        self.payment_requests = SimpleNamespace(create=self._create)
        self.closed = False

    async def _create(self, request):
        if self.fail:
            raise RuntimeError("network")
        return SimpleNamespace(order_code=request.order_code, amount=request.amount,
                               checkout_url="https://pay/x", qr_code="qr", account_name="A",
                               account_number="1", payment_link_id="link", status="PENDING")

    async def aclose(self):
        self.closed = True


class PayOSServiceTest(unittest.TestCase):
    def setUp(self):
        payos_service.reset_payos_clients()
        FakePayOS.created = 0
        self.updates = []
        self.patches = [
            patch.object(payos_service.Settings, "load", classmethod(lambda cls: SETTINGS)),
            patch.object(payos_service, "_update_session",
                         lambda ref, data: self.updates.append((ref, data, threading.current_thread()))),
        ]
        for p in self.patches:
            p.start()

    def tearDown(self):
        for p in self.patches:
            p.stop()
        payos_service.reset_payos_clients()

    def test_new_session_runs_firestore_off_the_event_loop_and_stores_link(self):
        threads = []

        def reserve(uid, booking_id):
            threads.append(threading.current_thread())
            return session(), dict(BOOKING), True

        async def run():
            loop_thread = threading.current_thread()
            with patch.object(payos_service, "_reserve_session", reserve), \
                    patch.object(payos_service, "AsyncPayOS", FakePayOS):
                result = await payos_service.create_session("c1", "b1")
            return loop_thread, result

        loop_thread, result = asyncio.run(run())
        self.assertEqual(result["status"], "pending")
        self.assertEqual(result["checkoutUrl"], "https://pay/x")
        self.assertIsNot(threads[0], loop_thread)          # transaction ở worker thread
        self.assertIsNot(self.updates[0][2], loop_thread)  # update cũng vậy
        self.assertEqual(self.updates[0][1]["paymentUrl"], "https://pay/x")

    def test_reused_session_does_not_call_payos(self):
        existing = dict(session(), paymentUrl="https://pay/old")
        with patch.object(payos_service, "_reserve_session", lambda u, b: (existing, dict(BOOKING), False)), \
                patch.object(payos_service, "AsyncPayOS", FakePayOS):
            result = asyncio.run(payos_service.create_session("c1", "b1"))
        self.assertEqual(result["paymentUrl"], "https://pay/old")
        self.assertEqual(FakePayOS.created, 0)
        self.assertEqual(self.updates, [])

    def test_payos_failure_marks_session_failed(self):
        with patch.object(payos_service, "_reserve_session", lambda u, b: (session(), dict(BOOKING), True)), \
                patch.object(payos_service, "AsyncPayOS", lambda **kw: FakePayOS(fail=True, **kw)):
            with self.assertRaises(PaymentError) as ctx:
                asyncio.run(payos_service.create_session("c1", "b1"))
        self.assertEqual(ctx.exception.status, 503)
        self.assertEqual(self.updates[0][1]["status"], "failed")

    def test_client_is_reused_within_a_loop_and_closed_on_shutdown(self):
        async def run():
            with patch.object(payos_service, "AsyncPayOS", FakePayOS):
                first = payos_service.get_payos_client(SETTINGS)
                second = payos_service.get_payos_client(SETTINGS)
                other_keys = payos_service.get_payos_client(
                    payos_service.Settings("id2", "key", "checksum", "", "", ""))
                await payos_service.close_payos_clients()
                return first, second, other_keys

        first, second, other_keys = asyncio.run(run())
        self.assertIs(first, second)
        self.assertIsNot(first, other_keys)
        self.assertEqual(FakePayOS.created, 2)
        self.assertTrue(first.closed and other_keys.closed)

    def test_each_event_loop_gets_its_own_client(self):
        async def get():
            with patch.object(payos_service, "AsyncPayOS", FakePayOS):
                return payos_service.get_payos_client(SETTINGS)

        self.assertIsNot(asyncio.run(get()), asyncio.run(get()))

    def test_webhook_settlement_runs_in_worker_thread(self):
        seen = []

        class Webhooks:
            async def verify(self, payload):
                return SimpleNamespace(order_code=77)

        fake_client = SimpleNamespace(webhooks=Webhooks())

        def settle(webhook):
            seen.append(threading.current_thread())
            return {"status": "ignored", "reason": "unknown_order"}

        async def run():
            with patch.object(payos_service, "get_payos_client", lambda c: fake_client), \
                    patch.object(payos_service, "_settle_verified_webhook", settle):
                result = await payos_service.settle_webhook({"data": {}})
            return threading.current_thread(), result

        loop_thread, result = asyncio.run(run())
        self.assertEqual(result["status"], "ignored")
        self.assertIsNot(seen[0], loop_thread)

    def test_invalid_webhook_signature_is_rejected(self):
        class Webhooks:
            async def verify(self, payload):
                raise ValueError("bad signature")

        with patch.object(payos_service, "get_payos_client", lambda c: SimpleNamespace(webhooks=Webhooks())):
            with self.assertRaises(PaymentError) as ctx:
                asyncio.run(payos_service.settle_webhook({}))
        self.assertEqual(ctx.exception.status, 400)


if __name__ == "__main__":
    unittest.main()
