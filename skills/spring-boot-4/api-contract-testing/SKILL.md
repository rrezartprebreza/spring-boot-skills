---
name: api-contract-testing
description: >
  Use when verifying consumer/provider HTTP or messaging contracts, publishing versioned
  stubs, or preventing breaking API changes in Spring Boot 4. Not a replacement for
  authorization, database, or end-to-end tests.
---

# API Contract Testing

## Select the boundary

Inspect the effective Boot version, existing contract tooling, consumers and release process.
Preserve existing URLs, ID types, error envelopes, authentication and serializer behavior.
Do not introduce Pact alongside an established Spring Cloud Contract setup, or vice versa,
without a requirement. OpenAPI schema validation and consumer-driven contracts solve related
but different problems; an OpenAPI document alone does not prove consumer compatibility.

## Version alignment

Use the Boot 4-compatible Spring Cloud train and Contract 5.x. The fixture pairs
Boot 4.1.0 with Contract 5.0.3 and Java 17/21. Use the technology-specific MVC test
starter when loading Boot MVC slices; do not copy Boot 3 test package imports.
Use the project's BOM and align the verifier dependency and Maven plugin version.
The standalone verification fixture pins a tested pair, not every supported release.

## Producer and consumer workflow

1. Identify the consumer's required behavior. Keep stable examples and bounded matchers;
   do not replace meaningful assertions with "any string" or status-only checks.
2. Express method, path, headers, response status and required fields. Include a denied,
   missing-resource or validation case when part of the consumer's actual contract.
3. Generate producer tests against the real controller/HTTP adapter. Mock the business
   boundary only where appropriate; mocks returning the expected payload without invoking
   production mapping cannot prove provider compliance.
4. Build versioned stubs only after producer tests pass. Do not use mutable latest/SNAPSHOT
   stubs as the sole release gate.
5. Run consumer tests against those exact stubs. A successful provider build alone is not
   a consumer compatibility result.
6. Test old supported consumers against the candidate provider contract. Document intentional
   breaking changes and coordinated rollout; do not silently regenerate expectations to pass.

See [the executable contract](examples/good-order.yml). It preserves a numeric order ID
and a plain DTO. The fixture executes generated producer assertions and creates a local
stub JAR; it does not publish artifacts or prove a separately deployed consumer works.
[The bad example](examples/bad-contract.md) illustrates an ineffective test.

## Failure and security boundaries

Use synthetic identities and data. Keep real filter-chain tests for authentication, CSRF
and owner/tenant access; a standalone contract test bypasses that infrastructure.
Do not disable production security to satisfy generated tests. Where contracts require
authorization, supply a synthetic authenticated context or a local test issuer explicitly.
For event contracts, check headers/schema and payload separately from broker delivery,
ordering, retry and dead-letter semantics. A generated message does not prove delivery.

## Verification

Run the project's wrapper and inspect generated test results, not just stub creation.
In this repository run `verification/contracts` with `-Pboot4` using `verify`.
A mutation test must demonstrate that a wrong ID, status, missing field or incompatible
payload fails the actual generated assertions. Retain request/response evidence without
tokens. Never upload or publish contracts/stubs without authorization.

## Gotchas

- Agent generates stubs without running producer tests - test the provider first.
- Agent asserts only 200 - verify required payload fields, types and error contracts.
- Agent changes the consumer expectation to match a regression - preserve agreed contracts.
- Agent treats a mock-only test as security or broker verification - retain boundary tests.
- Agent adds a second contract framework unnecessarily - reuse the existing toolchain.

## Official sources

- [Spring Cloud Contract workflow](https://docs.spring.io/spring-cloud-contract/reference/getting-started/first-application.html)
- [Spring Cloud release train compatibility](https://spring.io/projects/spring-cloud#overview)
