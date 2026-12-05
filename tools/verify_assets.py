#!/usr/bin/env python3
"""Verifica a integridade da mídia dos alongamentos embarcada no APK.

A pasta app/src/main/assets/stretches/media/ não é versionada no Git por
causa do tamanho (~31 MB). Este script confere se todo asset referenciado
pelo catálogo existe e, opcionalmente, compara os arquivos com o manifesto
SHA-256 versionado em tools/stretch_media.sha256.

Uso:
    python3 tools/verify_assets.py            # valida existência e checksums
    python3 tools/verify_assets.py --write    # grava/atualiza o manifesto
"""

from __future__ import annotations

import argparse
import hashlib
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "app" / "src" / "main" / "assets"
CATALOG = ASSETS / "stretches" / "stretches.json"
MEDIA_DIR = ASSETS / "stretches" / "media"
MANIFEST = ROOT / "tools" / "stretch_media.sha256"

MEDIA_KEYS = ("imageAsset", "videoAsset")


def load_catalog() -> dict:
    with CATALOG.open(encoding="utf-8") as handle:
        return json.load(handle)


def referenced_assets(catalog: dict) -> list[str]:
    refs = set()
    for stretch in catalog.get("stretches", []):
        for key in MEDIA_KEYS:
            value = (stretch.get(key) or "").strip()
            if value:
                refs.add(value)
    return sorted(refs)


def sha256(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as handle:
        for chunk in iter(lambda: handle.read(1024 * 1024), b""):
            digest.update(chunk)
    return digest.hexdigest()


def read_manifest() -> dict[str, str]:
    entries: dict[str, str] = {}
    if not MANIFEST.is_file():
        return entries
    for line in MANIFEST.read_text(encoding="utf-8").splitlines():
        if not line.strip():
            continue
        checksum, _, relative = line.partition("  ")
        if checksum and relative:
            entries[relative.strip()] = checksum.strip()
    return entries


def write_manifest(assets: list[str]) -> int:
    lines = []
    for relative in assets:
        path = ASSETS / relative
        if path.is_file():
            lines.append(f"{sha256(path)}  {relative}")
    MANIFEST.write_text("\n".join(lines) + "\n", encoding="utf-8")
    print(f"Manifesto atualizado: {MANIFEST.relative_to(ROOT)} ({len(lines)} arquivos)")
    return len(lines)


def verify(catalog: dict, assets: list[str]) -> int:
    missing = [relative for relative in assets if not (ASSETS / relative).is_file()]
    extra = []
    if MEDIA_DIR.is_dir():
        known = {ASSETS / relative for relative in assets}
        extra = sorted(
            str(path.relative_to(ASSETS))
            for path in MEDIA_DIR.rglob("*")
            if path.is_file() and path not in known
        )

    ids = {stretch.get("id") for stretch in catalog.get("stretches", [])}
    broken_routines = [
        routine.get("id", "?")
        for routine in catalog.get("routines", [])
        if any(stretch_id not in ids for stretch_id in routine.get("stretchIds", []))
    ]

    manifest = read_manifest()
    checksum_errors: list[str] = []
    if not manifest:
        print("Aviso: tools/stretch_media.sha256 ausente; apenas existência foi conferida.")
    else:
        for relative in assets:
            path = ASSETS / relative
            if not path.is_file():
                continue
            expected = manifest.get(relative)
            if expected is None:
                checksum_errors.append(f"{relative} (fora do manifesto)")
            elif sha256(path) != expected:
                checksum_errors.append(f"{relative} (checksum divergente)")

    print(f"Catálogo: {len(catalog.get('stretches', []))} alongamentos, "
          f"{len(catalog.get('routines', []))} rotinas")
    print(f"Assets referenciados: {len(assets)} | ausentes: {len(missing)}")
    print(f"Arquivos extras na pasta de mídia: {len(extra)}")
    print(f"Rotinas com IDs inválidos: {len(broken_routines)}")
    if missing:
        print("Ausentes:")
        for relative in missing[:20]:
            print(f"  - {relative}")
        if len(missing) > 20:
            print(f"  ... e mais {len(missing) - 20}")
    if checksum_errors:
        print("Checksums com problema:")
        for relative in checksum_errors[:20]:
            print(f"  - {relative}")
        if len(checksum_errors) > 20:
            print(f"  ... e mais {len(checksum_errors) - 20}")
    if extra:
        print("Arquivos não referenciados (podem ser removidos):")
        for relative in extra[:10]:
            print(f"  - {relative}")
        if len(extra) > 10:
            print(f"  ... e mais {len(extra) - 10}")

    return 1 if missing or checksum_errors or broken_routines else 0


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument(
        "--write",
        action="store_true",
        help="grava o manifesto SHA-256 a partir dos arquivos atuais",
    )
    args = parser.parse_args()

    catalog = load_catalog()
    assets = referenced_assets(catalog)
    if args.write:
        write_manifest(assets)
    return verify(catalog, assets)


if __name__ == "__main__":
    sys.exit(main())
