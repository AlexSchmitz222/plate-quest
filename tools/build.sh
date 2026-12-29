#!/usr/bin/env bash
# SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
# Usage: tools/build.sh [test|lint|debug|release]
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
    lint) ./gradlew :app:lintDebug --console=plain ;;
    debug) ./gradlew test :app:assembleDebug --console=plain
           echo "APK: app/build/outputs/apk/debug/app-debug.apk" ;;
    release) version=$(sed -n 's/.*versionName = "\(.*\)"/\1/p' app/build.gradle.kts)
             apk="dist/plate-quest-$version.apk"
             # Needed to read the line numbers of crash reports of exactly this build:
             # retrace --partition-map FILE report.txt (Android SDK, cmdline-tools).
             mapping="dist/plate-quest-$version.mapping.prt"
             # Releases up to 0.15.5 have their mapping as .mapping.txt.
             for file in "$apk" "$mapping" "dist/plate-quest-$version.mapping.txt"; do
                 [ ! -e "$file" ] || { echo "$file exists already" >&2; exit 1; }
             done
             grep -q "^## \[$version\]" CHANGELOG.md || { echo "CHANGELOG.md has no section for $version" >&2; exit 1; }
             python3 tools/check_ui.py
             ./gradlew test :app:lintDebug :app:assembleRelease --console=plain
             mkdir -p dist
             # The mapping first: without it no APK gets into dist/.
             cp app/build/outputs/mapping/release/mapping.prt "$mapping"
             cp app/build/outputs/apk/release/app-release.apk "$apk"
             echo "APK: $apk" ;;
    *) echo "Usage: tools/build.sh [test|lint|debug|release]" >&2; exit 2 ;;
esac
