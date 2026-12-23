#!/usr/bin/env bash
# Encode the 48 Android contact strips from RosterMovementTest (-e motionPlayback true).
# Each tile is one native drawing. Use 100 ms per movement sample or 150 ms for RosterTransitionTest.
set -euo pipefail
input=${1:?Directory containing sequence-0.png through sequence-47.png}
output=${2:?Directory for MP4 reviews}
fps=${3:-10}
[[ "$fps" == 10 || "$fps" == 20/3 ]] || exit 2
mkdir -p "$output"
for group in {0..3}; do
    inputs=()
    filters=""
    tiles=""
    for tile in {0..11}; do
        inputs+=(-i "$input/sequence-$((group * 12 + tile)).png")
        filters+="[$tile:v]untile=8x8,settb=1/120,setpts=N/(($fps)*TB)[v$tile];"
        tiles+="[v$tile]"
    done
    ffmpeg -nostdin -loglevel error -y "${inputs[@]}" -filter_complex_threads 2 \
        -filter_complex "${filters}${tiles}xstack=inputs=12:grid=4x3[board]" \
        -map '[board]' -an -r "$fps" -frames:v 64 -c:v libx264 -threads 3 -crf 15 \
        -pix_fmt yuv420p -movflags +faststart "$output/motion-$group.mp4"
done
