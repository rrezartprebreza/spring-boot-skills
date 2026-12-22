---
name: spring-graphql
description: >
  Use when adding schema-first queries, mutations, field resolvers or DataLoader batching to a Spring GraphQL API. Not for REST pagination alone. Targets Spring Boot 4.
---

# Spring GraphQL (Boot 4)

On Boot 4.2 use the focused GraphQL test starter and resolve GraphQlTest from the Boot 4 module, not a copied Boot 3 test-autoconfigure import.

## Implementation

Start with the schema's nullable fields, IDs and error contract. Bind root fields with @QueryMapping or @MutationMapping. For nested fields use @BatchMapping with a map keyed by parent or a list in input order. Query all distinct keys within the authenticated tenant, then restore duplicates and missing values. Scope loaders to one request.

Enforce access in the service for root and nested reads. Bound page size, query depth and complexity. Test two parents sharing an author, a missing nullable author and a forbidden cross-tenant lookup. Assert data and errors with GraphQlTester and count SQL statements as parent count grows.

## Verification

A books query asks for authors. One scoped lookup resolves unique IDs; a missing author is null only when the schema permits it. Preserve input order.

Run `java -ea examples/good-spring-graphql.java` from this skill directory.
The [executable example](examples/good-spring-graphql.java) checks batch ordering, duplicates and missing values.
Compare the [failure case](examples/bad-spring-graphql.md) and add a test at the application's actual integration boundary.

## Gotchas

- Agent assumes database order matches DataLoader keys. Reassemble by key.
- Agent checks only HTTP 200. Assert GraphQL errors and field paths.
- Agent caches across principals. Keep authorization and loaders request scoped.

## Official sources

- [Spring GraphQL reference](https://docs.spring.io/spring-graphql/reference/controllers.html)
