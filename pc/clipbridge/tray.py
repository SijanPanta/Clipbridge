from __future__ import annotations

import threading
import time
from collections.abc import Callable
from typing import Any

import pystray
from PIL import Image, ImageDraw

from .server import ServerState


def create_image() -> Image.Image:
    image = Image.new("RGBA", (64, 64), (37, 99, 235, 255))
    draw = ImageDraw.Draw(image)
    draw.rounded_rectangle((10, 10, 54, 54), radius=12, fill=(255, 255, 255, 255))
    draw.line((24, 32, 40, 32), fill=(37, 99, 235, 255), width=6)
    draw.line((34, 26, 40, 32), fill=(37, 99, 235, 255), width=6)
    draw.line((34, 38, 40, 32), fill=(37, 99, 235, 255), width=6)
    return image


class TrayController:
    def __init__(
        self,
        state: ServerState,
        address: str,
        port: int,
        on_quit: Callable[[], None],
    ) -> None:
        self.state = state
        self.address = address
        self.port = port
        self.on_quit = on_quit
        self.icon: Any = pystray.Icon(
            "ClipBridge",
            icon=create_image(),
            title="ClipBridge",
            menu=self.build_menu(),
        )

    def build_menu(self) -> Any:
        return pystray.Menu(
            pystray.MenuItem(
                f"{self.state.config.device_name}", self.noop, enabled=False
            ),
            pystray.MenuItem(f"{self.address}:{self.port}", self.noop, enabled=False),
            pystray.Menu.SEPARATOR,
            pystray.MenuItem("Quit", self.handle_quit),
        )

    def run(self, timeout_seconds: float = 1.0) -> None:
        thread = threading.Thread(target=self.icon.run, daemon=True)
        thread.start()
        deadline = time.monotonic() + timeout_seconds
        while time.monotonic() < deadline:
            if self.is_docked():
                thread.join()
                return
            if not thread.is_alive():
                thread.join()
                raise RuntimeError("System tray exited during startup")
            time.sleep(0.05)
        self.stop()
        thread.join(timeout=2)
        raise RuntimeError("No system tray is available")

    def is_docked(self) -> bool:
        manager = getattr(self.icon, "_systray_manager", True)
        return manager is not False and manager is not None

    def stop(self) -> None:
        self.icon.stop()

    def noop(self, icon: Any, item: Any) -> None:
        return

    def handle_quit(self, icon: Any, item: Any) -> None:
        self.on_quit()
        self.icon.stop()
