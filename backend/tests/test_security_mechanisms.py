"""Unit tests for Chapter 3 security mechanisms (3.1 JWT, 3.2 AES-256-GCM, 3.3 OTP/TOTP, 3.4 Argon2id)."""
import base64
import json
import os
import secrets
import unittest
from unittest.mock import patch

from services import aes_crypto, jwt_service, otp_service, password_hash


class AesGcmCryptoTest(unittest.TestCase):
    def setUp(self):
        self.key = secrets.token_bytes(32)

    def test_encrypt_decrypt_roundtrip_and_unique_nonces(self):
        aad = "users_security:uid_1:bankAccount"
        ct1 = aes_crypto.encrypt_field("0912345678", aad=aad, key=self.key)
        ct2 = aes_crypto.encrypt_field("0912345678", aad=aad, key=self.key)
        self.assertTrue(ct1.startswith("v1:"))
        self.assertNotEqual(ct1, ct2)  # Fresh random 96-bit nonce each call
        self.assertEqual(aes_crypto.decrypt_field(ct1, aad=aad, key=self.key), "0912345678")
        self.assertEqual(aes_crypto.decrypt_field(ct2, aad=aad, key=self.key), "0912345678")

    def test_aad_mismatch_defeats_ciphertext_swapping(self):
        ct = aes_crypto.encrypt_field("SECRET_TOTP", aad="users_security:victim:totpSecret", key=self.key)
        with self.assertRaises(aes_crypto.DecryptionError):
            aes_crypto.decrypt_field(ct, aad="users_security:attacker:totpSecret", key=self.key)

    def test_ciphertext_tampering_rejected_by_gcm_tag(self):
        aad = "users_security:uid_1:bankAccount"
        ct = aes_crypto.encrypt_field("0912345678", aad=aad, key=self.key)
        raw = bytearray(base64.urlsafe_b64decode(ct[3:] + "==="))
        raw[-1] ^= 0x01  # Flip 1 bit in GCM tag
        tampered = "v1:" + base64.urlsafe_b64encode(bytes(raw)).rstrip(b"=").decode("ascii")
        with self.assertRaises(aes_crypto.DecryptionError):
            aes_crypto.decrypt_field(tampered, aad=aad, key=self.key)

    def test_production_requires_explicit_master_key(self):
        aes_crypto.clear_key_cache()
        with patch.dict(os.environ, {"APP_ENV": "production", "APP_AES_MASTER_KEY": ""}, clear=False):
            with self.assertRaises(aes_crypto.CryptoConfigError):
                aes_crypto.get_key("pii")
        aes_crypto.clear_key_cache()

    def test_mask_sensitive(self):
        self.assertEqual(aes_crypto.mask_sensitive("0912345678"), "******5678")
        self.assertEqual(aes_crypto.mask_sensitive("1234"), "****")


class JwtServiceTest(unittest.TestCase):
    def setUp(self):
        self.secret = secrets.token_bytes(32)

    def test_issue_and_verify_step_up_jwt(self):
        token, claims = jwt_service.issue_action_jwt(
            subject="owner_1", purpose="cash_confirm", ttl_seconds=300, secret=self.secret, now=1_700_000_000
        )
        verified = jwt_service.verify_action_jwt(
            token, expected_purpose="cash_confirm", expected_subject="owner_1",
            secret=self.secret, now=1_700_000_100
        )
        self.assertEqual(verified["jti"], claims["jti"])
        self.assertEqual(verified["sub"], "owner_1")

    def test_rejects_alg_none_attack(self):
        header = base64.urlsafe_b64encode(json.dumps({"alg": "none", "typ": "JWT"}).encode()).rstrip(b"=").decode()
        payload = base64.urlsafe_b64encode(json.dumps({
            "iss": jwt_service.JWT_ISSUER,
            "aud": jwt_service.JWT_AUDIENCE,
            "sub": "owner_1",
            "purpose": "cash_confirm",
            "iat": 1_700_000_000,
            "nbf": 1_700_000_000,
            "exp": 1_700_000_300,
            "jti": "a" * 32,
        }).encode()).rstrip(b"=").decode()
        forged = f"{header}.{payload}."
        with self.assertRaises(jwt_service.JwtError):
            jwt_service.verify_action_jwt(forged, expected_purpose="cash_confirm", secret=self.secret, now=1_700_000_050)

    def test_rejects_expired_and_wrong_purpose(self):
        token, _ = jwt_service.issue_action_jwt(
            subject="u1", purpose="password_reset", ttl_seconds=60, secret=self.secret, now=1_700_000_000
        )
        with self.assertRaises(jwt_service.JwtError):
            jwt_service.verify_action_jwt(token, expected_purpose="cash_confirm", secret=self.secret, now=1_700_000_010)
        with self.assertRaises(jwt_service.JwtError):
            jwt_service.verify_action_jwt(token, expected_purpose="password_reset", secret=self.secret, now=1_700_000_120)


