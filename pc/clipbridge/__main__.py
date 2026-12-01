from __future__ import annotations

import argparse

from .app import run


def build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(prog="clipbridge")
    parser.add_argument("--host", default="0.0.0.0")
    parser.add_argument("--port", type=int)
    parser.add_argument("--name")
    parser.add_argument("--config-dir")
    parser.add_argument("--no-tray", action="store_true")
    parser.add_argument("--no-discovery", action="store_true")
    return parser


def main() -> None:
    run(build_parser().parse_args())


if __name__ == "__main__":
    main()
