#!/usr/bin/env python3
"""Unpacks Kotlin Toolchain's Spring-Boot executable JAR into a lean flat jpackage --input directory,
stripping unused cross-platform Skiko and webcam native binaries for the target OS/arch, skipping
dev-only/unused JARs, and keeping only the highest version of duplicate semver JARs."""

import argparse
import io
import re
import shutil
import zipfile
from pathlib import Path

SKIKO_NATIVE_PATTERNS = {
    "linux-x64": ("libskiko-linux-x64.so", "icudtl.dat"),
    "linux-arm64": ("libskiko-linux-arm64.so", "icudtl.dat"),
    "windows-x64": ("skiko-windows-x64.dll", "icudtl.dat"),
    "windows-arm64": ("skiko-windows-arm64.dll", "icudtl.dat"),
}

WEBCAM_NATIVE_PREFIXES = {
    "linux-x64": ("linux-x86-64/",),
    "linux-arm64": ("linux-aarch64/", "linux-arm64/"),
    "windows-x64": ("win32-x86-64/",),
    "windows-arm64": ("win32-aarch64/",),
}

SKIP_JAR_PREFIXES = (
    "bridj-",
    "hot-reload-",
    "dx-",
)

SEMVER_JAR_RE = re.compile(r"^(?P<artifact>.+)-(?P<version>\d+(?:\.\d+)+)\.jar$")


def parse_semver(ver: str) -> tuple[int, ...]:
    return tuple(int(part) for part in ver.split("."))


def strip_skiko_runtime(raw_bytes: bytes, keep_key: str) -> bytes:
    keep_names = SKIKO_NATIVE_PATTERNS[keep_key]
    buf = io.BytesIO()
    with zipfile.ZipFile(io.BytesIO(raw_bytes), "r") as zin, zipfile.ZipFile(
        buf, "w", compression=zipfile.ZIP_DEFLATED, compresslevel=6
    ) as zout:
        for item in zin.infolist():
            name = item.filename
            is_native = (
                name.endswith(".so")
                or name.endswith(".dll")
                or name.endswith(".dylib")
                or name.endswith(".dat")
            )
            if is_native and name not in keep_names:
                continue
            zout.writestr(item, zin.read(name))
    return buf.getvalue()


def strip_webcam_natives(raw_bytes: bytes, keep_key: str) -> bytes:
    keep_prefixes = WEBCAM_NATIVE_PREFIXES[keep_key]
    buf = io.BytesIO()
    with zipfile.ZipFile(io.BytesIO(raw_bytes), "r") as zin, zipfile.ZipFile(
        buf, "w", compression=zipfile.ZIP_DEFLATED, compresslevel=6
    ) as zout:
        for item in zin.infolist():
            name = item.filename
            is_native = (
                name.endswith(".so")
                or name.endswith(".dll")
                or name.endswith(".dylib")
            )
            if is_native and not name.startswith(keep_prefixes):
                continue
            zout.writestr(item, zin.read(name))
    return buf.getvalue()


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--jar", required=True, type=Path)
    parser.add_argument("--out", required=True, type=Path)
    parser.add_argument("--keep-skiko", required=True, choices=sorted(SKIKO_NATIVE_PATTERNS))
    args = parser.parse_args()

    if args.out.exists():
        shutil.rmtree(args.out)
    args.out.mkdir(parents=True, exist_ok=True)

    app_jar_path = args.out / "agent-app.jar"
    total_bytes = 0

    with zipfile.ZipFile(args.jar, "r") as outer:
        # 1. Pack BOOT-INF/classes into agent-app.jar
        with zipfile.ZipFile(app_jar_path, "w", compression=zipfile.ZIP_DEFLATED, compresslevel=6) as app_jar:
            for item in outer.infolist():
                if not item.filename.startswith("BOOT-INF/classes/") or item.is_dir():
                    continue
                rel = item.filename[len("BOOT-INF/classes/"):]
                if not rel:
                    continue
                app_jar.writestr(rel, outer.read(item.filename))
        total_bytes += app_jar_path.stat().st_size

        # 2. Find highest version among duplicate semver JARs (leave hash-suffixed JARs untouched).
        best_semver: dict[str, tuple[int, ...]] = {}
        for item in outer.infolist():
            if not item.filename.startswith("BOOT-INF/lib/") or item.is_dir():
                continue
            jar_name = Path(item.filename).name
            if not jar_name.endswith(".jar") or jar_name.startswith(SKIP_JAR_PREFIXES):
                continue
            match = SEMVER_JAR_RE.match(jar_name)
            if match:
                art = match.group("artifact")
                ver = parse_semver(match.group("version"))
                prev = best_semver.get(art)
                if prev is None or ver > prev:
                    best_semver[art] = ver

        # 3. Extract BOOT-INF/lib/*.jar flat into --input, stripping unused platform natives
        for item in outer.infolist():
            if not item.filename.startswith("BOOT-INF/lib/") or item.is_dir():
                continue
            jar_name = Path(item.filename).name
            if not jar_name.endswith(".jar"):
                continue
            if jar_name.startswith(SKIP_JAR_PREFIXES):
                print(f"Skipped unused jar: {jar_name}")
                continue
            match = SEMVER_JAR_RE.match(jar_name)
            if match:
                art = match.group("artifact")
                ver = parse_semver(match.group("version"))
                if ver < best_semver[art]:
                    print(f"Skipped duplicate older jar: {jar_name}")
                    continue
            data = outer.read(item.filename)
            if jar_name.startswith("skiko-awt-runtime-all-"):
                before_mb = len(data) / 1e6
                data = strip_skiko_runtime(data, args.keep_skiko)
                after_mb = len(data) / 1e6
                print(f"Stripped {jar_name} for {args.keep_skiko}: {before_mb:.1f} MB -> {after_mb:.1f} MB")
            elif jar_name.startswith("webcam-capture-driver-native-"):
                before_mb = len(data) / 1e6
                data = strip_webcam_natives(data, args.keep_skiko)
                after_mb = len(data) / 1e6
                print(f"Stripped {jar_name} for {args.keep_skiko}: {before_mb:.2f} MB -> {after_mb:.2f} MB")
            dest = args.out / jar_name
            dest.write_bytes(data)
            total_bytes += len(data)

    print(f"Prepared jpackage input at {args.out} ({total_bytes / 1e6:.1f} MB total)")


if __name__ == "__main__":
    main()
