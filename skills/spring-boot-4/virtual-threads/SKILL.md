---
name: virtual-threads
description: >
  Use when adopting virtual threads for blocking I/O, sizing concurrency limits or diagnosing carrier pinning. Not for accelerating CPU-bound work. Targets Spring Boot 4.
---

# Virtual Threads (Boot 4)

Even on Boot 4.2, a Java 17 runtime cannot create virtual threads. Check the runtime and compiler separately and verify custom executor beans have not replaced auto-configuration.

## Implementation

Trace the request through servlet, task executor and database pool. Virtual threads reduce waiting-thread cost, not the number of connections. Bound admission at each scarce resource and define a rejection or timeout response. Do not move blocking calls onto a Reactor event loop.

Review context propagation, cancellation and JVM liveness for jobs (virtual threads are daemon threads). Compare p95 latency, timeouts, queue delay and carrier pinning on the deployed JDK. For Java 21 inspect long blocking calls inside synchronized sections with JFR. Confirm interrupted calls release permits.

## Verification

Allow at most 12 concurrent remote calls despite 500 incoming requests. On saturation return a documented busy result and release permits even after exceptions.

Run `java -ea examples/good-virtual-threads.java` from this skill directory.
The [executable example](examples/good-virtual-threads.java) checks bounded admission and permit release, not virtual-thread scheduling.
Compare the [failure case](examples/bad-virtual-threads.md) and add a test at the application's actual integration boundary.

## Gotchas

- Agent pools virtual threads to cap work. Limit the resource with a semaphore.
- Agent ignores interruption. Propagate or restore it and stop work.
- Agent assumes all executors changed. Check the actual task thread and named beans.

## Official sources

- [Virtual Threads reference](https://docs.spring.io/spring-boot/reference/features/spring-application.html)