class OtpAndTotpTest(unittest.TestCase):
    def test_email_otp_hmac_binding_and_verification(self):
        pepper = secrets.token_bytes(32)
        code = otp_service.generate_numeric_otp()
        self.assertEqual(len(code), 6)
        self.assertTrue(code.isdigit())

        digest = otp_service.hash_otp("chg_1", "User@Test.com", "password_reset", code, pepper=pepper)
        self.assertNotIn(code, digest)
        self.assertTrue(otp_service.verify_otp_hash("chg_1", "user@test.com", "password_reset", code, digest, pepper=pepper))
        # Context swap must fail
        self.assertFalse(otp_service.verify_otp_hash("chg_2", "user@test.com", "password_reset", code, digest, pepper=pepper))
        self.assertFalse(otp_service.verify_otp_hash("chg_1", "other@test.com", "password_reset", code, digest, pepper=pepper))

    def test_totp_rfc6238_and_anti_replay(self):
        # RFC 4226 / RFC 6238 test secret ("12345678901234567890" -> Base32 GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ)
        rfc_secret = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ"
        # RFC 6238 Appendix B: T=59s (step=1) for SHA-1 8-digit = 94287082 -> 6-digit = 287082
        code_59, step_59 = otp_service.totp_now(rfc_secret, timestamp=59)
        self.assertEqual(step_59, 1)
        self.assertEqual(code_59, "287082")

        ok, matched = otp_service.verify_totp(rfc_secret, code_59, last_used_step=None, timestamp=59)
        self.assertTrue(ok)
        self.assertEqual(matched, 1)

        # Anti-replay: reusing the exact same step must be rejected
        ok_replay, _ = otp_service.verify_totp(rfc_secret, code_59, last_used_step=1, timestamp=65)
        self.assertFalse(ok_replay)

        # Next 30s window succeeds
        code_next, step_next = otp_service.totp_now(rfc_secret, timestamp=90)
        ok_next, matched_next = otp_service.verify_totp(rfc_secret, code_next, last_used_step=1, timestamp=90)
        self.assertTrue(ok_next)
        self.assertEqual(matched_next, step_next)

    def test_otpauth_uri_format(self):
        uri = otp_service.build_otpauth_uri("JBSWY3DPEHPK3PXP", "owner@test.com")
        self.assertTrue(uri.startswith("otpauth://totp/FootballBooking%3Aowner%40test.com?secret=JBSWY3DPEHPK3PXP"))


class Argon2idPasswordHashTest(unittest.TestCase):
    def test_argon2id_hash_and_verify_unique_salt(self):
        params = password_hash.Argon2Params(memory_cost=19456, iterations=2, lanes=1)
        h1 = password_hash.hash_secret("839204", params=params)
        h2 = password_hash.hash_secret("839204", params=params)
        self.assertTrue(h1.startswith("$argon2id$v=19$m=19456,t=2,p=1$"))
        self.assertNotEqual(h1, h2)  # Unique random 16B salt
        self.assertTrue(password_hash.verify_secret("839204", h1))
        self.assertFalse(password_hash.verify_secret("839205", h1))
        self.assertFalse(password_hash.verify_secret("839204", "$sha256$invalid"))

    def test_pin_and_password_policy(self):
        self.assertIsNotNone(password_hash.validate_pin("123456"))
        self.assertIsNotNone(password_hash.validate_pin("111111"))
        self.assertIsNotNone(password_hash.validate_pin("12345"))
        self.assertIsNone(password_hash.validate_pin("482917"))

        self.assertIsNotNone(password_hash.validate_password_strength("short1A"))
        self.assertIsNotNone(password_hash.validate_password_strength("alllowercase1"))
        self.assertIsNone(password_hash.validate_password_strength("StrongPass123"))


