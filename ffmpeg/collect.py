#!/usr/bin/env python3
"""Gathers the FFmpeg programs and every library they load into one folder of plain files.

Usage: collect.py <opt/jellyfin folder from the package> <folder of the build's libraries> <out folder>

Libraries come from the package's own lib folder (FFmpeg's) or from the builder's prefix (the
codec and image libraries), whichever has the name a program asks for. A library Android itself
provides is listed, not copied. Links are resolved so the result has no symlinks.
"""
import json
import os
import shutil
import subprocess
import sys

ANDROID = {"libc.so", "libm.so", "libdl.so", "liblog.so", "libandroid.so", "libmediandk.so",
           "libnativewindow.so", "libstdc++.so", "libjnigraphics.so", "libEGL.so", "libGLESv2.so",
           "libvulkan.so", "libOpenSLES.so", "libcamera2ndk.so"}


def needed(path):
    out = subprocess.run(["readelf", "-d", path], capture_output=True, text=True, check=True).stdout
    names = []
    for line in out.splitlines():
        if "(NEEDED)" in line and "[" in line:
            names.append(line.split("[", 1)[1].split("]", 1)[0])
    return names


def main(package, prefix_libs, out):
    ffmpeg_libs = os.path.join(package, "lib")
    for folder in ("opt/jellyfin/bin", "opt/jellyfin/lib", "lib"):
        os.makedirs(os.path.join(out, folder), exist_ok=True)
    queue, seen = [], set()
    report = {"android": [], "unresolved": [], "files": {}}

    def put(src, dest):
        shutil.copy2(os.path.realpath(src), dest)
        report["files"][os.path.relpath(dest, out)] = os.path.getsize(dest)

    for program in ("ffmpeg", "ffprobe"):
        src = os.path.join(package, "bin", program)
        if not os.path.isfile(src):
            sys.exit("missing " + src)
        put(src, os.path.join(out, "opt/jellyfin/bin", program))
        queue.append(os.path.realpath(src))
    while queue:
        current = queue.pop()
        for name in needed(current):
            if name in seen:
                continue
            seen.add(name)
            if name in ANDROID:
                report["android"].append(name)
                continue
            own = os.path.join(ffmpeg_libs, name)
            other = os.path.join(prefix_libs, name)
            if os.path.exists(own):
                put(own, os.path.join(out, "opt/jellyfin/lib", name))
                queue.append(os.path.realpath(own))
            elif os.path.exists(other):
                put(other, os.path.join(out, "lib", name))
                queue.append(os.path.realpath(other))
            else:
                report["unresolved"].append(name)
    report["android"].sort()
    report["unresolved"].sort()
    with open(os.path.join(out, "manifest.json"), "w") as stream:
        json.dump(report, stream, indent=1, sort_keys=True)
    total = sum(report["files"].values())
    print("%d files, %.1f MB; from Android: %s; unresolved: %s" % (
        len(report["files"]), total / 1e6, report["android"], report["unresolved"]))


if __name__ == "__main__":
    if len(sys.argv) != 4:
        sys.exit(__doc__)
    main(*sys.argv[1:])
