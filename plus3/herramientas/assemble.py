#!/usr/bin/env python3
"""Ensambla, alinea y firma Forge3D Studio Plus sin rutas absolutas externas."""
from __future__ import annotations

import argparse
import hashlib
import os
from pathlib import Path
import re
import shutil
import struct
import subprocess
import sys
import zipfile

ROOT = Path(__file__).resolve().parents[1]
BUILD = ROOT / "build"
WORK = BUILD / "assemble"


def run(cmd: list[str], log: Path | None = None) -> subprocess.CompletedProcess[str]:
    print("+", " ".join(str(x) for x in cmd), flush=True)
    p = subprocess.run([str(x) for x in cmd], text=True, capture_output=True)
    if log:
        log.parent.mkdir(parents=True, exist_ok=True)
        log.write_text(p.stdout + p.stderr)
    if p.returncode:
        sys.stdout.write(p.stdout[-6000:])
        sys.stderr.write(p.stderr[-6000:])
        raise subprocess.CalledProcessError(p.returncode, cmd)
    return p


def sha256(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as f:
        for block in iter(lambda: f.read(1024 * 1024), b""):
            h.update(block)
    return h.hexdigest()


def patch_tools(path: Path) -> None:
    text = path.read_text()
    # Permite partir tanto del APK limpio como del Plus ya parcheado.
    text, removed = re.subn(
        r"^[ \t]*invoke-static\s*\{\s*\}\s*,\s*"
        r"Lcom/forge3d/studio/plus/ToolsPlus;->register\(\)V\n?",
        "", text, flags=re.MULTILINE)
    if removed > 1:
        raise RuntimeError(f"ToolsPlus.register aparece {removed} veces en {path}")
    anchor = "    invoke-virtual { v0 }, Lcom/forge3d/studio/mcp/ToolsIO;->register()V\n"
    if text.count(anchor) != 1:
        raise RuntimeError(f"Ancla ToolsIO.register inesperada: {text.count(anchor)}")
    text = text.replace(anchor, anchor +
        "    invoke-static {}, Lcom/forge3d/studio/plus/ToolsPlus;->register()V\n")
    path.write_text(text)


def patch_env(path: Path) -> None:
    text = path.read_text()
    start = text.index(".method private final updateRig(")
    end = text.index(".end method", start)
    body = text[start:end]
    previous = re.compile(
        r"^[ \t]*move-object/from16 v0, p1\n"
        r"^[ \t]*move-object/from16 v1, p2\n"
        r"^[ \t]*move-object/from16 v2, p3\n"
        r"^[ \t]*move-object/from16 v3, p6\n"
        r"^[ \t]*invoke-static\s*\{\s*v0,\s*v1,\s*v2,\s*v3\s*\}\s*,\s*"
        r"Lcom/forge3d/studio/plus/EnvFx;->afterRig\("
        r"Lcom/forge3d/studio/engine/Camera3D;"
        r"Lcom/forge3d/studio/engine/RenderSettings;"
        r"Lcom/google/android/filament/Camera;"
        r"Lcom/google/android/filament/View;\)V\n?",
        re.MULTILINE)
    body, removed = previous.subn("", body)
    if removed > 1 or "Lcom/forge3d/studio/plus/EnvFx;->afterRig" in body:
        raise RuntimeError("No se pudo normalizar el gancho EnvFx.afterRig")
    if body.count("    return-void\n") != 1:
        raise RuntimeError("updateRig no tiene el único return-void esperado")
    hook = (
        "    move-object/from16 v0, p1\n"
        "    move-object/from16 v1, p2\n"
        "    move-object/from16 v2, p3\n"
        "    move-object/from16 v3, p6\n"
        "    invoke-static { v0, v1, v2, v3 }, "
        "Lcom/forge3d/studio/plus/EnvFx;->afterRig("
        "Lcom/forge3d/studio/engine/Camera3D;"
        "Lcom/forge3d/studio/engine/RenderSettings;"
        "Lcom/google/android/filament/Camera;"
        "Lcom/google/android/filament/View;)V\n")
    body = body.replace("    return-void\n", hook + "    return-void\n")
    path.write_text(text[:start] + body + text[end:])


def package_unsigned(base: Path, classes7: Path, destination: Path) -> None:
    replacements = {
        "classes4.dex": (BUILD / "classes4.dex").read_bytes(),
        "classes6.dex": (BUILD / "classes6.dex").read_bytes(),
    }
    plus = classes7.read_bytes()
    signature_suffixes = (".SF", ".RSA", ".DSA", ".EC", ".MF")
    with zipfile.ZipFile(base) as zin, zipfile.ZipFile(destination, "w") as zout:
        seen = set()
        for info in zin.infolist():
            name = info.filename
            upper = name.upper()
            if upper.startswith("META-INF/") and upper.endswith(signature_suffixes):
                continue
            if name == "classes7.dex":
                continue  # se añade una sola vez al final
            data = replacements.get(name)
            if data is None:
                data = zin.read(name)
            else:
                seen.add(name)
            new = zipfile.ZipInfo(name, date_time=info.date_time)
            new.compress_type = info.compress_type
            new.external_attr = info.external_attr
            new.comment = info.comment
            zout.writestr(new, data)
        if seen != set(replacements):
            raise RuntimeError(f"Faltan DEX en el APK base: {set(replacements) - seen}")
        new = zipfile.ZipInfo("classes7.dex", date_time=(2026, 12, 11, 0, 0, 0))
        new.compress_type = zipfile.ZIP_DEFLATED
        zout.writestr(new, plus)


def align_apk(source: Path, destination: Path) -> None:
    """Alinea stored a 4 bytes y .so a 16 KiB, antes de cualquier firma v2."""
    with zipfile.ZipFile(source) as archive:
        infos = archive.infolist()
    raw = source.read_bytes()
    out = bytearray()
    central = []
    for info in infos:
        offset = info.header_offset
        fields = struct.unpack("<IHHHHHIIIHH", raw[offset:offset + 30])
        sig, _ver, flag, comp, mtime, mdate, _crc, _csz, _usz, name_len, extra_len = fields
        if sig != 0x04034B50:
            raise RuntimeError(f"Cabecera local inválida: {info.filename}")
        name = raw[offset + 30:offset + 30 + name_len]
        data_start = offset + 30 + name_len + extra_len
        data = raw[data_start:data_start + info.compress_size]
        alignment = 0
        if comp == zipfile.ZIP_STORED:
            alignment = 16384 if info.filename.endswith(".so") else 4
        extra = b""
        position = len(out) + 30 + name_len
        if alignment and position % alignment:
            extra = b"\0" * (alignment - position % alignment)
        new_offset = len(out)
        out += struct.pack(
            "<IHHHHHIIIHH", sig, 20, flag & ~8, comp, mtime, mdate,
            info.CRC, info.compress_size, info.file_size, name_len, len(extra))
        out += name + extra + data
        central.append((info, new_offset))
    central_start = len(out)
    for info, new_offset in central:
        name = info.filename.encode("utf-8")
        dos_time = (info.date_time[3] << 11) | (info.date_time[4] << 5) | (info.date_time[5] // 2)
        dos_date = ((info.date_time[0] - 1980) << 9) | (info.date_time[1] << 5) | info.date_time[2]
        out += struct.pack(
            "<IHHHHHHIIIHHHHHII", 0x02014B50, 20, 20, info.flag_bits & ~8,
            info.compress_type, dos_time, dos_date, info.CRC, info.compress_size,
            info.file_size, len(name), 0, 0, 0, 0, info.external_attr, new_offset)
        out += name
    central_end = len(out)
    out += struct.pack("<IHHHHIIH", 0x06054B50, 0, 0, len(central), len(central),
                       central_end - central_start, central_start, 0)
    destination.parent.mkdir(parents=True, exist_ok=True)
    destination.write_bytes(out)


def check_alignment(path: Path) -> None:
    raw = path.read_bytes()
    with zipfile.ZipFile(path) as archive:
        bad = archive.testzip()
        if bad:
            raise RuntimeError(f"CRC inválido en {bad}")
        for info in archive.infolist():
            if info.compress_type != zipfile.ZIP_STORED:
                continue
            offset = info.header_offset
            name_len, extra_len = struct.unpack("<HH", raw[offset + 26:offset + 30])
            data_offset = offset + 30 + name_len + extra_len
            alignment = 16384 if info.filename.endswith(".so") else 4
            if data_offset % alignment:
                raise RuntimeError(f"{info.filename}: offset {data_offset} no alineado a {alignment}")


def ensure_debug_key(keystore: Path) -> None:
    if keystore.exists():
        return
    keystore.parent.mkdir(parents=True, exist_ok=True)
    run([
        "keytool", "-genkeypair", "-noprompt", "-storetype", "PKCS12",
        "-keystore", keystore, "-storepass", "android", "-keypass", "android",
        "-alias", "forge3d", "-dname", "CN=Forge3D Debug,O=NanoTec",
        "-keyalg", "RSA", "-keysize", "2048", "-validity", "10000",
        "-sigalg", "SHA256withRSA",
    ], BUILD / "keytool.log")


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--base", type=Path,
        default=ROOT / "base/Forge3DStudio_v2_3_plus3_SIN_FIRMAR.apk")
    parser.add_argument("--classes7", type=Path, default=BUILD / "classes7.dex")
    parser.add_argument("--unsigned-output", type=Path,
        default=ROOT / "dist/Forge3DStudio_v2_3_plus3_SIN_FIRMAR.apk")
    parser.add_argument("--output", type=Path,
        default=ROOT / "dist/Forge3DStudio_v2_3_plus3_debugfirmado.apk")
    parser.add_argument("--unsigned", action="store_true", help="No generar el APK firmado")
    parser.add_argument("--keystore", type=Path, default=BUILD / "debug.keystore")
    args = parser.parse_args()

    base = args.base.resolve()
    classes7 = args.classes7.resolve()
    if not base.is_file() or not classes7.is_file():
        raise SystemExit("Falta el APK base o classes7.dex; ejecuta primero herramientas/build.sh")
    shutil.rmtree(WORK, ignore_errors=True)
    WORK.mkdir(parents=True)

    for n in (4, 6):
        dex = WORK / f"classes{n}.dex"
        with zipfile.ZipFile(base) as archive:
            dex.write_bytes(archive.read(f"classes{n}.dex"))
        smali = WORK / f"s{n}"
        run(["d2j-dex2smali", "-f", "-o", smali, dex], WORK / f"dex2smali{n}.log")

    tools = WORK / "s4/com/forge3d/studio/mcp/McpTools.smali"
    filament = WORK / "s6/com/forge3d/studio/engine/FilamentHost.smali"
    patch_tools(tools)
    patch_env(filament)
    for n in (4, 6):
        run(["d2j-smali", "-o", BUILD / f"classes{n}.dex", WORK / f"s{n}"],
            WORK / f"smali{n}.log")

    packaged = BUILD / "unsigned.apk"
    package_unsigned(base, classes7, packaged)
    unsigned = args.unsigned_output.resolve()
    align_apk(packaged, unsigned)
    check_alignment(unsigned)
    print(f"APK sin firmar: {unsigned}\nSHA-256: {sha256(unsigned)}")

    if not args.unsigned:
        signed = args.output.resolve()
        signed.parent.mkdir(parents=True, exist_ok=True)
        ensure_debug_key(args.keystore.resolve())
        run([
            "apksigner", "sign", "--ks", args.keystore.resolve(),
            "--ks-key-alias", "forge3d", "--ks-pass", "pass:android",
            "--key-pass", "pass:android", "--v1-signing-enabled", "true",
            "--v2-signing-enabled", "true", "--v3-signing-enabled", "false",
            "--v4-signing-enabled", "false", "--out", signed, unsigned,
        ], BUILD / "apksigner.log")
        check_alignment(signed)
        result = run(["apksigner", "verify", "--verbose", "--print-certs", signed],
                     BUILD / "verify-signature.log")
        print(result.stdout)
        print(f"APK firmado v1+v2: {signed}\nSHA-256: {sha256(signed)}")


if __name__ == "__main__":
    main()
