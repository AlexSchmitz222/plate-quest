#!/usr/bin/env bash
# SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
# Usage: tools/sync.sh [-a degrees] [-l latency_ms] [-s WIDTHxHEIGHT@density] [vehicle ...]   (default screen 1080x2400@2.75;
# a tablet: -s 2560x1600@2.0; landscape and split screens too)
# Draws the rides of the vehicles on a phone-shaped screen (the motion model of the app), puts the sound under them and plays
# the videos on this computer, with the timeline of the sound below (see core/.../SyncVideo.kt). Videos: core/build/sync/<vehicle>.mp4
set -euo pipefail
cd "$(dirname "$0")/.."
angle=35; latency=0; screen=1080x2400@2.75
while getopts "a:l:s:" o; do case $o in a) angle=$OPTARG;; l) latency=$OPTARG;; s) screen=$OPTARG;; *) exit 1;; esac; done
shift $((OPTIND - 1))
if [ -z "${JAVA_HOME:-}" ]; then
    jdk=$(ls -d "$HOME"/.local/share/jdk/jdk-21* 2>/dev/null | head -1 || true)
    [ -n "$jdk" ] && export JAVA_HOME="$jdk"
fi
./gradlew -q :core:syncFrames -PsyncArgs="build/sync $angle $latency $screen $*"
names=("$@")
[ ${#names[@]} -eq 0 ] && names=(pedestrian bicycle bicycle_horn tractor oldtimer truck car ambulance police motorbike sports)
for n in "${names[@]}"; do
    d=core/build/sync/$n
    ffmpeg -loglevel error -y -framerate 30 -i "$d/frame%04d.png" -i "$d/sound.wav" -c:v libx264 -pix_fmt yuv420p -c:a aac -shortest "core/build/sync/$n.mp4"
done
for n in "${names[@]}"; do ffplay -loglevel error -autoexit "core/build/sync/$n.mp4"; done
