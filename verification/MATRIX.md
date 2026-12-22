# Skill verification coverage

This is the scope of checked-in verification, not proof that every snippet works in every application.
Both trees have structure, frontmatter, link and packaging validation. "Selected" means only the
named templates or examples are compiled; "No" means there is no dedicated executable coverage.
CI results determine whether these checks pass for a particular commit.

Java fixtures target Boot 3.5.16 / Boot 4.2.1 and JDK 17 / 21. AI audit fixtures additionally pin
Spring AI 1.0.0 / 2.1.1 respectively. Database CI uses PostgreSQL 16.

| Skill | Shipped Java compiled | Runtime verification |
| --- | --- | --- |
| agent-qa-browser-regression | No Java shipped | Response-level cases and illustrative plans; no live browser/provider execution |
| ai-observability | Advisor and metrics, both trees | Async saturation, shutdown, writes and failure isolation |
| api-contract-testing | Shipped YAML generates producer tests, both trees | Contract 4.3.4 / 5.0.3: real MVC adapter, changed-status mutation rejection and local stub JAR; no deployed consumer or authentication proof |
| api-versioning | No | No |
| async-execution | ReportTasks and executor configuration, both trees | Proxy dispatch, thread-bound transaction isolation, failed futures and saturation rejection/recovery; no durable job recovery |
| configuration-properties | ClientProperties, both trees | Valid and invalid startup configuration |
| container-native-deployment | No | No |
| database-performance | Standalone Java example, both trees | replica connection ceilings, not query timing; no Spring integration test |
| distributed-tracing | Standalone Java example, both trees | bounded unmatched-route fallback; no Spring integration test |
| domain-driven-design | No | No |
| event-driven-messaging | good-consumer.java, both trees | PostgreSQL duplicate/concurrent invocation and atomic rollback; embedded KRaft broker delivers duplicates through an adapter, bounded poison retry, DLT and committed offsets; no production serializer/schema or annotation wiring proof |
| feature-flags | Standalone Java example, both trees | cohort boundaries and kill-switch precedence; no Spring integration test |
| flyway-migrations | SQL, not Java | Shipped migration examples, concurrent index and documented baseline setting |
| grpc-services | Standalone Java example, both trees | child deadline and exhausted budget; no Spring integration test |
| hateoas | No | No |
| hexagonal-architecture | No | No |
| http-interface-clients | CatalogHttpClient, both trees | Real stub HTTP server: transient/permanent status classification and read timeout |
| idempotency-patterns | SQL, not Java | Claim schema, contention, tenant isolation and rollback; not a payment workflow |
| java-supply-chain-security | Python helper, not Java | Offline CycloneDX inventory, malformed input, size/depth limits and CLI; no scanner/signature verification |
| jvm-diagnostics | No Java shipped | Synthetic scenarios; no live attach/profiling or tuning benchmark |
| layered-architecture | CreateOrderRequest, both trees | Bean Validation and HTTP validation; not the full architecture |
| mcp-server | Boot 4 OrderMcpTools | Boot 4 stdio initialization, tool discovery and structured order response; no remote transport, authorization or Boot 3 session test |
| multi-module-maven | No | No |
| multi-tenancy | Shared-schema templates, both trees | PostgreSQL reads/writes, cache-key isolation, filter cleanup and pooled task propagation |
| null-safety | No | No |
| oauth2-resource-server | Config, extractor and identity, both trees | Signed-token issuer/audience/expiry rejection, missing scopes and email-independent account mapping |
| openapi-first | No | No |
| outbox-pattern | Standalone Java example, both trees | lease-token and confirmation decisions; no Spring integration test |
| problem-details-rfc9457 | Handler, both trees | Selected HTTP error contracts |
| production-observability | No | No |
| resilience-retry | CatalogRetryService, both trees | Real proxies: recovery, exhaustion, permanent errors and interruption |
| rest-api-conventions | Envelope, page DTO and handler, both trees | Pagination, HTTP errors and fixture create/retrieve |
| saga-orchestration | Standalone Java example, both trees | duplicate and uncertain payment transitions; no Spring integration test |
| scheduled-tasks | StaleOrderSchedule, both trees | Disabled/configured cron registration, next-fire calculation and bounded adapter; no distributed scheduler or lease implementation |
| secure-file-storage | UploadPolicy, both trees | Measured stream limits, empty input, owner/tenant denial and READY-state access; no HTTP multipart, object store, scanner or signed-URL integration |
| security-audit-logging | SecurityAuditRecord, both trees | Typed fields, identity requirements and correlation validation; no sink/outbox integration |
| spring-ai-integration | No | No provider or conversation tests |
| spring-ai-rag | Standalone Java example, both trees | citation membership only, not semantic grounding; no Spring integration test |
| spring-ai-security | DocumentReadTool, both trees | Scoped in-memory reads, argument validation, concurrent call budget and output limits; no model/adapter tests |
| spring-batch | No shipped templates | Equivalent two-step tasklet fixture: H2 JDBC metadata, rollback, same-instance restart and completed-instance rejection; no chunk/JPA reader or crash-recovery tests |
| spring-boot-migration | No | No generated application migration tests |
| spring-boot-scaffolding | No generator shipped | Synthetic scenarios; no live Initializr-generated application verification |
| spring-boot-verification | No runner shipped | Synthetic scenarios; no proof of an arbitrary application's readiness |
| spring-cloud-config | Standalone Java example, both trees | rejecting invalid configuration snapshots; no Spring integration test |
| spring-cloud-gateway | No | No |
| spring-data-jpa | No | Fixture entity checks mappings, versioning and rollback; not every shipped snippet |
| spring-data-redis | Config, coalescing manager, optional lookup and atomic limiter, both trees | Redis 7.4: concurrent loads, TTL, serialization, transaction callbacks, concurrent admission and fixed-window expiry; injected outage failures and real recovered reads |
| spring-graphql | Standalone Java example, both trees | batch ordering, duplicates and missing values; no Spring integration test |
| spring-incident-response | Python helper, not Java | Local hashes, changed/non-regular file rejection and CLI; no live collection or provenance proof |
| spring-modulith | Minimal fixture packages, not shipped examples | Modulith 1.4.13 / 2.2.0 accept public API dependency and reject internal access; no durable event publication tests |
| spring-security-jwt | Templates, both trees | Token/account rejection, authorization and real HTTP authentication |
| spring-security-review | DocumentAccess, both trees | Identity/scope rejection and scoped in-memory lookup; no HTTP chain or real SQL for this template |
| testing-pyramid | good-controller-test.java, both trees | Real MVC slices: accepted write, anonymous denial, missing CSRF and invalid body; other inline/Testcontainers snippets still illustrative |
| transactional-patterns | No | Fixture rollback only; no full skill-specific suite |
| virtual-threads | Standalone Java example, both trees | bounded admission and permit release, not virtual-thread scheduling; no Spring integration test |
| webflux-reactive-patterns | good-reactive-service.java, both trees | Reactor found/missing/error, timeout and cancellation; no HTTP/R2DBC/context propagation tests |

## Agent evidence

The [historical smoke review](../evaluations/SMOKE-REVIEW.md) is not a current-commit
regression result. See [the current run review](../evaluations/RUN-REVIEW.md) for collected
evidence and blocked clients, and [installation checks](../evaluations/INSTALLATION.md)
for the separate native-discovery procedure. Do not equate response collection with a pass.

Before claiming validated behavior for both agents, run all configured scenarios from a clean commit,
record the model identifier, CLI version and commit, and review the rubric for each response.
Separately test actual skill installation and automatic discovery: supplying a skill explicitly
in a prompt does not demonstrate discovery. Keep transcripts free of credentials and private code.

Next coverage priorities: full client deadline/cancellation under load, Redis failover and
cluster behavior, reactive tenant propagation, then executable slice/Testcontainers examples.
These fixtures do not claim distributed-lock correctness after lease expiry, database RLS
coverage, production identity-provider integration or autonomous agent benchmark results.
