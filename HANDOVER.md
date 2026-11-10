# Bloom · Handover

Start here if you are picking up Bloom. This page says where things stand on 3 October 2026, what to do first, and where everything lives. It is the only place that tracks progress. The concept is in [`PLAN.md`](PLAN.md), open work in [`TODO.md`](TODO.md), and how to build in [`README.md`](README.md).

## In one paragraph

Bloom is a calm Android app (Kotlin, Jetpack Compose) that guides a morning routine with spoken cues, a gong and a small figure. It has four programs: Wake (Qigong, stretches, stillness), Move (seven-minute workout), Grow (six-week bodyweight build-up) and Settle (autogenic training). All voice lines are generated in advance with Chatterbox and shipped as Opus files, so the app works offline without Google services. It is built for one person first: Linyeir, on a Fairphone 6 with /e/OS. She owns every product decision and reviews every text.

## Status at a glance

| Area | State |
|------|-------|
| Concept | Complete and current in `PLAN.md` |
| Texts and programs | All four programs are in `content/programs/*.yaml`, and all texts are approved. A line with a chosen take counts as approved, so only ask Linyeir about lines you are unsure of |
| Voice takes | **Done.** A take is chosen for every line of all four programs in both voices (Bella and Nicole), including the two lines reworded on 3 October. The next build converts them |
| Audio in the app | **Current.** All 488 Opus files were converted from the chosen takes on 3 October and are committed |
| App code | About 5,200 lines of Kotlin. All four programs run on the engine, and there is a background session, quiet mode, volume handling, reminder, onboarding, settings (with Grow, backup and About), fun facts on the done screen and the Settle look from the mockup |
| Builds | The debug APK of 3 October built cleanly with everything up to Settle. Since then, written without the Android build: the fixes from the first phone test, **Grow**, fun facts, the Settle look and its "finish early", the fade-out, backup and restore, and the Grow and About groups in the settings. All of it was type-checked against stand-ins for the Android and Compose APIs and the logic is unit-tested, so few compile errors are expected, but none of it has run on a phone |
| Phone test | First test on the Fairphone on 3 October. Works: the session with a locked screen, quiet mode, volume set and restore, onboarding with both permissions. Not checked yet: lock screen and headphone controls, the reminder, the countdown cuts |
| Tests | 47 unit tests in `app/src/test/`: engine, planner, week dots, reminder times, Grow (progression, adaptation, check-ins, session plans), fun facts and backup |
| Grow in the app | **Built, not yet tried on the phone.** Pick your three, starting point, sessions with sets, switch countdown and plank timer, "How did today feel?", check-ins and the six-week result. Code in `grow/` and `ui/screens/GrowScreens.kt` |
| Design | Mockups for every screen, including Grow, in `design/mockup/` |
| Figures | **In progress, look not approved.** The hand-drawn puppet is dropped. A Blender pipeline in `tools/figure/` poses one 3D character and renders her flat (see its README for the state and the open problems). Six test stills are in `design/figure/pilot/`. The app still shows a breathing circle |
| Release | `tools/release.sh` is written and was tried against a stand-in server. Missing: the signing key, a Forgejo token, the Obtainium entry |
| Git | Two commits on `forge.linyeir.net/lukasdohn/Bloom`. The second (`e57091e`, audio, mockups and cleanup) is not pushed yet. The fixes from the phone test are uncommitted |

## First steps for a new team

1. **Push, then build.** Push `e57091e`, run `tools/build_apk.sh --install` and fix whatever the compiler finds. Then work through "Next up" and "Still to check on the phone" in `TODO.md`. Commit once it all works.
2. **Try Grow for real.** A first session, a check-in (set `done` to 6 in a test build, or just wait two weeks) and the end of a cycle. The checklist is in `TODO.md`.
3. **Then the figures** (large), and the release setup. Details are in `TODO.md`.

## Where things live

"Tracked" means the path belongs in git. Most tracked files are not committed yet (see "First steps").

