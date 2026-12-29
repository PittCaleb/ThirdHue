"""Builds cues.tsv: five one-word cues for each of the 480 squares, best first. Makes no API calls.

A word listed in several regions belongs in the middle of them, so each square takes the words from its
own region whose middle is closest, and words that are already used a lot count as further away.
"""
import collections, pathlib, random

here = pathlib.Path(__file__).parent
random.seed(1)
regions, homes = {}, collections.defaultdict(list)
for line in (here / "cue-words.txt").read_text().splitlines():
    if not line or line[0] == "#":
        continue
    rows, cols, *words = line.split()
    top, left = ord(rows[0]) - 65, int(cols.split("-")[0]) - 1
    assert len(set(words)) == len(words), line
    regions[top, left] = words
    for w in words:
        homes[w].append((top + 0.5, left + 1))
assert len(regions) == 80
middle = {w: tuple(sum(x) / len(at) for x in zip(*at)) for w, at in homes.items()}

used, cues = collections.Counter(), {}
cells = [(r, c) for r in range(16) for c in range(30)]
random.shuffle(cells)
def far(w, r, c):
    return max(abs(middle[w][0] - r), abs(middle[w][1] - c))
for turn in range(5):
    for r, c in cells:
        mine = cues.setdefault((r, c), [])
        pool = [w for w in regions[r // 2 * 2, c // 3 * 3] if w not in mine]
        w = min(pool, key=lambda w: far(w, r, c) + 0.6 * used[w] / len(homes[w]))
        mine.append(w)
        used[w] += 1
with open(here.parent / "app/src/main/resources/cues.tsv", "w") as f:
    for (r, c), words in sorted(cues.items()):
        words.sort(key=lambda w: far(w, r, c))
        f.write("\t".join([f"{chr(65 + r)}{c + 1}", *words]) + "\n")
print(len(homes), "words; most used:", used.most_common(5), "least:", used.most_common()[-3:])
