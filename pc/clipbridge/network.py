from __future__ import annotations

import socket
from ipaddress import IPv4Address


def _is_usable_ipv4(value: str) -> bool:
    try:
        address = IPv4Address(value)
    except ValueError:
        return False
    return not address.is_loopback and not address.is_link_local and not address.is_multicast


def local_ipv4_addresses() -> list[str]:
    values: set[str] = set()
    primary: str | None = None
    probe = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
    try:
        probe.connect(("192.0.2.1", 80))
        candidate = probe.getsockname()[0]
        if _is_usable_ipv4(candidate):
            primary = candidate
            values.add(candidate)
    except OSError:
        pass
    finally:
        probe.close()

    try:
        results = socket.getaddrinfo(socket.gethostname(), None, socket.AF_INET)
    except OSError:
        results = []
    for result in results:
        candidate = str(result[4][0])
        if _is_usable_ipv4(candidate):
            values.add(candidate)
    ordered = [primary] if primary is not None else []
    ordered.extend(sorted(values - {primary}) if primary is not None else sorted(values))
    return ordered


def primary_ipv4() -> str:
    addresses = local_ipv4_addresses()
    return addresses[0] if addresses else "127.0.0.1"
