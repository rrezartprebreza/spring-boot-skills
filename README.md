<div align="center">

<img src="assets/banner.svg" alt="spring-boot-skills — version-aware Claude Code and Codex skills for Spring Boot" width="100%"/>

<br/>
<br/>

**Version-aware Spring Boot guidance for Claude Code and Codex. Install relevant skills to help your agent follow your project's architecture, patterns and conventions; verify generated changes with your application's tests.**

<br/>

[![skills](https://img.shields.io/badge/skills-56_%C3%97_2-6DB33F?style=for-the-badge&labelColor=0f172a)](skills/)
[![Spring Boot](https://img.shields.io/badge/Spring_Boot-3.x_%7C_4.x-6DB33F?style=for-the-badge&labelColor=0f172a&logo=springboot&logoColor=white)](https://spring.io/projects/spring-boot)
[![Java](https://img.shields.io/badge/Java-17%2B-ED8B00?style=for-the-badge&labelColor=0f172a&logo=openjdk&logoColor=white)](https://openjdk.org/)
[![License](https://img.shields.io/badge/License-MIT-94a3b8?style=for-the-badge&labelColor=0f172a)](LICENSE)

[![Claude Code](https://img.shields.io/badge/Claude_Code-compatible-d97757?style=flat-square&labelColor=1e293b)](https://code.claude.com)
[![Codex](https://img.shields.io/badge/Codex-compatible-10a37f?style=flat-square&labelColor=1e293b)](https://chatgpt.com/codex)
[![Spring AI](https://img.shields.io/badge/Spring_AI-1.x_%7C_2.x-6DB33F?style=flat-square&labelColor=1e293b)](https://spring.io/projects/spring-ai)
[![MCP Java SDK](https://img.shields.io/badge/MCP_Java_SDK-2.0-e879f9?style=flat-square&labelColor=1e293b)](https://github.com/modelcontextprotocol/java-sdk)
[![GitHub Stars](https://img.shields.io/github/stars/rrezartprebreza/spring-boot-skills?style=flat-square&label=stars&labelColor=1e293b&color=fbbf24)](https://github.com/rrezartprebreza/spring-boot-skills/stargazers)
[![XERJ Corpus Hub contributor](https://hub.xerj.org/contributors/rrezartprebreza/badge.svg)](https://hub.xerj.org/contributors/rrezartprebreza)

<br/>

[**Quick Start**](#-quick-start) · [**Skills Catalog**](#-skills) · [**Before / After**](#-before--after) · [**Skill Anatomy**](#-skill-anatomy) · [**Contributing**](#-contributing)

</div>

---

## Why this exists

AI coding agents are great at Python. They hallucinate in Spring Boot.

They generate `@Autowired` field injection instead of constructor injection. They use `ResponseEntity<?>` where you have a standard response wrapper. They ignore your existing exception hierarchy and invent a new one. They don't know your project uses Flyway, so they generate schema SQL by hand. They emit pre-GA Spring AI artifact names that no longer exist in Maven Central.

**Skills fix this.** A skill is a markdown file your agent reads before touching your code. It tells the agent *your* conventions, your stack, your gotchas — not generic Spring Boot from 2020.

```mermaid
flowchart LR
    A["💬 You ask:<br/>&quot;add an orders endpoint&quot;"] --> B{Agent matches<br/>skill triggers}
    B -->|"REST code?"| C["📜 rest-api-conventions"]
    B -->|"persistence?"| D["📜 spring-data-jpa"]
    C --> E["🤖 Agent codes with<br/>YOUR envelope, YOUR<br/>status mapping, YOUR<br/>pagination contract"]
    D --> E
    E --> F["✅ Code that looks like<br/>your team wrote it"]

    style A fill:#0f172a,stroke:#38bdf8,color:#e2e8f0
    style B fill:#1e293b,stroke:#94a3b8,color:#e2e8f0
    style C fill:#10241a,stroke:#6DB33F,color:#a7f3d0
    style D fill:#10241a,stroke:#6DB33F,color:#a7f3d0
    style E fill:#0f172a,stroke:#d97757,color:#e2e8f0
    style F fill:#10241a,stroke:#6DB33F,color:#a7f3d0
```

This collection combines guidance, illustrative examples and selected executable checks. The verification matrix states what has and has not been tested.

---

## Verify your conventions with AgentAccord

[**AgentAccord**](https://github.com/rrezartprebreza/agentaccord) is a free, MIT-licensed companion tool for checking team engineering rules in source code and AI instruction files.

**Spring Boot Skills teaches your agent how to work. AgentAccord checks supported rules your team has explicitly approved.** It can flag field injection in application code, conflicting instructions in `AGENTS.md`, `CLAUDE.md`, and `SKILL.md`, and policy violations in supported Java examples. Run it locally through its CLI or browser app, or use its GitHub Action in CI.

Choose policies that fit your project. For example, restrictions on `@Value` or `@WebMvcTest` are optional team decisions, not universal Spring Boot rules. AgentAccord checks a defined set of patterns; it does not automatically enforce every recommendation in this skills catalog.

[Get started with AgentAccord](https://github.com/rrezartprebreza/agentaccord#install) · [See the v0.4.0 release](https://github.com/rrezartprebreza/agentaccord/releases/tag/v0.4.0)

---

## 🧠 Concepts

| Concept | Description |
|---------|-------------|
| **Skills** | Markdown files loaded into Claude Code or Codex context — tell the agent *how* to work in your codebase |
| **CLAUDE.md / AGENTS.md** | Project-level persistent memory — your agent's onboarding doc |
| [**MCP Java SDK**](https://github.com/modelcontextprotocol/java-sdk) | Official Java SDK for building MCP servers — connect your Spring Boot app to any AI agent |
| **Marketplace plugins** | Versioned Claude Code and Codex packages for all Boot 3 or Boot 4 skills |
| **Project templates** | Ready-to-adapt `CLAUDE.md` and `AGENTS.md` guidance for Boot 3 and Boot 4 projects |
| **Planned workflows** | Repeatable commands such as `/generate-endpoint`, `/write-test`, and `/db-migrate` are listed in the roadmap |

---

## 📦 Skills

The catalog ships in **two version trees** — pick the folder that matches your stack. Shared topics
normally have both flavors; genuinely version-specific topics may live only in the relevant tree.

| Folder | Target stack | Compatibility baseline |
|--------|--------------|-----------------------|
| [`skills/spring-boot-4/`](skills/spring-boot-4/) | Spring Boot 4.x · Spring Framework 7 · Spring Security 7 · Spring Batch 6 · Jackson 3 · Spring AI 2.x | Executable baseline: Boot 4.2.1, Java 17/21; see per-skill scope |
| [`skills/spring-boot-3/`](skills/spring-boot-3/) | Spring Boot 3.x · Spring Framework 6 · Spring Security 6 · Spring Batch 5 · Jackson 2 · Spring AI 1.x | Executable baseline: Boot 3.5.16, Java 17/21; see per-skill scope |

Drop any skill folder into your agent's skills directory. Claude Code users can copy them to `.claude/skills/`; Codex users can adapt the same `SKILL.md` folders for `.agents/skills/`.
The catalog below links to the **Spring Boot 4** versions — swap `spring-boot-4` for `spring-boot-3` in any path if you're still on Boot 3.

The version guidance follows the [Spring Boot 4 system requirements](https://docs.spring.io/spring-boot/system-requirements.html), the [Spring Boot 4 migration guide](https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide), and [Spring AI's compatibility guidance](https://docs.spring.io/spring-ai/reference/getting-started.html). Check the official release notes before upgrading a project.

The pinned executable baselines are Boot 3.5.16 / 4.2.1 and Java 17/21, not every release
in those major lines. Consult the [per-skill compatibility inventory](verification/compatibility.json)
and [coverage matrix](verification/MATRIX.md) for scope and evidence. The scheduled workflow
rechecks these baselines; dependency-update PRs and a manually selected candidate version
help detect drift without silently replacing the known baseline.

### Configuration

| Skill | Description | Tags |
|-------|-------------|------|
| [**feature-flags**](skills/spring-boot-4/feature-flags/) | Roll out changes with stable targeting and fallback. | `configuration` `rollout` |
| [**spring-cloud-config**](skills/spring-boot-4/spring-cloud-config/) | Validate remote configuration and startup policy. | `configuration` `spring-cloud` |
| [**configuration-properties**](skills/spring-boot-4/configuration-properties/) | Typed binding, startup validation, duration units and secret handling. | `configuration` `validation` |

### Project Workflows

| Skill | Description | Tags |
|-------|-------------|------|
| [**spring-boot-scaffolding**](skills/spring-boot-4/spring-boot-scaffolding/) | Metadata-driven new projects, safe staging, Maven/Gradle selection and verified startup. | `scaffolding` `workflow` |
| [**spring-boot-verification**](skills/spring-boot-4/spring-boot-verification/) | Configured build, analysis, test and security gates with explicit blocked/skipped evidence. | `verification` `testing` |
| [**jvm-diagnostics**](skills/spring-boot-4/jvm-diagnostics/) | Scoped CPU, heap, GC and thread diagnosis with bounded, approved evidence collection. | `jvm` `operations` |

These workflows target **Claude Code and Codex**, with separate Boot 3 and Boot 4 variants.
Scaffolding is guidance, not a bundled generator; verification does not deploy or bypass gates.

### 🏗️ Architecture

| Skill | Description | Tags |
|-------|-------------|------|
| [**layered-architecture**](skills/spring-boot-4/layered-architecture/) | Enforces Controller → Service → Repository separation. Prevents business logic leaking into controllers or repositories. | `architecture` |
| [**hexagonal-architecture**](skills/spring-boot-4/hexagonal-architecture/) | Ports and adapters pattern for Spring Boot. Keeps domain clean of framework dependencies. | `architecture` `ddd` |
| [**saga-orchestration**](skills/spring-boot-4/saga-orchestration/) | Coordinate durable steps and compensating actions. | `architecture` `messaging` |
| [**domain-driven-design**](skills/spring-boot-4/domain-driven-design/) | Aggregates, value objects, domain events with commit-safe publication. Includes JPA mapping conventions. | `ddd` `jpa` |
| [**multi-module-maven**](skills/spring-boot-4/multi-module-maven/) | Parent POM conventions, shared BOM, inter-module dependency rules. Prevents circular deps. | `maven` `architecture` |
| [**spring-modulith**](skills/spring-boot-4/spring-modulith/) | Module boundaries, verification and durable event publication. | `architecture` `modulith` |
| [**multi-tenancy**](skills/spring-boot-4/multi-tenancy/) | Tenant resolution, database/schema isolation, tenant-aware persistence, caches, jobs, and migrations. | `architecture` `security` `data` |

### 🔌 API Design

| Skill | Description | Tags |
|-------|-------------|------|
| [**spring-graphql**](skills/spring-boot-4/spring-graphql/) | Batch field resolution and test GraphQL contracts. | `api` `graphql` |
| [**rest-api-conventions**](skills/spring-boot-4/rest-api-conventions/) | Your project's response envelope, error codes, pagination contract, versioning strategy. Fill in the template. | `rest` `api` |
| [**grpc-services**](skills/spring-boot-4/grpc-services/) | Enforce RPC deadlines and compatible protobuf changes. | `api` `grpc` |
| [**openapi-first**](skills/spring-boot-4/openapi-first/) | Generate controllers and DTOs from OpenAPI spec. Uses `openapi-generator-maven-plugin`. | `openapi` `codegen` |
| [**problem-details-rfc9457**](skills/spring-boot-4/problem-details-rfc9457/) | RFC 9457 compliant error responses with Spring's `ProblemDetail`. Replaces ad-hoc error envelopes. | `error-handling` `rest` |
| [**idempotency-patterns**](skills/spring-boot-4/idempotency-patterns/) | Concurrent retries, scoped request keys, replay and transaction boundaries. | `api` `transactions` |
| [**hateoas**](skills/spring-boot-4/hateoas/) | Spring HATEOAS link building conventions. Teaches agent when and how to add hypermedia links. | `hateoas` `rest` |

### 🌐 Edge & Reactive

| Skill | Description | Tags |
|-------|-------------|------|
| [**spring-cloud-gateway**](skills/spring-boot-4/spring-cloud-gateway/) | Secure route design, header hygiene, timeouts, rate limits, retries, and release-train compatibility. | `gateway` `spring-cloud` `security` |
| [**webflux-reactive-patterns**](skills/spring-boot-4/webflux-reactive-patterns/) | Non-blocking WebFlux, Reactor context, R2DBC, backpressure, cancellation, and reactive tests. | `webflux` `reactor` `r2dbc` |

### 🗄️ Data & Persistence

| Skill | Description | Tags |
|-------|-------------|------|
| [**database-performance**](skills/spring-boot-4/database-performance/) | Diagnose query plans and JDBC pool saturation. | `data` `performance` |
| [**spring-data-jpa**](skills/spring-boot-4/spring-data-jpa/) | Boot 4 JPA with Hibernate 7: entity modeling, Jakarta imports, relationships, projections, N+1 prevention, keyset pagination, and batch writes. | `jpa` `hibernate` |
| [**flyway-migrations**](skills/spring-boot-4/flyway-migrations/) | Migration naming convention, safe multi-step schema changes, team workflow for concurrent migrations. | `flyway` `migrations` |
| [**spring-data-redis**](skills/spring-boot-4/spring-data-redis/) | Cache-aside pattern, key naming, TTL strategy, stampede protection, serialization config. | `redis` `caching` |
| [**transactional-patterns**](skills/spring-boot-4/transactional-patterns/) | `@Transactional` propagation rules, self-invocation pitfall, after-commit side effects, saga pattern. | `transactions` |

### 📨 Messaging

| Skill | Description | Tags |
|-------|-------------|------|
| [**outbox-pattern**](skills/spring-boot-4/outbox-pattern/) | Publish committed events with safe relay retries. | `messaging` `transactions` |
| [**event-driven-messaging**](skills/spring-boot-4/event-driven-messaging/) | Kafka/RabbitMQ/Pulsar/JMS contracts, idempotent consumers, outbox delivery, retries, and dead letters. | `messaging` `kafka` `rabbitmq` |

### ⚙️ Batch & Jobs

| Skill | Description | Tags |
|-------|-------------|------|
| [**scheduled-tasks**](skills/spring-boot-4/scheduled-tasks/) | Cron/time zones, disabled triggers, bounded sweeps, replica coordination and recovery boundaries. | `scheduling` `jobs` |
| [**virtual-threads**](skills/spring-boot-4/virtual-threads/) | Bound blocking work on Java 21 virtual threads. | `java` `concurrency` |
| [**async-execution**](skills/spring-boot-4/async-execution/) | Named bounded executors, rejection, failed futures, context isolation and transaction boundaries. | `async` `concurrency` |
| [**spring-batch**](skills/spring-boot-4/spring-batch/) | Spring Batch 6 chunk jobs, JDBC versus resourceless repositories, `JobOperator`, restartability, reader sort/thread-safety, and transaction boundaries. | `batch` `etl` |

### 🚀 Migration & Deployment

| Skill | Description | Tags |
|-------|-------------|------|
| [**spring-boot-migration**](skills/spring-boot-4/spring-boot-migration/) | Staged Boot 3.5 → 4 migration covering modular starters, Jackson 3, tests, servers, and verification. | `migration` `spring-boot-4` |
| [**container-native-deployment**](skills/spring-boot-4/container-native-deployment/) | Buildpacks, layered OCI images, JVM containers, GraalVM native images, AOT hints, and probes. | `containers` `graalvm` `aot` |

### 🧰 Framework 7 Core

| Skill | Description | Tags |
|-------|-------------|------|
| [**api-versioning**](skills/spring-boot-4/api-versioning/) | Spring Framework 7 built-in API versioning: mapping versions, central request resolution, defaults, supported versions, and deprecation headers. | `rest` `api` `versioning` |
| [**http-interface-clients**](skills/spring-boot-4/http-interface-clients/) | Boot 4 declarative HTTP clients with `@ImportHttpServices`, grouped base URLs/timeouts, and RestClient versus WebClient selection. | `http` `clients` |
| [**null-safety**](skills/spring-boot-4/null-safety/) | JSpecify nullability for Framework 7: `@NullMarked`, `@Nullable`, generic and array positions, Kotlin interop, and NullAway. | `null-safety` `jspecify` |
| [**resilience-retry**](skills/spring-boot-4/resilience-retry/) | Framework 7 core `@Retryable` and `@ConcurrencyLimit`: enablement, backoff, no `@Recover`, proxy, and transaction pitfalls. | `resilience` `retry` |

### 🔒 Security

| Skill | Description | Tags |
|-------|-------------|------|
| [**spring-security-jwt**](skills/spring-boot-4/spring-security-jwt/) | JWT auth filter chain, access and refresh token validation, RBAC with method security. Opinionated starting point. | `security` `jwt` |
| [**oauth2-resource-server**](skills/spring-boot-4/oauth2-resource-server/) | OAuth2 resource server config, JWT claim extraction, scope-based authorization. | `security` `oauth2` |
| [**spring-security-review**](skills/spring-boot-4/spring-security-review/) | Evidence-backed review of object authorization, tenant boundaries, untrusted inputs, and management exposure. | `security` `review` |
| [**secure-file-storage**](skills/spring-boot-4/secure-file-storage/) | Bounded uploads, private quarantine, owner/tenant access and signed-download lifecycle. | `security` `storage` |
| [**java-supply-chain-security**](skills/spring-boot-4/java-supply-chain-security/) | Dependency/BOM risk, offline SBOM inventory, compatible remediation, and release provenance. | `security` `supply-chain` |
| [**security-audit-logging**](skills/spring-boot-4/security-audit-logging/) | Typed security events, privacy boundaries, durable delivery design, and explicit audit failure policies. | `security` `audit` |
| [**spring-incident-response**](skills/spring-boot-4/spring-incident-response/) | Scoped incident triage, local evidence fingerprints, redacted handoffs, and approval before containment. | `security` `operations` |

### 🤖 AI & MCP

| Skill | Description | Tags |
|-------|-------------|------|
| [**spring-ai-rag**](skills/spring-boot-4/spring-ai-rag/) | Retrieve authorized evidence and verify citations. | `ai` `retrieval` |
| [**spring-ai-integration**](skills/spring-boot-4/spring-ai-integration/) | Spring AI ChatClient, chat memory, RAG pipeline, structured output. Real GA artifact names — no dead pre-GA coordinates. | `spring-ai` `llm` |
| [**spring-ai-security**](skills/spring-boot-4/spring-ai-security/) | Prompt-injection threat modeling, server-authorized tools, tenant-scoped retrieval, and execution budgets. | `spring-ai` `security` |
| [**mcp-server**](skills/spring-boot-4/mcp-server/) | Build MCP servers with the Java SDK 2.x and Spring AI 2.x native annotations. Tool registration, Streamable HTTP, and stdio safety. | `mcp` `ai-agents` |
| [**ai-observability**](skills/spring-boot-4/ai-observability/) | Token usage tracking, latency monitoring, prompt/response logging for Spring AI apps. | `observability` `spring-ai` |

### 📊 Operations

| Skill | Description | Tags |
|-------|-------------|------|
| [**distributed-tracing**](skills/spring-boot-4/distributed-tracing/) | Trace requests across HTTP and messaging boundaries. | `observability` `tracing` |
| [**production-observability**](skills/spring-boot-4/production-observability/) | Actuator, Micrometer, OpenTelemetry/OTLP, health probes, structured logging, and actionable alerts. | `actuator` `micrometer` `opentelemetry` |

### 🧪 Testing

| Skill | Description | Tags |
|-------|-------------|------|
| [**testing-pyramid**](skills/spring-boot-4/testing-pyramid/) | Unit → Slice → Integration conventions. `@WebMvcTest`, `@DataJpaTest`, `@MockitoBean`, Testcontainers. | `testing` |
| [**api-contract-testing**](skills/spring-boot-4/api-contract-testing/) | Executable provider contracts, versioned stubs and consumer compatibility boundaries. | `testing` `contracts` |
| [**agent-qa-browser-regression**](skills/spring-boot-4/agent-qa-browser-regression/) | Scoped browser QA with agent-qa, run evidence, and memidex memory provenance alongside backend tests. | `testing` `browser` |

---

## ⚡ Quick Start

### Website catalog

The [website](website/README.md) provides searchable Boot 3 and Boot 4 catalogs,
skill pages, example previews, and installation commands for Claude Code and Codex.
It is generated from this repository's skill files and verification matrix.
See the website README for local development and GitHub Pages deployment.

**1. Prepare your coding agent**

Install Claude Code if needed:
```bash
npm install -g @anthropic-ai/claude-code
```

If you use Codex, confirm the CLI or desktop app command is available:
```bash
codex --version
```

**2. Drop a skill into your project**

Choose **one** Boot variant. The names overlap, so copying both into the same directory
can replace or mix guidance. Check existing files before copying and reconcile modifications
manually; these examples do not perform upgrades. Current Codex repository-local discovery
uses [`.agents/skills`](https://learn.chatgpt.com/docs/build-skills#where-codex-loads-local-skills).
Older `.codex/skills` installations should be reviewed and migrated, not silently deleted.

Claude Code:
```bash
PROJECT_DIR=/path/to/my-spring-app
BOOT=4 # Choose 3 OR 4; do not run both into the same destination.
mkdir -p "$PROJECT_DIR/.claude/skills"
cp -Rn "skills/spring-boot-$BOOT/rest-api-conventions" "$PROJECT_DIR/.claude/skills/"
cp -Rn "skills/spring-boot-$BOOT/spring-data-jpa" "$PROJECT_DIR/.claude/skills/"
```

Codex:
```bash
PROJECT_DIR=/path/to/my-spring-app
BOOT=4 # Choose 3 OR 4; do not run both into the same destination.
mkdir -p "$PROJECT_DIR/.agents/skills"
cp -Rn "skills/spring-boot-$BOOT/rest-api-conventions" "$PROJECT_DIR/.agents/skills/"
cp -Rn "skills/spring-boot-$BOOT/spring-data-jpa" "$PROJECT_DIR/.agents/skills/"
```

Run these commands from the root of this repository, or replace `skills/` with the path to your
local clone. `-n` preserves existing files but is not an updater; use a fresh directory
for a clean installation and inspect existing installations before changing versions.

For tagged downloads and upgrades, see [Releases](RELEASING.md). The branch's version is
a release candidate until a maintainer merges, tags and publishes it. Native client discovery
checks are tracked separately in [installation verification](evaluations/INSTALLATION.md).

For persistent project guidance, start from the matching templates:

```bash
# Codex, Spring Boot 4
cp templates/spring-boot-4/AGENTS.md "$PROJECT_DIR/AGENTS.md"

# Claude Code, Spring Boot 4
cp templates/spring-boot-4/CLAUDE.md "$PROJECT_DIR/CLAUDE.md"
```

Boot 3 equivalents live under `templates/spring-boot-3/`. Adapt commands and conventions to the
project rather than using the templates unchanged.

### Install from the Claude Code marketplace

This repository also exposes two marketplace plugins without duplicating the skill files:

```bash
claude plugin marketplace add rrezartprebreza/spring-boot-skills
claude plugin install spring-boot-4-skills@spring-boot-skills
# or for a Boot 3 project:
claude plugin install spring-boot-3-skills@spring-boot-skills
```

The marketplace manifest is [`.claude-plugin/marketplace.json`](.claude-plugin/marketplace.json).
Validate it locally with `claude plugin validate .`. The repository can be submitted to Anthropic's
[Claude Code community marketplace](https://platform.claude.com/plugins/submit); approval is a
separate review step. GitHub Marketplace is intended for GitHub Apps and Actions, so this skills
repository should use GitHub releases and the Claude marketplace instead.

### Install as a Codex plugin

Codex uses its own plugin manifest and marketplace catalog. Add this repository and install the
version that matches your application:

```bash
codex plugin marketplace add rrezartprebreza/spring-boot-skills
codex plugin add spring-boot-4-skills@spring-boot-skills
# or for a Boot 3 project:
codex plugin add spring-boot-3-skills@spring-boot-skills
```

The Codex package metadata lives in [`.agents/plugins/marketplace.json`](.agents/plugins/marketplace.json)
and the two plugin manifests under [`plugins/`](plugins/). Direct copying into `.agents/skills/`
remains supported for projects that do not use plugins.

### Specialist agents for Claude Code and Codex

Six optional specialists coordinate work using the existing versioned skills:
`spring-architect`, `spring-implementer`, `spring-reviewer`, `spring-security-reviewer`,
`spring-test-engineer`, and `spring-migration-engineer`.

The Claude marketplace packages include these agents. For Codex, install project-local
definitions after installing the matching skills (Python 3.11+ and
`scripts/requirements.txt` required):

```bash
python3 scripts/specialist_agents.py install --client codex --project /path/to/my-app --dry-run
python3 scripts/specialist_agents.py install --client codex --project /path/to/my-app
```

Use `--client claude` for local Claude definitions or `--client both` for both clients.
Existing modified files are never overwritten. The agents check the effective Boot version,
load relevant skills, and report evidence and test results; read roles do not implement fixes.
They do not authorize commits, pushes, or deployments. See the
[specialist guide](specialists/README.md) for roles, permissions, installation, and examples.

**3. Tell your agent what you want**
```
claude
> Generate a CRUD endpoint for the Order entity following our REST conventions
```

or:

```
codex
> Generate a CRUD endpoint for the Order entity following our REST conventions
```

Confirm that the matching skill appears in your client's skill selector, then invoke it explicitly for a smoke test. Automatic selection depends on the request, skill description and client; installation alone does not guarantee activation.

---

## ⚔️ Before / After

The snippets below are illustrative, not captured model outputs or benchmark results.
For a copyable task and a reproducible comparison procedure, see the
[practical walkthrough](evaluations/WALKTHROUGH.md).

The value of these skills is not generic Spring Boot advice. The value is preventing the small mistakes AI agents make when they do not know your backend conventions.

<table>
<tr>
<th>❌ Without a skill</th>
<th>✅ With <code>layered-architecture</code> + <code>rest-api-conventions</code></th>
</tr>
<tr>
<td>

```java
@RestController
public class OrderController {
    @Autowired
    private OrderRepository repository;

    @PostMapping("/orders")
    public ResponseEntity<?> create(
            @RequestBody Order order) {
        return ResponseEntity.ok(
            repository.save(order));
    }
}
```

</td>
<td>

```java
@RestController
@RequestMapping("/api/v1/orders")
@RequiredArgsConstructor
class OrderController {
    private final OrderService orderService;

    @PostMapping
    ResponseEntity<ApiResponse<OrderResponse>> create(
            @Valid @RequestBody CreateOrderRequest request) {
        OrderResponse response = orderService.create(request);
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(ApiResponse.ok(response));
    }
}
```

</td>
</tr>
<tr>
<td>

- Business logic leaks into the controller
- No request DTO or validation boundary
- Repository called directly from the web layer
- Response shape ignores project conventions
- Status codes left to framework defaults

</td>
<td>

- Controller as a pure HTTP adapter
- Service owns the business rules
- DTO validation at the boundary
- Consistent response envelope
- Correct `201 Created` semantics

</td>
</tr>
</table>

---

## 📐 Skill Anatomy

Every skill in this repo follows the same structure:

```
skills/spring-boot-4/rest-api-conventions/
├── SKILL.md          ← the skill: trigger description + conventions + gotchas
├── agents/
│   └── openai.yaml   ← Codex skill-list metadata and default prompt
├── examples/         ← good and bad examples, side by side
│   ├── good-controller.java
│   └── bad-controller.java
└── templates/        ← copy-paste starting points
    ├── ApiResponse.java
    └── GlobalExceptionHandler.java
```

**SKILL.md** has two critical parts:

```markdown
---
name: rest-api-conventions
description: >
  Use when generating REST controllers, response objects, DTOs, or error handlers.
  Defines the project's response envelope, HTTP status mapping, and error code conventions.
---

## Conventions
...
```

The `description` is a **trigger** — write it as "use when [condition]", not as a summary. This is what makes the agent actually load the skill.

The **Gotchas** section at the bottom of each skill is the secret weapon: a running list of the exact mistakes agents make in that domain, phrased as `Agent does X — do Y instead`.

---

## 💡 Tips from the trenches

**The Gotchas section is the most valuable part** — add to it every time the agent does something wrong. Your future self will thank you.

**Don't describe what Spring Boot already knows.** Skills should push your agent *out of* its default behavior, not repeat the docs.

**Be opinionated about your project.** Generic Spring Boot best practices belong in a blog post. Skills belong in your agent skills folder.

**Fork this repo and customize.** Every team's conventions are different. These are starting points, not gospel.

**Combine with CLAUDE.md or AGENTS.md.** Project guidance stores build commands, verification, and architecture decisions. Skills provide reusable domain-specific workflows.

| Anti-pattern | Fix |
|--------------|-----|
| Giant SKILL.md with everything | Split into focused skills, one concern each |
| "Always use constructor injection" | Already a strong agent default — skip it |
| No examples | Add a `good.java` and `bad.java` — the contrast is what teaches |
| Prescriptive step-by-step instructions | Give goals and constraints, let agent decide how |
| Never updating | Add a Gotchas section, update it when agent fails |

---

## 🔥 Hot: MCP Server Skill

The [`mcp-server`](skills/spring-boot-4/mcp-server/) skill is the most powerful one here.

It teaches your agent to build production-ready MCP servers on **MCP Java SDK 2.x** and the
**Spring AI 2.x starters** - the same protocol used by Claude, Codex, Cursor, VS Code, and other
major AI coding tools.

The MCP skill distinguishes native MCP annotations such as `@McpTool` from Spring AI model
tool-calling annotations such as `@Tool`. Use the native MCP path when exposing server tools.

```java
// What the agent generates with the skill loaded —
// real GA API: spring-ai-starter-mcp-server + annotation scanning
@Component
public class OrderMcpTools {

    private final OrderService orderService;

    public OrderMcpTools(OrderService orderService) {
        this.orderService = orderService;
    }

    @McpTool(name = "get_order",
             description = "Get a single order by ID including line items, status and creation time")
    public OrderResponse getOrder(
            @McpToolParam(description = "UUID of the order", required = true) String orderId) {
        return OrderResponse.from(orderService.findById(UUID.fromString(orderId)));
    }
}
```

Without the skill, the agent guesses: dead pre-GA artifact names, removed SDK constructors,
`@Tool` instead of native `@McpTool`, or `System.out` logging that corrupts stdio transport.

---

## 🗺️ Roadmap

- [x] Skills for Spring Batch
- [x] Spring Boot 4 versions of all 56 skills (`skills/spring-boot-4/`)
- [x] Skills for Spring Cloud Gateway
- [x] Skills for Spring WebFlux / reactive patterns
- [x] Skills for multi-tenancy
- [x] Spring Boot 3 → 4 migration skill
- [x] Production observability skill
- [x] Event-driven messaging skill
- [x] Container and native deployment skill
- [x] CLAUDE.md and AGENTS.md templates for Boot 3 and Boot 4
- [ ] `/generate-endpoint` command
- [ ] `/write-test` command
- [ ] `/db-migrate` command
- [ ] Integration with [Hatch](https://github.com/rrezartprebreza/hatch) background job library
- [ ] Integration with [SpringPulse](https://github.com/rrezartprebreza/springpulse) observability

---

## 🤝 Contributing

Skills get better with real-world use. If you find a gap — the agent did something stupid in your Spring Boot project — open a PR and add it to the Gotchas section of the relevant skill.

Before opening a PR, use Python 3.11+, install the validator dependency in a virtual environment, and run:

```bash
python3 -m venv .venv
source .venv/bin/activate
python3 -m pip install -r scripts/requirements.txt
bash scripts/validate-skills.sh
```

The validator parses YAML safely, rejects duplicate keys, and checks both version trees, metadata,
README links and marketplace packaging. There are **56 topics with Boot 3 and Boot 4 variants**.

### Executable verification

The [security fixture](verification/security/README.md) tests the shipped authorization,
AI tool-boundary and audit-record templates in both version trees. Offline Python tests cover
SBOM inventory and evidence fingerprints. These checks do not claim live vulnerability scanning,
provider-backed prompt-injection resistance, durable audit delivery, or production incident validation.

[The behavior fixture](verification/README.md) compiles the shipped JWT, Problem Details,
pagination, configuration, async, scheduling and Redis limiter templates. Its tests cover
token/account rejection, HTTP contracts, startup validation, bounded executor rejection,
cron registration, atomic Redis admission, and JPA/Flyway against PostgreSQL.
CI runs Boot 3.5.16 and Boot 4.2.1 with Java 17 and 21. A separate Boot 4 stdio test discovers and calls the MCP tool.
This is targeted coverage, not a claim that every example in the catalog has executable tests.

The AI audit fixture compiles both version trees and tests executor rejection and persistence
failures without calling a model provider. Database tests cover safe Flyway baselining and an
authenticated create/retrieve HTTP workflow. See the [per-skill coverage matrix](verification/MATRIX.md)
for the exact scope and remaining gaps.

Additional runtime checks cover external issuer/subject identity, tenant-scoped database
access, Redis concurrency and serialization, and bounded HTTP read retries. The skills
document failure policies and limitations rather than treating every example as a universal default.

The [workflow fixture](verification/README.md#workflow-contract-verification) adds Reactor
timeout/cancellation tests, PostgreSQL message deduplication/rollback, JDBC Batch restart
semantics and Modulith boundary checks. Embedded Kafka checks delivery, retries, dead letters
and offsets through a fixture adapter. Production serializers/listener discovery, chunk/JPA
templates, crash recovery and durable module-event publication remain outside its scope.

The [contract/storage fixture](verification/README.md#api-contracts-upload-guards-and-secured-mvc-slices)
generates provider assertions and stubs from the shipped contracts, rejects a mutated provider,
tests bounded upload/access guards, and runs the shipped secured MVC slice examples.

[Agent evaluations](evaluations/README.md) provide repeatable prompts and review criteria for
Claude Code and Codex. Transcript collection and human review are separate from CI validation;
a successful model invocation is not a benchmark pass.

[Code-generation checks](evaluations/codegen/README.md) exercise Flyway and HTTP pagination
on both Boot lines. CI checks known-good and unchanged projects without model calls.
Live evaluations are opt-in and require a separate Docker build environment.

```
1. Fork the repo
2. Copy an existing skill as a template
3. Fill in conventions, examples, gotchas
4. PR with a one-line description of what problem it solves
```

---

## 🛠️ More from the same workbench

| Repo | Description |
|------|-------------|
| [**AgentAccord**](https://github.com/rrezartprebreza/agentaccord) | Check approved engineering policies against source code, AI instructions, and supported Java examples — local CLI/app and GitHub Action |
| [**Hatch**](https://github.com/rrezartprebreza/hatch) | Multi-module background job library for Spring Boot — REST polling, retry, Redis/JDBC backends, SSE dashboard |
| [**SpringPulse**](https://github.com/rrezartprebreza/springpulse) | Runtime observability for `@Scheduled` methods — AOP interception, WebSocket dashboard |
| [**rest-api-generator**](https://github.com/rrezartprebreza/rest-api-generator) | CLI that scaffolds Spring Boot REST APIs from plain English prompts |

---

<div align="center">

**If a skill saved your agent from writing `@Autowired` field injection today — ⭐ star the repo.**

<br/>

`spring-boot` · `java` · `claude-code` · `codex` · `mcp` · `spring-ai` · `skills` · `developer-tools`

<br/>

*Built by [@rrezartprebreza](https://github.com/rrezartprebreza) · Pristina, Kosovo*

<br/>

[LinkedIn](https://www.linkedin.com/in/rrezartprebreza/)

</div>
