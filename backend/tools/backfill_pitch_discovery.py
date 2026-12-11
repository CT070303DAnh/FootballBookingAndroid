"""Backfill discovery fields on legacy pitches. Default is read-only (dry run).

Run from backend: python -m tools.backfill_pitch_discovery --project PROJECT_ID [--apply]

Why: discovery queries now filter ``moderationStatus == 'approved'`` on the
server. Firestore equality filters never match documents that lack the field,
so legacy pitches (which the app and rules treat as approved) would disappear
from Home/Availability. This script writes the implicit defaults explicitly:

- ``moderationStatus`` missing/empty -> ``'approved'`` (same as
  ``Pitch.getEffectiveModerationStatus()`` and ``firestore.rules``)
- ``rating`` missing/non-numeric     -> ``0.0``

Only missing fields are written; existing values are never changed.
Run this BEFORE deploying the new firestore.rules / Android build.
"""
import argparse
import math

import firebase_admin
from firebase_admin import firestore


def build_update(pitch: dict) -> dict:
    """Pure: return only the fields that must be added to this pitch."""
    update = {}
    status = pitch.get("moderationStatus")
    if not isinstance(status, str) or not status.strip():
        update["moderationStatus"] = "approved"
    rating = pitch.get("rating")
    if isinstance(rating, bool) or not isinstance(rating, (int, float)) or not math.isfinite(rating):
        update["rating"] = 0.0
    return update


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--project", required=True)
    parser.add_argument("--apply", action="store_true", help="Write the missing fields")
    args = parser.parse_args()
    firebase_admin.initialize_app(options={"projectId": args.project})
    db = firestore.client()

    planned = []
    for snapshot in db.collection("pitches").stream():
        update = build_update(snapshot.to_dict() or {})
        if update:
            planned.append((snapshot.reference, update))
            print(f"{snapshot.id}: {update}")
    print(f"{len(planned)} pitch(es) need backfill.")

    if not args.apply:
        print("DRY RUN: no writes. Re-run with --apply after review.")
        return
    batch = db.batch()
    for index, (ref, update) in enumerate(planned, start=1):
        batch.update(ref, {**update, "updatedAt": firestore.SERVER_TIMESTAMP})
        if index % 400 == 0:
            batch.commit()
            batch = db.batch()
    batch.commit()
    print("Applied. Deploy firestore.rules and the new Android build afterwards.")


if __name__ == "__main__":
    main()
