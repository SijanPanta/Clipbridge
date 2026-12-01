from __future__ import annotations

import socket
from typing import Any

from zeroconf import ServiceInfo, Zeroconf

from .protocol import SERVICE_TYPE, VERSION
from .server import ServerState


def service_type_name(device_id: str) -> str:
    return f"ClipBridge {device_id[:8]}.{SERVICE_TYPE}"


def register_service(state: ServerState, address: str, port: int) -> tuple[Zeroconf, ServiceInfo]:
    zeroconf = Zeroconf()
    info = ServiceInfo(
        SERVICE_TYPE,
        service_type_name(state.config.device_id),
        addresses=[socket.inet_aton(address)],
        port=port,
        properties={
            b"id": state.config.device_id.encode("utf-8"),
            b"name": state.config.device_name.encode("utf-8"),
            b"fp": state.fingerprint.encode("utf-8"),
            b"v": str(VERSION).encode("ascii"),
        },
        server=f"clipbridge-{state.config.device_id[:8]}.local.",
    )
    zeroconf.register_service(info)
    return zeroconf, info


def unregister_service(zeroconf: Zeroconf | None, info: ServiceInfo | None) -> None:
    if zeroconf is None or info is None:
        return
    zeroconf.unregister_service(info)
    zeroconf.close()


def service_properties(info: ServiceInfo) -> dict[str, str]:
    properties: dict[str, str] = {}
    for key, value in info.properties.items():
        key_text = key.decode("utf-8") if isinstance(key, bytes) else str(key)
        value_text = value.decode("utf-8") if isinstance(value, bytes) else str(value)
        properties[key_text.lower()] = value_text
    return properties


def describe_service(info: ServiceInfo) -> dict[str, Any]:
    return {
        "name": info.name,
        "server": info.server,
        "addresses": info.addresses,
        "port": info.port,
        "properties": service_properties(info),
    }
