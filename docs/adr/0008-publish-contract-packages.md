# 0008. Publish the contract packages from release tags

- Status: accepted
- Date: 2026-12-11
- Supersedes: ADR 0007 only where it said no release or package publication is configured; build
  verification and the deferral of deployment stay as ADR 0007 decided

## Context

`contracts/` generates an npm package (OpenAPI types, a thin client, the GraphQL schema) and a
Python package (event models, API models, a typed client). Until now CI only built them, and
trellis-web and trellis-ai kept committed snapshots of the generated code, refreshed by hand. The
snapshots drift, hide which contract version a consumer runs, and force the consumers to borrow
files from a backend checkout.

The repositories are public and owned by the GitHub organization `trellis-lms`. GitHub Packages
hosts npm but has no Python registry, and requires a token to install even public npm packages.
Plan and evidence: [TL-156](../tasks/TL-156/plan-publish-contracts.md).

## Decision

- Publish both packages from one tag, `contracts-vX.Y.Z` or `contracts-vX.Y.Z-rc.N`, pushed on a
  commit of `main`. The tag is the only version source; committed metadata stays `0.0.0` and
  `build-logic/scripts/contracts/version.sh` stamps it.
- npm: `@trellis-lms/contracts` on GitHub Packages (`https://npm.pkg.github.com`), linked to
  `trellis-lms/trellis-backend` by its `repository` field. Consumers install it under that name.
- Python: `trellis-contracts` wheel and sdist attached to the GitHub Release of the tag; consumers
  pin the release URL. The wheel carries the event JSON Schemas, examples and shared test vectors as
  package data, so no consumer needs a snapshot of `contracts/`.
- `.github/workflows/release-contracts.yml` builds with a read-only token, then publishes in a job
  bound to the GitHub environment `contracts-release` with its own permissions
  (`contents: write`, `packages: write`, `id-token: write`, `attestations: write`). The organization
  default `GITHUB_TOKEN` stays read-only. Every artifact gets a GitHub build-provenance attestation.
  A manual dispatch is a dry run that builds and packs without publishing.
- The owner creates the environment `contracts-release` with a required reviewer and a tag ruleset
  that restricts `contracts-v*` to the owner. The workflow cannot publish without that approval.
- Published versions are immutable: a bad version is fixed forward, never deleted.
- Maven artifacts of the platform modules and the trellis-ai libraries are not published. Revisit
  when a second generated product needs platform upgrades as a dependency rather than a fork merge.

## Consequences

- Consumers pin an exact contract version, and a contract change reaches them through a reviewed
  bump instead of a copied snapshot (trellis-ai and trellis-web migrate in follow-up work).
- Installing the npm package needs a classic PAT with `read:packages` on developer machines and in
  Dependabot; consumer CI uses `GITHUB_TOKEN` after the package grants that repository read access.
- If a repository turns private, the Python release URL stops working without a token, and the
  Python channel must move to an index.
- A generated product must rename both the product token and the GitHub owner before its first
  release (`docs/guide/rename-module.md`).
- Setup and the release checklist: [delivery guide](../architecture/delivery.md#contract-releases).
