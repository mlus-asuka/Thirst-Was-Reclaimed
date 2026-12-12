import hashlib
import json
import re
from pathlib import Path


directory = Path(__file__).resolve().parent
index = {}
for path in sorted(directory.glob("*.json")):
    if re.fullmatch(r"[a-z0-9_]+", path.stem):
        index[path.stem] = hashlib.sha256(path.read_bytes()).hexdigest()

(directory / "index-v2.json").write_text(
    json.dumps(index, indent=2) + "\n", encoding="utf-8", newline="\n"
)
