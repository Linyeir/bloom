# Bloom · Handover

Start here if you are picking up Bloom. This page says where things stand on 3 October 2026, what to do first, and where everything lives. The concept is in [`PLAN.md`](PLAN.md), open work in [`TODO.md`](TODO.md), and how to build in [`README.md`](README.md).

## In one paragraph

Bloom is a calm Android app (Kotlin, Jetpack Compose) that guides a morning routine with spoken cues, a gong and a small figure. It has four programs: Wake (Qigong, stretches, stillness), Move (seven-minute workout), Grow (six-week bodyweight build-up) and Settle (autogenic training). All voice lines are generated in advance with Chatterbox and shipped as Opus files, so the app works offline without Google services. It is built for one person first: Linyeir, on a Fairphone 6 with /e/OS. She owns every product decision and reviews every text.

## Status at a glance

| Area | State |
|------|-------|
| Concept | Complete and current in `PLAN.md` |
| Texts and programs | All four programs are in `content/programs/*.yaml`. Wake and Move are final. Linyeir still reads the second Settle draft (`content/drafts/autogenic.md`) and the Grow lines (`content/drafts/grow.md`) |
| Voice takes | **Done for now.** A take is chosen for all 228 lines of all four programs in both voices (Bella and Nicole). Any text that still changes in the Settle or Grow review needs new takes |
| Audio in the app | **Stale.** `app/src/main/assets/` still holds the build from 28 September. The next `tools/build_apk.sh` converts the current choices |
| App code | About 3,400 lines of Kotlin. Wake, Move and Settle run on the engine, and there is a background session, quiet mode, volume handling, reminder, onboarding and settings |
| Builds | **Only milestone 1 was ever compiled.** That was the first debug APK on 28 September: the content pipeline, the session engine, and the start, session, meditation and done screens, running through Wake and Move. Everything written since then has not been compiled or run |
| Tests | Unit tests for the engine, the planner, week dots and reminder times in `app/src/test/` |
| Grow in the app | Content and progression values are in `grow.yaml`. The planner and all screens are missing |
| Design | Mockups for every screen, including Grow, in `design/mockup/` |
| Figures | Style and two reference poses are drawn in `design/figure/`. The puppet is not in the app yet, which shows a breathing circle instead |
| Release | Nothing set up yet: no signing key, no upload script, no Obtainium entry |
| Git | One commit (`init`) on `forge.linyeir.net/lukasdohn/Bloom`. Most of the work is uncommitted, see "First steps" |

## First steps for a new team

1. **Commit the current state.** Almost everything since the first commit is uncommitted, including the docs, the figure and mockup export, the take selections and the TTS tool changes.
2. **Build and fix.** On a Linux PC run `tools/setup_android.sh` once, then `tools/build_apk.sh`. Expect compile errors, because the code since 28 September has never been compiled. The build also converts the chosen takes to Opus and warns about countdown cuts. Commit the regenerated `app/src/main/assets/` afterwards, so the audio is safe in git.
3. **Test on the phone.** Install with `tools/build_apk.sh --install` and work through the phone checklist in `TODO.md`. The risky parts are the foreground session with a locked screen, the Do Not Disturb rule, and volume restore after a crash.
4. **Then build features, in this order.** Settle polish (small), fun facts on the done screen (small in code, but the remaining sources need checking first), Grow (large), figures (large). Details are in `TODO.md`.

## Where things live

"Tracked" means the path belongs in git. Most tracked files are not committed yet (see "First steps").

| Path | Tracked | Contents |
|------|:------:|----------|
| `PLAN.md`, `TODO.md`, `README.md`, `HANDOVER.md` | yes | Concept, open work, public intro, this page |
| `app/` | yes | The Android app. Code is under `app/src/main/java/net/linyeir/bloom/` in the packages `content`, `engine`, `session`, `audio`, `settings`, `reminder` and `ui` |
| `app/src/main/assets/` | yes | **Generated** by `tools/build_content.py`, never edit by hand |
| `content/programs/*.yaml`, `content/app.yaml` | yes | The single source for every program, step and spoken line. The format is in `content/SCHEMA.md` |
| `content/drafts/` | yes | Text drafts that Linyeir reviews before they move into the YAML. Partly German |
| `content/audio/lines.json` | yes | Catalogue of every spoken line (key, text, mood, where it is used), written by the generator |
| `content/audio/selection.json`, `trims.json`, `notes.json` | yes | Linyeir's choices from the review page: chosen take per line and voice, trims, notes |
| `content/audio/raw/` | **no** | All raw takes (about 360 MB, WAV) on Linyeir's PC. `build_content.py` needs them to make new Opus files. Without them it skips the audio step and the app uses the Opus files already in `assets/`, so anyone can build once those are committed |
| `tools/` | yes | `setup_android.sh`, `build_apk.sh`, `build_content.py`, and the voice pipeline in `tools/tts/` |
| `design/icon/` | yes | App icon in three palettes |
| `design/figure/` | yes | Figure style I, two reference poses as SVG |
| `design/mockup/` | yes | Export of the design canvas: PNG of every screen plus sources. See its README |
| `docs/decisions.md` | **no** | Archive of the original questions Q1 to Q100. Code comments cite these numbers |
| `CLAUDE.md` | **no** | Working notes for the AI assistant |
| `sources/` | **no** | Source video transcripts, videos, stills, and the third-party stock images the figure style is based on. Never commit the stock images |

The paths marked "no" are deliberately left out of git and exist only on Linyeir's PC. Code comments and `TODO.md` cite question numbers such as "Q74". They refer to `docs/decisions.md`, so ask her for a copy of it, and of `sources/transcripts/` if you need them. Her local folder is called `health_app`, the repository is `Bloom`.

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
- **Language.** Docs, UI and voice are in English. Older code comments, shell scripts and some drafts are still German and are translated over time.
- **Generated files.** Do not edit `app/src/main/assets/` or `content/audio/lines.json` by hand.
- **Licences.** Code is GPL-3.0, fonts are OFL, the voices are based on synthetic Kokoro voices (Apache-2.0). Texts are our own wording, never quotes beyond short phrases from the source videos.

## Known weak spots

- **Uncompiled code.** Everything after milestone 1 is unverified. Plan for a round of fixes.
- **One weak voice take.** Nicole's "Your hips thank you." (Wake, Figure Four, key `393f1866305f`) kept splitting into two sentences. The chosen take is a shortened-pause version that Linyeir accepted but is not happy with. Worth another try with a different wording later.
- **Raw takes exist once.** They are only on Linyeir's PC. Until the Opus files are committed, losing that folder means regenerating and re-reviewing everything.
- **Grow is the biggest open block.** It needs the planner, the progression logic and eight screens. The mockups and `grow.yaml` define the behaviour. Still open are the review of its lines and whether pull-ups are offered by default (see appendix C in `PLAN.md`).

## Open decisions for Linyeir

- Pull-ups in Grow by default, or only if she has a bar.
- One voice everywhere, or a voice per program (Q74 in the archive).
- More "begin again" lines after a break, and the remaining fun facts.
- F-Droid later or not.
