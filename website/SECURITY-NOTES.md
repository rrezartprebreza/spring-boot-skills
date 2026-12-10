# Dependency review - 2026-12-10

`npm audit` reports four moderate affected packages in the Astro -> SVGO -> css-select /
css-what build dependency chain. This is not a claim that four separate website endpoints
are vulnerable. No high or critical advisory was returned in this run.

- [Selector delimiter handling](https://github.com/advisories/GHSA-4x64-245j-54h4)
- [Nested-selector parsing](https://github.com/advisories/GHSA-2xp8-p559-r942)
- [Nested-selector serialization](https://github.com/advisories/GHSA-9j36-46c5-8qff)

The site is a static build of repository-owned content. It does not accept public SVG/CSS
uploads or execute a production Astro server. Keep untrusted assets out of privileged build
jobs and do not treat this deployment shape as proof that the dependency issue is harmless.

The suggested automatic fix downgrades Astro from 7.x to 5.15.9. That breaking framework
change was not applied, nor was a cross-major transitive override added merely to silence
the audit. Dependency-update PRs should adopt an upstream-compatible fix and rerun the
content, production build and browser tests. This finding remains open; it is not an
exception suppressing future audit results. Recheck before the next public release.
