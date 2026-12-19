#!/usr/bin/env python3
"""Fail on Kotlin comment blocks longer than the limit CONTRIBUTING.md sets.

A block is one KDoc, one block comment, or a run of consecutive ``//`` lines. Its length is the
lines that hold text, not counting the first line of each block tag (``@param``, ``@return``...),
so a wide signature can document every parameter.

``baseline.txt`` lists how many oversized blocks each file may still have. ``--update-baseline``
rewrites it.

Exits 1 on any finding.
"""

from __future__ import annotations

import argparse
import re
import subprocess
import sys
from collections.abc import Iterator
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
BASELINE = Path(__file__).resolve().parent / "baseline.txt"
LIMIT = 8

TAG = re.compile(r"@[a-z]+\b")


def text_lines(block: list[str]) -> int:
    """Count the lines of ``block`` that count against the limit."""
    stripped = (re.sub(r"^\s*(?://+|/\*+|\*(?!/))|\*+/\s*$", "", line).strip() for line in block)
    return sum(1 for line in stripped if line and not TAG.match(line))


def blocks(source: str) -> Iterator[tuple[int, list[str]]]:
    """Yield the 1-based first line and the lines of every comment that starts its own line."""
    start, block, closing = 0, [], None
    for number, line in enumerate(source.splitlines(), 1):
        text = line.strip()
        if closing is None and block and not text.startswith("//"):
            yield start, block
            block = []
        if closing is None and text.startswith(("//", "/*")):
            if not block:
                start = number
            closing = "*/" if text.startswith("/*") else None
        elif closing is None:
            continue
        block.append(line)
        if closing and closing in text:
            yield start, block
            block, closing = [], None
    if block:
        yield start, block


def oversized(source: str) -> list[tuple[int, int]]:
    """Return the first line and length of every block of ``source`` over the limit."""
    return [(line, length) for line, block in blocks(source) if (length := text_lines(block)) > LIMIT]


def tracked_files() -> list[str]:
    """Return the repo-relative path of every tracked Kotlin file that exists."""
    listed = subprocess.run(
        ["git", "ls-files", "-z", "*.kt", "*.kts"], cwd=ROOT, check=True, capture_output=True, text=True
    ).stdout.split("\0")
    return [path for path in listed if path and (ROOT / path).is_file()]


def read_baseline(text: str) -> dict[str, int]:
    """Parse ``<count> <path>`` lines."""
    return {path: int(count) for count, path in (line.split(" ", 1) for line in text.splitlines() if line)}


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--update-baseline", action="store_true", help="rewrite baseline.txt from the current tree")
    args = parser.parse_args()

    found = {path: hits for path in tracked_files() if (hits := oversized((ROOT / path).read_text(encoding="utf-8")))}
    if args.update_baseline:
        BASELINE.write_text("".join(f"{len(hits)} {path}\n" for path, hits in found.items()), encoding="utf-8")
        return 0

    allowed = read_baseline(BASELINE.read_text(encoding="utf-8")) if BASELINE.exists() else {}
    failed = {path: hits for path, hits in found.items() if len(hits) > allowed.get(path, 0)}
    for path, hits in failed.items():
        print(f"{path}: {len(hits)} oversized comment blocks, {allowed.get(path, 0)} allowed")
        for line, length in hits:
            print(f"  {path}:{line}: {length} lines, limit {LIMIT}")
    if failed:
        print('See "Comments" in CONTRIBUTING.md.')
    return 1 if failed else 0


if __name__ == "__main__":
    sys.exit(main())
