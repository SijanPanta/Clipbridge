from __future__ import annotations

from pathlib import Path

from clipbridge.config import Config


def test_config_round_trip(tmp_path: Path) -> None:
    path = tmp_path / "config.json"
    config = Config(device_id="pc-1", device_name="Desk PC", port=9000)
    config.save(path)
    loaded = Config.load(path)
    assert loaded.device_id == "pc-1"
    assert loaded.device_name == "Desk PC"
    assert loaded.port == 9000
