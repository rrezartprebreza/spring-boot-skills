---
name: database-performance
description: >
  Use when investigating slow queries, N+1 reads, lock waits, JDBC pool exhaustion or indexes using measurable evidence. Not for creating a migration without performance evidence. Targets Spring Boot 3.
---

# Database Performance (Boot 3)

On Boot 3.5 inspect Hibernate 6 generated SQL including binds and pagination. Use the existing DataSource and read-only metrics before changing Hikari settings.

## Implementation

Separate connection acquisition, lock waits, execution time and serialization. Start with sanitized query fingerprints, request counts and latency percentiles. Inspect EXPLAIN without execution first. ANALYZE executes the statement; use representative disposable data and explicit approval for expensive runs.

Compare row estimates, actual rows, loops, buffers and sort spills. For a tenant-filtered feed ordered by created_at and id, evaluate a matching composite index against write cost. Compare before/after plans and requests with skewed tenants. Budget connections across all replicas, including rolling deployments, jobs and operational headroom.

## Verification

A deployment can run six replicas at once. From 100 connections reserve 28 for maintenance and other services; the per-replica ceiling is 12, not a recommended target.

Run `java -ea examples/good-database-performance.java` from this skill directory.
The [executable example](examples/good-database-performance.java) checks replica connection ceilings, not query timing.
Compare the [failure case](examples/bad-database-performance.md) and add a test at the application's actual integration boundary.

## Gotchas

- Agent treats every sequential scan as a defect. Compare selectivity and actual work.
- Agent runs EXPLAIN ANALYZE on a live mutation. Use a disposable replay.
- Agent indexes every predicate independently. Verify the sort and leading equality keys.

## Official sources

- [Database Performance reference](https://www.postgresql.org/docs/current/using-explain.html)
