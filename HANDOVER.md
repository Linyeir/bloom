# Bloom · Handover

Start here if you are picking up Bloom. This page says where things stand on 10 November 2026, what to do first, and where everything lives. It is the only place that tracks progress.

**Reading order:** this page, then [`PLAN.md`](PLAN.md) (what Bloom is and the tone rules), then [`ARCHITECTURE.md`](ARCHITECTURE.md) (how the code works and why). Open work is in [`TODO.md`](TODO.md), build commands are in [`README.md`](README.md), and the content format is in [`content/SCHEMA.md`](content/SCHEMA.md).

## In one paragraph

Bloom is a calm Android app (Kotlin, Jetpack Compose) that guides a morning routine with spoken cues, a gong and a small figure. It has four programs: Wake (Qigong, stretches, stillness), Move (seven-minute workout), Grow (six-week bodyweight build-up) and Settle (autogenic training). All voice lines are generated in advance with Chatterbox and shipped as Opus files, so the app works offline without Google services. It was built for one person first: Linyeir, the project owner, on a Fairphone 6 with /e/OS. She owns the product decisions and reviews every text.

## Status at a glance

| Area | State |
|------|-------|
| Concept | Complete and current in `PLAN.md` |
| Texts and programs | All four programs are in `content/programs/*.yaml`, and all texts are approved. A line with a chosen take counts as approved |
| Voice takes | **Done.** A take is chosen for every line of all four programs in both voices (Bella and Nicole) |
| Audio in the app | **Current.** 237 Opus files per voice in `app/src/main/assets/audio/`, one per line in use. Unused files from reworded lines were removed in November, and `build_content.py` now prunes them automatically |
| App code | About 5,800 lines of Kotlin. All four programs run on the engine, with background session, quiet mode, volume handling, reminder, onboarding, settings (with Grow, backup and About), fun facts on the done screen. All screens got a new look in December: sky, sun and water instead of cards on beige (`PLAN.md` section 6) |
| Builds | **The debug APK builds and all 60 unit tests pass** with Gradle (checked on 24 December 2026). Everything since 3 October (Grow, fun facts, backup, the new look, the fixes from the first phone test) compiles against the real libraries but has **not run on a phone yet** |
| Phone test | One test on the Fairphone on 3 October, before Grow and the later features. Works: the session with a locked screen, quiet mode, volume set and restore, onboarding with both permissions. Not checked yet: lock screen and headphone controls, the reminder, the countdown cuts, and everything listed under "Next up" in `TODO.md` |
| Tests | 60 unit tests in `app/src/test/`: engine, plan builder, week dots, on-screen sentences, palette contrast, reminder times, Grow (progression, adaptation, check-ins, session plans), fun facts and backup. No UI or instrumented tests. GitHub Actions runs them on every push to `main` and every pull request |
| Design | The current screens are in `design/app-screens.png`. `design/mockup/` shows the first design from October |
| Figures | Style and two reference poses are drawn in `design/figure/` and stand in the app (Stretching Palms and lunges). The puppet is not built yet, every other exercise shows the breathing sun |
| Release | A push to the branch `release` builds, signs and publishes through GitHub Actions. 0.1.0 was the first release (24 December 2026). Missing: the Obtainium entry |

## First steps for a new team

1. **Get it building.** Run `tools/setup_android.sh` once, then `tools/build_apk.sh`. If GitHub is behind your local `main`, push first.
2. **Put it on a phone.** `tools/build_apk.sh --install`, then work through "Next up" and "Still to check on the phone" in `TODO.md`. Grow, the newer settings and the done screen have never been seen on a device.
3. **Try Grow for real.** A first session, a check-in and the end of a cycle. The checklist is in `TODO.md`.
4. **Then the figures** (large), the palette icon and the release setup. Details are in `TODO.md`.

## Where things live

