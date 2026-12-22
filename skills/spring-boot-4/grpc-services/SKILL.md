---
name: grpc-services
description: >
  Use when implementing protobuf services, gRPC clients, interceptors, streaming or deadline propagation, not generic REST clients. Targets Spring Boot 4.
---

# gRPC Services (Boot 4)

On Boot 4.2 inspect the project's managed gRPC modules and generated Java stub versions. Check the Boot 4 registration mechanism before reusing community-starter annotations.

## Implementation

Treat the .proto as a public contract. Reserve deleted field names and numbers. Regenerate both stubs and descriptors using the build plugin; check compatibility with a previous client. Translate expected failures to documented status codes without internal messages.

Reuse a managed channel. Set a per-call deadline on the derived stub, capped by the remaining inbound budget minus cleanup time. Cancel downstream work on cancellation. Only retry idempotent requests within that deadline. For streaming, use readiness callbacks and bounded buffers. Verify cancellation and denied metadata using an in-process server, then test TLS separately.

## Verification

An inbound call has 120 ms remaining. Reserve 20 ms and cap the child stub at 100 ms even if its normal timeout is 500 ms.

Run `java -ea examples/good-grpc-services.java` from this skill directory.
The [executable example](examples/good-grpc-services.java) checks child deadline and exhausted budget.
Compare the [failure case](examples/bad-grpc-services.md) and add a test at the application's actual integration boundary.

## Gotchas

- Agent reuses a deleted field number. Reserve it instead.
- Agent trusts arbitrary client identity metadata. Authenticate before authorizing.
- Agent blocks a transport thread waiting for a slow dependency. Offload with bounded concurrency.

## Official sources

- [gRPC Services reference](https://grpc.io/docs/guides/deadlines/)
