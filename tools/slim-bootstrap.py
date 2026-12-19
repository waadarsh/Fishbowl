#!/usr/bin/env python3
"""Drops what the Jellyfin server never reads at run time from the runtime tar.

Usage: slim-bootstrap.py <runtime tar or its .xz pieces in order> ... <slim tar out>

Removed: the unused .NET 9 runtime (Jellyfin runs on 10.0.x), the static .a libraries,
the Mono C headers, the Termux package database and the test files, the Noto Sans CJK web
fonts (browsers use the system CJK fonts) with their @font-face rules, and the subtitle
renderer's no-WebAssembly fallback. Pack the result with pack-bootstrap.py. The kept files
and their order do not change.
"""
import fnmatch
import io
import posixpath
import re
import struct
import subprocess
import sys
import tarfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
PROGRAMS = ROOT / "app/src/main/programs"

# Folders that go with their files (the rest of the folders stay, empty folders are harmless).
DROP_DIRS = ["lib/dotnet/*/9.*", "lib/dotnet/*/*/9.*", "lib/dotnet/metadata/workloads/9.*",
             "libexec/installed-tests*"]

# Matched against the member name without a leading "./". Directories are kept.
DROP = [
    "lib/dotnet/shared/*/9.*",           # .NET 9 runtimes (Jellyfin 12 targets net10)
    "lib/dotnet/host/fxr/9.*",           # .NET 9 host resolver
    "lib/dotnet/metadata/workloads/9.*",
    "*.a",                               # static libraries
    "lib/dotnet/*.h",                    # Mono headers
    "var/lib/dpkg/*",                    # Termux package database
    "var/lib/apt/*",
    "libexec/installed-tests/*",         # test binaries and scripts
    "lib/libicutest.so*",
    "bin/gtester",
    "bin/*",                             # Termux shell tools: nothing in the app runs them
    "lib/apt/*", "lib/gawk/*", "lib/gbm/*", "lib/dri/*", "lib/cairo/*", "lib/bash/*",  # tool plugins
    "lib/jellyfin/jellyfin-web/libraries/subtitles-octopus-worker-legacy.js",  # no-WebAssembly fallback
]

WEB = "lib/jellyfin/jellyfin-web/"
CJK = ("HK", "JP", "KR", "SC", "TC")
CJK_FONT = re.compile(r"^noto-sans-(%s)-.*\.woff2$" % "|".join(c.lower() for c in CJK))
CJK_FACE = re.compile(r"@font-face\s*\{[^}]*font-family:\s*['\"]?Noto Sans (?:%s)\b[^}]*\}" % "|".join(CJK))


def clean(name):
    return name[2:] if name.startswith("./") else name


def dropped(member):
    name = clean(member.name)
    if name.startswith(WEB) and CJK_FONT.match(name.rsplit("/", 1)[-1]):
        return True
    patterns = DROP_DIRS if member.isdir() else DROP
    return any(fnmatch.fnmatchcase(name.rstrip("/"), pattern) for pattern in patterns)


# Native libraries that nothing loads: not needed by any program, by the .NET runtime or by the
# server's own libraries, neither by dependency list nor by a name mentioned inside a library
# that is loaded. Plugin files in subfolders (OpenSSL modules and engines) count as needed.
LIB_NAME = re.compile(rb"lib[A-Za-z0-9_+.-]+\.so(?:\.[0-9]+)*")
# Libraries the managed code opens by name at run time.
LOADED_BY_NAME = ("libssl.so.3", "libcrypto.so.3", "libz.so.1", "libz.so", "libSkiaSharp.so",
                  "libHarfBuzzSharp.so", "libe_sqlite3.so", "libfontconfig.so", "libfontconfig.so.1")


