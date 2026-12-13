#!/usr/bin/env bash
# SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
# Usage: tools/build.sh [test|debug]
set -euo pipefail
cd "$(dirname "$0")/.."

if [ -z "${JAVA_HOME:-}" ]; then
    jdk=$(ls -d "$HOME"/.local/share/jdk/jdk-21* 2>/dev/null | head -1 || true)
    [ -n "$jdk" ] && export JAVA_HOME="$jdk"
fi
[ -d "$HOME/Android/Sdk" ] && export ANDROID_HOME="${ANDROID_HOME:-$HOME/Android/Sdk}"

case "${1:-test}" in
    test) ./gradlew test --console=plain ;;
    debug) ./gradlew test :app:assembleDebug --console=plain
           echo "APK: app/build/outputs/apk/debug/app-debug.apk" ;;
    *) echo "Unknown mode: $1" >&2; exit 2 ;;
esac
