#!/usr/bin/env python3
"""Replaces the Jellyfin server and web client in the runtime with the ones built on GitHub.

Usage: swap-jellyfin.py [--ffmpeg <ffmpeg dir>] <server dir> <web dir> <runtime tar or its .xz pieces in order> ... <tar out>

<server dir> is the "out" folder of the jellyfin-server artifact (the workflow in
.github/workflows/runtime-build.yml on the ci/runtime-build branch) and <web dir> its jellyfin-web
"dist" folder. Everything under lib/jellyfin is replaced; the rest of the runtime is kept.

With --ffmpeg, FFmpeg is replaced too: <ffmpeg dir> is the "result" folder of the jellyfin-ffmpeg
artifact (.github/workflows/ffmpeg-build.yml), which has opt/jellyfin (FFmpeg's own libraries) and
lib (the libraries it uses from Termux). Everything under opt/jellyfin/lib and opt/jellyfin/bin is
replaced, and a library in lib with the same name is replaced by the new one.

Run slim-bootstrap.py on the result, then pack-bootstrap.py.
"""
import io
import os
import posixpath
import subprocess
import sys
import tarfile

TARGET = "lib/jellyfin"


def clean(name):
    return name[2:] if name.startswith("./") else name


def read(paths):
    data = b""
    for path in paths:
        if path.endswith(".xz"):
            data += subprocess.run(["xz", "-dc", path], capture_output=True, check=True).stdout
        else:
            data += open(path, "rb").read()
    return data


def main(args):
    ffmpeg = None
    if args[:1] == ["--ffmpeg"]:
        ffmpeg, args = args[1], args[2:]
        if not os.path.isfile(os.path.join(ffmpeg, "opt/jellyfin/bin/ffmpeg")):
            sys.exit("no opt/jellyfin/bin/ffmpeg in " + ffmpeg)
    if len(args) < 4:
        sys.exit(__doc__)
    server, web, inputs, output = args[0], args[1], args[2:-1], args[-1]
    for folder in (server, web):
        if not os.path.isdir(folder):
            sys.exit("not a folder: " + folder)
    if not os.path.isfile(os.path.join(server, "jellyfin.dll")):
        sys.exit("no jellyfin.dll in " + server)
    if not os.path.isfile(os.path.join(web, "index.html")):
        sys.exit("no index.html in " + web)

    source = tarfile.open(fileobj=io.BytesIO(read(inputs)))
    reference = source.getmember(TARGET + "/jellyfin.dll")

    def stamp(info):
        info.mtime, info.uid, info.gid = reference.mtime, reference.uid, reference.gid
        info.uname, info.gname = reference.uname, reference.gname
        return info

    removed = added = 0
    with tarfile.open(output, "w", format=source.format) as out:
        def add_dir(name):
            info = stamp(tarfile.TarInfo(name))
            info.type, info.mode = tarfile.DIRTYPE, 0o755
            out.addfile(info)

        def add_tree(folder, base):
            count = 0
            add_dir(base)
            for root, dirs, files in os.walk(folder):
                dirs.sort()
                rel = os.path.relpath(root, folder).replace("\\", "/")
                here = base if rel == "." else base + "/" + rel
                if rel != ".":
                    add_dir(here)
                for name in sorted(files):
                    path = os.path.join(root, name)
                    info = stamp(tarfile.TarInfo(here + "/" + name))
                    info.size, info.mode = os.path.getsize(path), 0o644
                    with open(path, "rb") as stream:
                        out.addfile(info, stream)
                    count += 1
            return count

        replaced = set()
        if ffmpeg:
            for _, _, names in os.walk(os.path.join(ffmpeg, "lib")):
                replaced.update("lib/" + name for name in names)
        for member in source:
            name = clean(member.name).rstrip("/")
            if name == TARGET or name.startswith(TARGET + "/"):
                removed += 1
                continue
            if ffmpeg and (name in replaced or posixpath.dirname(name) in ("opt/jellyfin/lib", "opt/jellyfin/bin")):
                removed += 1
                continue
            out.addfile(member, source.extractfile(member) if member.isreg() else None)
        files = add_tree(server, TARGET)
        files += add_tree(web, TARGET + "/jellyfin-web")
        if ffmpeg:
            for root, _, names in os.walk(ffmpeg):
                for name in sorted(names):
                    path = os.path.join(root, name)
                    arc = os.path.relpath(path, ffmpeg).replace("\\", "/")
                    if not arc.startswith(("opt/jellyfin/", "lib/")):
                        continue
                    info = stamp(tarfile.TarInfo(arc))
                    info.size = os.path.getsize(path)
                    info.mode = 0o755 if arc.startswith("opt/jellyfin/bin/") else 0o644
                    with open(path, "rb") as stream:
                        out.addfile(info, stream)
                    files += 1
        added = files
    print("replaced %d entries under %s with %d files" % (removed, TARGET, added))


if __name__ == "__main__":
    main(sys.argv[1:])
