# BAD: filename-driven public upload

Use uploads.resolve(file.getOriginalFilename()), trust getSize() and Content-Type,
copy with replacement into a public directory, and return its URL immediately.

This trusts a client path, risks overwrite, bypasses content and quarantine checks,
and provides no owner/tenant authorization on download. A UUID URL alone is not access control.
