---
name: outbox-pattern
description: >
  Use when persisting business updates and durable outbound events together or operating a polling or CDC relay. Use event-driven-messaging for broker consumer configuration. Targets Spring Boot 3.
---

# Transactional Outbox (Boot 3)

With Boot 3.5 and Hibernate 6, keep the outbox insert on the business transaction's DataSource. Verify JDBC work joins the JPA transaction with an explicit rollback test.

## Implementation

Persist the aggregate and an immutable row (event ID, aggregate ID, sequence, payload, schema version) in one local transaction. Enforce unique event IDs and aggregate sequences. Choose one publisher: CDC or an independent relay.

For polling, claim a bounded batch in a short transaction with a lease token. In PostgreSQL, SKIP LOCKED alone does not guarantee aggregate ordering: gate on the earliest unpublished sequence. Publish outside the lock, then mark sent only after broker acknowledgement and only for the current token. Back off on failure, reclaim expired leases and alarm on oldest pending age. Deduplicate by event ID in the consumer transaction.

## Verification

Commit order and event; crash after broker acknowledgement. Replay the same event ID and assert one consumer-side effect and rejection of the stale worker's acknowledgement.

Run `java -ea examples/good-outbox-pattern.java` from this skill directory.
The [executable example](examples/good-outbox-pattern.java) checks lease-token and confirmation decisions.
Compare the [failure case](examples/bad-outbox-pattern.md) and add a test at the application's actual integration boundary.

## Gotchas

- Agent uses REQUIRES_NEW for the insert. Rollback must remove both writes.
- Agent marks sent before confirmation. Preserve retryability after a timeout.
- Agent promises exactly once. Test duplicate delivery and failover.

## Official sources

- [Transactional Outbox reference](https://docs.aws.amazon.com/prescriptive-guidance/latest/cloud-design-patterns/transactional-outbox.html)
