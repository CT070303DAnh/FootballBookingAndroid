import unittest

from tools.backfill_pitch_discovery import build_update


class BackfillPitchDiscoveryTest(unittest.TestCase):
    def test_legacy_pitch_gets_defaults(self):
        self.assertEqual(build_update({"name": "Old"}),
                         {"moderationStatus": "approved", "rating": 0.0})

    def test_existing_values_are_never_overwritten(self):
        self.assertEqual(build_update({"moderationStatus": "pending", "rating": 4.5}), {})
        self.assertEqual(build_update({"moderationStatus": "rejected", "rating": 0}), {})

    def test_blank_or_invalid_values_are_repaired(self):
        self.assertEqual(build_update({"moderationStatus": "  ", "rating": 3}),
                         {"moderationStatus": "approved"})
        self.assertEqual(build_update({"moderationStatus": "approved", "rating": "5"}),
                         {"rating": 0.0})
        self.assertEqual(build_update({"moderationStatus": "approved", "rating": True}),
                         {"rating": 0.0})
        self.assertEqual(build_update({"moderationStatus": "approved", "rating": float("nan")}),
                         {"rating": 0.0})


if __name__ == "__main__":
    unittest.main()
