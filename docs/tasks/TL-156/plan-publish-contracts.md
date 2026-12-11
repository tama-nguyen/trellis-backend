# Plan: publish the contract packages through GitHub Packages and Releases

Jira: [TL-156](https://tama-nguyen.atlassian.net/browse/TL-156), child of
[TL-6](https://tama-nguyen.atlassian.net/browse/TL-6) "[EPIC-05] Platform Operations & Contracts".
Related drift tickets, none of which owns publication: TL-36, TL-104, TL-105, TL-106.

Decision record: [ADR 0008](../../adr/0008-publish-contract-packages.md). This plan holds the
phases, evidence and open questions; the ADR holds the decision.

Status (2026-12-11): P0–P2 implemented on `feat/TL-156-publish-contracts` in trellis-backend, not
merged, no tag pushed, nothing published. P3 (trellis-ai) and P4 (trellis-web) not started.
Baseline: trellis-backend `main` at `3755dde`.

---

## 0. Facts this plan rests on

### Repository facts

| Fact | Where |
| --- | --- |
| The three repositories are **public** and owned by the GitHub **organization** `trellis-lms`. | `gh repo view trellis-lms/trellis-backend` |
| Backend CI builds both packages and uploads them as 7-day artifacts. ADR 0007 recorded "no release, package publication or deployment"; ADR 0008 supersedes the publication part. | `.github/workflows/ci.yml` job `contracts` |
| The tag is the version source: `contracts-vX.Y.Z[-rc.N]` gives npm `X.Y.Z[-rc.N]` and PEP 440 `X.Y.Z[rcN]`; committed metadata stays `0.0.0`. | `build-logic/scripts/contracts/version.sh` |
| Generation is pinned and drift-checked by `build-logic/scripts/contracts/generate.sh --check`. npm `dist/` is committed; Python `dist/` is not. | `contracts/packages/npm/dist/` |
| Before P1 the Python package shipped no JSON Schemas, examples or test vectors, which trellis-ai needs at runtime (`ContractValidator`) and in tests. | `trellis-ai/packages/trellis-events/src/trellis_events/contract_validation.py` |
| Before P1 `HttpTransport.request(..., json: object \| None)` was narrower than trellis-ai's `TrellisHttpClient.request(..., json: JsonValue = None)`, so the client was not a structural subtype under `mypy --strict`. | `contracts/packages/python/src/trellis_contracts/transport.py`, `trellis-ai/packages/trellis-sdk/src/trellis_sdk/http.py` |
| trellis-ai imports generated code in 13 files; trellis-web's REST snapshot holds `openapi.ts` plus orval-style wrappers that no generator produces. | `rg "trellis_(events\|sdk).generated"`, `trellis-web/src/shared/api/generated/` |

### GitHub Packages facts (docs.github.com, 2026-12-11)

1. Registries: npm, Maven, Gradle, NuGet, RubyGems, Container. **No Python registry.**
2. A token is needed to **install** even public npm packages; outside Actions only a classic PAT
   with `read:packages` works.
3. npm packages must be scoped to the owner: `@trellis-lms/<name>`, mapped with
   `@trellis-lms:registry=https://npm.pkg.github.com`.
4. In Actions, `GITHUB_TOKEN` publishes for the workflow's repository. Another repository installs
   only after it is granted access in the package's "Manage Actions access".
5. Public packages are free.
6. A package whose `package.json` `repository` names a repository is linked to it and inherits its
   visibility and permissions.
7. npm `--provenance` is an npmjs.org feature; GitHub artifact attestations
   (`actions/attest-build-provenance`, verified with `gh attestation verify`) replace it.

---

## 1. What becomes a package

| Candidate | Ecosystem | Consumer | Publish |
| --- | --- | --- | --- |
| `contracts/packages/npm` as `@trellis-lms/contracts` | npm, GitHub Packages | trellis-web | now |
| `contracts/packages/python` as `trellis-contracts` | wheel + sdist on a GitHub Release | trellis-ai | now |
| JSON Schemas, examples, test vectors | package data in the wheel (`trellis_contracts/contracts/`) | trellis-ai runtime and tests | now |
| GraphQL schema | `schema.graphqls` in the npm package (already) | web codegen | now |
| `trellis-common`, `trellis-platform*`, `trellis-identity` (Maven) | — | only trellis-app | deferred (D9) |
| trellis-ai libraries (`trellis-core`, `trellis-events`, ...) | — | only the trellis-ai workspace | deferred (D9) |
| Container images | — | none | out of scope (deployment stays deferred) |

---

## 2. Registry and naming

### npm

- Name `@trellis-lms/contracts`, imported under that name by consumers. No alias.
- `publishConfig.registry` is `https://npm.pkg.github.com`, and a package-local `.npmrc` maps the
  scope there, so a stray `npm publish` cannot reach npmjs.org.
- `repository` names `trellis-lms/trellis-backend` (directory `contracts/packages/npm`) so GitHub
  links the package to the repository.
- Consumer auth: committed `.npmrc` holds only the scope line. The token line lives in the user's
  `~/.npmrc` (classic PAT, `read:packages`), in CI it comes from `GITHUB_TOKEN`, and Docker gets it
  through the existing `npmrc_auth` BuildKit secret.

### Python

Option A of the original comparison: the wheel and sdist are attached to the GitHub Release of the
tag, and trellis-ai pins the direct URL:

```toml
[tool.uv.sources]
trellis-contracts = { url = "https://github.com/trellis-lms/trellis-backend/releases/download/contracts-v0.1.0/trellis_contracts-0.1.0-py3-none-any.whl" }
```

No credentials (public repository), `uv.lock` records the sha256. If a repository ever turns
private, switch to a static PEP 503 index or a hosted index (D10).

The wheel carries `trellis_contracts/contracts/{events,examples,testdata}` (copied by
`contracts/codegen/python/generate_resources.py`, drift-checked) and
`trellis_contracts.resources.contracts_dir()` returns that directory.

---

## 3. Versioning and release flow

- One version for both packages, from the tag `contracts-vX.Y.Z[-rc.N]` on trellis-backend.
- Semver; before 1.0 the MINOR digit carries breaking changes. MAJOR: remove or rename a path,
  field, enum value or GraphQL field, make a request field required, drop an event version. MINOR:
  additive endpoint, optional field, new event type or version. PATCH: glue fixes with identical wire
  shape.
- The owner pushes the tag after the contract change is merged to `main`.
- [`.github/workflows/release-contracts.yml`](../../../.github/workflows/release-contracts.yml):
  - `build` job (read-only token): checks the tagged commit is on `main`, runs
    `generate.sh --check`, stamps the version with `version.sh --apply`, verifies it equals the tag,
    builds and packs the npm package, builds wheel + sdist, proves the wheel holds the schemas,
    writes `SHA256SUMS`, uploads everything as a workflow artifact.
  - `publish` job (tag push only, environment `contracts-release`, job permissions
    `contents: write`, `packages: write`, `id-token: write`, `attestations: write`): attests the
    artifacts, `npm publish` to GitHub Packages with `GITHUB_TOKEN` (dist-tag `next` for an rc,
    `latest` otherwise), creates the GitHub Release with the wheel, sdist, npm tarball and
    `SHA256SUMS` (pre-release for an rc).
  - `workflow_dispatch` is a dry run: the `build` job only, with a `0.0.0-dev.N` version.
- Release notes are neutral and point at `docs/how/breaking-changes.md`; they are never generated
  from PR titles or branch names that carry ticket keys.
- A published version is never deleted: fix forward with the next patch.

How a change travels (producer first, `docs/architecture/cross-repo.md` §4): backend PR → tag →
approval → packages → trellis-ai bumps the pin → trellis-web bumps the pin.

---

## 4. Phases

### P0 — decisions and documents (done)

`docs/tasks/TL-156/` (this plan and the index), ADR 0008 superseding the publication clause of
ADR 0007, and the contracts, delivery, cross-repo and rename documents.

### P1 — package readiness (done)

- `contracts/packages/npm/package.json`: name, `publishConfig`, `repository`, `homepage`,
  `files`; `contracts/packages/npm/.npmrc`; README and `src/index.ts` comment renamed; `dist/`
  rebuilt.
- `contracts/packages/python`: schemas, examples and test vectors as package data,
  `trellis_contracts.resources.contracts_dir()`, `Homepage`/`Repository` URLs on `trellis-lms`.
- `transport.py`: the `json` parameter takes a recursive `JsonValue` alias equal to trellis-ai's,
  so `TrellisHttpClient` satisfies `HttpTransport` under `mypy --strict` (D7).
- `generate.sh` runs the resource copy in normal and `--check` mode.

Verification: `generate.sh --check`, `npm pack --dry-run`, `uv build` with the wheel listing,
a strict mypy probe of a `TrellisHttpClient`-shaped transport, the backend gates.

### P2 — release workflow (done, not yet run)

`.github/workflows/release-contracts.yml`, `docs/architecture/delivery.md` release section.
Owner steps before the first run: see §6.

### P3 — trellis-ai on `trellis-contracts` (not started, other repository)

Pin `trellis-contracts==X.Y.Z` with the release URL; replace `trellis_events.generated.*` and
`trellis_sdk.generated.*` imports with `trellis_contracts.events.*` / `trellis_contracts.api.*`;
contract lookup order `TRELLIS_CONTRACTS_DIR` → `trellis_contracts.resources.contracts_dir()` →
upward search; delete `contracts-snapshot/`, both generated trees and the snapshot script; Docker no
longer copies the snapshot; add a small bump script (Dependabot cannot bump a URL).

### P4 — trellis-web on `@trellis-lms/contracts` (not started, other repository)

`.npmrc` scope line; exact pin `"@trellis-lms/contracts": "X.Y.Z"`; imports move from the REST
snapshot to `@trellis-lms/contracts/openapi` types behind `http.ts` (D6); graphql-codegen reads
`node_modules/@trellis-lms/contracts/schema.graphqls`; delete `src/shared/api/generated/` and
`scripts/fetch-contract-inputs.mjs`; CI job `packages: read` and the token written to the user
npm config; Docker build passes the `npmrc_auth` secret.

### P5 — cleanup (not started)

Stop committing npm `dist/` (D8), remove stale `cd web && pnpm codegen` hints, init-script inputs.

---

## 5. Decisions

| ID | Question | State |
| --- | --- | --- |
| D1 | Owner namespace | **Decided**: the GitHub organization `trellis-lms`. |
| D2 | npm name | **Decided**: `@trellis-lms/contracts`, consumed under that real name, no alias. |
| D3 | Python channel | **Decided**: wheel + sdist attached to the GitHub Release (direct URL pin). |
| D4 | ADR | **Decided**: ADR 0008, tag-driven publication behind the `contracts-release` environment; supersedes the publication clause of ADR 0007. |
| D5 | Bump automation | **Open**. Recommendation: Dependabot `npm` with a `registries` entry for web (needs a classic PAT as a Dependabot secret), a bump script for ai. |
| D6 | Web REST layer | **Open**. Recommendation: package `openapi` types behind `http.ts`, dropping the orval-style wrappers. |
| D7 | Transport protocol mismatch | **Decided and done in P1**: align `HttpTransport` in the package. |
| D8 | Committed npm `dist/` | **Open**. Recommendation: stop committing once web consumes the package (P5). |
| D9 | Java and trellis-ai libraries | **Decided**: deferred until a second product needs upgrades by dependency. |
| D10 | Visibility | **Decided**: repositories and packages stay public; the org default `GITHUB_TOKEN` stays read-only and the release workflow asks for its own write permissions. |
| D11 | Jira owner | **Decided**: TL-156 under TL-6. |

---

## 6. Owner steps in GitHub (not done by the implementation)

1. Organization settings → Packages: allow **public** package creation for members if it is
   restricted.
2. Repository `trellis-backend` → Settings → Environments → create `contracts-release` with the
   owner as required reviewer, deployment restricted to tags matching `contracts-v*`.
3. Repository rulesets → a tag ruleset for `contracts-v*` that restricts creation, update and
   deletion to the owner (bypass list), so only an approved person can start a release.
4. Merge the branch, then push `contracts-v0.1.0-rc.1` from a commit on `main` and approve the
   `publish` job.
5. After the first publish: confirm `@trellis-lms/contracts` is public and linked to
   `trellis-backend`; in its "Manage Actions access" grant **read** to `trellis-web`.
6. Verify: `gh release view contracts-v0.1.0-rc.1 --repo trellis-lms/trellis-backend`,
   `gh attestation verify <file> --repo trellis-lms/trellis-backend`, and
   `npm view @trellis-lms/contracts@0.1.0-rc.1 --registry https://npm.pkg.github.com` with a PAT.
   Then tag `contracts-v0.1.0`.

---

## 7. Risks

| Risk | Mitigation |
| --- | --- |
| Every web developer and Dependabot need a classic PAT even for a public package. | Document once in web README; `read:packages` only; CI uses `GITHUB_TOKEN` and the access grant. |
| Access grant forgotten: web CI 403 on `npm ci`. | §6 step 5; the P4 PR proves it. |
| Release URL breaks if the backend repository becomes private. | D10; move to an index. |
| Wheel without schemas. | The release `build` job inspects the wheel; `generate.sh --check` keeps the copy current. |
| Tag pushed from an unmerged commit. | Ancestry check in the workflow, tag ruleset, environment approval. |
| `main` lacks the TL-7 contract changes still on `feat/TL-7-video-transcripts`. | Cut the first release after that branch is merged. |
| A generated product publishes under the template owner. | The rename guide lists the owner scope as an init-script input. |
