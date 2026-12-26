"""
Batch uploader for scaling Shafra riddles up to 5,000 documents in Cloud Firestore.
Usage:
    pip install firebase-admin
    python3 scripts/upload_to_firestore.py path/to/riddles.json path/to/serviceAccountKey.json
"""
import json
import sys
from pathlib import Path

def main():
    if len(sys.argv) < 3:
        print("Usage: python3 scripts/upload_to_firestore.py <riddles.json> <serviceAccountKey.json>")
        sys.exit(1)

    import firebase_admin
    from firebase_admin import credentials, firestore

    riddles_path = Path(sys.argv[1])
    key_path = Path(sys.argv[2])
    riddles = json.loads(riddles_path.read_text(encoding="utf-8"))

    cred = credentials.Certificate(str(key_path))
    firebase_admin.initialize_app(cred)
    db = firestore.client()

    batch = db.batch()
    count = 0
    for item in riddles:
        doc_ref = db.collection("riddles").document(f"riddle_{item['index']}")
        batch.set(doc_ref, item)
        count += 1
        if count % 450 == 0:
            batch.commit()
            batch = db.batch()
            print(f"Uploaded {count}/{len(riddles)}...")
    if count % 450 != 0:
        batch.commit()
    print(f"DONE: uploaded {count} riddles to Firestore collection 'riddles'.")

if __name__ == "__main__":
    main()
