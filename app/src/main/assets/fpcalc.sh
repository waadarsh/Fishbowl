#!/system/bin/sh
# Audio fingerprints for Lidarr, made with the bundled FFmpeg's chromaprint output.
# @PREFIX@ is filled in when the app installs this script.
PREFIX="@PREFIX@"
FFMPEG="$PREFIX/opt/jellyfin/bin/ffmpeg"
export LD_LIBRARY_PATH="$PREFIX/opt/jellyfin/lib:$PREFIX/lib${LD_LIBRARY_PATH:+:$LD_LIBRARY_PATH}"

length=120
format=default
input=
while [ $# -gt 0 ]; do
    case "$1" in
        -json) format=json ;;
        -plain) format=plain ;;
        -length) shift; length="$1" ;;
        -version|--version) echo "fpcalc (Pocketfin script, FFmpeg chromaprint)"; exit 0 ;;
        -h|-help|--help) echo "usage: fpcalc [-length SECS] [-json|-plain] FILE"; exit 0 ;;
        -*) echo "fpcalc: unknown option $1" >&2; exit 2 ;;
        *) input="$1" ;;
    esac
    shift
done
[ -n "$input" ] || { echo "fpcalc: no input file" >&2; exit 2; }

fingerprint=$("$FFMPEG" -nostdin -v error -t "$length" -i "$input" -vn -f chromaprint -) || exit 1
[ -n "$fingerprint" ] || { echo "fpcalc: could not fingerprint $input" >&2; exit 1; }

time=$("$FFMPEG" -nostdin -hide_banner -i "$input" 2>&1 | sed -n 's/.*Duration: \([0-9:.]*\).*/\1/p' | head -n 1)
seconds=$(echo "$time" | awk -F: '{ printf "%.2f", $1 * 3600 + $2 * 60 + $3 }')

case "$format" in
    json) printf '{\n  "duration": %s,\n  "fingerprint": "%s"\n}\n' "$seconds" "$fingerprint" ;;
    plain) printf '%s\n' "$fingerprint" ;;
    *) printf 'DURATION=%s\nFINGERPRINT=%s\n' "${seconds%.*}" "$fingerprint" ;;
esac
