#!/usr/bin/env bash
# Runs lint and builds the APK in a second copy, so it can run at the same time as test.sh.
cd "$(dirname "$0")/../.."
W=${QURAN_BUILD:-$HOME/.quran-build}; export ANDROID_HOME=$W/sdk
mkdir -p "$W/copy"; rm -rf "$W/copy/app/src"
tar cf - --exclude=.git --exclude=build --exclude=.gradle . | tar xf - -C "$W/copy"; cd "$W/copy" || exit 1
./gradlew -I tools/cloud/mirror.gradle --console=plain -q --max-workers=1 :app:lintDebug :app:assembleDebug 2>&1 | grep "^e:\|went wrong\|rror" | head -20
echo "exit ${PIPESTATUS[0]}"
grep -o 'severity="[A-Za-z]*"' app/build/reports/lint-results-debug.xml | sort | uniq -c
ls -l "$W/copy/app/build/outputs/apk/debug/app-debug.apk"
