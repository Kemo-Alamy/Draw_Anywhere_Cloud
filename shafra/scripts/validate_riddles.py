import json
import sys
from pathlib import Path

path = Path(sys.argv[1]) if len(sys.argv) > 1 else Path("app/src/main/assets/sample_riddles.json")
if not path.exists():
    print(f"ERROR: file not found: {path}")
    sys.exit(1)

data = json.loads(path.read_text(encoding="utf-8"))
if not isinstance(data, list) or not data:
    print("ERROR: riddles JSON must be a non-empty list")
    sys.exit(1)

seen = set()
for item in data:
    for field in ("index", "question", "acceptedAnswers", "canonicalAnswer"):
        if field not in item:
            print(f"ERROR: missing field '{field}' in {item}")
            sys.exit(1)
    idx = item["index"]
    if not isinstance(idx, int) or idx < 1 or idx in seen:
        print(f"ERROR: invalid or duplicate index: {idx}")
        sys.exit(1)
    seen.add(idx)
    if not isinstance(item["acceptedAnswers"], list) or not item["acceptedAnswers"]:
        print(f"ERROR: empty acceptedAnswers for riddle #{idx}")
        sys.exit(1)

print(f"OK: validated {len(data)} riddles in {path}")
