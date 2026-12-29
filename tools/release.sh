#!/bin/bash
# Publish the app file as a GitHub release, from an up-to-date main. The owner runs this, or asks for it.
#
#   tools/release.sh "What changed, in a sentence or two."
#
# Every pull request raises the version in app/build.gradle.kts, so there is nothing to change here.
set -euo pipefail
cd "$(dirname "$0")/.."
notes="${1:?Say what changed, for the release notes.}"
export JAVA_HOME="${JAVA_HOME:-/Applications/Android Studio.app/Contents/jbr/Contents/Home}"
sdk="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
# Android only installs an update that is signed with the same key as the version before it.
signer=815f786d0d1bf70a914fddf1cbe41c7326c54ab55c609122ba5136d1dac8f86d

git fetch -q origin main
if [ "$(git branch --show-current)" != main ] || [ -n "$(git status --porcelain)" ] ||
    [ "$(git rev-parse HEAD)" != "$(git rev-parse origin/main)" ]; then
    echo "Release only from a clean main that matches GitHub." >&2; exit 1
fi
version=$(sed -n 's/.*versionName = "\(.*\)"/\1/p' app/build.gradle.kts)
if gh release view "v$version" >/dev/null 2>&1; then echo "v$version is already out. Raise the version first." >&2; exit 1; fi

./gradlew testDebugUnitTest assembleRelease -q
tools/check-secrets.sh
apksigner=$(ls "$sdk"/build-tools/*/apksigner | tail -1)
if ! "$apksigner" verify --print-certs app/build/outputs/apk/release/app-release.apk 2>/dev/null | grep -q "SHA-256 digest: $signer"; then
    echo "This computer signs with a different key, so nobody could update to this build." >&2; exit 1
fi

# The name stays the same so that the README's download link always gets the latest version.
cp app/build/outputs/apk/release/app-release.apk app/build/ThirdHue.apk
gh release create "v$version" app/build/ThirdHue.apk --target "$(git rev-parse HEAD)" --title "Third Hue $version" --notes "$notes

To install it, download **ThirdHue.apk** below and follow the [README](https://github.com/PittCaleb/ThirdHue#install). You'll need your own Claude API key."
