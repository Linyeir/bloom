# Bloom · Content format

Every program is a YAML file in `content/programs/`. It is the **single source** for texts, sequences and spoken lines. `tools/build_content.py` compiles it into JSON for the app.

## Basics

- **Program** (`morning`, `move`, `grow`, `autogenic`) → **variants** → **sections** → **steps**
- **Cue**: an event inside a step at time `at` (seconds or `"m:ss"`)
  - `say: "Text"`: a spoken line
  - `pool: name`: a random line from a pool
  - `part: [name, index]`: one piece of a segmented line (see below)
  - `sound: gong | tick`: a tone synthesised by the app
  - optional `mood: calm | neutral | warm` (default: the program's `default_mood`)
- **Audio mapping**: every line is identified by `sha1(mood|text)`. Identical lines share one recording. Changing a text only regenerates that line.

## Step types

| Type | Meaning |
|------|---------|
| `guided` | Exercise with figure, timer and cues |
| `hold` | Like `guided`, with `sides: 2` and an automatic side switch halfway |
| `transition` | Short transition without a figure |
| `stillness` | Meditation and Settle: breathing circle, no clock, the `hint` is shown as text to read along |
| `interval` | Move: work phase `work` plus breather `rest` |
| `circuit` | Grow: built in the app from the chosen exercises |

For `hold` with `sides: 2`, `at` counts from the start of the step across both sides (total length = 2 × `duration_per_side`). Holds of 30 seconds per side follow the hold-length setting, and their cues move proportionally.

## Pools

`pools:` in each program file. Praise, transitions and so on are picked at random per session, never the same line twice in a row.

## Segments

Very short lines such as single numbers often come out as noise when generated alone. A program can therefore define a whole sentence under `segments:`, for example a countdown, and refer to its pieces with `part: [name, index]`. The sentence is generated and reviewed as one line. When building, the chosen take is cut at its longest pauses into as many pieces as the text has parts separated by `...`.

```yaml
segments:
  countdown: "Ten... nine... eight... seven... six... five... four... three... two... one."
# ...
cues:
  - { at: 30, part: [countdown, 0] }
  - { at: 32.5, part: [countdown, 1] }
```
