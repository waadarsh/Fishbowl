#!/usr/bin/env bash
# Builds jellyfin-ffmpeg for Android arm64 with MediaCodec, linked against the libraries in
# Fishbowl's bootstrap archive so it can replace the bundled build.
# Needs ANDROID_NDK and a work directory: build.sh <work dir>
set -euo pipefail

REPO_DIR=$(cd "$(dirname "$0")/../.." && pwd)
WORK=$(mkdir -p "$1" && cd "$1" && pwd)

# Matches the bundled build (Termux jellyfin-server 10.11.11-2)
FFMPEG_VERSION=7.1.4-3
FFMPEG_SHA256=38fff90f73b3c4f9c3c7270711411a4ec3cbe63b205d4b4a5525bcc532d3d31f
TERMUX_RECIPE=bfd5b8a7e9
API=24

PREFIX=/data/data/com.termux/files/usr
FFMPEG_PREFIX=$PREFIX/opt/jellyfin
SYSROOT=$WORK/sysroot
SRC=$WORK/jellyfin-ffmpeg-$FFMPEG_VERSION
OUT=$WORK/out
TC=$ANDROID_NDK/toolchains/llvm/prebuilt/linux-x86_64/bin

echo "== headers"
python3 "$REPO_DIR/tools/jellyfin-ffmpeg/sysroot.py" "$SYSROOT"

echo "== libraries from the bootstrap archive"
mkdir -p "$WORK/bundle"
cat "$REPO_DIR"/app/src/main/assets/jellyfin-bootstrap.tar.gz.part_* | tar -xzf - -C "$WORK/bundle" ./lib
cp -a "$WORK/bundle/lib/." "$SYSROOT/lib/"

echo "== source"
curl -fsSL -A generic-client -o "$WORK/ffmpeg.tar.gz" \
    "https://github.com/jellyfin/jellyfin-ffmpeg/archive/refs/tags/v$FFMPEG_VERSION.tar.gz"
echo "$FFMPEG_SHA256  $WORK/ffmpeg.tar.gz" | sha256sum -c -
tar -xzf "$WORK/ffmpeg.tar.gz" -C "$WORK"
cd "$SRC"
for p in $(<debian/patches/series); do
    git apply --whitespace=nowarn "debian/patches/$p"
done
for p in ffmpeg-configure.patch ffmpeg-libavutil-file_open.c.patch; do
    curl -fsSL -A generic-client \
        "https://raw.githubusercontent.com/termux/termux-packages/$TERMUX_RECIPE/packages/jellyfin-server/$p" |
        sed "s|@TERMUX_PREFIX@|$PREFIX|g" | patch -p2
done

echo "== configure"
export PKG_CONFIG_LIBDIR=$SYSROOT/lib/pkgconfig:$SYSROOT/share/pkgconfig
unset PKG_CONFIG_PATH
if ! ./configure \
    --prefix="$FFMPEG_PREFIX" \
    --arch=aarch64 \
    --target-os=android \
    --enable-cross-compile \
    --cc="$TC/aarch64-linux-android$API-clang" \
    --cxx="$TC/aarch64-linux-android$API-clang++" \
    --as="$TC/aarch64-linux-android$API-clang" \
    --nm="$TC/llvm-nm" \
    --ar="$TC/llvm-ar" \
    --ranlib="$TC/llvm-ranlib" \
    --strip="$TC/llvm-strip" \
    --pkg-config=pkg-config \
    --extra-version=Jellyfin \
    --extra-cflags="-I$SYSROOT/include" \
    --extra-ldflags="-L$SYSROOT/lib -Wl,-rpath-link=$SYSROOT/lib -Wl,-z,max-page-size=16384 -Wl,-z,defs -Wl,-rpath=$FFMPEG_PREFIX/lib -Wl,-rpath=$PREFIX/lib" \
    --extra-ldexeflags=-pie \
    --extra-libs="-ldl -landroid-glob" \
    --disable-static --enable-shared --enable-gpl --enable-version3 \
    --disable-ffplay --disable-debug --disable-doc --disable-sdl2 --disable-libxcb --disable-xlib \
    --enable-lto=auto \
    --enable-iconv --enable-zlib --enable-libfreetype --enable-libfribidi --enable-gmp \
    --enable-libxml2 --enable-openssl --enable-lzma --enable-fontconfig --enable-libharfbuzz \
    --enable-libvorbis --enable-opencl --enable-chromaprint --enable-libdav1d --enable-libass \
    --enable-libbluray --enable-libmp3lame --enable-libopus --enable-libtheora --enable-libvpx \
    --enable-libwebp --enable-libopenmpt --enable-libsrt --enable-libsvtav1 --enable-libx264 \
    --enable-libx265 --enable-libzimg --enable-neon \
    --disable-indev=android_camera --disable-vulkan \
    --enable-jni --enable-mediacodec; then
    tail -n 60 ffbuild/config.log
    exit 1
fi

for name in H264_MEDIACODEC_ENCODER HEVC_MEDIACODEC_ENCODER H264_MEDIACODEC_DECODER HEVC_MEDIACODEC_DECODER; do
    grep -q "^CONFIG_$name=yes" ffbuild/config.mak || { echo "missing: $name"; exit 1; }
done

echo "== build"
make -j"$(nproc)" >"$WORK/make.log" 2>&1 || { grep -E -B5 'error:|Error ' "$WORK/make.log" | head -80; exit 1; }
make install DESTDIR="$OUT" >/dev/null
rm -rf "${OUT:?}$FFMPEG_PREFIX/include" "${OUT:?}$FFMPEG_PREFIX/share" "${OUT:?}$FFMPEG_PREFIX/lib/pkgconfig"

echo "== checks"
cd "$OUT$FFMPEG_PREFIX"
fail=0
for f in bin/ffmpeg bin/ffprobe lib/*.so*; do
    [ -L "$f" ] && continue
    align=$("$TC/llvm-readelf" -lW "$f" | awk '$1=="LOAD"{print $NF}' | sort -u | tr '\n' ' ')
    [ "$align" = "0x4000 " ] || { echo "$f: LOAD alignment $align"; fail=1; }
    for lib in $("$TC/llvm-readelf" -d "$f" | sed -n 's/.*NEEDED.*\[\(.*\)\]/\1/p'); do
        case $lib in
            libc.so | libm.so | libdl.so | liblog.so | libandroid.so | libmediandk.so) continue ;;
        esac
        [ -e "lib/$lib" ] || [ -e "$WORK/bundle/lib/$lib" ] || { echo "$f needs $lib, not in the bundle"; fail=1; }
    done
done
[ "$fail" = 0 ]
ls -l bin lib
echo "all files are 16 KB aligned and every needed library is in the bundle"
tar -czf "$WORK/jellyfin-ffmpeg-$FFMPEG_VERSION-mediacodec-arm64.tar.gz" -C "$OUT$FFMPEG_PREFIX" bin lib
sha256sum "$WORK"/*-mediacodec-arm64.tar.gz