def needed(data):
    """The DT_NEEDED names of an ELF file, [] if it has none, None if it is not an ELF file."""
    if data[:4] != b"\x7fELF" or data[4] != 2:
        return None
    phoff, = struct.unpack_from("<Q", data, 0x20)
    phentsize, phnum = struct.unpack_from("<HH", data, 0x36)
    dynamic, loads = None, []
    for i in range(phnum):
        kind, _, off, va, _, size, _, _ = struct.unpack_from("<IIQQQQQQ", data, phoff + i * phentsize)
        if kind == 2:
            dynamic = (off, size)
        elif kind == 1:
            loads.append((va, off, size))
    if not dynamic:
        return []
    entries = [struct.unpack_from("<qQ", data, dynamic[0] + i * 16) for i in range(dynamic[1] // 16)]
    strtab = next((v for k, v in entries if k == 5), None)
    start = next((strtab - va + off for va, off, size in loads if strtab is not None and va <= strtab < va + size), None)
    if start is None:
        return []
    return [data[start + v:data.index(b"\0", start + v)].decode() for k, v in entries if k == 1]


def unused_libraries(source, members):
    by_path = {clean(m.name).rstrip("/"): m for m in members}
    by_name = {}
    for path in by_path:
        folder, name = posixpath.split(path)
        if folder in ("lib", "opt/jellyfin/lib", "lib/jellyfin") or folder.startswith("lib/dotnet/shared"):
            by_name.setdefault(name, []).append(path)

    def target(path):
        for _ in range(10):
            member = by_path.get(path)
            if member is None or not member.issym():
                break
            link = member.linkname
            path = link.lstrip("/") if link.startswith("/") else posixpath.normpath(
                posixpath.join(posixpath.dirname(path), link))
        return path

    reached, queued, pending = set(), set(), []

    def reach(path):
        path = target(path)
        reached.add(path)
        if path not in queued:
            queued.add(path)
            pending.append(path)

    def visit(name):
        for path in by_name.get(name, []):
            reached.add(path)
            reach(path)

    for path, member in by_path.items():
        if member.isreg() and path.endswith(".so") and path.startswith(("lib/jellyfin/", "lib/dotnet/")):
            reach(path)
    for path in ("opt/jellyfin/bin/ffmpeg", "opt/jellyfin/bin/ffprobe"):
        reach(path)
    for name in LOADED_BY_NAME:
        visit(name)
    for path, member in by_path.items():
        if posixpath.dirname(path) == "lib" and posixpath.basename(path).startswith("libicu"):
            reach(path)
        elif member.isreg() and path.endswith(".so") and path.startswith(("lib/", "opt/jellyfin/lib/")) \
                and posixpath.dirname(path) not in ("lib", "opt/jellyfin/lib") \
                and not path.startswith(("lib/jellyfin/", "lib/dotnet/")):
            reach(path)
    for program in PROGRAMS.glob("*.so"):
        for name in needed(program.read_bytes()) or []:
            visit(name)
    while pending:
        path = pending.pop()
        member = by_path.get(path)
        if member is None or not member.isreg():
            continue
        data = source.extractfile(member).read()
        for name in needed(data) or []:
            visit(name)
        if data[:4] == b"\x7fELF":
            for name in {m.decode() for m in LIB_NAME.findall(data)}:
                visit(name)
    unused = set()
    for path, member in by_path.items():
        folder, name = posixpath.split(path)
        if folder in ("lib", "opt/jellyfin/lib") and ".so" in name and path not in reached \
                and (member.isreg() or target(path) not in reached):
            unused.add(path)
    return unused


def check_needed(source, members, gone):
    """Fails if a file that stays needs a library that was in the bundle and is now removed."""
    present = {posixpath.basename(clean(m.name).rstrip("/")) for m in members}
    removed = {posixpath.basename(clean(m.name).rstrip("/")) for m in members if dropped(m) or clean(m.name) in gone}
    problems = []
    for member in members:
        path = clean(member.name)
        if not member.isreg() or path in gone or dropped(member) or member.size < 64:
            continue
        for name in needed(source.extractfile(member).read(0x4000000)) or []:
            if name in removed and not any(
                    posixpath.basename(clean(m.name)) == name and not dropped(m) and clean(m.name) not in gone
                    for m in members if posixpath.basename(clean(m.name)) == name):
                problems.append("%s needs %s" % (path, name))
    return problems


def read(paths):
    data = b""
    for path in paths:
        if path.endswith(".xz"):
            data += subprocess.run(["xz", "-dc", path], capture_output=True, check=True).stdout
        else:
            data += open(path, "rb").read()
    return data


def main(args):
    if len(args) < 2:
        sys.exit(__doc__)
    *inputs, output = args
    source = tarfile.open(fileobj=io.BytesIO(read(inputs)))
    members = source.getmembers()
    unused = unused_libraries(source, members)
    problems = check_needed(source, members, unused)
    if problems:
        sys.exit("removed libraries that are still needed:\n  " + "\n  ".join(problems[:30]))
    kept = removed = freed = stripped = 0
    print("%d unused native library files" % len(unused))
    with tarfile.open(output, "w", format=source.format) as out:
        for member in source:
            if dropped(member) or clean(member.name) in unused:
                removed += 1
                freed += member.size
                continue
            data = source.extractfile(member) if member.isreg() else None
            name = clean(member.name)
            if data and name.startswith(WEB) and name.endswith(".css"):
                original = data.read()
                text, faces = CJK_FACE.subn("", original.decode("utf-8"))
                body = text.encode("utf-8") if faces else original
                member.size = len(body)
                data = io.BytesIO(body)
                stripped += faces
            out.addfile(member, data)
            kept += 1
    print("kept %d, removed %d files (%.1f MB), %d CJK @font-face rules stripped"
          % (kept, removed, freed / 1e6, stripped))


if __name__ == "__main__":
    main(sys.argv[1:])
