TERMUX_PKG_HOMEPAGE=https://github.com/jellyfin/jellyfin-ffmpeg
TERMUX_PKG_DESCRIPTION="jellyfin-ffmpeg with MediaCodec, for Pocketfin"
TERMUX_PKG_LICENSE="GPL-3.0"
TERMUX_PKG_MAINTAINER="@waadarsh"
# 8.1.3-1, the version Termux's jellyfin-server 12.4 uses
TERMUX_PKG_VERSION=8.1.3.1
TERMUX_PKG_SRCURL="https://github.com/jellyfin/jellyfin-ffmpeg/archive/refs/tags/v${TERMUX_PKG_VERSION%.*}-${TERMUX_PKG_VERSION##*.}.tar.gz"
TERMUX_PKG_SHA256=87bedcefc860cd234cdeddbebdcd3ce45aeedc81d0fbb258ed839ff778be3140
# the same libraries as Termux's jellyfin-ffmpeg package
TERMUX_PKG_DEPENDS="libchromaprint, fontconfig, freetype, fribidi, harfbuzz, libandroid-glob, libass, libbluray, libbz2, libdav1d, libgmp, libiconv, liblzma, libmp3lame, libopenmpt, libopus, libsrt, libtheora, libvorbis, libvpx, libwebp, libx264, libx265, libxml2, libzimg, ocl-icd, openssl, svt-av1, zlib"
TERMUX_PKG_BUILD_DEPENDS="opencl-headers"
TERMUX_PKG_EXCLUDED_ARCHES="arm, i686, x86_64"
TERMUX_PKG_BUILD_IN_SRC=true

termux_step_post_get_source() {
	# Jellyfin's patches: tone mapping, subtitles and the hardware paths the server expects
	local _patch
	for _patch in $(<debian/patches/series); do
		git apply --whitespace=nowarn "debian/patches/${_patch}"
	done
	# git apply skips a patch without a word when the source is inside another checkout
	test -f libavfilter/vf_tonemapx.c || termux_error_exit "Jellyfin's patches were not applied."
}

termux_step_configure() {
	local _FFMPEG_PREFIX="${TERMUX_PREFIX}/opt/jellyfin"
	LDFLAGS="-Wl,-rpath=${_FFMPEG_PREFIX}/lib ${LDFLAGS}"

	# Termux's configure line for jellyfin-ffmpeg, plus --enable-jni --enable-mediacodec
	./configure --prefix="${_FFMPEG_PREFIX}" \
		--arch=aarch64 \
		--as="$AS" \
		--cc="$CC" \
		--cxx="$CXX" \
		--nm="$NM" \
		--ar="$AR" \
		--ranlib=llvm-ranlib \
		--pkg-config="$PKG_CONFIG" \
		--strip="$STRIP" \
		--enable-cross-compile \
		--extra-version="Jellyfin" \
		--extra-cflags="" \
		--extra-cxxflags="" \
		--extra-ldflags="" \
		--extra-ldexeflags="-pie" \
		--extra-libs="-ldl -landroid-glob" \
		--target-os=android \
		--disable-static \
		--enable-shared \
		--enable-gpl \
		--enable-version3 \
		--disable-ffplay \
		--disable-debug \
		--disable-doc \
		--disable-sdl2 \
		--disable-libxcb \
		--disable-xlib \
		--disable-indevs \
		--disable-outdevs \
		--enable-indev=lavfi \
		--enable-lto=auto \
		--enable-iconv \
		--enable-zlib \
		--enable-libfreetype \
		--enable-libfribidi \
		--enable-gmp \
		--enable-libxml2 \
		--enable-openssl \
		--enable-lzma \
		--enable-fontconfig \
		--enable-libharfbuzz \
		--enable-libvorbis \
		--enable-opencl \
		--enable-chromaprint \
		--enable-libdav1d \
		--enable-libass \
		--enable-libbluray \
		--enable-libmp3lame \
		--enable-libopus \
		--enable-libtheora \
		--enable-libvpx \
		--enable-libwebp \
		--enable-libopenmpt \
		--enable-libsrt \
		--enable-libsvtav1 \
		--enable-libx264 \
		--enable-libx265 \
		--enable-libzimg \
		--enable-neon \
		--disable-indev=android_camera \
		--enable-jni \
		--enable-mediacodec \
		--disable-vulkan

	# fail now, not after an hour of compiling, if the chip codecs did not make it in
	grep -q '^#define CONFIG_H264_MEDIACODEC_DECODER 1' config_components.h \
		|| termux_error_exit "MediaCodec is not enabled."
	grep -q '^#define CONFIG_H264_MEDIACODEC_ENCODER 1' config_components.h \
		|| termux_error_exit "The MediaCodec encoder is not enabled."
}
