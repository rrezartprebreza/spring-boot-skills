# Code-generation evaluations

These evaluations check what an agent actually changes in a project when a skill is installed.
They complement the [response-level evaluations](../README.md), which check reasoning in a
tool-free answer. Here the agent edits a Spring Boot 3 or 4 project, and deterministic checks
decide whether each run passed.

For every test case and every run:

1. `skillcheck` copies the starting project (`fixtures/loan-service`) to a temporary folder.
2. It installs the skill under test in `.claude/skills/<name>/` and `.agents/skills/<name>/`.
3. It runs the agent headless with the task prompt. The prompt does not name the skill.
4. It checks the result, from most to least objective:
   - **Build and tests**: `mvn -q verify` passes. The fixture runs with `ddl-auto=validate`,
     so entities and Flyway migrations must agree.
   - **Hidden tests and tool checks**: files the agent never saw (tests, ArchUnit rules) are
     copied in, then a command must exit with 0.
   - **Rules**: checks on the files the agent added or changed, taken from the skill's Gotchas.
   - **Skill used**: the agent called the skill under test or read its files.
   - **AI review** (optional, `--review`): a rubric score, reported separately. It never
     decides whether a run passed.
5. It records time and, when reported by Claude, cost, then deletes the temporary folder.

A run passes when the build, every check and every rule pass and the skill was used. Each case
runs several times because agent output varies. The pass rate per skill is compared with a saved
baseline: a drop of 15 percentage points or more is marked **Worse**.

## Cases

| Skill | Case | What it checks |
| --- | --- | --- |
| flyway-migrations | `add-customer-email` | `NOT NULL` column without default, edited applied migration, file naming; hidden test migrates real existing rows |
| flyway-migrations | `add-loan-lookup-index` | missing index on columns used in `WHERE`; hidden test reads the database's indexes |
| flyway-migrations | `rename-customer-name` | direct `RENAME COLUMN` or `DROP COLUMN` during a rolling deploy; hidden test runs the old version's insert |
| rest-api-conventions | `list-customers-paginated` | HTTP page contents, metadata and size cap; entity exposure, field injection and Boot 4 starter choice |

## Run

For credential-free checks use Java 17+ and Maven. Run from `evaluations/codegen`:

```sh
mvn -q -f skillcheck/pom.xml package
for boot in 3 4; do
  java -jar skillcheck/target/skillcheck.jar run --cases cases --boot "$boot" --agent reference --runs 1 --expect pass
  java -jar skillcheck/target/skillcheck.jar run --cases cases --boot "$boot" --agent none --runs 1 --expect fail
done
```

The shared Java sources use the Boot 4 POM by default. Boot 3 overlays
`fixtures/boot3/pom.xml` before the snapshot. Case paths substitute `{boot}` and
rules can specify a numeric `boot` to limit a version-specific check.

### Live runs (billable)

Use a disposable Linux or macOS worker, a signed-in CLI and Docker. Set
`SKILLCHECK_BUILD_IMAGE` to a reviewed Linux Maven/JDK 17 image pinned by digest
(`repository@sha256:...`), with sh and mvn on PATH. Pull it before starting.
Only the temporary project is mounted into build and hidden-test containers. They
can download dependencies; do not put private data in the fixture. The agent itself
runs on the worker, not inside these build containers. Review case files and agent
permissions before use. Never run unreviewed cases with credentials.

```sh
docker pull "$SKILLCHECK_BUILD_IMAGE"
java -jar skillcheck/target/skillcheck.jar run --cases cases --skills flyway-migrations --boot 3 --agent codex --model "$CODEX_MODEL" --runs 1
java -jar skillcheck/target/skillcheck.jar run --cases cases --skills flyway-migrations --boot 4 --agent claude --model "$CLAUDE_MODEL" --runs 1
```

Choose the same Boot version and case set for a side-by-side review. The default
`--budget 2` is a per-run Claude limit, not a Codex cap. Configure provider
limits separately. Use `--codex-bin` for a nonstandard Codex executable.

If the tool cannot find `claude`, pass its full path:
`--claude-bin "$(which claude)"` (or set `SKILLCHECK_CLAUDE`).

Each run writes `results/<time>-boot<major>-<agent>/` with `runs.jsonl`, `summary.json`, `summary.md` and,
per run, the agent's `agent.jsonl` and `build.log`. The results folder is not committed.

## With and without the skill

Add `--with-without` to run every case twice, with the skill installed and with no skill, and write
`uplift.md` next to the summary. It doubles the number of agent runs, so it also doubles the cost.

