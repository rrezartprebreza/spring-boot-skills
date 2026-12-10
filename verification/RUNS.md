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
