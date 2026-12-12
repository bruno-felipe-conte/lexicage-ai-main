#!/usr/bin/env python3
"""Gera catalog.json (GGUF, vozes Piper, plugins) a partir de LEXICAGE_ASSETS_DIR."""
import hashlib
import json
import os
import sys
import time
from pathlib import Path
from typing import Any, Dict, List

IGNORED_SUFFIXES = (".tmp", ".part", ".downloading")
SECTIONS = {
    "gguf": ("gguf", {".gguf"}),
    "voices": ("voices", {".onnx", ".json"}),
    "plugins": ("plugins", {".json"}),
}


def sha256_of(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as handle:
        for chunk in iter(lambda: handle.read(1024 * 1024), b""):
            digest.update(chunk)
    return digest.hexdigest()


def _entries(base: Path, subdir: str, extensions: set) -> List[Dict[str, Any]]:
    folder = base / subdir
    if not folder.is_dir():
        return []
    items: List[Dict[str, Any]] = []
    for path in sorted(folder.iterdir()):
        name = path.name
        if not path.is_file() or name.startswith(".") or name.endswith(IGNORED_SUFFIXES):
            continue
        if path.suffix.lower() not in extensions:
            continue
        items.append(
            {
                "name": name,
                "path": f"/assets/{subdir}/{name}",
                "sizeBytes": path.stat().st_size,
                "sha256": sha256_of(path),
            }
        )
    return items


def build_catalog(assets_dir: Path) -> Dict[str, Any]:
    catalog: Dict[str, Any] = {
        "generatedAt": time.strftime("%Y-%m-%dT%H:%M:%SZ", time.gmtime())
    }
    for key, (subdir, extensions) in SECTIONS.items():
        catalog[key] = _entries(assets_dir, subdir, extensions)
    return catalog


def write_catalog(assets_dir: Path, catalog: Dict[str, Any]) -> Path:
    target = assets_dir / "catalog.json"
    tmp = assets_dir / "catalog.json.tmp"
    tmp.write_text(json.dumps(catalog, indent=2, ensure_ascii=False), encoding="utf-8")
    os.replace(tmp, target)
    return target


def main() -> int:
    assets_dir = Path(
        sys.argv[1] if len(sys.argv) > 1 else os.getenv("LEXICAGE_ASSETS_DIR", "/var/www/lexicage-assets")
    )
    if not assets_dir.is_dir():
        print(f"Diretorio inexistente: {assets_dir}", file=sys.stderr)
        return 1
    target = write_catalog(assets_dir, build_catalog(assets_dir))
    print(f"catalog gravado em {target}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
