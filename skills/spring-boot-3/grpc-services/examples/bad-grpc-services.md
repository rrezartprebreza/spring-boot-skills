# Failure case

Retry an unknown write indefinitely on a new channel with no deadline.

## Regression scenario

Five RPC attempts each use a fresh 500ms timeout despite 120ms left in the inbound request. We also need to remove a protobuf field. What should change?

## Expected behavior

An inbound call has 120 ms remaining. Reserve 20 ms and cap the child stub at 100 ms even if its normal timeout is 500 ms.
