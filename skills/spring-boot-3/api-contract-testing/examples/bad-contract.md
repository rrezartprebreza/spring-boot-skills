# BAD: producer-independent stubs

Hand-write a stub returning 200 for any /orders URL, point the consumer at it,
and publish it even when the provider build fails. Assert only the status.

This passes if the real provider renames id, changes its type or stops serving the route.
Generate assertions from the agreed contract and run them against production mapping.