| Path | In git | Contents |
|------|:------:|----------|
| `README.md`, `PLAN.md`, `ARCHITECTURE.md`, `TODO.md`, `HANDOVER.md` | yes | Public intro, concept, code structure and design decisions, open work, this page |
| `app/` | yes | The Android app. Code is under `app/src/main/java/net/linyeir/bloom/`, see `ARCHITECTURE.md` for the packages |
| `app/src/main/assets/` | yes | **Generated** by `tools/build_content.py`, never edit by hand |
| `content/programs/*.yaml`, `content/app.yaml` | yes | The single source for every program, step and spoken line. The format is in `content/SCHEMA.md` |
| `content/funfacts.yaml` | yes | Fun facts for the done screen, one list per program, with their sources |
| `content/drafts/` | yes | Short notes per program: what changed after the takes were chosen and why some lines are worded as they are. New lines are drafted here first |
| `content/audio/lines.json` | yes | Catalogue of every spoken line (key, text, mood, where it is used), written by the generator |
| `content/audio/selection.json`, `trims.json`, `notes.json` | yes | Choices from the review page: chosen take per line and voice, trims, notes |
| `tools/` | yes | `setup_android.sh`, `build_apk.sh` (content, unit tests, APK), `version.py`, `collect_release.sh` and `publish_release.sh` (steps of the release workflow), `setup_signing.sh` (signing key and GitHub secrets), `build_content.py`, `gong.py` (renders the app's gong as WAV for listening), and the voice pipeline in `tools/tts/` |
| `design/` | yes | App icon in three palettes (`icon/`), figure style (`figure/`), the current screens (`app-screens.png`), first mockups (`mockup/`, see its README) |
| `content/audio/raw/` | no | All raw takes (about 360 MB, WAV), only on the project owner's PC. Needed for new picks and trims, not for building |
| `sources/` | no | Source video transcripts, videos, stills, and third-party stock images the figure style is based on. Never commit the stock images |
| `docs/` | no | The private decision record from the planning phase (see below) |
| `keystore.properties`, `*.jks` | no | The release signing key, kept in `~/.config/bloom` and as GitHub secrets. Never commit it |

**About the Q numbers.** Many code comments cite numbers such as "Q37". They refer to the original decision record from the planning phase, which is kept privately by the project owner. The comments say what each one is about, and the decisions that still matter are explained in `ARCHITECTURE.md` and `PLAN.md`. Ask the project owner if you need the background of a specific number. Do not add new ones.

## What you need

- **To build and test:** a Linux PC with `uv` and `ffmpeg`, and any Android 12+ phone with USB debugging. Android Studio works too but is not required. The real target is a Fairphone 6 with /e/OS and microG, so test on a phone without Google services if you can.
- **To make new voice lines:** an NVIDIA GPU with CUDA 12.8 support (the takes so far were made on an RTX 5070 Ti). Without one, write the text and let the project owner generate and review the takes.
- **For texts:** every line is reviewed before it goes into the YAML. Put drafts in `content/drafts/` and ask the project owner.
- **To release:** run `tools/setup_signing.sh` once. It creates the key, `keystore.properties` for local release builds, and the GitHub secrets, and needs the GitHub CLI logged in (`gh auth login`). Back up `~/.config/bloom`: without that key phones reject every update. Then merge `main` into `release` on GitHub, see "Releasing" in `README.md`.

## How content becomes the app

1. Programs are written in `content/programs/<id>.yaml`. Internal ids are `morning` (Wake), `move`, `grow` and `autogenic` (Settle). The ids stayed when the programs were renamed, so settings and audio keep working. Do not rename them.
2. `tools/tts/run_generate.sh` collects every spoken line and makes takes for both voices with Chatterbox on an NVIDIA GPU. The first run sets up about 7 GB. A line's key is `sha1("mood|text")[:12]`, so **changing a line's text or mood creates a new line** that needs new takes in both voices.
3. `tools/tts/run_rank.sh` suggests the best take with Whisper. `tools/tts/review_takes.sh` opens a local page where a person picks, trims or marks a take "redo". The page is still in German.
4. `tools/build_content.py` (called by `build_apk.sh`) writes JSON and Opus files into `app/src/main/assets/` and deletes Opus files no line uses any more. Without the raw takes it skips the encoding step and keeps the committed files, so anyone can build.

Two tools exist for lines that keep coming out wrong:

- `TWEAKS` and `SPEAK_AS` in `tools/tts/generate_audio.py` set gentler settings or alternative wordings for a single line and voice, without changing its key.
- `tools/tts/squeeze_pauses.py` shortens a long pause inside a take and saves it as a new take.

## Rules that are easy to break

- **Tone.** Bloom invites and never expects, with people with demand avoidance (PDA) in mind. No "don't forget", no streaks or missed-day counts, no AI-style phrasing, warm humour only. Read section 2 of `PLAN.md` before writing any text. New lines go to `content/drafts/` for review first.
- **No Google.** Nothing may need Google Play Services. The target runs microG.
- **Language.** Docs, UI, voice, code comments, scripts and drafts are in English. Only the page of the local review tool (`tools/tts/review_takes.html`) is still German.
- **Generated files.** Do not edit `app/src/main/assets/` or `content/audio/lines.json` by hand.
- **Ids are forever.** Program and step ids end up in stored settings and backup files. Change titles, not ids.
- **Licences.** Code is GPL-3.0, fonts are OFL, the voices are based on synthetic Kokoro voices (Apache-2.0). Texts are our own wording, never quotes beyond short phrases from the source videos.

## Known weak spots

- **Only one phone test so far, and it was before Grow.** The build is clean, but the newer screens and the Compose APIs that could not be checked earlier (the styled `DropdownMenu` and `rememberSnapFlingBehavior` for the time wheels) have only been compiled, never seen.
- **One weak voice take.** Nicole's "Your hips thank you." (Wake, Figure Four, key `393f1866305f`) kept splitting into two sentences. The chosen take is a shortened-pause version that is accepted but not great. See `TODO.md`.
- **Raw takes exist once.** They are only on the project owner's PC. The app is safe because the Opus files are committed, but losing the raw takes means no more trims or new picks without regenerating.
- **Grow's state is in its own DataStore** (`grow`). Clearing app data resets it, and so does removing an exercise from `grow.yaml` that someone has picked.
- **No crash reporting** (on purpose, no Google services). CI covers the unit tests and the build, other bugs only show up through manual testing.
