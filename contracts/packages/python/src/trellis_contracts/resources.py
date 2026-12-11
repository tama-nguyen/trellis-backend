"""The contract files shipped inside the package: ``events/``, ``examples/`` and ``testdata/``.

They are byte copies of the backend's ``contracts/`` directories, refreshed by
``build-logic/scripts/contracts/generate.sh``, so a consumer validates envelopes against the JSON
Schemas and runs the shared test vectors without a snapshot of the backend repository.
"""

from importlib.resources import files
from pathlib import Path
from typing import Final

_PACKAGE: Final = "trellis_contracts"
_DATA_DIR: Final = "contracts"


def contracts_dir() -> Path:
    """The packaged directory laid out like the backend's ``contracts/``.

    A real directory on disk: wheels install unzipped. Running from a zip archive is not supported.
    """
    path = Path(str(files(_PACKAGE).joinpath(_DATA_DIR)))
    if not path.is_dir():
        raise FileNotFoundError(f"packaged contracts not found at {path}")
    return path
