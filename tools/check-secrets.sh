#!/bin/bash
# Fail if anything that looks like a Claude API key is in the files git would publish, in git's
# history, or in a built APK.
set -euo pipefail
cd "$(dirname "$0")/.."
key='sk-ant-[A-Za-z0-9_-]{20,}'
bad=0

files=$(git ls-files -co --exclude-standard -z | xargs -0 grep -laE -- "$key" 2>/dev/null || true)
if [ -n "$files" ]; then echo "Looks like an API key in: $files" >&2; bad=1; fi

if git rev-parse -q --verify HEAD >/dev/null; then
    commits=$(git log --all --format=%h -G"$key" --extended-regexp)
    if [ -n "$commits" ]; then echo "Looks like an API key in commits: $commits" >&2; bad=1; fi
fi

for apk in app/build/outputs/apk/*/*.apk; do
    [ -e "$apk" ] || continue
    if [ "$(unzip -p "$apk" | LC_ALL=C grep -acE -- "$key" || true)" != 0 ]; then echo "Looks like an API key inside $apk" >&2; bad=1; fi
done

[ $bad = 0 ] && echo "No API keys found."
exit $bad
