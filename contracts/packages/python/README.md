# trellis-contracts (Python)

Generated from the Trellis backend contracts: event payload models and a typed client for the REST
API, plus the event JSON Schemas, examples and shared test vectors. Never edit generated modules.
Released from the backend tag `contracts-vX.Y.Z` as a wheel and sdist attached to the GitHub Release
(ADR 0008); GitHub Packages has no Python registry. Pin the release URL (no credentials while the
repository is public):

```toml
[project]
dependencies = ["trellis-contracts==0.1.0"]

[tool.uv.sources]
trellis-contracts = { url = "https://github.com/trellis-lms/trellis-backend/releases/download/contracts-v0.1.0/trellis_contracts-0.1.0-py3-none-any.whl" }
```

```python
from trellis_contracts import TrellisApi
from trellis_contracts.events import PAYLOAD_MODELS, envelope

api = TrellisApi(my_http_transport)          # anything implementing HttpTransport
page = api.notification.list_notifications(first=20)     # typed request and response

model = PAYLOAD_MODELS[("notification.published", 1)]
payload = model.model_validate(message["payload"])

from trellis_contracts.resources import contracts_dir

envelope_schema = contracts_dir() / "events" / "envelope.schema.json"
```

What is inside:

| Module                     | What                                                                 |
| -------------------------- | -------------------------------------------------------------------- |
| `trellis_contracts.events` | envelope + one module per `contracts/events/<type>/vN.schema.json`, and `PAYLOAD_MODELS` |
| `trellis_contracts.api.models.<tag>` | pydantic models of the OpenAPI schemas used by one tag; shared ones in `models.common` |
| `trellis_contracts.api.resources.<tag>` | one resource class per OpenAPI tag (`resources.video_transcript.VideoTranscriptResource`) |
| `trellis_contracts.api.resource_registry` | `GeneratedResources`, every resource as a property, the base of `TrellisApi` |
| `trellis_contracts.transport` | the `HttpTransport` protocol the consumer implements               |
| `trellis_contracts.client` | `TrellisApi`, the resources bound to one transport                    |
| `trellis_contracts.resources` | `contracts_dir()`: the packaged `events/`, `examples/` and `testdata/`, laid out like the backend's `contracts/` |

Models are tolerant readers (`extra="ignore"`), so a consumer pinned to an older minor version keeps
working when the backend adds a field. Release process and versioning:
`docs/architecture/contracts.md` in the backend repo.
