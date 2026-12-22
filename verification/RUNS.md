# Executable verification evidence

The compatibility inventory records source fingerprints and coverage scope, not a blanket
certification. A result applies only to the tested dependency/JDK combination and fixtures.

## 2026-12-10 candidate

The following suites passed for Boot 3.5.16 and Boot 4.1.0, each on Java 17 and Java 21:

| Fixture | Tests per Boot/JDK combination | Scope |
| --- | --- | --- |
| behavior | 93 | PostgreSQL 16, Redis 7.4 and shipped application-boundary templates |
| ai | 7 | Local audit/metrics checks, no model provider calls |
| security | 15 | Shipped scoped-access, audit and tool guards |
| workflows | 12 | Reactor, PostgreSQL, H2 Batch, Modulith and embedded KRaft Kafka |
| contracts | 14 | Generated provider assertions/mutation, upload guards and secured MVC slices |

Total: 564 passing test executions across the four combinations. Each fixture used:
`mvn -f verification/FIXTURE/pom.xml -PbootN -Dmaven.compiler.release=JDK clean verify`.
Contract 4.3.4 / 5.0.3 produced local stub JARs. These are not published consumer artifacts.
Services used disposable local data, not shared/production databases.

The full matrix ran before the final two upload-policy regression additions; the finalized
14-test contracts suite was then rerun successfully across all four combinations. No changes
to the other executable fixture sources followed their successful runs.

See MATRIX.md for coverage exclusions. In particular, storage-provider/scanner integration,
production message serialization, native-client discovery and all-model evaluation remain
separate from these executable checks.

## Cold-cache packaging regression

The first pull-request CI run passed all Java tests but failed at contract JAR packaging
in all four Boot/JDK combinations. The earlier local runs used a warm Maven cache and
did not establish cold-cache packaging compatibility.

The contract plugin now overrides only `maven-resolver-transport-http` to 1.9.25 to avoid
the cross-classloader authentication-cache regression in 1.9.26/1.9.27. See
[upstream issue 1919](https://github.com/apache/maven-resolver/issues/1919).
Remove the workaround after upgrading Contract to a release carrying the upstream fix
and passing the cold-cache matrix. Application dependencies and test assertions are unchanged.
CI uses a fresh, job-local Maven repository for `contracts clean verify`, including both
the main JAR and generated stub JAR; it does not bypass packaging or skip tests.

Local regression verification on 2026-12-10 reproduced the original class-cast failure
using an empty repository. With the workaround, Boot 4.1.0 / Java 17 and Boot 3.5.16 /
Java 21 each passed all 14 tests and built both JARs from separate empty repositories.
The repository's 55 Python tests also passed. The GitHub matrix independently checks
all four Boot/JDK combinations.

## 2026-12-11 grouped Maven update

The fixture baseline advances to Boot 4.2.0, Spring AI 2.1.0 and Modulith 2.2.0;
the Boot 3 baseline remains 3.5.16. The original grouped update failed the inventory
alignment check and reintroduced the Resolver 1.9.27 classloader failure. Restoring the
plugin-only 1.9.25 workaround and aligning the inventory corrects those regressions.
Dependabot excludes only the known-bad transport versions 1.9.26 and 1.9.27.

Local verification of the repair:

- 60 repository tests passed; all 92 skill variants and 39 evaluation cases validated.
- Boot 4.2.0 / Java 17 and Boot 3.5.16 / Java 21 each passed all 14 contract tests and
  packaged both JARs using separate empty Maven repositories.
- The Boot 4 MCP fixture passed `clean package` on Java 17. It has no runtime tests.

The updated full matrix is checked independently by the validation workflow on
[PR #45](https://github.com/rrezartprebreza/spring-boot-skills/pull/45/checks).
The earlier 2026-12-10 results above remain evidence for the earlier baseline only.

## Local catalog and evaluator checks

On the skills-evidence worktree based on `4e5d85b`, the Boot 4.2.0 MCP stdio test
passed on Java 17 and 21 using the shipped tool and a synthetic order service.
The Java 17 code-generation controls accepted the four reference implementations
and rejected all four unchanged fixtures on each of Boot 3.5.16 and Boot 4.2.0.
These checks use H2, not production databases. Standalone example assertions check
narrow Java decisions, not framework integration. No paid models were invoked.
