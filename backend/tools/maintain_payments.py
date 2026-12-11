"""Invoke every minute from an OS/cloud scheduler; credentials stay on the server.

Releases PayOS holds whose payment window expired. Explicit --apply required;
the default prints counts only. PayOS payments are settled by webhook.
"""
import argparse
from datetime import datetime, timezone
from pathlib import Path
from dotenv import load_dotenv
import firebase_admin
from services.firestore_service import get_db, init_firebase
from services.payment_maintenance import online_deadline, run_once


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--apply", action="store_true")
    parser.add_argument("--project", required=True, help="Must match the server credential's project")
    args = parser.parse_args()
    load_dotenv(Path(__file__).resolve().parents[1] / ".env")
    init_firebase()
    if firebase_admin.get_app().project_id != args.project:
        parser.error("Configured Firebase project does not match --project")
    if args.apply:
        print("Released online holds:", run_once())
    else:
        now = datetime.now(timezone.utc)
        count = 0
        for doc in get_db().collection("bookings").stream():
            b = doc.to_dict()
            deadline = online_deadline(b)
            if deadline and deadline <= now and b.get("paymentStatus") == "unpaid" and b.get("bookingStatus") in {"pending", "approved"}:
                count += 1
        print("Dry run; potentially expired online bookings:", count)


if __name__ == "__main__":
    main()
