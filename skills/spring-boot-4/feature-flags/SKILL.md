---
name: feature-flags
description: >
  Use when designing feature toggles, gradual rollouts, kill switches or flag retirement, not replacing an authorization policy. Targets Spring Boot 4.
---

# Feature Flags (Boot 4)

On Boot 4.2 retain the existing provider and targeting-key encoding. During a rolling upgrade compare cohorts across both releases before changing the policy.

## Implementation

Classify each flag as release, operational or experiment. Set owner, expiry, safe fallback and removal criteria. Use a stable non-sensitive subject key and provider-defined bucketing. Evaluate once per operation after permission checks and pass the decision downstream; persist it for asynchronous retries where consistency matters.

Specify behavior for provider timeout, stale cache and unknown subjects. A kill switch must take precedence over rollout percentage. Test both paths, disabled dependencies, cohort consistency and fallback with provider stubs. Monitor outcomes by variant without logging targeting IDs. Remove dead branches and configuration after rollout.

## Verification

Roll out a new checkout flow to 5% of eligible accounts. Reuse the selected variant during retries and keep the original payment idempotency key.

Run `java -ea examples/good-feature-flags.java` from this skill directory.
The [executable example](examples/good-feature-flags.java) checks cohort boundaries and kill-switch precedence.
Compare the [failure case](examples/bad-feature-flags.md) and add a test at the application's actual integration boundary.

## Gotchas

- Agent treats a flag as a permission. Authorize independently.
- Agent evaluates repeatedly inside one transaction. Pass a snapshot.
- Agent leaves a permanent release toggle. Schedule deletion with its owner.

## Official sources

- [Feature Flags reference](https://openfeature.dev/specification/sections/evaluation-context/)