| Path | Tracked | Contents |
|------|:------:|----------|
| `PLAN.md`, `TODO.md`, `README.md`, `HANDOVER.md` | yes | Concept, open work, public intro, this page |
| `app/` | yes | The Android app. Code is under `app/src/main/java/net/linyeir/bloom/` in the packages `content`, `engine`, `grow`, `session`, `audio`, `settings`, `reminder` and `ui` |
| `app/src/main/assets/` | yes | **Generated** by `tools/build_content.py`, never edit by hand |
| `content/programs/*.yaml`, `content/app.yaml` | yes | The single source for every program, step and spoken line. The format is in `content/SCHEMA.md` |
| `content/funfacts.yaml` | yes | Fun facts for the done screen, one list per program, with their sources |
| `content/drafts/` | yes | Short notes per program: what changed after the takes were chosen and why some lines are worded as they are. New lines are drafted here first |
| `content/audio/lines.json` | yes | Catalogue of every spoken line (key, text, mood, where it is used), written by the generator |
| `content/audio/selection.json`, `trims.json`, `notes.json` | yes | Linyeir's choices from the review page: chosen take per line and voice, trims, notes |
| `content/audio/raw/` | **no** | All raw takes (about 360 MB, WAV) on Linyeir's PC. `build_content.py` needs them to make new Opus files. Without them it skips the audio step and the app uses the committed Opus files in `assets/`, so anyone can build |
| `tools/` | yes | `setup_android.sh`, `build_apk.sh` (content, unit tests, APK), `release.sh` (version, signed APK, tag, Forgejo release), `build_content.py`, `gong.py` (renders the app's gong as WAV for listening), and the voice pipeline in `tools/tts/` |
| `design/icon/` | yes | App icon in three palettes |
| `design/figure/` | yes | Figure style I, two reference poses as SVG |
| `design/mockup/` | yes | Export of the design canvas: PNG of every screen plus sources. See its README |
| `docs/decisions.md` | **no** | Archive of the original questions Q1 to Q100. Code comments cite these numbers |
| `CLAUDE.md` | **no** | Working notes for the AI assistant |
| `tools/offline-check/` | **no** | Type check and unit tests without Gradle, for environments that cannot reach Maven (see its README) |
| `sources/` | **no** | Source video transcripts, videos, stills, and the third-party stock images the figure style is based on. Never commit the stock images |

The paths marked "no" are deliberately left out of git and exist only on Linyeir's PC. Code comments cite question numbers such as "Q74". They refer to `docs/decisions.md`, so ask her for a copy of it, and of `sources/transcripts/` if you need them. Her local folder is called `health_app`, the repository is `Bloom`.

## What you need

- **To build and test:** a Linux PC with `uv` and `ffmpeg`, and any Android 12+ phone with USB debugging. The real target is a Fairphone 6 with /e/OS and microG, so test on a phone without Google services if you can.
- **To make new voice lines:** an NVIDIA GPU with CUDA (Linyeir uses an RTX 5070 Ti). Without one, write the text and let Linyeir generate and review the takes on her PC.
- **For texts:** Linyeir reviews every line before it goes into the YAML. Put drafts in `content/drafts/` and ask her.

## How content becomes the app

1. Programs are written in `content/programs/<id>.yaml`. Internal ids are `morning` (Wake), `move`, `grow` and `autogenic` (Settle). The ids stayed when the programs were renamed, so settings and audio keep working. Do not rename them.
2. `tools/tts/run_generate.sh` collects every spoken line and makes takes for both voices with Chatterbox on an NVIDIA GPU. The first run sets up about 7 GB. A line's key is `sha1("mood|text")[:12]`, so **changing a line's text or mood creates a new line** that needs new takes in both voices.
3. `tools/tts/run_rank.sh` suggests the best take with Whisper. `tools/tts/review_takes.sh` opens a local page where Linyeir picks, trims or marks a take "redo".
4. `tools/build_content.py` (called by `build_apk.sh`) writes JSON and Opus files into `app/src/main/assets/`.

Two tools exist for lines that keep coming out wrong:

- `TWEAKS` and `SPEAK_AS` in `tools/tts/generate_audio.py` set gentler settings or alternative wordings for a single line and voice, without changing its key.
- `tools/tts/squeeze_pauses.py` shortens a long pause inside a take and saves it as a new take.

## Rules that are easy to break

- **Tone.** Bloom invites and never expects, with people with demand avoidance (PDA) in mind. No "don't forget", no streaks or missed-day counts, no AI-style phrasing, warm humour only. Read section 2 of `PLAN.md` before writing any text. New lines go to `content/drafts/` for Linyeir's review first.
- **No Google.** Nothing may need Google Play Services. The target runs microG.
- **Language.** Docs, UI, voice, code comments, scripts and drafts are in English. Only the page of the local review tool (`tools/tts/review_takes.html`) is still German.
- **Generated files.** Do not edit `app/src/main/assets/` or `content/audio/lines.json` by hand.
- **Licences.** Code is GPL-3.0, fonts are OFL, the voices are based on synthetic Kokoro voices (Apache-2.0). Texts are our own wording, never quotes beyond short phrases from the source videos.

## Known weak spots

- **Not yet built with Gradle.** Everything since the APK of 3 October was type-checked here against stand-ins, not against the real libraries. Where the stand-ins could be wrong is whether an API exists in this Compose version: the styled `DropdownMenu` (`shape`, `containerColor`, `shadowElevation`, Material 3 1.3) and `rememberSnapFlingBehavior(lazyListState)` for the time wheels. If either fails, the fix is local to `StartScreen.kt` or `Components.kt`.
- **One weak voice take.** Nicole's "Your hips thank you." (Wake, Figure Four, key `393f1866305f`) kept splitting into two sentences. The chosen take is a shortened-pause version that Linyeir accepted but is not happy with. Worth another try with a different wording later.
- **Raw takes exist once.** They are only on Linyeir's PC. The app is safe because the Opus files are committed, but losing the raw takes means no more trims or new picks without regenerating.
- **Grow has only run in tests.** The planner and the session flow are tested here, including a full session through the session controller, but the screens have not been seen on a phone. Grow's state is stored in its own DataStore (`grow`), so clearing app data resets it.
