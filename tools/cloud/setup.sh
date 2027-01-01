#!/usr/bin/env bash
# Installs what a Linux cloud machine needs to build the app. Usage: tools/cloud/setup.sh [work folder]
set -euo pipefail
W=${1:-$HOME/.quran-build}; export ANDROID_HOME=$W/sdk
mkdir -p "$W"
if [ ! -d "$ANDROID_HOME/platforms/android-34" ]; then
  mkdir -p "$W/dl" "$ANDROID_HOME/cmdline-tools"
  curl -fsSL -o "$W/dl/tools.zip" https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip
  rm -rf "$W/dl/x"; unzip -q "$W/dl/tools.zip" -d "$W/dl/x"
  rm -rf "$ANDROID_HOME/cmdline-tools/latest"; mv "$W/dl/x/cmdline-tools" "$ANDROID_HOME/cmdline-tools/latest"
  M="$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager"
  (yes || true) | "$M" --sdk_root="$ANDROID_HOME" --licenses >/dev/null
  "$M" --sdk_root="$ANDROID_HOME" "platforms;android-34" "build-tools;34.0.0" "platform-tools" >/dev/null
fi
[ -d "$W/py" ] || { python3 -m venv "$W/py"; "$W/py/bin/pip" -q install pyarrow pillow; }
echo "Ready in $W"
