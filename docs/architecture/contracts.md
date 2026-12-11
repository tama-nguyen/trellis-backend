# Contracts (decision T22)

`contracts/` is owned by the backend: event schemas, REST OpenAPI, GraphQL schema, shared test
vectors and publishable TypeScript/Python clients. Generated output is committed and never edited
by hand.

## Verification

`./gradlew build` includes `:trellis-app:checkApiContracts`, which boots the application with
Testcontainers and compares the exported API with `contracts/openapi/openapi.json` and
`contracts/graphql/schema.graphqls`.

`build-logic/scripts/contracts/generate.sh --check` verifies the generated package sources using
pinned generators. GitHub CI then compiles `contracts/packages/npm`, builds
`contracts/packages/python`, checks for changes to committed output, and uploads the resulting
packages as workflow artifacts.

| Package | Contents | Consumer |
| --- | --- | --- |
| `@trellis-lms/contracts` (npm, GitHub Packages) | OpenAPI types/client and GraphQL schema | trellis-web |
| `trellis-contracts` (wheel on the GitHub Release) | Event models, typed API client, and the event JSON Schemas, examples and test vectors as package data (`trellis_contracts.resources.contracts_dir()`) | trellis-ai |

## Updating contracts

1. Change the owning schema, controller or GraphQL source.
2. Run `./gradlew :trellis-app:exportApiContracts`.
3. Run `build-logic/scripts/contracts/generate.sh` (models, API client, and the copy of
   `events/`, `examples/`, `testdata/` into the Python package), then `pnpm build` in
   `contracts/packages/npm`.
4. Commit the sources and generated output together; run the build and generation checks.
5. Update the consumer snapshot/pin according to that repository's rules.

Breaking changes use `!` and an entry in `docs/how/breaking-changes.md`. Events use a new
`eventVersion` while consumers transition.

## Releases

[ADR 0008](../adr/0008-publish-contract-packages.md) decides publication; ADR 0007 had deferred it.
A tag `contracts-vX.Y.Z` (or `contracts-vX.Y.Z-rc.N`) on a commit of `main` starts
[`release-contracts.yml`](../../.github/workflows/release-contracts.yml). After the owner approves the
`contracts-release` environment it publishes `@trellis-lms/contracts` to `https://npm.pkg.github.com`
and creates a GitHub Release holding the Python wheel, sdist, npm tarball and `SHA256SUMS`, each
with a build-provenance attestation. The tag is the only version source: committed metadata stays
`0.0.0` and `build-logic/scripts/contracts/version.sh` stamps it.

| Tag | npm version (dist-tag) | Python version |
| --- | --- | --- |
| `contracts-v0.1.0` | `0.1.0` (`latest`) | `0.1.0` |
| `contracts-v0.1.0-rc.1` | `0.1.0-rc.1` (`next`) | `0.1.0rc1` |

Semver applies; before 1.0 the minor digit carries breaking changes. A published version is never
deleted: fix forward. Setup and the owner checklist:
[delivery guide](delivery.md#contract-releases).

Consumers:

- npm: `@trellis-lms:registry=https://npm.pkg.github.com` in the project `.npmrc`, the token in the
  user's `~/.npmrc` (classic PAT, `read:packages`; GitHub Packages needs it even for public
  packages) or `GITHUB_TOKEN` in CI after the package grants that repository read access.
- Python: pin the release URL, for example
  `trellis-contracts = { url = "https://github.com/trellis-lms/trellis-backend/releases/download/contracts-v0.1.0/trellis_contracts-0.1.0-py3-none-any.whl" }`
  under `[tool.uv.sources]`; no credentials while the repository is public.

Until trellis-web and trellis-ai move to the packages, they keep their committed generated snapshots.
Web CI fetches only the schema/compiler inputs at its pinned backend SHA from GitHub; Python uses its
reviewed `contracts-snapshot/` mirror.

## UI operation ownership

The backend exports the schema. Web owns composed UI operation documents and generates their
selection and variable types with the client preset. Run `npm run contracts:generate` in web after
changing an operation. Its `contracts:check` validates operations and compares generated TypeScript.
