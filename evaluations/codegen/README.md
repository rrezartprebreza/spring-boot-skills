# Code-generation evaluations

These evaluations check what an agent actually changes in a project when a skill is installed.
They complement the [response-level evaluations](../README.md), which check reasoning in a
tool-free answer. Here the agent edits a real Spring Boot 4 project, and deterministic checks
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
5. It records cost and time, then deletes the temporary folder.

A run passes when the build, every check and every rule pass and the skill was used. Each case
runs several times because agent output varies. The pass rate per skill is compared with a saved
baseline: a drop of 15 percentage points or more is marked **Worse**.

## Cases

| Skill | Case | What it checks |
| --- | --- | --- |
| flyway-migrations | `add-customer-email` | `NOT NULL` column without default, edited applied migration, file naming; hidden test migrates real existing rows |
| flyway-migrations | `add-loan-lookup-index` | missing index on columns used in `WHERE`; hidden test reads the database's indexes |
| flyway-migrations | `rename-customer-name` | direct `RENAME COLUMN` or `DROP COLUMN` during a rolling deploy; hidden test runs the old version's insert |
| rest-api-conventions | `list-customers-paginated` | unbounded `Pageable`, entity `Page` in the API, field injection, Boot 3 web starter |

## Run

Requirements: Java 17+, Maven, and Claude Code installed and signed in.
Runs use your normal model usage; `--budget` caps each run (default 2 USD).

```sh
cd evaluations/codegen
mvn -q -f skillcheck/pom.xml package

# Try one skill cheaply first
java -jar skillcheck/target/skillcheck.jar run --cases cases/flyway-migrations --runs 2

# Full run
java -jar skillcheck/target/skillcheck.jar run --cases cases --runs 5
```

If the tool cannot find `claude`, pass its full path:
`--claude-bin "$(which claude)"` (or set `SKILLCHECK_CLAUDE`).

Each run writes `results/<time>-claude/` with `runs.jsonl`, `summary.json`, `summary.md` and,
per run, the agent's `agent.jsonl` and `build.log`. The results folder is not committed.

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

## Automatic checks on pull requests

The [Skill quality workflow](../../.github/workflows/skill-quality.yml) runs on pull requests
that change `skills/spring-boot-4/**` or `evaluations/codegen/**`:

1. `changed-skills.sh` selects only the skills the pull request touches. A change to the
   checker or the fixture selects every skill with cases.
2. It runs those cases twice each and compares them with `baselines/claude.json`.
3. It posts the comparison on the pull request and fails the check if a skill got Worse.

It is opt-in. Add one repository secret to enable it, preferably with a spending limit:
`ANTHROPIC_API_KEY`, or `CLAUDE_CODE_OAUTH_TOKEN` from `claude setup-token`. Without a secret,
and for pull requests from forks, the workflow skips the model run. You can also start it by
hand from the Actions tab and choose the skills and the number of runs.

After an intended improvement, update the baseline in the same pull request: copy the new
`summary.json` from the workflow's artifact to `baselines/claude.json`.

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

### Self-check a case before spending model usage

```sh
# The known-good solution must pass every check, hidden tests included
java -jar skillcheck/target/skillcheck.jar run --cases cases --runs 1 --agent reference --expect pass
# The unchanged project must fail, so the checks really detect the task
java -jar skillcheck/target/skillcheck.jar run --cases cases --runs 1 --agent none --expect fail
```

Both run in the Validate workflow on every pull request, with no model calls.

### Other agents

Claude Code is built in. Any other command-line agent runs through `--agent command`; the
command reads the task from `$SKILLCHECK_PROMPT`. Skills are also installed in `.agents/skills/`.
For example (check your agent's own flags for non-interactive runs):

```sh
java -jar skillcheck/target/skillcheck.jar run --cases cases --runs 2 \
  --agent command --agent-name codex --agent-cmd 'codex exec "$SKILLCHECK_PROMPT"'
```

For a generic agent, "skill used" counts only when its output names the skill folder;
otherwise it is not required.

### AI review

Add `--review` (and optionally `--review-model <model>`) to score each run against the case's
`review.rubric` with Claude Code. The reviewer sees only the task, the rubric and the changed
files. Its average shows as a separate "AI review" column and never changes pass or fail.

## Limits

- Rules are pattern checks, not proof of correct code. Review failing runs in `agent.jsonl`.
- Five runs per case give a rough pass rate. Small differences are noise.
- Runs allow file edits and only the `mvn`, `./mvnw` and `git diff` shell commands.
- Runs skip your user settings (`--setting-sources project,local`), so an installed copy of
  these skills, for example from the marketplace plugin, is not loaded. Only the copy under
  test counts as "skill used".
- Model calls run in CI only through the opt-in workflow above. A case without reviewed results
  is unverified, not passed.
- Hidden tests and self-checks are only as good as the reference solutions; review them like code.
