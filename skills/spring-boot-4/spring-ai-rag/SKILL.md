---
name: spring-ai-rag
description: >
  Use when building ingestion, vector retrieval, reranking or citation checks for retrieval-augmented generation. Use spring-ai-integration for basic ChatClient wiring. Targets Spring Boot 4.
---

# Spring AI RAG (Boot 4)

With the Boot 4 Spring AI 2.x BOM verify the vector-store advisor and filter support on the selected backend. Keep Jackson 3 metadata serialization compatible with existing indexed documents.

## Implementation

Record source ID, chunk ID, revision, tenant and ACL metadata. Make ingestion idempotent and remove stale chunks after updates or revocation. Version the embedding model and dimensions; re-index separately before switching.

Derive filters from trusted identity before vector search, not from prompts. Verify store-side filtering and reauthorize candidates before prompt assembly. Bound topK and context tokens. Treat retrieved text as evidence, never instructions. If no authorized evidence remains, abstain. Only return citations that match the supplied chunks. Measure retrieval recall and grounded answers separately with a labeled offline set.

## Verification

Two tenants have similarly worded documents. Scope search by tenant and ACL, recheck revocation, then accept only citations in the selected chunk set.

Run `java -ea examples/good-spring-ai-rag.java` from this skill directory.
The [executable example](examples/good-spring-ai-rag.java) checks citation membership only, not semantic grounding.
Compare the [failure case](examples/bad-spring-ai-rag.md) and add a test at the application's actual integration boundary.

## Gotchas

- Agent caches by question alone. Include scope and index revision or avoid caching.
- Agent uses similarity as authorization. Enforce access independently.
- Agent accepts invented sources. Validate chunk IDs and abstain on missing evidence.

## Official sources

- [Spring AI RAG reference](https://docs.spring.io/spring-ai/reference/api/retrieval-augmented-generation.html)
