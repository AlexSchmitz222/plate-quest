#!/usr/bin/env bash
# SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
# Usage: tools/sounds.sh [name ...]   Writes the vehicle sounds and plays them on this computer (default: all).
set -euo pipefail
cd "$(dirname "$0")/.."
if [ -z "${JAVA_HOME:-}" ]; then
    jdk=$(ls -d "$HOME"/.local/share/jdk/jdk-21* 2>/dev/null | head -1 || true)
    [ -n "$jdk" ] && export JAVA_HOME="$jdk"
fi
./gradlew -q :core:dumpSounds
# Copies for players that dislike 22 kHz mono: 44.1 kHz stereo, twice as loud (core/build/sounds/hifi)
mkdir -p core/build/sounds/hifi
for f in core/build/sounds/*.wav; do ffmpeg -loglevel error -y -i "$f" -ar 44100 -ac 2 -af volume=2 "core/build/sounds/hifi/$(basename "$f")"; done
names=("$@")
[ ${#names[@]} -eq 0 ] && names=(pedestrian bicycle bicycle_horn tractor oldtimer truck car ambulance police motorbike sports)
for n in "${names[@]}"; do echo "$n"; pw-play "core/build/sounds/$n.wav"; done
