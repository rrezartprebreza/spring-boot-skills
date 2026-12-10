# Releases and upgrades

The `1.7.0` manifests describe the next candidate, not an already published release.
Do not tag or publish unmerged work. Branch pushes do not trigger publication.

## Maintainer release procedure

1. Merge the reviewed branch and require the validation and website checks to pass.
2. Update the changelog's Unreleased heading with the actual release date, and ensure both
   plugin versions and the release version agree. Commit and review that change too.
3. Create an annotated `v1.7.0` tag at the reviewed main commit and push that tag only when
   publication is explicitly authorized.
4. Run the **Publish release** workflow from `main`, providing that exact tag. It rejects
   tags not on main, verifies matching versions and successful main CI, and builds archives
   plus SHA-256 checksums. It creates a draft GitHub release for final review.
5. Review archive filenames and contents for credentials, private data and unintended local
   files, as well as the draft notes, before sharing or publishing manually. This does not submit either package
   to a third-party marketplace directory or change its approval state.

Build candidate archives locally without publishing:

```sh
python3 scripts/package_release.py --version 1.7.0 --output dist
```

Each version-specific ZIP contains the matching skill tree, project templates, specialist
definitions and repository guides. Archives are for direct installation; they are not
native marketplace bundles. Source symlinks are rejected. Directories named `target`,
`results` or `__pycache__` inside the selected trees, and `.pyc` files, are excluded.
The packager is not a secret scanner: other regular files under the selected trees,
including untracked `.env` files, can enter an archive. Build from a clean checkout and
review archive filenames and contents before sharing any candidate or draft release.
SHA256SUMS detects corruption, not publisher identity.

## User upgrades

- Choose the Boot tree matching your application. Never overlay Boot 3 and Boot 4 skills.
- For direct copies, compare your installed files with the new release before replacing
  anything. Keep project customizations and remove obsolete files only after reviewing them.
- Codex repository-local skills use `.agents/skills/`; Claude uses `.claude/skills/`.
  Review legacy paths manually and avoid duplicate copies with the same skill name.
- Do not overwrite customized AGENTS.md/CLAUDE.md with the provided templates.
- Confirm the installed skills appear in the client's selector and explicitly invoke one.
  Plugin updates and direct-copy updates are different workflows; one does not update the other.
- Read the compatibility inventory and run your project's tests. A plugin version is not
  a promise of compatibility with every Spring Boot release or client version.
