#!/usr/bin/env python3
"""Collects the headers and pkg-config files needed to build against the bootstrap libraries.

The bootstrap archive ships the libraries but no headers. Headers are taken from the Termux
package repository, checksums verified; the libraries themselves come from the archive.
Usage: sysroot.py <sysroot dir>
"""
import hashlib
import io
import os
import posixpath
import re
import sys
import tarfile
import urllib.request

REPO = "https://packages.termux.dev/apt/termux-main/"
PREFIX = "/data/data/com.termux/files/usr"
# Dependencies of the Termux jellyfin-ffmpeg subpackage, plus header-only build inputs
WANTED = """libchromaprint fontconfig freetype fribidi harfbuzz libandroid-glob libass libbluray
libbz2 libdav1d libgmp libiconv liblzma libmp3lame libopenmpt libopus libsrt libtheora
libvorbis libvpx libwebp libx264 libx265 libxml2 libzimg ocl-icd openssl3 svt-av1 zlib
libogg opencl-headers opencl-clhpp""".split()
# The bootstrap archive has OpenSSL 3; the current "openssl" package is OpenSSL 4
SKIP = {"openssl"}


def fetch(url):
    request = urllib.request.Request(url, headers={"User-Agent": "generic-client"})
    with urllib.request.urlopen(request, timeout=180) as response:
        return response.read()


def packages():
    index = fetch(REPO + "dists/stable/main/binary-aarch64/Packages").decode("utf-8", "replace")
    result = {}
    for block in index.split("\n\n"):
        fields = dict(re.findall(r"(?m)^([A-Za-z0-9-]+): (.*)$", block))
        if "Package" in fields:
            result[fields["Package"]] = fields
    return result


def closure(index, names):
    todo, seen = list(names), []
    while todo:
        name = todo.pop(0)
        if name in seen or name in SKIP or name not in index:
            continue
        seen.append(name)
        todo += [d.strip().split(" ")[0] for d in index[name].get("Depends", "").split(",") if d.strip()]
    return seen


def data_tar(deb):
    """A .deb is an ar archive; return its data.tar member."""
    position = 8
    while position < len(deb):
        name = deb[position:position + 16].decode().strip().rstrip("/")
        size = int(deb[position + 48:position + 58])
        if name.startswith("data.tar"):
            return tarfile.open(fileobj=io.BytesIO(deb[position + 60:position + 60 + size]))
        position += 60 + size + size % 2
    raise ValueError("no data.tar in package")


def target_path(name, relative):
    """Where a packaged file goes in the sysroot, or None to leave it out."""
    if name == "openssl3":
        # installed beside OpenSSL 4 under its own directory; flatten the headers
        match = re.search(r"(?:^|/)include/(?:[^/]+/)?(openssl/.+)$", relative)
        return "include/" + match.group(1) if match else None
    if relative.startswith("include/"):
        return relative
    if relative.startswith(("lib/pkgconfig/", "share/pkgconfig/")):
        return relative
    # headers that live under lib/, for example glib's configuration header
    if relative.startswith("lib/") and "/include/" in relative:
        return relative
    return None


def main(sysroot):
    index = packages()
    for name in closure(index, WANTED):
        info = index[name]
        deb = fetch(REPO + info["Filename"])
        if hashlib.sha256(deb).hexdigest() != info["SHA256"]:
            raise SystemExit("checksum mismatch: " + name)
        with data_tar(deb) as tar:
            members = {posixpath.normpath(m.name): m for m in tar}
            for path, member in members.items():
                marker = PREFIX.lstrip("/") + "/"
                if marker not in path:
                    continue
                destination = target_path(name, path.split(marker, 1)[1])
                if destination is None:
                    continue
                target = member
                for _ in range(8):
                    if target is None or not target.issym():
                        break
                    target = members.get(posixpath.normpath(
                        posixpath.join(posixpath.dirname(posixpath.normpath(target.name)), target.linkname)))
                if target is None or not target.isfile():
                    continue
                content = tar.extractfile(target).read()
                if destination.endswith(".pc"):
                    content = content.replace(PREFIX.encode(), sysroot.encode())
                out = os.path.join(sysroot, destination)
                os.makedirs(os.path.dirname(out), exist_ok=True)
                with open(out, "wb") as handle:
                    handle.write(content)
        print(name, info["Version"])

    for module, libs in (("libcrypto", "-lcrypto"), ("libssl", "-lssl -lcrypto"), ("openssl", "-lssl -lcrypto")):
        with open(os.path.join(sysroot, "lib/pkgconfig", module + ".pc"), "w") as handle:
            handle.write("Name: %s\nDescription: OpenSSL 3 from the bootstrap archive\nVersion: 3.6.1\n"
                         "Cflags: -I%s/include\nLibs: -L%s/lib %s\n" % (module, sysroot, sysroot, libs))


if __name__ == "__main__":
    main(os.path.abspath(sys.argv[1]))
