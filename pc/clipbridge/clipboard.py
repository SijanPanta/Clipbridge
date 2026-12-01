from __future__ import annotations

from typing import Protocol

import pyperclip


class Clipboard(Protocol):
    def get_text(self) -> str: ...

    def set_text(self, text: str) -> None: ...


class ClipboardError(RuntimeError):
    pass


class SystemClipboard:
    def get_text(self) -> str:
        try:
            return str(pyperclip.paste())
        except Exception as error:
            raise ClipboardError(str(error)) from error

    def set_text(self, text: str) -> None:
        try:
            pyperclip.copy(text)
        except Exception as error:
            raise ClipboardError(str(error)) from error


class MemoryClipboard:
    def __init__(self, text: str = "") -> None:
        self.text = text

    def get_text(self) -> str:
        return self.text

    def set_text(self, text: str) -> None:
        self.text = text
