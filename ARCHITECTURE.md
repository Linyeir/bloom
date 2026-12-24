# Bloom · Architecture

How the code is put together, why it is built this way, and how to make the usual changes. Read [`PLAN.md`](PLAN.md) first for *what* Bloom is. This page is about *how*. Where things stand is in [`HANDOVER.md`](HANDOVER.md).

## The big picture

Bloom has two halves. A content pipeline on a PC turns YAML into JSON and audio, and the app plays that back without a network.

```
 content/programs/*.yaml ──┐
 content/app.yaml ─────────┤
 content/funfacts.yaml ────┤
                           │   tools/tts/run_generate.sh    (Chatterbox on a GPU, 3 takes per line and voice)
                           ├─► content/audio/raw/*.wav       (local only, not in git)
                           │   tools/tts/run_rank.sh         (Whisper suggests a take)
                           │   tools/tts/review_takes.sh     (a person picks, trims or marks "redo")
                           ├─► content/audio/selection.json, trims.json, notes.json
                           │
                           │   tools/build_content.py        (called by tools/build_apk.sh)
                           ▼
 app/src/main/assets/content/<program>.json, app.json, funfacts.json
 app/src/main/assets/audio/<voice>/<key>.ogg                 (Opus, mono, 32 kbit/s, committed)
                           │
                           ▼
 Android app: ContentRepository ─► PlanBuilder / GrowPlanBuilder ─► SessionPlan
              SessionController ─► SessionEngine ─► VoicePlayer + ToneSynth
                                └─► SessionService (Media3) + SessionEnvironment (DND, volume, wake lock)
```

Everything in `app/src/main/assets/` is generated. Edit the YAML and run `tools/build_content.py`, never the JSON. The Opus files are committed so that anyone can build the app without a GPU or the raw takes.

## Packages

All code is under `app/src/main/java/net/linyeir/bloom/`.

| Package | What it does | Android-free? |
|---------|--------------|:-------------:|
| (root) | `BloomApplication` creates the `AppContainer`, the hand-wired object graph. `MainActivity` is the only activity and decides which screen to show | no |
| `content` | `Model.kt` mirrors the compiled JSON (kotlinx.serialization). `ContentRepository` loads it from the assets and caches it. `FunFacts` picks a fact for the done screen | mostly |
| `engine` | `PlanBuilder` turns a program, a variant and the settings into a flat `SessionPlan` of `PlannedStep`s with timed events. `SessionEngine` is the state machine that walks through it | **yes** |
| `grow` | `GrowPlanner` holds the six-week rules (targets, adaptation, check-ins). `GrowPlanBuilder` turns the next Grow session into a normal `SessionPlan`. `GrowStore` persists the cycle | planner and builder yes, store no |
| `session` | `SessionController` runs a session outside the UI. `SessionService` and `SessionPlayer` expose it to Media3. `SessionEnvironment` changes and restores the device state. `SoundCheck` plays samples in onboarding and settings | no |
| `audio` | `VoicePlayer` queues and plays the voice lines from the assets. `ToneSynth` synthesises the gong and the countdown tick | no |
| `settings` | `Settings` (one immutable data class), `SettingsRepository` (DataStore), `WeekDots`, `Backup` (JSON export and import) | `Settings`, `WeekDots`, `Backup` yes |
| `reminder` | `ReminderScheduler` sets the next alarm, `ReminderReceiver` shows the notification and reschedules, `ReminderTime` computes the next time | `ReminderTime` yes |
| `ui` | `Phrases` builds the little sentences (lists, done days, time left in words) | **yes** |
| `ui.scene` | `Scene` draws sky, sun, horizon, water and glints behind every screen. `Figure` holds the drawn poses as vector paths | no |
| `ui.screens` | One file per screen or flow, plus shared pieces in `Components.kt` | no |
| `ui.theme` | The three palettes, the font and `BloomTheme` | palettes yes |

The Android-free parts are exactly the parts with unit tests. Keep new logic there when you can.

## How a session runs

