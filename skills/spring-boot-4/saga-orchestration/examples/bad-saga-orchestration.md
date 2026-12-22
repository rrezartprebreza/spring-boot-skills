# Failure case

Start a database transaction around remote calls and assume rollback will issue refunds.

## Regression scenario

Payment timed out after reservation. A late payment success races a compensation timer. How should we recover after restarting the orchestrator?

## Expected behavior

A reservation succeeds but payment times out. Query the original payment key, release inventory only after a definitive decline, and reconcile late replies.
