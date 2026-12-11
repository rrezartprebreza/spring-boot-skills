#!/usr/bin/env python3
"""Generate/check a scoped compatibility inventory without inventing runtime evidence."""

import argparse
import datetime
import hashlib
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]


def inventory(root=ROOT):
    """Bind every skill and its supporting files to the documented coverage row."""
    rows = {}
    for line in (root / "verification/MATRIX.md").read_text().splitlines():
        cells = [cell.strip() for cell in line.strip().strip("|").split("|")]
        if line.startswith("| ") and len(cells) == 3 and cells[0] not in ("Skill", "---"):
            rows[cells[0]] = cells[1:]
    entries = []
    for boot in (3, 4):
        for directory in sorted((root / "skills" / f"spring-boot-{boot}").iterdir()):
            if not directory.is_dir():
                continue
            if directory.name not in rows:
                raise ValueError(f"Missing coverage row: {directory.name}")
            digest = hashlib.sha256()
            for file in sorted(directory.rglob("*")):
                if file.is_symlink():
                    raise ValueError(f"Unexpected source symlink: {file}")
                if file.is_file() and "__pycache__" not in file.parts and file.suffix != ".pyc":
                    digest.update(file.relative_to(directory).as_posix().encode() + b"\0")
                    digest.update(file.read_bytes() + b"\0")
            entries.append({"boot": boot, "skill": directory.name, "source_sha256": digest.hexdigest(),
                            "compiled": rows[directory.name][0], "runtime": rows[directory.name][1],
                            "evidence": "verification/MATRIX.md"})
    return entries


def check(root=ROOT):
    """Reject stale hashes/coverage; inventory dates do not certify executable tests."""
    record = json.loads((root / "verification/compatibility.json").read_text())
    datetime.date.fromisoformat(record["inventory_reviewed_on"])
    if record["skills"] != inventory(root):
        raise ValueError("Compatibility inventory drift; review coverage and regenerate with --write")
    return record


def main():
    """Write only on request, otherwise verify the committed inventory."""
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--write", action="store_true")
    parser.add_argument("--date", help="Explicit inventory review date (YYYY-MM-DD), required with --write")
    args = parser.parse_args()
    if args.write:
        if not args.date:
            parser.error("--write requires --date; do not invent a verification date")
        datetime.date.fromisoformat(args.date)
        record = {"inventory_reviewed_on": args.date,
                  "scope": "Hashes and documented coverage, not per-skill execution or model certification.",
                  "baselines": {"3": {"boot": "3.5.16", "java": [17, 21], "contract": "4.3.4"},
                                "4": {"boot": "4.2.0", "java": [17, 21], "contract": "5.0.3"}},
                  "runtime_evidence": "verification/RUNS.md", "skills": inventory()}
        (ROOT / "verification/compatibility.json").write_text(json.dumps(record, indent=2) + "\n")
    else:
        check()
    print("Compatibility inventory is consistent with skill sources and coverage.")


if __name__ == "__main__":
    main()
