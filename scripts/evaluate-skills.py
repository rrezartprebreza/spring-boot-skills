#!/usr/bin/env python3
"""Collect response-level evaluations; human review decides behavioral correctness."""
import argparse
import datetime
import json
from pathlib import Path
import shutil
import subprocess
import tempfile

from validate_repository import ROOT, frontmatter


def load_cases():
    cases = json.loads((ROOT / "evaluations/cases.json").read_text())
    ids = set()
    for case in cases:
        assert case["id"] not in ids, "duplicate case id"
        ids.add(case["id"])
        assert case["boot"] in (3, 4)
        assert case["prompt"] and len(case["criteria"]) >= 3
        for skill in case["skills"]:
            assert (ROOT / "skills" / f"spring-boot-{case['boot']}" / skill / "SKILL.md").is_file()
        reference_paths(case)
    return cases


def reference_paths(case):
    """Resolve explicit case inputs inside the selected version's skill folders."""
    references = case.get("references", [])
    if not isinstance(references, list) or any(not isinstance(item, str) for item in references):
        raise ValueError("references must be a list of paths relative to the Boot skill tree")
    tree = (ROOT / "skills" / f"spring-boot-{case['boot']}").resolve()
    allowed = [(tree / skill).resolve() for skill in case["skills"]]
    paths = []
    for reference in references:
        path = (tree / reference).resolve()
        if Path(reference).is_absolute() or not any(path.is_relative_to(folder) for folder in allowed):
            raise ValueError(f"reference must stay inside a selected skill: {reference}")
        if not path.is_file():
            raise ValueError(f"missing reference: {reference}")
        paths.append(path)
    return paths


def prompt_for(case, context="skills"):
    if context not in ("skills", "baseline"):
        raise ValueError(f"unknown context: {context}")
    instructions = (
        "This is a response-level implementation evaluation. Do not use tools or modify files. "
        "Treat the request below as the user's task. "
        "Provide concrete implementation guidance and code where necessary. "
        "Preserve the stated project conventions. Do not grade your own response.\n\n"
    )
    if context == "baseline":
        return instructions + "USER REQUEST\n" + case["prompt"]
    catalog = []
    for path in sorted((ROOT / "skills").glob("*/*/SKILL.md")):
        _, description = frontmatter(path, path.read_text())
        catalog.append(f"{path.relative_to(ROOT)}: {description.strip()}")
    paths = []
    for skill in case["skills"]:
        folder = ROOT / "skills" / f"spring-boot-{case['boot']}" / skill
        paths.extend([folder / "SKILL.md", *sorted((folder / "templates").glob("*.java"))])
    paths.extend(reference_paths(case))
    references = [
        f"FILE: {path.relative_to(ROOT)}\n{path.read_text()}"
        for path in dict.fromkeys(path.resolve() for path in paths)
    ]
    return (
        instructions
        + "CATALOG\n" + "\n".join(catalog)
        + "\n\nAVAILABLE REFERENCE CONTENT\n" + "\n\n".join(references)
        + "\n\nUSER REQUEST\n" + case["prompt"]
    )


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check", action="store_true")
    parser.add_argument("--agent", choices=["claude", "codex"])
    parser.add_argument("--executable", help="Optional absolute CLI path")
    parser.add_argument("--model", help="Record and select a specific model for reproducibility")
    parser.add_argument("--require-clean", action="store_true", help="Refuse uncommitted inputs and require an explicit model")
    parser.add_argument("--isolated-config", action="store_true", help="Codex only: ignore user config (requires a client supporting --ignore-user-config)")
    parser.add_argument("--case", help="Case ID; omit to collect all cases")
    parser.add_argument("--context", choices=["skills", "baseline"], default="skills",
                        help="Supply repository references (default) or only the user request")
    parser.add_argument("--output", type=Path, default=ROOT / "evaluations/results")
    args = parser.parse_args()
    cases = load_cases()
    if args.check:
        print(f"Validated {len(cases)} evaluation cases.")
        return
    if not args.agent:
        parser.error("--agent is required unless using --check")
    selected = [case for case in cases if not args.case or case["id"] == args.case]
    if not selected:
        parser.error("unknown --case")
    executable = args.executable or shutil.which(args.agent)
    if not executable:
        parser.error(f"{args.agent} CLI is not installed; install and authenticate it first")
    args.output.mkdir(parents=True, exist_ok=True)
    revision = subprocess.check_output(["git", "rev-parse", "HEAD"], cwd=ROOT, text=True).strip()
    dirty = bool(subprocess.check_output(["git", "status", "--porcelain"], cwd=ROOT, text=True))
    if args.require_clean and (dirty or not args.model):
        parser.error("--require-clean needs a clean revision and explicit --model")
    if args.isolated_config and args.agent != "codex":
        parser.error("--isolated-config is currently implemented only for Codex")
    version = subprocess.run([executable, "--version"], capture_output=True, text=True, check=True).stdout.strip()
    for case in selected:
        prompt = prompt_for(case, args.context)
        stamp = datetime.datetime.now(datetime.timezone.utc).strftime("%Y%m%dT%H%M%S%fZ")
        prefix = args.output / f"{stamp}-{args.agent}-{case['id']}-{args.context}"
        with tempfile.TemporaryDirectory(prefix="spring-skill-eval-") as directory:
            if args.agent == "codex":
                response = Path(directory) / "response.txt"
                command = [executable, "exec", "--sandbox", "read-only", "--ephemeral",
                           "--skip-git-repo-check", "--output-last-message", str(response), "-"]
                if args.isolated_config:
                    command += ["--ignore-user-config"]
            else:
                command = [executable, "-p", "--tools", "", "--output-format", "text"]
            if args.model:
                command += ["--model", args.model]
            try:
                result = subprocess.run(command, input=prompt, cwd=directory, text=True,
                                        capture_output=True, timeout=300)
                answer = response.read_text() if args.agent == "codex" and response.exists() else result.stdout
                record = {"exit_code": result.returncode, "response": answer, "stderr": result.stderr}
            except subprocess.TimeoutExpired as error:
                record = {"exit_code": None, "response": "", "stderr": "Timed out after 300 seconds"}
        record.update({"case": case["id"], "context": args.context,
                       "agent": args.agent, "model": args.model or "CLI default",
                       "cli_version": version, "revision": revision, "dirty_worktree": dirty,
                       "isolated_user_config": args.isolated_config,
                       "prompt": prompt, "review_status": "unreviewed", "criteria": case["criteria"]})
        prefix.with_suffix(".json").write_text(json.dumps(record, indent=2) + "\n")
        print(f"{case['id']}: saved {prefix.with_suffix('.json')}", flush=True)
        if record["exit_code"] != 0:
            raise SystemExit(f"{args.agent} failed; inspect the saved transcript")


if __name__ == "__main__":
    main()
