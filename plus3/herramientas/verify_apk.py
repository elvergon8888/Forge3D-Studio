#!/usr/bin/env python3
"""Validación estructural, de ganchos, alineación, badging y firma de los APK."""
from __future__ import annotations

import argparse
from pathlib import Path
import shutil
import struct
import subprocess
import sys
import zipfile

ROOT = Path(__file__).resolve().parents[1]


def run(cmd: list[str]) -> str:
    p = subprocess.run([str(x) for x in cmd], text=True, capture_output=True)
    if p.returncode:
        sys.stdout.write(p.stdout)
        sys.stderr.write(p.stderr)
        raise RuntimeError(f"Fallo: {' '.join(str(x) for x in cmd)}")
    return p.stdout + p.stderr


def check_apk(path: Path, base: Path | None) -> None:
    print(f"\n=== {path.name} ===")
    raw = path.read_bytes()
    with zipfile.ZipFile(path) as archive:
        bad = archive.testzip()
        assert bad is None, f"CRC incorrecto: {bad}"
        names = archive.namelist()
        assert len(names) == len(set(names)), "Hay entradas ZIP duplicadas"
        for n in range(1, 8):
            name = f"classes{n if n > 1 else ''}.dex"
            assert archive.read(name).startswith(b"dex\n"), f"DEX inválido: {name}"
        for info in archive.infolist():
            if info.compress_type != zipfile.ZIP_STORED:
                continue
            offset = info.header_offset
            name_len, extra_len = struct.unpack("<HH", raw[offset + 26:offset + 30])
            data_offset = offset + 30 + name_len + extra_len
            alignment = 16384 if info.filename.endswith(".so") else 4
            assert data_offset % alignment == 0, (
                f"{info.filename}: offset {data_offset}, alineación {alignment}")
        if base:
            with zipfile.ZipFile(base) as reference:
                assert archive.read("classes7.dex") == reference.read("classes7.dex"), \
                    "classes7.dex no coincide con la referencia"
            print("classes7.dex: idéntico a la referencia")
    print("ZIP/CRC, 7 DEX y alineación 4/16384: correctos")

    badging = run(["aapt2", "dump", "badging", path])
    first = badging.splitlines()[0]
    print(first)
    assert "name='com.forge3d.studio'" in first
    assert "versionCode='2'" in first and "versionName='2.0.0'" in first

    verify_dir = ROOT / "build" / ("verify_" + path.stem)
    shutil.rmtree(verify_dir, ignore_errors=True)
    verify_dir.mkdir(parents=True)
    for n, class_name, hook in (
        (4, "com/forge3d/studio/mcp/McpTools.smali", "ToolsPlus;->register"),
        (6, "com/forge3d/studio/engine/FilamentHost.smali", "EnvFx;->afterRig"),
    ):
        dex = verify_dir / f"classes{n}.dex"
        with zipfile.ZipFile(path) as archive:
            dex.write_bytes(archive.read(f"classes{n}.dex"))
        out = verify_dir / f"s{n}"
        run(["d2j-dex2smali", "-f", "-o", out, dex])
        smali = (out / class_name).read_text()
        assert smali.count(hook) == 1, f"{hook}: {smali.count(hook)} apariciones"
    print("Ganchos ToolsPlus y EnvFx: exactamente uno por método")

    if "SIN_FIRMAR" not in path.name:
        signature = run(["apksigner", "verify", "--verbose", "--print-certs", path])
        assert "Verified using v1 scheme (JAR signing): true" in signature
        assert "Verified using v2 scheme (APK Signature Scheme v2): true" in signature
        print("Firma: v1 + v2 verificadas")
        for line in signature.splitlines():
            if "Signer #1 certificate SHA-256" in line:
                print(line)


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("apk", nargs="+", type=Path)
    parser.add_argument("--base", type=Path)
    args = parser.parse_args()
    for apk in args.apk:
        check_apk(apk.resolve(), args.base.resolve() if args.base else None)
    print("\nTODAS LAS VALIDACIONES HAN PASADO")


if __name__ == "__main__":
    main()
