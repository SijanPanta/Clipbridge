from __future__ import annotations

import argparse
import logging
import ssl
import sys
import threading
from dataclasses import dataclass
from pathlib import Path
from typing import Any

from .clipboard import SystemClipboard
from .config import Config, default_config_dir
from .crypto import build_ssl_context, ensure_tls_material
from .discovery import register_service, unregister_service
from .network import local_ipv4_addresses, primary_ipv4
from .server import ClipBridgeServer, ServerState, create_server


@dataclass
class AppHandle:
    state: ServerState
    server: ClipBridgeServer
    thread: threading.Thread
    zeroconf: Any
    service_info: Any
    address: str
    port: int

    def stop(self) -> None:
        unregister_service(self.zeroconf, self.service_info)
        self.server.shutdown()
        self.server.server_close()
        self.thread.join(timeout=5)


def build_state(config_dir: Path, name: str | None = None) -> tuple[ServerState, ssl.SSLContext]:
    config = Config.load(config_dir / "config.json")
    if name:
        config.device_name = name[:64]
    addresses = local_ipv4_addresses() + ["127.0.0.1"]
    cert_path, key_path, fingerprint = ensure_tls_material(config_dir, addresses)
    config.save(config_dir / "config.json")
    ssl_context = build_ssl_context(cert_path, key_path)
    state = ServerState(
        config=config,
        config_path=config_dir / "config.json",
        clipboard=SystemClipboard(),
        fingerprint=fingerprint,
    )
    return state, ssl_context


def start(
    config_dir: Path | None = None,
    host: str = "0.0.0.0",
    port: int | None = None,
    name: str | None = None,
    enable_discovery: bool = True,
) -> AppHandle:
    directory = config_dir or default_config_dir()
    state, ssl_context = build_state(directory, name)
    if port is not None:
        state.config.port = port
    server = create_server(host, state.config.port, state, ssl_context)
    actual_port = int(server.server_address[1])
    state.config.port = actual_port
    state.config.save(state.config_path)
    print(f"Device: {state.config.device_name}")
    print(f"Address: {primary_ipv4()}:{actual_port}")
    print(f"Certificate fingerprint: {state.fingerprint}")

    thread = threading.Thread(
        target=server.serve_forever,
        kwargs={"poll_interval": 0.2},
        daemon=True,
    )
    thread.start()

    zeroconf = None
    service_info = None
    if enable_discovery:
        try:
            zeroconf, service_info = register_service(state, primary_ipv4(), actual_port)
        except Exception as error:
            print(f"mDNS registration failed: {error}")

    return AppHandle(
        state=state,
        server=server,
        thread=thread,
        zeroconf=zeroconf,
        service_info=service_info,
        address=primary_ipv4(),
        port=actual_port,
    )


def run_terminal(handle: AppHandle) -> None:
    print("Terminal mode: press Ctrl+C to stop.")
    while handle.thread.is_alive():
        line = sys.stdin.readline()
        if line == "":
            handle.thread.join()
            return


def run(args: argparse.Namespace) -> None:
    handle = start(
        config_dir=Path(args.config_dir).expanduser() if args.config_dir else None,
        host=args.host,
        port=args.port,
        name=args.name,
        enable_discovery=not args.no_discovery,
    )
    try:
        if args.no_tray:
            run_terminal(handle)
        else:
            from .tray import TrayController

            logging.getLogger("pystray").setLevel(logging.CRITICAL)
            try:
                controller = TrayController(
                    state=handle.state,
                    address=handle.address,
                    port=handle.port,
                    on_quit=handle.stop,
                )
                controller.run()
            except (Exception, SystemExit) as error:
                print(f"Tray unavailable ({error}); switching to terminal mode.")
                run_terminal(handle)
    except KeyboardInterrupt:
        print("Stopping ClipBridge")
    finally:
        handle.stop()