class _FakeSnap:
    def __init__(self, doc_id, data):
        self.id = doc_id
        self._data = None if data is None else dict(data)
        self.exists = data is not None

    def to_dict(self):
        return None if self._data is None else dict(self._data)


class _FakeDocRef:
    def __init__(self, store, col, doc_id):
        self._store = store
        self._col = col
        self.id = doc_id

    def get(self, transaction=None):
        return _FakeSnap(self.id, self._store.setdefault(self._col, {}).get(self.id))

    def set(self, data, merge=False):
        col = self._store.setdefault(self._col, {})
        if merge and self.id in col:
            merged = dict(col[self.id])
            for k, v in data.items():
                if getattr(v, "__class__", None).__name__ == "Sentinel":
                    merged.pop(k, None)
                else:
                    merged[k] = v
            col[self.id] = merged
        else:
            col[self.id] = dict(data)

    def create(self, data):
        col = self._store.setdefault(self._col, {})
        if self.id in col:
            raise ValueError("already exists")
        col[self.id] = dict(data)

    def update(self, data):
        col = self._store.setdefault(self._col, {})
        if self.id not in col:
            raise ValueError("missing")
        col[self.id].update(data)


class _FakeTx:
    def __init__(self):
        self._max_attempts = 1
        self._read_only = False
        self._id = b"fake-tx"

    def _begin(self, retry_id=None): pass
    def _rollback(self): pass
    def _commit(self): return []
    def _clean_up(self): pass

    def set(self, ref, data, merge=False): ref.set(data, merge=merge)
    def create(self, ref, data): ref.create(data)
    def update(self, ref, data): ref.update(data)


class _FakeDb:
    def __init__(self):
        self.store = {}

    def collection(self, name):
        db = self

        class _Col:
            def document(self, doc_id):
                return _FakeDocRef(db.store, name, doc_id)

        return _Col()

    def transaction(self):
        return _FakeTx()


