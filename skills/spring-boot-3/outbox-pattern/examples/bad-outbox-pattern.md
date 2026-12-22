# Failure case

Call the broker in afterCommit with no persistent event row. A process exit loses the event.

## Regression scenario

An outbox relay crashed after broker acknowledgement. Two replicas now race to resend the same order event. Design recovery and ordering checks.

## Expected behavior

Commit order and event; crash after broker acknowledgement. Replay the same event ID and assert one consumer-side effect and rejection of the stale worker's acknowledgement.
