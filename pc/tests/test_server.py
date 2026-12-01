from __future__ import annotations

import http.client
import json
import ssl
import threading
from collections.abc import Iterator
from pathlib import Path
from typing import Any

import pytest

from clipbridge.clipboard import Clipboard, MemoryClipboard
from clipbridge.config import Config
from clipbridge.crypto import build_ssl_context, certificate_fingerprint, ensure_tls_material
from clipbridge.server import ServerState, create_server


@pytest.fixture()
def server(tmp_path: Path) -> Iterator[tuple[Any, ServerState, Clipboard, ssl.SSLContext]]:
    config_path = tmp_path / "config.json"
    config = Config(device_id="pc-1", device_name="Desk PC", port=0)
    config.save(config_path)
    cert_path, key_path, _ = ensure_tls_material(tmp_path, ["127.0.0.1"])
    state = ServerState(
        config=config,
        config_path=config_path,
        clipboard=MemoryClipboard("PC clipboard"),
        fingerprint=certificate_fingerprint(cert_path.read_bytes()),
    )
    instance = create_server("127.0.0.1", 0, state, build_ssl_context(cert_path, key_path))
    thread = threading.Thread(
        target=instance.serve_forever,
        kwargs={"poll_interval": 0.05},
        daemon=True,
    )
    thread.start()
    client_context = ssl.SSLContext(ssl.PROTOCOL_TLS_CLIENT)
    client_context.check_hostname = False
    client_context.verify_mode = ssl.CERT_NONE
    yield instance, state, state.clipboard, client_context
    instance.shutdown()
    instance.server_close()
    thread.join(timeout=5)


def request(
    context: ssl.SSLContext,
    port: int,
    method: str,
    path: str,
    body: dict[str, Any] | None = None,
) -> tuple[int, dict[str, Any]]:
    headers: dict[str, str] = {}
    encoded: str | None = None
    if body is not None:
        encoded = json.dumps(body)
        headers["Content-Type"] = "application/json"
        headers["Content-Length"] = str(len(encoded.encode("utf-8")))
    connection = http.client.HTTPSConnection("127.0.0.1", port, context=context, timeout=5)
    connection.request(method, path, body=encoded, headers=headers)
    response = connection.getresponse()
    payload = json.loads(response.read().decode("utf-8"))
    connection.close()
    return response.status, payload


def test_info_is_public(server: tuple[Any, ServerState, Clipboard, ssl.SSLContext]) -> None:
    instance, state, _, context = server
    status, body = request(context, instance.server_address[1], "GET", "/api/v1/info")
    assert status == 200
    assert body["name"] == "Desk PC"
    assert body["fingerprint"] == state.fingerprint


def test_status_is_public(server: tuple[Any, ServerState, Clipboard, ssl.SSLContext]) -> None:
    instance, state, _, context = server
    status, body = request(context, instance.server_address[1], "GET", "/api/v1/status")
    assert status == 200
    assert body["deviceId"] == state.config.device_id
    assert body["name"] == "Desk PC"


def test_send_and_receive(server: tuple[Any, ServerState, Clipboard, ssl.SSLContext]) -> None:
    instance, _, clipboard, context = server
    port = instance.server_address[1]

    status, body = request(context, port, "GET", "/api/v1/clipboard")
    assert status == 200
    assert body["text"] == "PC clipboard"

    status, _ = request(
        context,
        port,
        "PUT",
        "/api/v1/clipboard",
        {"type": "text", "text": "from phone"},
    )
    assert status == 200
    assert clipboard.get_text() == "from phone"


def test_oversized_clipboard_is_rejected(
    server: tuple[Any, ServerState, Clipboard, ssl.SSLContext],
) -> None:
    instance, _, _, context = server
    status, _ = request(
        context,
        instance.server_address[1],
        "PUT",
        "/api/v1/clipboard",
        {"type": "text", "text": "x" * (1024 * 1024 + 1)},
    )
    assert status == 413
