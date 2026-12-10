---
name: secure-file-storage
description: >
  Use when implementing multipart uploads, private file storage, signed downloads or
  file lifecycle authorization in Spring Boot 4. Covers bounded streams, quarantine
  and tenant/owner checks; not arbitrary filesystem cleanup or malware analysis.
---

# Secure File Storage

## Establish the trust boundary

Inspect the MVC/reactive stack, storage adapter, accepted formats, ownership model,
quotas and retention rules before editing. Derive tenant/user identity from verified
authentication, never a client-supplied tenant header or storage path. Keep the project's
authorization model; the included owner-only guard is an example policy, not a global rule.

For Boot 4 MVC use the dedicated webmvc starter and matching webmvc test starter.
Do not copy Boot 3 test annotation package imports; use Boot 4's test modules.
Servlet multipart properties do not configure WebFlux: use streaming PartEvent/FilePart
handling and enforce reactive byte limits without collecting the entire upload.

## Upload lifecycle

1. Authorize the operation before allocating storage; enforce per-file/request limits and
   per-user/tenant quotas. Apply reverse-proxy and application limits as separate defenses.
2. Allocate an opaque server-generated key. Treat the original filename as display metadata,
   not a path, object key or trusted response header. Store outside the web root in private
   storage; prevent overwrite and unsafe symlink traversal for filesystem adapters.
3. Stream into quarantine with a measured byte bound. Content-Length and MultipartFile.getSize()
   are hints, not the only enforcement. On failure close handles and delete partial objects.
4. Allowlist formats; independently inspect content, not only extensions or Content-Type.
   Signature detection alone does not establish safety. Scan or transform according to the
   threat model, with bounded processing, decompression and time limits.
5. Keep metadata in PENDING/QUARANTINED until validation succeeds. Scan timeout/error stays
   non-downloadable. Record READY only after the stored object and approved metadata agree.
6. Reconcile abandoned objects and failed metadata updates with an authorized, scoped job.
   A database transaction cannot atomically commit an object-store upload.

[UploadPolicy.java](templates/UploadPolicy.java) is a reusable bounded-copy and owner/tenant
guard. It deliberately does not implement MIME validation, scanning, storage or HTTP security.
Wire it into the application's lifecycle; do not expose a raw copy result as READY.
Map UploadTooLargeException to the existing 413 contract, distinguish EmptyUploadException
from infrastructure IOException, and retain the application's empty-file policy. The short
overload rejects empty documents; pass allowEmpty=true only when the API permits them.

## Downloads and signed URLs

Look up metadata using the authorized owner/tenant scope before reading or signing a key.
Reject missing, quarantined, rejected and deleted objects consistently with the API contract.
Never derive a download path from the original filename. Use safe Content-Disposition APIs
and attachment semantics for untrusted active content; avoid reflecting raw header values.

A signed URL is a bearer capability. Bound its lifetime and object/method, avoid logging it,
and account for the fact that permission revocation may not invalidate an already issued URL.
Do not make a bucket public to simplify downloads. Apply size/range/download rate policy
where required. Test permission checks again on direct download paths, not only list views.

## Verification

Use [the good workflow](examples/good-upload.md) and compare [the bad one](examples/bad-upload.md).
The repository fixture compiles the guard for both Boot profiles and tests exact/oversize
streams, dishonest sizes through actual byte counting, owner/tenant mismatches and lifecycle
states. It is not proof of an HTTP upload endpoint, storage provider, antivirus or presigner.
Add real multipart 413 tests, CSRF tests for cookie-authenticated uploads, partial-object
cleanup, signature mismatch, expired/revoked access and cross-tenant download tests in the
target application. Keep fixtures synthetic; never upload private files to public scanners.

## Gotchas

- Agent trusts the original filename as a path - use a server-generated storage key.
- Agent trusts Content-Length or Content-Type alone - count bytes and inspect content.
- Agent serves files before scanning completes - require a READY state at every read path.
- Agent scopes upload but not download/signing - authorize every object access.
- Agent assumes DB rollback deletes object-store data - implement bounded reconciliation.

## Official sources

- [OWASP file upload controls](https://cheatsheetseries.owasp.org/cheatsheets/File_Upload_Cheat_Sheet.html)
- [Spring MVC multipart handling](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-controller/ann-methods/multipart-forms.html)
- [Spring reactive multipart streaming](https://docs.spring.io/spring-framework/reference/web/webflux/controller/ann-methods/multipart-forms.html)
