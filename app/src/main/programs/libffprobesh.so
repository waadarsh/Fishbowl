#!/system/bin/sh
# Installed by Fishbowl as opt/jellyfin/bin/ffprobe; the real binary sits beside it as ffprobe.bin
here=${0%/*}
root=${here%/bin}
export LD_LIBRARY_PATH="$root/syslib:$root/lib:${root%/opt/jellyfin}/lib${LD_LIBRARY_PATH:+:$LD_LIBRARY_PATH}"
exec "$here/ffprobe.bin" "$@"
