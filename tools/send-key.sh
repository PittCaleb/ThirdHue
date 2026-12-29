#!/bin/bash
# Type your Claude API key into the app over USB, so you don't have to type it on the tablet.
# In the app, open Settings and tap the key box first. Then run this, and tap Save.
#
# Asks for the key, or takes it from ANTHROPIC_API_KEY=... in secrets.properties if you have that
# file (git ignores it).
set -euo pipefail
cd "$(dirname "$0")/.."
key=""
if [ -f secrets.properties ]; then key=$(sed -n 's/^ANTHROPIC_API_KEY=//p' secrets.properties | tr -d '"[:space:]'); fi
if [ -z "$key" ]; then read -rsp "Paste your key (it won't show): " key; echo; fi
if ! [[ "$key" =~ ^sk-ant-[A-Za-z0-9_-]{20,}$ ]]; then echo "That doesn't look like a Claude API key." >&2; exit 1; fi
if ! adb shell dumpsys window | grep mCurrentFocus | grep -q com.mockingbird.thirdhue; then
    echo "Third Hue isn't open on the tablet. Open its Settings, tap the key box, and try again." >&2; exit 1
fi
# Only the key box is a password box (type 0x81, plus flags on newer Android). Anywhere else, the key would show on screen.
box=$(adb shell dumpsys input_method | awk '/mInputEditorInfo/ {found=1} found && match($0, /inputType=0x[0-9a-f]+/) {print substr($0, RSTART + 10, RLENGTH - 10); exit}')
if [ $((${box:-0} & 0xfff)) != $((0x81)) ]; then
    echo "The key box isn't selected, so nothing was sent. In Settings, tap the key box so the keyboard comes up, and try again." >&2; exit 1
fi
# Sent on standard input, so the key never shows up in this computer's list of running commands.
printf 'input text %s\n' "$key" | adb shell
echo "Sent. Tap Save on the tablet."
