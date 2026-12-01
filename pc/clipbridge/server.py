from __future__ import annotations

import json
import ssl
from dataclasses import dataclass
from datetime import UTC, datetime
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from typing import Any, cast
from urllib.parse import urlsplit

from .clipboard import Clipboard, ClipboardError
from .config import Config
from .protocol import API_PREFIX, MAX_TEXT_BYTES, VERSION


class HttpError(Exception):
    def __init__(self, status: int, message: str) -> None:
        super().__init__(message)
        self.status = status
        self.message = message


def _timestamp() -> str:
    return datetime.now(UTC).isoformat().replace("+00:00", "Z")


@dataclass
class ServerState:
    config: Config
    config_path: Path
    clipboard: Clipboard
    fingerprint: str

    def info(self) -> dict[str, object]:
        return {
            "deviceId": self.config.device_id,
            "name": self.config.device_name,
            "version": VERSION,
            "fingerprint": self.fingerprint,
        }

    def status(self) -> dict[str, object]:
        return {
            "deviceId": self.config.device_id,
            "name": self.config.device_name,
            "version": VERSION,
            "timestamp": _timestamp(),
        }

    def get_clipboard(self) -> dict[str, object]:
        try:
            text = self.clipboard.get_text()
        except ClipboardError as error:
            raise HttpError(503, str(error)) from error
        return {
            "type": "text",
            "text": text,
            "deviceId": self.config.device_id,
            "timestamp": _timestamp(),
        }

    def set_clipboard(self, payload: dict[str, Any]) -> dict[str, object]:
        kind = payload.get("type")
        text = payload.get("text")
        if kind != "text" or not isinstance(text, str):
            raise HttpError(400, "Only plain text is supported")
        if len(text.encode("utf-8")) > MAX_TEXT_BYTES:
            raise HttpError(413, "Clipboard text is too large")
        try:
            self.clipboard.set_text(text)
        except ClipboardError as error:
            raise HttpError(503, str(error)) from error
        return {
            "status": "ok",
            "deviceId": self.config.device_id,
            "timestamp": _timestamp(),
        }


class ClipboardRequestHandler(BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.1"
    server_version = "ClipBridge"
    sys_version = ""

    def log_message(self, format: str, *args: object) -> None:
        return

    @property
    def state(self) -> ServerState:
        server = cast(ClipBridgeServer, self.server)
        return server.state

    def do_GET(self) -> None:
        self._dispatch("GET")

    def do_PUT(self) -> None:
        self._dispatch("PUT")

    def _dispatch(self, method: str) -> None:
        path = urlsplit(self.path).path
        try:
            if method == "GET" and path == f"{API_PREFIX}/info":
                self._send_json(200, self.state.info())
            elif method == "GET" and path == f"{API_PREFIX}/status":
                self._send_json(200, self.state.status())
            elif method == "GET" and path == f"{API_PREFIX}/clipboard":
                self._send_json(200, self.state.get_clipboard())
            elif method == "PUT" and path == f"{API_PREFIX}/clipboard":
                self._send_json(200, self.state.set_clipboard(self._read_json()))
            else:
                raise HttpError(404, "Not found")
        except HttpError as error:
            self._send_json(error.status, {"error": error.message})
        except Exception:
            self._send_json(500, {"error": "Internal error"})

    def _read_json(self) -> dict[str, Any]:
        header = self.headers.get("Content-Length")
        if header is None:
            raise HttpError(411, "Content-Length is required")
        try:
            length = int(header)
        except ValueError as error:
            raise HttpError(400, "Invalid Content-Length") from error
        if length < 0 or length > MAX_TEXT_BYTES + 8192:
            raise HttpError(413, "Request is too large")
        raw = self.rfile.read(length)
        try:
            payload = json.loads(raw.decode("utf-8"))
        except (UnicodeDecodeError, json.JSONDecodeError) as error:
            raise HttpError(400, "Invalid JSON") from error
        if not isinstance(payload, dict):
            raise HttpError(400, "JSON object is required")
        return payload

    def _send_json(self, status: int, body: dict[str, object]) -> None:
        encoded = json.dumps(body).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(encoded)))
        self.send_header("Cache-Control", "no-store")
        self.end_headers()
        self.wfile.write(encoded)


class ClipBridgeServer(ThreadingHTTPServer):
    daemon_threads = True
    allow_reuse_address = True

    def __init__(
        self,
        server_address: tuple[str, int],
        state: ServerState,
        ssl_context: ssl.SSLContext,
    ) -> None:
        self.state = state
        self.ssl_context = ssl_context
        super().__init__(server_address, ClipboardRequestHandler)

    def get_request(self) -> tuple[ssl.SSLSocket, Any]:
        raw_socket, address = super().get_request()
        return self.ssl_context.wrap_socket(raw_socket, server_side=True), address


def create_server(
    host: str,
    port: int,
    state: ServerState,
    ssl_context: ssl.SSLContext,
) -> ClipBridgeServer:
    return ClipBridgeServer((host, port), state, ssl_context)
