---
name: distributed-tracing
description: >
  Use when tracking lost parent spans, missing trace IDs or duplicate OpenTelemetry spans across Spring services. For metric dashboards alone use production-observability. Targets Spring Boot 3.
---

# Distributed Tracing (Boot 3)

Use Boot 3.5 Actuator with the existing Micrometer bridge and matching exporter. Keep the tracing bridge singular; do not add a second SDK when a Java agent already owns instrumentation.

## Implementation

Inventory the inbound server, outgoing client and async handoff. Use a managed RestClient.Builder or WebClient.Builder so observation customizers run. Inject context at send time, extract at receive time and close the scope in finally. Use the configured propagator; do not assemble traceparent from MDC.

At trust boundaries start a fresh trace when policy disallows external context. Allowlist baggage independently of authentication. Record low-cardinality route templates, not concrete URLs. Check a sampled request through a stub downstream and a reused executor; the second unrelated request must not inherit the first span.

## Verification

An HTTP client sends no trace headers after a refactor to RestClient.create(). Restore the managed builder; assert one downstream child and no baggage leakage.

Run `java -ea examples/good-distributed-tracing.java` from this skill directory.
The [executable example](examples/good-distributed-tracing.java) checks bounded unmatched-route fallback.
Compare the [failure case](examples/bad-distributed-tracing.md) and add a test at the application's actual integration boundary.

## Gotchas

- Agent copies MDC to propagate a span. Use observation context and close the scope.
- Agent creates manual spans on top of automatic client instrumentation. Check span count first.
- Agent sets sampling to 100% in production to diagnose a missing parent. Reproduce with a test sampler.

## Official sources

- [Distributed Tracing reference](https://docs.spring.io/spring-boot/reference/actuator/tracing.html)
