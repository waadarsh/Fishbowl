#!/usr/bin/env python3
"""Packs the Jellyfin runtime into the chunks the app unpacks side by side.

Usage: pack-bootstrap.py <runtime tar, .gz or .xz, or its parts in order> ... <assets folder>

The tar is cut into pieces of CHUNK bytes and each is packed as its own .xz file, so the
app can unpack several at once. The files put together are still one valid .tar.xz.
Each piece uses the ARM64 filter where that makes it smaller. Needs xz 5.4 or newer.
"""
import concurrent.futures
import gzip
import lzma
import os
import subprocess
import sys

CHUNK = 8 * 1024 * 1024
NAME = "jellyfin-bootstrap.tar."


def read_tar(paths):
    data = b"".join(open(path, "rb").read() for path in paths)
    if data[:2] == b"\x1f\x8b":
        return gzip.decompress(data)
    if data[:6] == b"\xfd7zXZ\x00":
        return lzma.decompress(data)
    return data


def xz(piece, *filters):
    return subprocess.run(["xz", "--stdout", "--check=crc32", *filters],
                          input=piece, capture_output=True, check=True).stdout


def pack(piece):
    return min(xz(piece, "-6"), xz(piece, "--arm64", "--lzma2=preset=6"), key=len)


def main(args):
    if len(args) < 2:
        sys.exit(__doc__)
    *inputs, folder = args
    tar = read_tar(inputs)
    pieces = [tar[start:start + CHUNK] for start in range(0, len(tar), CHUNK)]
    for name in os.listdir(folder):
        if name.startswith(NAME) and name.endswith(".xz"):
            os.remove(os.path.join(folder, name))
    total = 0
    with concurrent.futures.ThreadPoolExecutor(os.cpu_count()) as pool:
        for number, packed in enumerate(pool.map(pack, pieces)):
            with open(os.path.join(folder, "%s%03d.xz" % (NAME, number)), "wb") as out:
                out.write(packed)
            total += len(packed)
    print("%d pieces, %.1f MB from %.1f MB" % (len(pieces), total / 1e6, len(tar) / 1e6))


if __name__ == "__main__":
    main(sys.argv[1:])
