#!/usr/bin/env python3
"""Writes runtime/runtime.lock for a folder of runtime pieces (the output of pack-bootstrap.py).

Usage: make-runtime-lock.py <folder with jellyfin-bootstrap.tar.NNN.xz> <release tag> <out file>

The lock pins every piece by SHA-256. The app build (fetchRuntime in app/build.gradle) downloads the
pieces from the release of that tag on waadarsh/Pocketfin and refuses any file that differs.
"""
import hashlib
import json
import os
import sys

REPOSITORY = "waadarsh/Pocketfin"


def main(folder, tag, out):
    names = sorted(n for n in os.listdir(folder) if n.startswith("jellyfin-bootstrap.tar.") and n.endswith(".xz"))
    if not names:
        sys.exit("no pieces in " + folder)
    pieces = []
    for name in names:
        data = open(os.path.join(folder, name), "rb").read()
        pieces.append({"name": name, "size": len(data), "sha256": hashlib.sha256(data).hexdigest()})
    lock = {
        "tag": tag,
        "url": "https://github.com/%s/releases/download/%s/" % (REPOSITORY, tag),
        "pieces": pieces,
    }
    with open(out, "w", newline="\n") as stream:
        json.dump(lock, stream, indent=2)
        stream.write("\n")
    print("%d pieces, %.1f MB" % (len(pieces), sum(p["size"] for p in pieces) / 1e6))


if __name__ == "__main__":
    if len(sys.argv) != 4:
        sys.exit(__doc__)
    main(*sys.argv[1:])
