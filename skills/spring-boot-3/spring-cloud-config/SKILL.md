---
name: spring-cloud-config
description: >
  Use when connecting Spring Cloud Config clients, diagnosing remote property precedence or planning a controlled refresh. For local binding alone use configuration-properties. Targets Spring Boot 3.
---

# Spring Cloud Config (Boot 3)

On Boot 3.5 resolve spring-cloud-starter-config through the existing compatible Spring Cloud BOM. Check for legacy bootstrap configuration before adding a Config Data import.

## Implementation

Identify application name, profiles, label and owning repository. Use spring.config.import=configserver:https://config.example.invalid for mandatory configuration; optional:configserver: is only appropriate with safe local defaults. Keep bootstrap credentials external and verify TLS. Avoid configuring both legacy bootstrap and Config Data.

Validate the effective values at startup with typed properties. Check origins without dumping secrets. Set bounded connection and read timeouts; test unavailable server, wrong label and malformed overrides. Prefer rolling restarts for changes spanning multiple beans. For live refresh validate a complete candidate before replacing a snapshot and retain the previous revision on failure.

## Verification

Set a mandatory import in production. Test server unavailability during startup and reject a refresh where read timeout is lower than the agreed connect budget.

Run `java -ea examples/good-spring-cloud-config.java` from this skill directory.
The [executable example](examples/good-spring-cloud-config.java) checks rejecting invalid configuration snapshots.
Compare the [failure case](examples/bad-spring-cloud-config.md) and add a test at the application's actual integration boundary.

## Gotchas

- Agent puts credentials in a committed import URI. Use externally supplied credentials.
- Agent assumes a refreshed bean updates every dependent object. Test the actual consumers.
- Agent treats multiple profile fetches as a retry storm. Inspect Config Data loading phases.

## Official sources

- [Spring Cloud Config reference](https://docs.spring.io/spring-cloud-config/reference/client.html)
