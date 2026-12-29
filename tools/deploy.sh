#!/bin/bash
# Run the tests, build the release app, install it on the connected tablet and open it.
set -euo pipefail
cd "$(dirname "$0")/.."
export JAVA_HOME="${JAVA_HOME:-/Applications/Android Studio.app/Contents/jbr/Contents/Home}"
./gradlew testDebugUnitTest assembleRelease -q
tools/check-secrets.sh
adb install -r app/build/outputs/apk/release/app-release.apk
# `am start` hangs on the lock screen, so wake the tablet first (it has no PIN).
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
adb shell am start -n com.mockingbird.thirdhue/.MainActivity
