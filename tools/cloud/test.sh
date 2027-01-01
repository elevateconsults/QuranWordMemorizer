#!/usr/bin/env bash
# Runs the tests, saves screenshots in app/build/screenshots and prints results. Extra arguments go to Gradle,
# for example: tools/cloud/test.sh --tests '*AppTest*'
cd "$(dirname "$0")/../.."
W=${QURAN_BUILD:-$HOME/.quran-build}
export ANDROID_HOME=$W/sdk ROBOLECTRIC_REPO=https://maven-central.storage-download.googleapis.com/maven2
rm -rf app/build/test-results
./gradlew -I tools/cloud/mirror.gradle --console=plain -q --max-workers=3 -Pscreenshots :app:testDebugUnitTest --continue "$@" 2>&1 |
  grep "^e:\|BUILD\|went wrong"
python3 tools/cloud/results.py
