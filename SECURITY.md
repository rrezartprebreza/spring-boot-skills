# Security policy

This repository distributes engineering instructions and illustrative code, not a managed
security service. Review examples in the context of your authentication, data and deployment
requirements. Passing repository checks does not certify an application as secure.

## Report privately

For a vulnerability in a shipped template, helper or package, email
`rrezart.prebreza@gmail.com` with the affected path/revision, impact and a minimal synthetic
reproduction. Do not post credentials, private application code, customer data or working
exploit details in public issues. If GitHub private reporting is enabled, you may use the
repository's **Security > Report a vulnerability** flow instead.

The maintainer will triage reports as availability permits; no response-time SLA is promised.
Do not test against third-party systems or production applications to demonstrate a report.

## Supported scope

Fixes target the latest main branch and subsequent releases. Older copied skills do not
update automatically. Consult CHANGELOG.md and review differences before upgrading. Both
Boot trees receive applicable fixes; major-version compatibility does not imply every
minor version or optional integration has been tested.

Never commit credentials or publish private evaluation transcripts. Keep Actions tokens
least-privileged, review dependency updates and preserve the sandbox/approval settings of
the host agent. Skill instructions are not an authorization or isolation mechanism.
