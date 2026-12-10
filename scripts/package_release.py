#!/usr/bin/env python3
"""Build deterministic direct-install archives; never publish or follow source symlinks."""

import argparse
import hashlib
import json
from pathlib import Path
import re
import zipfile

ROOT = Path(__file__).resolve().parents[1]


def reject_source_symlinks(root, path):
    """Reject links in a source path and its ancestors inside the checkout boundary."""
    relative = path.relative_to(root)
    current = root
    if current.is_symlink():
        raise ValueError(f"Unexpected symlink: {current}")
    for part in relative.parts:
        current = current / part
        if current.is_symlink():
            raise ValueError(f"Unexpected symlink: {current}")


def release_files(root, boot):
    """Select only distributable guidance, excluding caches, builds and evaluation outputs."""
    files = [root / name for name in ("README.md", "LICENSE", "CHANGELOG.md", "SECURITY.md", "RELEASING.md")]
    files += [root / "verification" / name for name in ("MATRIX.md", "compatibility.json", "RUNS.md")]
    for path in files:
        reject_source_symlinks(root, path)
    for relative in (f"skills/spring-boot-{boot}", f"templates/spring-boot-{boot}", "specialists"):
        base = root / relative
        reject_source_symlinks(root, base)
        for path in sorted(base.rglob("*")):
            reject_source_symlinks(root, path)
            if path.is_file() and not {"__pycache__", "target", "results"}.intersection(path.relative_to(root).parts) and path.suffix != ".pyc":
                files.append(path)
    return sorted(files)


def package(version, output, root=ROOT):
    """Require matching manifests and produce fixed-metadata ZIPs with checksums."""
    if not re.fullmatch(r"\d+\.\d+\.\d+", version):
        raise ValueError("Version must be major.minor.patch")
    for boot in (3, 4):
        path = root / "plugins" / f"spring-boot-{boot}-skills/.codex-plugin/plugin.json"
        reject_source_symlinks(root, path)
        if json.loads(path.read_text())["version"] != version:
            raise ValueError(f"Boot {boot} plugin version does not match {version}")
    sources = {boot: release_files(root, boot) for boot in (3, 4)}
    # Read and validate all sources before creating any output archive.
    payloads = {boot: [(p.relative_to(root).as_posix(), p.read_bytes()) for p in paths]
                for boot, paths in sources.items()}
    if output.is_symlink():
        raise ValueError("Release output must not be a symlink")
    output.mkdir(parents=True, exist_ok=True)
    targets = [output / f"spring-boot-{boot}-skills-{version}.zip" for boot in (3, 4)]
    targets.append(output / "SHA256SUMS")
    if any(path.is_symlink() for path in targets):
        raise ValueError("Refusing symlink release artifact")
    sums = []
    for boot, files in payloads.items():
        target = output / f"spring-boot-{boot}-skills-{version}.zip"
        with zipfile.ZipFile(target, "w", compression=zipfile.ZIP_DEFLATED) as archive:
            for name, data in files:
                info = zipfile.ZipInfo(name, date_time=(1980, 1, 1, 0, 0, 0))
                info.compress_type = zipfile.ZIP_DEFLATED
                info.external_attr = 0o100644 << 16
                archive.writestr(info, data)
        sums.append(f"{hashlib.sha256(target.read_bytes()).hexdigest()}  {target.name}")
    (output / "SHA256SUMS").write_text("\n".join(sums) + "\n")
    return sums


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--version", required=True)
    parser.add_argument("--output", type=Path, default=Path("dist"))
    args = parser.parse_args()
    for line in package(args.version, args.output):
        print(line)


if __name__ == "__main__":
    main()