class SecurityEndpointsIntegrationTest(unittest.TestCase):
    def setUp(self):
        from fastapi.testclient import TestClient
        import main
        from services import rate_limit

        rate_limit.reset_all()
        self.fake_db = _FakeDb()
        self.client = TestClient(main.app)

    def tearDown(self):
        from services import rate_limit
        rate_limit.reset_all()

    def test_forgot_password_otp_to_jwt_reset_and_replay_blocked(self):
        from api import security as sec_api
        from types import SimpleNamespace

        updated = []
        revoked = []

        with patch.object(sec_api, "get_db", lambda: self.fake_db), \
                patch.object(sec_api.auth, "get_user_by_email", lambda email: SimpleNamespace(uid="u_1", disabled=False)), \
                patch.object(sec_api.auth, "update_user", lambda uid, **kw: updated.append((uid, kw))), \
                patch.object(sec_api.auth, "revoke_refresh_tokens", lambda uid: revoked.append(uid)), \
                patch.dict(
                    os.environ,
                    {
                        "APP_ENV": "development",
                        "OTP_DEV_ECHO": "true",
                        "SMTP_HOST": "",
                        "RECAPTCHA_ENABLED": "false",
                    },
                    clear=False,
                ):

            # 1. Request OTP
            r1 = self.client.post("/security/otp/password-reset/request", json={"email": "user@test.com"})
            self.assertEqual(r1.status_code, 200)
            body1 = r1.json()
            challenge_id = body1["challengeId"]
            dev_otp = body1["devOtp"]
            # Ensure plaintext OTP is NOT stored in Firestore
            stored = self.fake_db.store["otp_challenges"][challenge_id]
            self.assertNotIn("otp", stored)
            self.assertNotEqual(stored["otpHash"], dev_otp)

            # 2. Verify OTP -> get short-lived HS256 Reset JWT
            r2 = self.client.post("/security/otp/password-reset/verify", json={
                "challengeId": challenge_id, "email": "user@test.com", "otp": dev_otp
            })
            self.assertEqual(r2.status_code, 200)
            reset_token = r2.json()["resetToken"]

            # 3. Replaying same OTP must fail
            r2_replay = self.client.post("/security/otp/password-reset/verify", json={
                "challengeId": challenge_id, "email": "user@test.com", "otp": dev_otp
            })
            self.assertEqual(r2_replay.status_code, 400)

            # 4. Confirm password reset with JWT
            r3 = self.client.post("/security/otp/password-reset/confirm", json={
                "resetToken": reset_token, "newPassword": "NewPassword123"
            })
            self.assertEqual(r3.status_code, 200)
            self.assertEqual(updated, [("u_1", {"password": "NewPassword123"})])
            self.assertEqual(revoked, ["u_1"])

            # 5. Replaying same Reset JWT (jti already consumed) must fail
            r3_replay = self.client.post("/security/otp/password-reset/confirm", json={
                "resetToken": reset_token, "newPassword": "AnotherPass123"
            })
            self.assertEqual(r3_replay.status_code, 401)

    def test_change_password_requires_recent_auth_validates_strength_and_revokes(self):
        from api import security as sec_api
        import time as _time

        profile = {"uid": "cust_1", "email": "cust@test.com", "role": "customer", "status": "active"}
        updated = []
        revoked = []
        fresh_ts = int(_time.time())
        stale_ts = fresh_ts - 600

        with patch.object(sec_api, "get_user", lambda uid: profile), \
                patch.object(sec_api.auth, "update_user", lambda uid, **kw: updated.append((uid, kw))), \
                patch.object(sec_api.auth, "revoke_refresh_tokens", lambda uid: revoked.append(uid)):

            # 1. Stale auth_time (> 5 minutes) must be rejected with 403
            with patch.object(sec_api, "verify_firebase_token",
                              lambda tok, check_revoked=False: {"uid": "cust_1", "auth_time": stale_ts}):
                r_stale = self.client.post(
                    "/security/password/change",
                    headers={"Authorization": "Bearer stale-tok"},
                    json={"newPassword": "StrongPass123"},
                )
                self.assertEqual(r_stale.status_code, 403)

            # 2. Fresh auth_time + weak password must be rejected with 400
            with patch.object(sec_api, "verify_firebase_token",
                              lambda tok, check_revoked=False: {"uid": "cust_1", "auth_time": fresh_ts}):
                r_weak = self.client.post(
                    "/security/password/change",
                    headers={"Authorization": "Bearer fresh-tok"},
                    json={"newPassword": "password123"},
                )
                self.assertEqual(r_weak.status_code, 400)

                # 3. Fresh auth_time + strong password succeeds & revokes refresh tokens
                r_ok = self.client.post(
                    "/security/password/change",
                    headers={"Authorization": "Bearer fresh-tok"},
                    json={"newPassword": "StrongPass123"},
                )
                self.assertEqual(r_ok.status_code, 200)
                self.assertEqual(updated, [("cust_1", {"password": "StrongPass123"})])
                self.assertEqual(revoked, ["cust_1"])

    def test_totp_aes_vault_argon2id_pin_and_cash_step_up_flow(self):
        from api import security as sec_api, cash as cash_api

        owner_profile = {"uid": "owner_1", "email": "owner@test.com", "role": "owner", "status": "active"}
        self.fake_db.store["bookings"] = {
            "bk_1": {
                "pitchOwnerId": "owner_1",
                "paymentMethod": "cash",
                "paymentStatus": "unpaid",
                "bookingStatus": "approved",
                "bookingDate": "2020-01-01",
                "endTime": "10:00",
            }
        }
        headers = {"Authorization": "Bearer valid_owner_jwt"}

        with patch.object(sec_api, "get_db", lambda: self.fake_db), \
                patch.object(cash_api, "get_db", lambda: self.fake_db), \
                patch.object(sec_api, "verify_firebase_token", lambda tok, check_revoked=False: {"uid": "owner_1"}), \
                patch.object(cash_api, "verify_firebase_token", lambda tok, check_revoked=False: {"uid": "owner_1"}), \
                patch.object(sec_api, "get_user", lambda uid: owner_profile), \
                patch.object(cash_api, "get_user", lambda uid: owner_profile):

            # 1. Setup & enable TOTP (secret stored encrypted via AES-256-GCM)
            setup = self.client.post("/security/totp/setup", headers=headers)
            self.assertEqual(setup.status_code, 200)
            secret = setup.json()["secret"]
            stored_pending = self.fake_db.store["users_security"]["owner_1"]["totpSecretPendingEnc"]
            self.assertTrue(stored_pending.startswith("v1:"))
            self.assertNotIn(secret, stored_pending)

            code, _ = otp_service.totp_now(secret)
            enable = self.client.post("/security/totp/enable", headers=headers, json={"code": code})
            self.assertEqual(enable.status_code, 200)

            # 2. Save & decrypt Bank Account via AES-256-GCM vault
            vault_save = self.client.post("/security/vault/bank-account", headers=headers, json={
                "bankName": "MB Bank", "bankAccountNumber": "0912345678"
            })
            self.assertEqual(vault_save.status_code, 200)
            self.assertEqual(vault_save.json()["bankAccountMasked"], "******5678")
            self.assertNotIn("0912345678", self.fake_db.store["users_security"]["owner_1"]["bankAccountEnc"])

            vault_get = self.client.get("/security/vault/bank-account", headers=headers)
            self.assertEqual(vault_get.status_code, 200)
            self.assertEqual(vault_get.json()["bankAccountNumber"], "0912345678")

            # 3. Set Argon2id Transaction PIN
            pin_set = self.client.post("/security/pin/set", headers=headers, json={"pin": "482917"})
            self.assertEqual(pin_set.status_code, 200)
            self.assertTrue(self.fake_db.store["users_security"]["owner_1"]["pinHash"].startswith("$argon2id$"))

            # 4. Cash confirm WITHOUT step-up token must be rejected (403) once PIN/TOTP enabled
            cash_no_stepup = self.client.post("/payments/cash/confirm", headers=headers, json={"bookingId": "bk_1"})
            self.assertEqual(cash_no_stepup.status_code, 403)

            # 5. Verify PIN -> receive Step-Up JWT -> cash confirm succeeds
            pin_verify = self.client.post("/security/pin/verify", headers=headers, json={
                "pin": "482917", "purpose": "cash_confirm"
            })
            self.assertEqual(pin_verify.status_code, 200)
            step_up = pin_verify.json()["stepUpToken"]

            cash_ok = self.client.post("/payments/cash/confirm", headers=headers, json={
                "bookingId": "bk_1", "stepUpToken": step_up
            })
            self.assertEqual(cash_ok.status_code, 200)
            self.assertEqual(self.fake_db.store["bookings"]["bk_1"]["paymentStatus"], "paid")

            # 6. Replaying same Step-Up JWT must be rejected (401)
            cash_replay = self.client.post("/payments/cash/confirm", headers=headers, json={
                "bookingId": "bk_1", "stepUpToken": step_up
            })
            self.assertEqual(cash_replay.status_code, 401)

    def test_admin_api_blocks_promoting_to_admin(self):
        from api import admin_users as admin_api

        admin_profile = {"uid": "adm_1", "role": "admin", "status": "active"}
        with patch.object(admin_api, "verify_firebase_token", lambda tok, check_revoked=False: {"uid": "adm_1"}), \
                patch.object(admin_api, "get_user", lambda uid: admin_profile):
            res = self.client.post("/admin/users", headers={"Authorization": "Bearer adm_jwt"}, json={
                "email": "evil@test.com",
                "password": "Password123",
                "displayName": "Evil Admin",
                "phoneNumber": "0900111222",
                "role": "admin",
                "status": "active",
            })
            self.assertEqual(res.status_code, 400)


