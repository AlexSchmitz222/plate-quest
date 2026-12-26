#!/usr/bin/env bash
# SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
# Usage: tools/build.sh [test|debug|release]
set -euo pipefail
cd "$(dirname "$0")/.."

if [ -z "${JAVA_HOME:-}" ]; then
    jdk=$(ls -d "$HOME"/.local/share/jdk/jdk-21* 2>/dev/null | head -1 || true)
    [ -n "$jdk" ] && export JAVA_HOME="$jdk"
fi
[ -d "$HOME/Android/Sdk" ] && export ANDROID_HOME="${ANDROID_HOME:-$HOME/Android/Sdk}"

case "${1:-test}" in
    test) python3 tools/check_ui.py
          ./gradlew test --console=plain ;;
    debug) ./gradlew test :app:assembleDebug --console=plain
           echo "APK: app/build/outputs/apk/debug/app-debug.apk" ;;
    release) ./gradlew test :app:assembleRelease --console=plain
             mkdir -p dist
             version=$(sed -n 's/.*versionName = "\(.*\)"/\1/p' app/build.gradle.kts)
             cp app/build/outputs/apk/release/app-release.apk "dist/plate-quest-$version.apk"
             # Needed to read the line numbers of crash reports of exactly this build.
             cp app/build/outputs/mapping/release/mapping.txt "dist/plate-quest-$version.mapping.txt"
             echo "APK: dist/plate-quest-$version.apk" ;;
    *) echo "Unknown mode: $1" >&2; exit 2 ;;
esac
