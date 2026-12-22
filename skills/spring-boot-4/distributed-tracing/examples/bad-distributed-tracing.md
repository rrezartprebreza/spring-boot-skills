# Failure case

Copy every request header into baggage and use a trace ID as the authenticated account.

## Regression scenario

We lost downstream traces after replacing the injected client builder. Our gateway forwards arbitrary baggage. Diagnose and test a fix without recording account identifiers.

## Expected behavior

An HTTP client sends no trace headers after a refactor to RestClient.create(). Restore the managed builder; assert one downstream child and no baggage leakage.