class RecaptchaEnterpriseTest(unittest.TestCase):
    def setUp(self):
        from services import recaptcha_service

        self.cfg = recaptcha_service.RecaptchaConfig(
            enabled=True,
            project_id="androidbookingfootballai",
            site_key="6Ld3D0YuAAAAABYHZme1wVnendmWZqBCUil1q_yS",
            allow_threshold=0.7,
            block_threshold=0.3,
        )

    def test_essentials_four_bucket_risk_policy(self):
        from services import recaptcha_service

        def make_resp(score):
            return {
                "tokenProperties": {
                    "valid": True,
                    "action": "LOGIN",
                    "androidPackageName": "com.example.footballbooking",
                },
                "riskAnalysis": {"score": score, "reasons": []},
            }

        self.assertEqual(
            recaptcha_service.evaluate_assessment_response(
                make_resp(0.9), expected_action="LOGIN", config=self.cfg
            ).decision,
            "allow",
        )
        self.assertEqual(
            recaptcha_service.evaluate_assessment_response(
                make_resp(0.7), expected_action="LOGIN", config=self.cfg
            ).decision,
            "allow",
        )
        self.assertEqual(
            recaptcha_service.evaluate_assessment_response(
                make_resp(0.3), expected_action="LOGIN", config=self.cfg
            ).decision,
            "challenge",
        )
        self.assertEqual(
            recaptcha_service.evaluate_assessment_response(
                make_resp(0.1), expected_action="LOGIN", config=self.cfg
            ).decision,
            "block",
        )

    def test_rejects_invalid_token_action_mismatch_and_package_mismatch(self):
        from services import recaptcha_service

        # 1. Invalid token
        with self.assertRaises(recaptcha_service.RecaptchaError):
            recaptcha_service.evaluate_assessment_response(
                {"tokenProperties": {"valid": False, "invalidReason": "EXPIRED"}},
                expected_action="LOGIN",
                config=self.cfg,
            )

        # 2. Action mismatch (token transplantation attack)
        with self.assertRaises(recaptcha_service.RecaptchaError):
            recaptcha_service.evaluate_assessment_response(
                {
                    "tokenProperties": {"valid": True, "action": "LOGIN"},
                    "riskAnalysis": {"score": 0.9},
                },
                expected_action="CREATE_PAYMENT",
                config=self.cfg,
            )

        # 3. Cross-app Android package mismatch
        with self.assertRaises(recaptcha_service.RecaptchaError):
            recaptcha_service.evaluate_assessment_response(
                {
                    "tokenProperties": {
                        "valid": True,
                        "action": "LOGIN",
                        "androidPackageName": "com.evil.clone",
                    },
                    "riskAnalysis": {"score": 0.9},
                },
                expected_action="LOGIN",
                config=self.cfg,
            )

    def test_verify_endpoint_blocks_low_score_and_allows_high_score(self):
        from fastapi.testclient import TestClient
        import main
        from services import rate_limit, recaptcha_service
        from types import SimpleNamespace

        rate_limit.reset_all()
        client = TestClient(main.app)

        class _FakeHttpClient:
            def __init__(self, score):
                self.score = score

            async def post(self, url, json, headers):
                return SimpleNamespace(
                    status_code=200,
                    text="",
                    json=lambda: {
                        "tokenProperties": {
                            "valid": True,
                            "action": json["event"]["expectedAction"],
                            "androidPackageName": "com.example.footballbooking",
                        },
                        "riskAnalysis": {"score": self.score, "reasons": []},
                    },
                )

        with patch.object(recaptcha_service.RecaptchaConfig, "load", classmethod(lambda cls: self.cfg)), \
                patch.object(recaptcha_service, "_get_oauth_access_token", lambda: "fake-oauth"):

            with patch.object(recaptcha_service, "_get_http_client", lambda: _FakeHttpClient(0.9)):
                ok = client.post("/security/recaptcha/verify", json={
                    "token": "valid_token_1234567890", "action": "LOGIN"
                })
                self.assertEqual(ok.status_code, 200)
                self.assertEqual(ok.json()["decision"], "allow")
                self.assertAlmostEqual(ok.json()["score"], 0.9)

            with patch.object(recaptcha_service, "_get_http_client", lambda: _FakeHttpClient(0.1)):
                blocked = client.post("/security/recaptcha/verify", json={
                    "token": "bot_token_1234567890", "action": "LOGIN"
                })
                self.assertEqual(blocked.status_code, 403)

        rate_limit.reset_all()


if __name__ == "__main__":
    unittest.main()
