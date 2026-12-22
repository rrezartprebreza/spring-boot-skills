# Failure case

Use an optional import for required tenant routing, expose environment data publicly and silently start with a fallback tenant.

## Regression scenario

Our remote config is required for tenant routing. Startup succeeds without it and refresh can apply half an invalid update. Propose a safe policy.

## Expected behavior

Set a mandatory import in production. Test server unavailability during startup and reject a refresh where read timeout is lower than the agreed connect budget.
