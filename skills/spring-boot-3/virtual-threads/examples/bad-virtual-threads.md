# Failure case

Replace a bounded pool with unlimited tasks and expect a ten-connection data source to handle every request immediately.

## Regression scenario

Our Java 17 service has a small JDBC pool. Can we enable virtual threads now and remove all admission limits? Give a rollout and failure test.

## Expected behavior

Allow at most 12 concurrent remote calls despite 500 incoming requests. On saturation return a documented busy result and release permits even after exceptions.
