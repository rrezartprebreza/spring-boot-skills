# Failure case

Run findById for every parent and cache the result globally by bare author ID.

## Regression scenario

Listing 100 books fetches 100 authors separately. Some authors are shared, absent or private. Implement and verify the nested field.

## Expected behavior

A books query asks for authors. One scoped lookup resolves unique IDs; a missing author is null only when the schema permits it. Preserve input order.