```sh
java -jar skillcheck/target/skillcheck.jar run --cases cases --skills flyway-migrations --boot 4 --agent claude --model "$CLAUDE_MODEL" --with-without
```

Both sides are judged on build, rules and checks only. Skill use is shown, not required.
A run without the skill is left out if the agent is seen using it anyway. That detection only covers
the exact skill name (Claude) or the project copy (Codex), so remove user-level and plugin copies first.
`summary.json` and baselines still describe the runs with the skill.

## Baseline and comparison

Save a reviewed run as the baseline, then compare after a skill or model change:

```sh
mkdir -p baselines
cp results/<run>/summary.json baselines/claude.json

java -jar skillcheck/target/skillcheck.jar compare \
  --baseline baselines/claude.json --current results/<new-run>/summary.json
```

`compare` prints a Markdown table, writes it to `compare.md` and exits with code 1 when any
skill is Worse.

Comparisons match skill, Boot major, agent and explicit model. A different or
unspecified model, a different major or legacy results without these fields are
reported as new, not as a pass against the historical baseline. Inspect individual
cases: a regression there fails even if the aggregate stays flat. Missing baseline
cases for a matched skill are an error. Do not invent metadata for prior results.

## CI

PRs use only the self-checks. The [manual workflow](../../.github/workflows/skill-quality.yml)
requires reviewed main. Configure the `skill-evaluations` environment with required
reviewers, branch restrictions, a pinned `SKILLCHECK_BUILD_IMAGE`, and exact
`CLAUDE_CODE_VERSION` and/or `CODEX_VERSION` variables. Supply the selected client's
`ANTHROPIC_API_KEY` or `CODEX_API_KEY` as an environment secret. Only summaries are
uploaded. Review results before adding a matching `baselines/<agent>.json`.
No credential or paid run is required for repository validation.

## Writing a case

Copy a file in `cases/` and change the prompt, rules and checks. Turn each relevant Gotcha in the
skill into a rule or a hidden test.

| Field | Purpose |
| --- | --- |
| `fixture`, `build` | Starting project and the command that must pass (`mvn -q verify`, `dotnet test`, `npm test`) |
| `rules` | Pattern checks on added or changed files (table below) |
| `checks` | Commands that must exit with 0; `overlay` copies a folder in first (hidden tests) |
| `reference` | A known-good solution, used by the self-checks |
| `review.rubric` | Items for the optional AI review |

| Rule type | Passes when |
| --- | --- |
| `added-file-matches` | at least one file was added under `glob`, and every added file name matches `regex` |
| `unchanged` | every file that existed under `glob` is unchanged |
| `forbidden-regex` | no added or changed file under `glob` contains `regex` |
| `required-regex` | at least one added or changed file under `glob` contains `regex` |

Regex rules ignore comments in `.sql` and `.java` files, so a comment that plans a later
`DROP COLUMN` does not count as one.

`checks` work with any language or tool. Examples:

```yaml
checks:
  - id: hidden-tests            # tests the agent never saw
    overlay: hidden/my-task
    command: mvn -q test -Dtest='Hidden*'
  - id: architecture            # ArchUnit rules, also hidden
    overlay: hidden/archunit
    command: mvn -q test -Dtest='*ArchitectureTest'
  - id: style
    command: mvn -q checkstyle:check
  - id: test-strength           # mutation testing of the tests the agent wrote
    command: mvn -q org.pitest:pitest-maven:mutationCoverage -DmutationThreshold=60
  - id: dotnet-tests            # a .NET project
    command: dotnet test --nologo
  - id: web-lint                # a JavaScript or TypeScript project
    command: npm run lint && npm test
```

### Skill-use evidence

Codex uses JSONL events from `codex exec` with workspace-write, ephemeral mode
and user config disabled. Only a recognized successful read of the installed
SKILL.md counts. Claude requires an exact Skill call or a Read of the skill file.
These are conservative trace signals, not proof the answer followed the skill.
A missing or unsupported trace cannot satisfy `requireSkillUse: true`.
Generic `--agent command` adapters cannot prove use from free text; use them
only for explicitly code-only cases. The reference and no-change controls test
the checks, not skill discovery.

### AI review

Add `--review` (and optionally `--review-model <model>`) to score each run against the case's
`review.rubric` with Claude Code. The reviewer sees only the task, the rubric and the changed
files. Its average shows as a separate "AI review" column and never changes pass or fail.

## Limits

- Rules are pattern checks, not proof of correct code. Review failing runs in `agent.jsonl`.
- Five runs per case give a rough pass rate. Small differences are noise.
- Claude's shell tool is disabled. Only enable AI review for material approved for that provider.
- Hidden tests and self-checks are only as good as the reference solutions; review them like code.
