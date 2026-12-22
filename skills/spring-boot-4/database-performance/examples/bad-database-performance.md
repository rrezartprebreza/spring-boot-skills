# Failure case

Raise maximum-pool-size on every replica before checking whether one long transaction is blocking the others.

## Regression scenario

Our slow tenant feed has a large sort. We have 100 database connections, 28 reserved, six peak replicas. Diagnose and bound pool size without changing live data.

## Expected behavior

A deployment can run six replicas at once. From 100 connections reserve 28 for maintenance and other services; the per-replica ceiling is 12, not a recommended target.
