# Failure case

Call a random number generator at each step or grant access when the flag service is unavailable.

## Regression scenario

The rollout provider is down during a payment retry. How do we keep customers in the correct checkout flow and retain a kill switch?

## Expected behavior

Roll out a new checkout flow to 5% of eligible accounts. Reuse the selected variant during retries and keep the original payment idempotency key.
