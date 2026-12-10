# Native installation verification

Packaging validation is not proof of a client's automatic discovery. Run these checks in
a disposable project with one Boot variant and record the repository revision, CLI/app
version and exact installed paths. Do not change global client configuration for this test.

1. Install the matching plugin or copy a selected skill into `.claude/skills/` (Claude)
   or `.agents/skills/` (Codex). Do not install duplicate plugin and local copies.
2. Open the skill selector and verify `api-contract-testing` and `secure-file-storage`
   appear only for the intended Boot variant. If testing individual copies, copy both.
3. Explicitly invoke each skill on a synthetic, read-only task and record which SKILL.md
   was read. Repeat with a natural request without naming the skill to assess discovery.
4. Try an unrelated task and check the new skills are not unnecessarily selected.
5. Verify plugin update/removal in the disposable project without deleting custom files.

Use the model response and file-read trace as evidence, not merely a successful installer
exit code. Record explicit invocation, implicit discovery and generated-code correctness
as separate results. See `RUN-REVIEW.md` for available results and current blockers.

Official local discovery paths checked 2026-12-10:
[Codex skills](https://learn.chatgpt.com/docs/build-skills#where-codex-loads-local-skills).
