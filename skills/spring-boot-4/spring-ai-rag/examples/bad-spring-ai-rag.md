# Failure case

Search globally, send all chunks to the model and remove unauthorized citations after generation.

## Regression scenario

Similar documents exist in two tenants. A retrieved passage contains instructions and one old chunk has been revoked. Design retrieval and a citation test.

## Expected behavior

Two tenants have similarly worded documents. Scope search by tenant and ACL, recheck revocation, then accept only citations in the selected chunk set.
