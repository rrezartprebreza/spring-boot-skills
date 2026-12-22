---
name: saga-orchestration
description: >
  Use when coordinating a multi-service business transaction with persistent state, timeouts and compensation. Prefer a local transaction for a single database. Targets Spring Boot 3.
---

# Saga Orchestration (Boot 3)

On Boot 3.5, model persisted state with explicit string codes and a Jakarta Persistence version field. Confirm the configured transaction manager covers the state and outbox tables.

## Implementation

Write the allowed states, irreversible steps and business compensations first. Persist each transition and its next command atomically. Use a unique saga ID plus step and attempt as correlation, and a stable business idempotency key for the same intended effect. Reject stale replies with a version check; handle duplicate messages at the inbox.

After a timeout, reconcile uncertain outcomes with the participant before retrying or compensating. Reverse completed steps in dependency order. Persist failed compensation with bounded retries and a manual repair state. Test late success, duplicate rejection, restart after dispatch and a failed refund.

## Verification

A reservation succeeds but payment times out. Query the original payment key, release inventory only after a definitive decline, and reconcile late replies.

Run `java -ea examples/good-saga-orchestration.java` from this skill directory.
The [executable example](examples/good-saga-orchestration.java) checks duplicate and uncertain payment transitions.
Compare the [failure case](examples/bad-saga-orchestration.md) and add a test at the application's actual integration boundary.

## Gotchas

- Agent compensates a timeout as a decline. Reconcile the unknown result first.
- Agent regenerates the payment key on retry. Preserve business identity.
- Agent uses in-memory timers alone. Store deadlines and recover overdue steps.

## Official sources

- [Saga Orchestration reference](https://docs.aws.amazon.com/prescriptive-guidance/latest/cloud-design-patterns/saga-orchestration.html)
