#!/usr/bin/env bash
# Print the comma-separated skills with code-generation cases that changed since BASE.
# A change to the checker or the fixture selects every skill with cases.
# Usage: changed-skills.sh [BASE]   (default: origin/main)
set -euo pipefail

base="${1:-origin/main}"
root="$(git rev-parse --show-toplevel)"
cd "$root"

cases_dir="evaluations/codegen/cases"
changed="$(git diff --name-only "$base"...HEAD)"
selected=()

for dir in "$cases_dir"/*/; do
  skill="$(basename "$dir")"
  if grep -qE "^evaluations/codegen/(skillcheck|fixtures)/" <<<"$changed" \
     || grep -qE "^(skills/spring-boot-[34]/$skill/|$cases_dir/$skill/)" <<<"$changed"; then
    selected+=("$skill")
  fi
done

(IFS=,; echo "${selected[*]:-}")