1. **Start.** The start screen calls `SessionController.start(programId, variantId)`. `PlanBuilder.build` flattens the variant's sections into steps, drops steps switched off in the settings (`"program/step"` ids), stretches 30-second holds to the chosen hold length and resolves `pool` cues into concrete lines with `PoolPicker` (random, never the same line twice in a row). Grow instead calls `startGrow` with a plan from `GrowPlanBuilder`.
2. **Environment.** The controller sets the media volume, turns on quiet mode, requests audio focus and takes a partial wake lock (see below), then starts `SessionService`.
3. **Ticking.** A coroutine on the main scope wakes every 100 ms, reads `SystemClock.elapsedRealtime()` and calls `engine.advanceBy(delta)`. The engine has no clock of its own. It moves through steps and fires `Say` and `Sound` events whose time has come. The controller forwards those to `VoicePlayer.say` and `ToneSynth.play`.
4. **Publishing.** After every tick the controller builds a `SessionUi` snapshot and puts it in a `StateFlow`. Compose screens collect it. `SessionService` collects it too, but only reacts when the step, pause or finished state changes, and then invalidates the Media3 player so the notification, lock screen and headphone buttons stay in sync.
5. **Controls.** Pause, next, previous, finish early and end all go through `SessionController`, whether they come from the screen or from Media3 (`SessionPlayer` maps play, pause, next and previous back to the controller).
6. **End.** A plan that runs out, or "end" after the halfway point, marks the day as done and shows the done screen. "End" before the halfway point goes back to the start. The environment is restored after a short grace period, so the closing line can finish.

`SessionPlayer` is a `SimpleBasePlayer` that plays no audio at all. Each step is a playlist entry, which gives Media3 a title, a duration and next and previous for free. The real audio is played by `VoicePlayer` (`MediaPlayer`, one line at a time) and `ToneSynth` (`AudioTrack` in static mode).

### Grow inside the same engine

Grow does not have its own player. `GrowPlanBuilder` produces a plan with warm-up, sets, switch countdowns and a closing step. A set has `waitsForUser = true`, so the engine lets its time run past the nominal length until "Done" (or "next" on headphones). The `grow` field of `PlannedStep` carries the extra data the Grow screens need (target, round, what comes next). After the session, `SessionController.growOutcome()` reports what happened, and `MainActivity.GrowFinish` asks "How did today feel?" and saves the new state through `GrowPlanner.afterSession` or `afterCheckIn`. A session that was ended early leaves the plan unchanged.

## Device state a session changes

All of it lives in `SessionEnvironment` and is restored afterwards.

| What | How | Restore |
|------|-----|---------|
| Quiet mode | An own `AutomaticZenRule` called "Bloom" in priority mode that only lets media through. Needs Do Not Disturb access, granted in onboarding | Setting the rule's condition to false. Android restores the previous DND state by itself |
| Volume | Sets `STREAM_MUSIC` to the louder of the voice and gong sliders. Voice and gong are lowered relative to it in software | The previous volume is saved in SharedPreferences (`session_env`) before changing it. If the user changed the volume during the session, the new level is saved as the next default |
| Audio focus | `AUDIOFOCUS_GAIN`. Losing focus pauses the session, a transient loss resumes it afterwards | Abandoned at the end |
| CPU | A partial wake lock with a timeout of the remaining session plus ten minutes, so cues arrive on time with the screen locked | Released on pause and at the end |

If the process dies during a session, `SessionEnvironment.recover()` runs on the next start (from the `SessionController` constructor) and undoes quiet mode and the volume. A session itself never restarts after a process death.

## Storage

| Where | What | Notes |
|-------|------|-------|
| DataStore `settings` | Everything in `Settings`, including the done days as epoch days (kept for 400 days) | Read as a `StateFlow<Settings?>`. `null` means still loading, which keeps onboarding from flashing up |
| DataStore `grow` | The current `GrowState` as one JSON string | One JSON value so fields can be added with defaults. A state whose exercises no longer exist in `grow.yaml` is treated as no state |
| SharedPreferences `session_env` | The volume before a session, whether quiet mode is on, the id of the Zen rule | Written with `commit = true`, because it must survive a crash right after |
| Backup file | `BackupFile` in `settings/Backup.kt`: settings, done days as ISO dates, and the Grow state | Saved and opened through the system file picker. Missing fields keep their defaults, out-of-range values are clamped, unknown fields are ignored. Bump `FORMAT` only for breaking changes |

`android:allowBackup` is `false`. There is no cloud backup by design, only the explicit file.

## UI structure

There is no Navigation library. `MainActivity.BloomContent` chooses the screen from state:

- not onboarded → `OnboardingScreen`
- no session → `Home`, which switches between start, settings and Grow's own screens with a small `HomeScreen` enum kept in `rememberSaveable`
- a session is running → `SessionScreen` or `GrowSessionScreen`
- the session finished → `DoneScreen`, or for Grow first the feedback or check-in result

