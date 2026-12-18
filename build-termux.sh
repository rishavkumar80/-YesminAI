#!/data/data/com.termux/files/usr/bin/bash
set -euo pipefail
cd "$(dirname "$0")"

echo "=== YESMIN AI Android build ==="
if ! command -v java >/dev/null 2>&1; then
  echo "Java missing. Run: pkg install openjdk-17"
  exit 1
fi
if ! command -v gradle >/dev/null 2>&1; then
  echo "Gradle missing. Run: pkg install gradle"
  exit 1
fi

if [ -z "${ANDROID_HOME:-}" ] && [ -d "$HOME/android-sdk" ]; then
  export ANDROID_HOME="$HOME/android-sdk"
fi
if [ -z "${ANDROID_HOME:-}" ] && [ -n "${ANDROID_SDK_ROOT:-}" ]; then
  export ANDROID_HOME="$ANDROID_SDK_ROOT"
fi
if [ -n "${ANDROID_HOME:-}" ]; then
  export ANDROID_SDK_ROOT="$ANDROID_HOME"
  echo "Android SDK: $ANDROID_HOME"
else
  echo "WARNING: ANDROID_HOME is not set. Android Gradle Plugin needs an installed Android SDK."
  echo "Configure ANDROID_HOME or build this project using Android Studio."
fi

gradle --no-daemon --stacktrace assembleDebug
APK="app/build/outputs/apk/debug/app-debug.apk"
if [ -f "$APK" ]; then
  echo "SUCCESS: $APK"
else
  echo "Build finished but APK was not found at $APK"
  exit 2
fi
