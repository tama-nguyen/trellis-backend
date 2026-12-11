# TL-156 — Publish contract packages to GitHub Packages and Releases

Jira: [TL-156](https://tama-nguyen.atlassian.net/browse/TL-156), child of epic
[TL-6](https://tama-nguyen.atlassian.net/browse/TL-6).
Observed 2026-12-11: Jira **To Do** (created that day). Repository: P0–P2 implemented on branch
`feat/TL-156-publish-contracts` of trellis-backend (base `main` `3755dde`), pushed, no pull request,
no release tag, nothing published. P3 (trellis-ai) and P4 (trellis-web) not started.

## Impact index

| Document | Purpose and status | Affected areas | Relevant commits |
| --- | --- | --- | --- |
| [Publish the contract packages](plan-publish-contracts.md) | Current plan: facts, registry choice, release flow, phases P0–P5, decisions D1–D11 (D5, D6, D8 open), owner GitHub steps, risks. Replaces the untracked draft written before the owner chose the `trellis-lms` organization and dropped the npm alias | contracts packages `@trellis-lms/contracts` (npm, GitHub Packages) and `trellis-contracts` (wheel on GitHub Release); `contracts/packages/npm`, `contracts/packages/python`, `contracts/codegen/python/generate_resources.py`, `build-logic/scripts/contracts/generate.sh`, `version.sh`, tag `contracts-v*`; `.github/workflows/release-contracts.yml`, environment `contracts-release`; ADR 0007/0008; `docs/architecture/{contracts,delivery,cross-repo,trellis-app-docs}.md`, `docs/guide/rename-module.md`; later trellis-ai `contracts-snapshot/` and trellis-web `src/shared/api/generated/` | P0 `ffa667d`; P1 `9d51c21`; P2 the `ci(contracts): add the tag-driven contract release workflow` commit that also fills this column |
| [ADR 0008](../../adr/0008-publish-contract-packages.md) | Accepted decision: tag-driven publication behind an approved environment; supersedes the publication clause of ADR 0007 | release workflow, package names, consumer pins | `ffa667d` |

Read the plan before changing contract packaging or the release workflow, then verify the current
code: the plan records the state of 2026-12-11.
