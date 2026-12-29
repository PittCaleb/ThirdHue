# Third Hue

An Android tablet app (Kotlin, Compose) that plays as the third player in Hues and Cues. The README explains
the game, the code layout and how to build.

## Git

- **Never commit or push to `main`.** The first commit, which created it, was the only exception.
- Every change, docs included, goes on a branch cut from an up-to-date `main` and lands through a pull request.
- Follow-ups to an open pull request go on that same pull request.
- **Every new pull request raises the version.** In `app/build.gradle.kts`, add 1 to `versionCode`, raise
  `versionName` (the last number for fixes, the middle one for new features), and set `BUILD_DATE` to that day's
  date. Follow-ups to the same pull request keep its version but update the date. Settings shows both.
- The owner merges. Don't merge or turn on auto-merge unless asked.
- Before cleaning up a branch, confirm on GitHub that its pull request really was merged.

## API keys

This repository is public.

- Never put an API key in code, tests, docs, build files, commits, issues or pull requests. Never print one.
- Each player enters their own key in the app's Settings, and `KeyBox.kt` encrypts it on the tablet. Never
  move it back into the build: anything built in can be read out of the APK.
- Run `tools/check-secrets.sh` before every commit. `tools/deploy.sh` runs it before installing.
- **API calls cost the key's owner real money.** Only the app itself, while someone is playing, may call the
  API. No tests, evaluations or bulk generation may use a key without the owner's OK and a cost estimate first.
  Test with the network off.

## Working on it

- Tests and build: `./gradlew testDebugUnitTest assembleRelease`. Add a test with each bug fix.
- Install: `tools/deploy.sh`. Install over the top, never uninstall, so the saved game, used cues and key
  survive. Someone may be mid-game, so check the screen first.
- Saved games from older versions must still open: give every new field in `Game` a default.
- Test with player names filled in as well as blank.

## Releases

- People download `ThirdHue.apk` from the GitHub release, never from the repository. Don't commit an APK.
- Publish with `tools/release.sh`, only from an up-to-date `main` and only when the owner asks.
- Every release must be signed with the same key, which is the owner's `~/.android/debug.keystore`. Never
  commit it. Without it, nobody can update.
- When a library is added or updated, update `licenses/THIRD-PARTY.txt`.

## Cues

- Stored cues come from `tools/cue-words.txt`. After editing it, run `python3 tools/make-cues.py`. Never edit
  `cues.tsv` by hand.
- Use words nearly every adult knows that bring one color to mind. No paint names, minerals or obscure flowers.
- Follow the game's rules: one word, letters only, and no basic color names, even inside a longer word.
