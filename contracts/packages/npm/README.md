# @trellis-lms/contracts

Generated from the Trellis backend contracts: types and a typed client for the REST API, plus the
GraphQL schema. Never edit the generated files. Released from the backend tag `contracts-vX.Y.Z` to
GitHub Packages (ADR 0008). The registry needs a token even for a public package: a classic PAT with
`read:packages` in `~/.npmrc` locally, `GITHUB_TOKEN` in CI once the package grants the repository
read access.

```ini
# project .npmrc (committed)
@trellis-lms:registry=https://npm.pkg.github.com
# ~/.npmrc (never committed)
//npm.pkg.github.com/:_authToken=<classic PAT with read:packages>
```

```bash
npm install --save-exact @trellis-lms/contracts@0.1.0
```

```ts
import { createTrellisClient } from "@trellis-lms/contracts";
import type { components } from "@trellis-lms/contracts/openapi";
import type { Notification } from "@trellis-lms/contracts/graphql";

const api = createTrellisClient({ baseUrl: process.env.TRELLIS_BACKEND_URL });
const { data, error } = await api.GET("/api/notifications", { params: { query: { first: 20 } } });

type NotificationView = components["schemas"]["NotificationView"];
```

| Entry point                      | What                                                                     |
| -------------------------------- | ------------------------------------------------------------------------ |
| `@trellis-lms/contracts`             | `createTrellisClient`, `TrellisClient`, and the `paths`/`components`/`operations` types |
| `@trellis-lms/contracts/openapi`     | the generated OpenAPI types on their own                                  |
| `@trellis-lms/contracts/graphql`     | one TypeScript type per GraphQL schema type (scalars: `DateTime` is `string`) |
| `@trellis-lms/contracts/schema.graphqls` | the schema file, so a consumer can generate types for *its own* operations |

Operation types (the result type of a specific query a UI writes) stay in the consumer: point
graphql-codegen at `node_modules/@trellis-lms/contracts/schema.graphqls` and at your own documents.

The client is deliberately thin - no auth, no retries, no error mapping - so the consumer keeps
those. Release process and versioning: `docs/architecture/contracts.md` in the backend repo.
