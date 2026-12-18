#!/usr/bin/env python3
"""Re-inject the app's real strings into preview/index.html.

The mock lives next to the Android resources on purpose: colours, typography and copy
must not drift. Run this after editing any `strings.xml`:

    python3 preview/generate.py

It rewrites the `const STR = {...}` block of the page with the current content of
`values/`, `values-eu/` and `values-en/`.
"""
from __future__ import annotations

import json
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "app" / "src" / "main" / "res"
PAGE = ROOT / "preview" / "index.html"
LOCALES = {"es": "values", "eu": "values-eu", "en": "values-en"}


def load(res_dir: str) -> dict[str, str]:
    path = RES / res_dir / "strings.xml"
    if not path.exists():
        sys.exit(f"missing {path}")
    root = ET.parse(path).getroot()
    out: dict[str, str] = {}
    for element in root.findall("string"):
        if element.get("translatable") == "false":
            continue
        out[element.get("name")] = "".join(element.itertext()).strip()
    return out


def main() -> None:
    strings = {lang: load(res_dir) for lang, res_dir in LOCALES.items()}

    reference = set(strings["es"])
    for lang, table in strings.items():
        missing = sorted(reference - set(table))
        if missing:
            sys.exit(f"{lang} is missing: {', '.join(missing)}")

    html = PAGE.read_text(encoding="utf-8")
    block = "const STR = " + json.dumps(strings, ensure_ascii=False, indent=1) + ";"
    updated, count = re.subn(r"const STR = \{.*?\};", lambda _: block, html, count=1, flags=re.S)
    if count != 1:
        sys.exit("could not find the `const STR = {...};` block in preview/index.html")

    PAGE.write_text(updated, encoding="utf-8")
    print(f"preview/index.html updated with {len(reference)} strings per locale "
          f"({', '.join(strings)}).")


if __name__ == "__main__":
    main()