The back button during a session means "end". Screens take plain values and lambdas, not the container, except where they need several services (onboarding and settings).

Almost every screen is a `Scene`: a sky (`palette.dawn`, `day` or `dusk`), a horizon, content above it and content on the water below. Positions are given in a 390 × 844 frame. Heights scale with the phone, circles keep their shape. `skyFor(programId)` picks the light.

`BloomTheme` provides the chosen `BloomPalette` through a `CompositionLocal`. Use the palette's named tones (`ink`, `water`, `light`, `onWater`, `soft` and so on), not Material colours. Shared controls take their colours from `LocalTones` (`OnWater` or `OnGround`), so the same switch or slider works on the water and in the settings. `PaletteContrastTest` checks every text and ground pair, add new pairs there.

`Sentence` draws the large text. Words in `[square brackets]` in `strings.xml` become underlined and tappable, and the text shrinks until it fits. The font is Alegreya Sans in three weights in `res/font/`. The current look is in `design/app-screens.png`.

An exercise shows a figure when `Pose.of(stepId)` knows a drawing for it, otherwise the sun breathes.

## Reminder

`ReminderScheduler` only ever schedules the next reminder, with `AlarmManager.setWindow` and a ten-minute window, so no exact-alarm permission is needed. The app reschedules whenever the reminder settings change (`BloomApplication`), and `ReminderReceiver` reschedules after it fires and after a reboot, a time or time zone change, or an app update. The notification is skipped if a session was already done that day. Its "Begin" action opens `MainActivity` with `ACTION_BEGIN`, which starts Wake's first variant.

## Design decisions and why

These are the decisions a new developer is most likely to question. Each one was made on purpose.

| Decision | Why | Consequence |
|----------|-----|-------------|
| **Voice lines are generated ahead of time and shipped as Opus** instead of on-device text-to-speech | The target phone runs /e/OS without Google services, so there is no good system TTS. Offline, consistent quality, and a person can approve every take | A text change needs new takes on a GPU. The APK carries about 8 MB of audio for two voices |
| **Audio keys are `sha1("mood|text")[:12]`** | Identical lines share one file, and changing a text automatically makes a new line instead of silently reusing a wrong recording | Rewording a line means new takes in both voices. Use `SPEAK_AS` or `TWEAKS` in `generate_audio.py` to fix a pronunciation without changing the key. `build_content.py` deletes Opus files that no line uses any more |
| **Countdowns are generated as one sentence and cut at the pauses** (`segments` in the YAML) | Single words such as "seven" generated on their own often come out as noise | A segmented take needs clear pauses. `build_content.py` warns when a cut is tight |
| **The gong and tick are synthesised in code** (`ToneSynth`) | No sound files and no licensing questions, and the sound can be tuned | Inharmonic partials so it sounds like a gong, not a piano. Prototype in `tools/gong.py`. Built off the main thread at start, so the first gong is on time |
| **No Google Play Services, no Firebase, no analytics** | The target is a de-Googled phone with microG, and privacy is a core promise | Reminders use `AlarmManager`. No crash reporting, so bugs come from manual testing |
| **No DI framework**, a hand-wired `AppContainer` | The app is small, and the graph fits on one screen | Add new services to `AppContainer`. Tests construct the Android-free classes directly |
| **The session lives in `SessionController`, not in a ViewModel** | It must survive screen lock, rotation and activity recreation, and be controllable from the notification | The controller is a singleton in the container. UI state is a snapshot `StateFlow` |
| **`SessionEngine` has no clock** | Fully deterministic tests: `advanceBy(ms)` drives time | The controller ticks it with a monotonic clock every 100 ms |
| **Media3 with a fake player** for the foreground service | One API for the foreground notification, lock screen controls, headphone buttons and audio focus integration | Each step is a playlist item. `SessionPlayer` plays nothing itself |
| **An own `AutomaticZenRule`** for quiet mode instead of `setInterruptionFilter` | Android restores the previous DND state itself when the rule ends, and "total silence" would mute Bloom's own voice | Needs Do Not Disturb access. Without it quiet mode silently does nothing |
| **Grow reuses the normal session engine** | Background running, media controls, quiet mode and volume handling come for free | Grow steps carry extra data in `PlannedStep.grow`. Sets use `waitsForUser` |
| **Grow rules live in YAML** (`progression`, `adaptation`, `schedule` in `grow.yaml`) | The numbers come from research and may be tuned without touching code | `GrowPlanner` reads them. Unit tests cover the rules |
| **Ending after the halfway point still counts the day** | Kind rather than strict, in line with the tone rules | `COUNTS_FROM = 0.5f` in `SessionController` |
| **No streaks, no missed-day counts, no nagging** | The app is written with people with demand avoidance (PDA) in mind. See `PLAN.md` section 2 | Applies to every string, notification and voice line. Only one reminder, never a second |
| **Internal ids `morning` and `autogenic`** although the app says Wake and Settle | The programs were renamed late, and the ids are part of stored settings (`skippedSteps`) and backups | Never rename program or step ids. Change titles in the YAML instead |
| **Portrait only, no dark theme** | A calm, fixed layout that works with the phone on the floor. How light a screen is follows the program, not the system | `screenOrientation="portrait"` in the manifest. The meditation and Settle are always dark, everything else has its own light |
| **`showDots` is still written to backups** next to `weekView` | An older Bloom can read a newer backup file | `WeekView.of` translates the old switch: on becomes lights, off becomes hidden, missing becomes the sentence |
| **Distribution through GitHub and Obtainium** | No store account. F-Droid stays possible because there are no proprietary dependencies | `.github/workflows/release.yml` builds, tags and publishes on every push to the branch `release`. Debug builds use the `.debug` suffix and can be installed next to a release |

