# GOOD: private upload state machine

Authorize the verified actor; allocate an opaque key; stream with a byte limit to
private quarantine. Reject and clean up partial output on failure. Validate allowed
content and scan with a bounded policy. Keep scan failures quarantined. Publish READY
only after the object and metadata agree. Authorize owner/tenant and READY status before
download or signing. Reconcile orphaned data separately from the database transaction.

For cookie-authenticated browser uploads retain CSRF protection. Configure servlet
multipart limits as well as the streaming bound; test the real HTTP 413 response.
