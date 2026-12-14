#!/system/bin/sh
# Installed by Fishbowl as opt/jellyfin/bin/ffmpeg; the real binary sits beside it as ffmpeg.bin.
# Transcodes on the phone's video chip (MediaCodec) when the Fishbowl switch is on, and falls back
# to software if the chip cannot do it. V4L2 does not work on Android, so if Jellyfin's hardware
# acceleration is set to it, its encoder is replaced according to the same switch.

here=${0%/*}
root=${here%/bin}
real=$here/ffmpeg.bin
# libmediandk pulls in Android libraries that must not resolve to same-named ones in the bundle
export LD_LIBRARY_PATH="$root/syslib:$root/lib:${root%/opt/jellyfin}/lib${LD_LIBRARY_PATH:+:$LD_LIBRARY_PATH}"

v4l2=0 software=0 input= filter= maxrate= bitrate= segment=3 rate_given= prev=
for arg in "$@"; do
    case $arg in
        h264_v4l2m2m | hevc_v4l2m2m) v4l2=1 ;;
        libx264 | libx265) software=1 ;;
    esac
    case $prev in
        -i) [ -z "$input" ] && input=$arg ;;
        -vf | -filter_complex) filter=$arg ;;
        -maxrate | -maxrate:v*) maxrate=$arg ;;
        -b:v | -b:v:*) bitrate=$arg ;;
        -hls_time) segment=${arg%.*} ;;
    esac
    case $arg in
        -r | -r:v*) rate_given=1 ;;
    esac
    prev=$arg
done

chip=0
[ -e "$root/use-video-chip" ] && chip=1
[ $v4l2 = 1 ] || { [ $software = 1 ] && [ $chip = 1 ]; } || exec "$real" "$@"

mode=software decoder= rate= gop=
if [ $chip = 1 ]; then
    # Codec name and frame rate of the video stream, as "hevc,24000/1001"
    probe=$("$here/ffprobe" -v error -select_streams v:0 -show_entries stream=codec_name,r_frame_rate \
        -of csv=p=0 "$input" </dev/null 2>/dev/null | head -n 1)

    # 10-bit tone mapping needs the software decoder's frames
    decoder=
    case $filter in
        *tonemap*) ;;
        *)
            case ${probe%%,*} in
                h264 | hevc) decoder=${probe%%,*}_mediacodec ;;
            esac
            ;;
    esac

    # The chip places keyframes at a rounded-down frame rate and ignores -force_key_frames, so a
    # 23.976 fps source is raised to 24 to keep every segment exactly as long as Jellyfin expects
    rate=
    gop=
    fraction=${probe#*,}
    num=${fraction%/*}
    den=${fraction#*/}
    case "$num$den" in
        "" | *[!0-9]*) ;;
        *)
            if [ "$den" -gt 0 ] && [ "$segment" -gt 0 ] 2>/dev/null; then
                whole=$(((num + den / 2) / den))
                if [ $whole -gt 0 ] && [ $whole -le 120 ]; then
                    [ $((num % den)) != 0 ] && [ -z "$rate_given" ] && rate=$whole
                    gop=$((whole * segment))
                fi
            fi
            ;;
    esac

    encoder=h264_mediacodec
    for arg in "$@"; do
        case $arg in
            libx265 | hevc_v4l2m2m) encoder=hevc_mediacodec ;;
        esac
    done

    # Try a few frames with the real filter before committing: a chip failure here is recoverable
    try() {
        case $filter in
            "" | *"["*) "$real" -nostdin -v error $1 -i "$input" -map 0:v:0 -frames:v 8 -an -sn \
                -c:v $encoder -b:v 1000000 -f null - </dev/null >/dev/null 2>&1 ;;
            *) "$real" -nostdin -v error $1 -i "$input" -map 0:v:0 -frames:v 8 -an -sn -vf "$filter" \
                -c:v $encoder -b:v 1000000 -f null - </dev/null >/dev/null 2>&1 ;;
        esac
    }

    mode=software
    if [ -n "$decoder" ] && try "-c:v $decoder"; then
        mode=both
    elif try ""; then
        mode=encode
    fi
    echo "Fishbowl: video chip mode=$mode decoder=${decoder:-none}" >&2
fi

# Rebuild the argument list in place: every argument is shifted off the front and appended again
count=$# drop=0 codec_next=0 added_decoder=0
while [ $count -gt 0 ]; do
    arg=$1
    shift
    count=$((count - 1))
    if [ $drop = 1 ]; then
        drop=0
        continue
    fi
    if [ $codec_next = 1 ]; then
        codec_next=0
        case $arg in
            libx264 | h264_v4l2m2m)
                if [ $mode = software ]; then
                    set -- "$@" libx264
                    [ $v4l2 = 1 ] && set -- "$@" -preset veryfast
                else
                    set -- "$@" h264_mediacodec
                    [ -z "$bitrate" ] && set -- "$@" -b:v "${maxrate:-4000000}"
                    [ -n "$rate" ] && set -- "$@" -r $rate
                    [ -n "$gop" ] && set -- "$@" -g $gop
                fi
                continue
                ;;
            libx265 | hevc_v4l2m2m)
                if [ $mode = software ]; then
                    set -- "$@" libx265
                    [ $v4l2 = 1 ] && set -- "$@" -preset veryfast
                else
                    set -- "$@" hevc_mediacodec
                    [ -z "$bitrate" ] && set -- "$@" -b:v "${maxrate:-4000000}"
                    [ -n "$rate" ] && set -- "$@" -r $rate
                    [ -n "$gop" ] && set -- "$@" -g $gop
                fi
                continue
                ;;
        esac
        set -- "$@" "$arg"
        continue
    fi
    case $arg in
        -codec:v | -codec:v:* | -c:v | -c:v:* | -vcodec) codec_next=1 ;;
        -preset | -crf | -x264opts | -x264opts:* | -x265-params | -x265-params:* | \
            -profile:v | -profile:v:* | -level | -sc_threshold | -sc_threshold:* | -tune)
            if [ $mode != software ]; then
                drop=1
                continue
            fi
            ;;
        -g | -g:v | -g:v:* | -keyint_min | -keyint_min:v | -keyint_min:v:*)
            if [ $mode != software ] && [ -n "$gop" ]; then
                drop=1
                continue
            fi
            ;;
        -i)
            if [ $mode = both ] && [ $added_decoder = 0 ]; then
                set -- "$@" -c:v "$decoder"
                added_decoder=1
            fi
            ;;
    esac
    set -- "$@" "$arg"
done

exec "$real" "$@"