### About the "Q" numbers in comments

Many comments cite numbers such as `(Q37)` or `(Q62: no DI framework)`. They refer to the original decision record from the planning phase, which is kept privately and is not part of this repository. The comment around each number already says what it is about, and the decisions that still matter are explained in this page and in `PLAN.md`. If you need the background of a specific number, ask the project owner. Do not add new Q numbers. Explain the reason in the comment itself instead.

## Making common changes

**Change or add a spoken line.** Edit the text in `content/programs/<id>.yaml` (format in [`content/SCHEMA.md`](content/SCHEMA.md)). Draft new lines in `content/drafts/` first and have them reviewed for tone. Then generate takes with `tools/tts/run_generate.sh` (needs an NVIDIA GPU), pick them on the review page, and run `tools/build_content.py`. Until a take exists the app simply skips that line, so you can build in between.

**Change an on-screen text.** `app/src/main/res/values/strings.xml`. Check it against the tone rules in `PLAN.md` section 2.

**Add a step to Wake or a formula to Settle.** Add the step to the right section in the YAML with a new, stable `id`. Hold steps with `duration_per_side: 30` follow the hold-length setting. Rebuild the content. If the step should be switchable, it automatically appears in the settings list for Wake. Settle's switches are limited to heartbeat and forehead in `SettingsScreen.kt`.

**Add a Grow exercise.** Add it under `exercises:` in `grow.yaml` with `id`, `title`, `say` ("Next up, …"), `hint`, and `timed: true` for seconds. Generate the `say` line in both voices.

**Add a setting.** Add a field with a default to `Settings`, a key and read/write in `SettingsRepository`, a field in `BackupSettings` with clamping in `Backup.kt`, and a row in `SettingsScreen.kt`. Add a test to `BackupTest` if it has a range.

**Add a program.** Add a YAML file, add its id to `ContentRepository.programIds`, and add fun facts for it in `content/funfacts.yaml`. Interval programs like Move use the `interval:` block, everything else uses sections and steps.

**Tune the gong.** Change `tools/gong.py`, listen to the WAV, then copy the values into `ToneSynth.gongSamples()`.

## Testing

- **CI** (`.github/workflows/ci.yml`): every push to `main` and every pull request checks that the content JSON matches the YAML, runs the unit tests and builds a debug APK, which can be downloaded from the run.
- **Unit tests** (`app/src/test/`, 60 tests, plain JUnit 4): the engine, `PlanBuilder`, the Grow planner and plan builder, week dots, on-screen sentences, palette contrast, reminder times, the fun fact picker and backup parsing. Run them with `./gradlew testDebugUnitTest` or as part of `tools/build_apk.sh`.
- **No instrumented or UI tests yet.** Screens, the service, quiet mode, volume handling and the reminder are tested by hand on a phone. The manual checklist is in `TODO.md`. Espresso or Compose UI tests are an open item there too.
