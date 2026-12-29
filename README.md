# Third Hue

Hues and Cues needs at least three players. Third Hue is an Android tablet app that plays as the third,
so two people can play. You use your own copy of the board game, and Claude guesses from your cues and
gives cues of its own.

![Claude's turn: the cue, the board, and the running score](docs/claudes-turn.png)

This is an unofficial fan project. It isn't connected to or endorsed by the makers of Hues and Cues, and
it doesn't replace the game: you need the board, the pieces and the scoring frame.

## What you need

- The Hues and Cues board game
- An Android tablet running Android 8 or later. It's built for a 10-inch Amazon Fire HD, held sideways.
- Your own Claude API key (see below)
- A computer with [Android Studio](https://developer.android.com/studio) to build and install the app

## How a round works

**When one of you gives the cue**

1. Pick your secret color from a card as usual, and type your one-word cue.
2. The app shows which square Claude picks. Put its piece there. If someone is already on that square, tap
   **Square is taken**, or tap the board where the other player went, and Claude moves to the next best one.
3. Type your two-word cue, and Claude guesses again.
4. Tap **Score it**, then tap the secret color.

**When Claude gives the cue**

1. It picks a random square and shows a one-word cue.
2. Put your pieces on the real board, and tap the app's board to show where you each went.
3. Tap **Second cue**. Claude writes a two-word cue that tries to steer you from where you guessed.
4. Mark your second guesses and tap **Reveal** to see where to center the scoring frame.

The app keeps the score for all three of you, using the three-player rules: a guess scores 3 for the exact
square, 2 inside the frame and 1 just outside it, diagonals included. The cue giver scores 2 for each piece
inside the frame. It can only count the pieces you mark. **Fix scores** on the home screen corrects a total.

## Your Claude API key

Claude's guesses and two-word cues come from the Claude API, so the app needs a key. **No key comes with the
app or this repository.** Everyone uses their own.

1. Create one at [platform.claude.com/settings/keys](https://platform.claude.com/settings/keys). The account
   needs some API credit. A Claude.ai subscription is separate from API billing.
2. In the app, open **Settings**, enter the key and tap **Save**.

A key is long to type on a tablet. To send it from your computer over USB, open **Settings** on the tablet,
tap the key box, run `tools/send-key.sh`, and tap **Save**.

The key is encrypted on the tablet using the Android Keystore, left out of backups, and sent only to
Anthropic. You can replace or remove it in **Settings**. It never becomes part of the app file.

The app uses Claude Haiku 5.5. Each guess is one short request, and each two-word cue is usually two. A
whole game should cost under a cent, but check your own usage in the Claude Console and consider setting a
spending limit there.

Without a key, the app still opens and gives Claude's one-word cues, but that's all Claude can do.

## Build and install

1. Turn on USB debugging on the tablet and connect it. On a Fire tablet: Settings, Device Options, About
   Fire Tablet, tap the serial number seven times, then turn on USB debugging in Developer Options.
2. Make sure `adb` is on your path. It comes with Android Studio, in the SDK's `platform-tools` folder.
3. Run:

       tools/deploy.sh

That runs the tests, builds the app, checks that no API key has slipped in, then installs and opens it. The
script assumes Android Studio is in the usual place on a Mac; set `JAVA_HOME` if yours is elsewhere. With
more than one device connected, set `ANDROID_SERIAL` to choose one.

## How it works

- **Guessing:** Claude names the color it pictures for your cue, and the app picks the closest free square
  by how different colors look to people (OKLab), not by raw red, green and blue values.
- **One-word cues:** five for each of the 480 squares are stored in the app, 2,400 in all, using about 720
  different words. Every one is used before any repeat, across games. They cost nothing to use.
- **Two-word cues:** Claude suggests eight, knowing where you guessed and how far off you were. The app drops
  any that break the rules, then has Claude try the rest without knowing the answer, and uses the one that
  lands closest.

| File | What's in it |
|---|---|
| `Board.kt` | The 480 printed colors, and distances between them |
| `Game.kt` | The game and its scoring, plus the cue rules |
| `CueStock.kt` | The stored cues, and which have been used |
| `Brain.kt` | The prompts and calls to Claude |
| `KeyBox.kt` | The encrypted API key |
| `Table.kt`, `Screens.kt` | Saving, and everything you see |
| `tools/cue-words.txt`, `tools/make-cues.py` | The word list, and the script that turns it into `cues.tsv` |

To change the stored cues, edit `tools/cue-words.txt` and run `python3 tools/make-cues.py`. It works offline.

## Credits and license

The code is under the [MIT License](LICENSE).

The board's color values come from [Rietta5/HuesAndCues](https://github.com/Rietta5/HuesAndCues), used under
the [Apache License 2.0](licenses/Apache-2.0.txt) and converted here to hex codes. Hues and Cues, and the
brands and characters mentioned in cues, belong to their owners.
