from __future__ import annotations

import json
import platform
import uuid
from dataclasses import asdict, dataclass, field
from pathlib import Path


@dataclass
class Config:
    device_id: str = field(default_factory=lambda: str(uuid.uuid4()))
    device_name: str = field(default_factory=lambda: (platform.node() or "PC")[:64])
    port: int = 8787

    @classmethod
    def load(cls, path: Path) -> Config:
        if not path.exists():
            return cls()
        try:
            payload = json.loads(path.read_text(encoding="utf-8"))
        except (OSError, json.JSONDecodeError):
            return cls()
        if not isinstance(payload, dict):
            return cls()
        defaults = cls()
        port = payload.get("port", defaults.port)
        if not isinstance(port, int) or not (1 <= port <= 65535):
            port = defaults.port
        device_id = payload.get("device_id")
        device_name = payload.get("device_name")
        return cls(
            device_id=device_id if isinstance(device_id, str) and device_id else defaults.device_id,
            device_name=(
                device_name[:64]
                if isinstance(device_name, str) and device_name
                else defaults.device_name
            ),
            port=port,
        )

    def save(self, path: Path) -> None:
        path.parent.mkdir(parents=True, exist_ok=True)
        temporary = path.with_suffix(path.suffix + ".tmp")
        temporary.write_text(json.dumps(asdict(self), indent=2), encoding="utf-8")
        temporary.replace(path)


def default_config_dir() -> Path:
    return Path.home() / ".clipbridge"
