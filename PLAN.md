# Bloom · Concept

Last updated 24 December 2026. This document describes what Bloom is and why it is built the way it is. It is updated whenever the concept changes and says nothing about progress. Where things stand is in `HANDOVER.md`, open work and open decisions are in `TODO.md`. How the code implements all this is in `ARCHITECTURE.md`. The original question-by-question record (Q1 to Q100, still cited in code comments) is kept privately by the project owner and is not part of the repository.

## 1. The idea

Bloom is an Android app that guides you through a calm morning routine. It replaces four YouTube videos (Qigong, five stretches, morning yoga and the Kaya Sthairyam meditation) with its own guided sequence of timers, spoken cues and a gong. Three more modes were added later, so Bloom now has four programs: Wake, Move, Grow and Settle.

Bloom is built for Linyeir first. The target device is a Fairphone 6 running /e/OS 4.2 (Android 16) with microG, so nothing may depend on Google services. The app is distributed through GitHub releases and Obtainium, possibly F-Droid later. All data stays on the device.

## 2. Tone and language

Bloom invites and never expects. This is the most important rule for every text, from the notification to the last spoken line, and it deliberately takes people with Pathological Demand Avoidance (PDA) into account.

- No demands or expectations such as "X is waiting", "don't forget", "time to …" or "you should".
- No numbers about missed days and no loss framing. After a break of a few days you only see a gentle line like "Today is a lovely place to begin again."
- Options sound optional ("if it feels good today", "whenever you like"). Not practising needs no button and no answer: closing the app is always fine, and Bloom never comments on it.
- Humour is warm and takes its cue from the source videos, the Qigong teacher ("that's wonderful", sunshine on your face) and Dr. K ("no smiling", the mind that files a complaint). Nobody makes fun of their own effort, posture or shortcomings.
- No typical AI phrasing. No puns on the app or mode names ("You're growing"), with one exception Linyeir chose: Grow starts with "Here we grow." No pathos ("Every rep counts …"), no bullet-style summaries ("Three moves, taking turns.") and no fake enthusiasm ("Hello!"). Plain, warm lines are welcome: "Okay.", "That's wonderful.", "Let's begin slowly.", "You've got this."

The guide has no name. App and voice are in English. UI strings live in `strings.xml`, a German translation can follow later. Short phrases from the videos are quoted as they are, longer passages are retold in our own words. Praise, transitions and asides come in three or four variants that rotate randomly without repeating the same line twice in a row. Exercise instructions stay fixed.

## 3. The four modes

A small menu at the top left of the start screen picks the program. Each entry has a short name and one line of description. Internally Wake and Settle are still called `morning` and `autogenic`, so settings and audio stay valid.

### Wake (Qigong, stretching, stillness)

Wake is the original morning routine. Movement comes first and stillness last. The only comparative study on this (Edwards & Loprinzi 2018) found no difference, but the yoga tradition and Kaya Sthairyam itself both favour this order.

| Part | Content | Length |
|------|---------|--------|
| Arrive | Standing, palms open, three deep breaths | 0:45 |
| Qigong | Warm-up, Stretching Palms, Circle Arms, Bending Lower Back, self-massage, cleansing breath, hands on heart and belly | about 11 min |
| Stretches | Pancake, Figure Four, Hip Flexor, Chest Opener with a stick, Lat Stretch on a bench | about 6 min |
| Yoga (Long only) | Spinal waves through child's pose from the morning yoga video | about 9:30 |
| Stillness | Kaya Sthairyam | 8:00 |
| Closing | Gong and one line | 0:15 |

Standard takes about 25 minutes, Long about 35. A stick and a bench are needed for the stretches, the voice uses exactly these words and mentions them beforehand. Each stretch is held 30 seconds per side, adjustable from 20 to 60 seconds, and the cues move along with it. Qigong is time-based, the voice sets the breathing pace and announces the last round. Single steps can be switched off in the settings, and the minutes on the start screen take that into account.

The meditation follows Kaya Sthairyam (stillness of the body). A countdown from ten to one leads into stillness, followed by a few asides about the body's signals and the breath as a refuge, and a slow second countdown at the end. The screen only shows a breathing circle on dark, warm rings, like light through closed eyelids, dimmed and without a clock. Tapping it reveals pause and "finish early".

### Move (Classic 7)

Move is the classic seven-minute workout after Klika & Jordan (2013), with exactly one variant. Twelve exercises of 30 seconds each with a 10-second breather: jumping jacks, wall sit, push-ups, crunches, step-ups and dips on a bench, squats, plank, high knees, lunges, push-up with rotation and side plank. The voice names each exercise with a short tip, says "halfway", and three soft tones count down the last seconds. During the breather a full sentence announces the next exercise ("Breathe. Next up, wall sit."), because short names generated on their own often came out as noise. The tone is a little more energetic, the language rules still apply.

### Grow (six-week build-up)

Grow builds up three bodyweight exercises over six weeks, one each for legs, core and arms. The choices are squats, lunges, glute bridges, step-ups and wall sit for legs, crunches, leg raises, dead bug and plank for core, and push-ups (also from the knees or on a bench), dips, pull-ups (marked as needing a bar, starting with negatives at zero) and inverted rows under a table for arms. Wall sit and plank count seconds instead of reps. Every exercise is always offered, and anyone without a bar simply picks another one for arms.

A session starts with a two-minute warm-up and then runs as a circuit of legs, core and arms over five rounds. There is no separate rest. One exercise recovers while the other two are done, with only a ten-second switch countdown in between. The plan is three sessions a week on any days, 18 in total.

At the start you test your maximum for each exercise. Bloom derives the sets from that with a scheme based on the research (see appendix C). Sets one to four sit between 45 and 75 percent of the maximum, depending on the week, and end with two to four reps in reserve. Set five is "as many as feel clean, at least X" and measures progress. You retest after weeks two and four and at the end of week six. If set five clearly beats the target or you report "easy", the next session goes up by five percent. If you fall short or report "tough", the session is repeated. The exact values are in `content/programs/grow.yaml`.

The screen shows the target number in large type, with subtle + and − buttons everywhere. On the last set the recommended number is prefilled. A set ends when you tap "Done" (or press "next" on headphones or the lock screen), then the switch screen counts down ten seconds with three soft ticks and says what comes next, its number and its form hint. "Ready" skips the rest of the countdown. Plank and wall sit have a small timer: in sets one to four it counts down from the target with ticks and the gong at the end, in the last set and on check-ins it counts up until you stop it, and the seconds become the result. The voice only names the exercise ("Next up, squats."), adds a start line before the first set and "Last round." before the last round, and numbers appear only on screen.

The first time, "Begin" opens "Pick your three" and then "Your starting point", where a guess is fine, and "Start week 1" begins the first session right away. Check-ins after weeks two and four and at the end are short sessions of their own: warm-up, a line that explains them, each exercise once with as many clean reps as feel good, then the new numbers as "Squats  18 → 26". While the closing line of a session plays, the screen already asks "How did today feel?" with Easy, Just right and Tough. A session that is ended early still counts as a day after the halfway point, but leaves the plan as it is, so the same session comes again. Progress stays minimal, "It's week 3, day 2." or "with a check-in" on the start screen, without charts. During the sets a flower gains one petal per round. After six weeks you see "Six weeks. Look how far you've come." with the before and after, and can either start another round with the same exercises from the new maximum or pick new exercises. The whole cycle is stored on the device.

### Settle (autogenic training)

Settle is the basic course of autogenic training after J. H. Schultz, always complete and without a week-by-week learning path, about 13 minutes long. The formulas are in the first person. The voice says each one three times, you repeat it silently, and "I am completely calm." comes in between.

The sequence is arrive, calm, heaviness (right arm, then left arm, then arms and legs), warmth in the same order, heartbeat ("My heartbeat is calm and steady."), breath, belly ("My belly is pleasantly warm."), forehead ("My forehead is pleasantly cool."), a minute of rest and finally coming back with fists, firm arms, a deep breath and open eyes. The heartbeat and forehead formulas can be switched off, without any explanatory text about medical conditions. The screen is dark like the meditation, with the step name at the top, a small mark per formula (the current one longer), and the current formula in large type to read along. The controls are pause, next formula and finish early. Finishing early jumps to coming back, so a session always ends with fists, firm arms and open eyes. The whole screen takes the colour of the formula and fades between them: dark violet for calm, heaviness and rest, warm red for warmth, the heartbeat and the belly, green for the breath and blue for the forehead. Coming back leaves the dark, the sun rises again.

## 4. During a session

The screen stays on during a session (this can be turned off). Pause, next and back sit at the bottom. Wake shows no countdown, only words such as "Under a minute, then circle arms." Move and Grow keep their numbers, because there the seconds are the exercise. "Back" restarts the step after three seconds and otherwise jumps to the previous one. Switching sides is part of the hold steps.

The session keeps running in a foreground service, also when the screen is locked. A media session shows the title and controls on the lock screen, in the notification and on headphone buttons. If another media app starts playing, Bloom pauses.

While a session runs, Bloom turns on its own Do Not Disturb rule that only lets media through. Calls, repeat callers, messages and alarms wait. While a session is paused, quiet mode is off, so a forgotten session never holds back an alarm. Afterwards Android restores the previous state by itself. Bloom also sets the media volume to the stored level and restores it afterwards. Voice and gong have separate sliders, the media channel follows the louder one and the other is lowered relative to it. If you adjust the volume during a session, Bloom remembers the new level and keeps the balance between voice and gong. If the app crashes, it ends quiet mode right away. If Android kills it, a small background check ends quiet mode a few minutes later. The volume is restored on the next start.

Ending a session after the halfway point still leads to the done screen and the day counts. Before that you go back to the start. Either way a line that is still playing fades out instead of stopping mid-word. Optionally the phone vibrates with the gong.

## 5. Around the sessions

**Start screen.** One invitation in a full sentence: "Good morning. If it feels good today, let's wake up slowly, for 25 minutes." The underlined words can be tapped. The program opens the four modes, the minutes open the length. On the first three visits a small finger taps the program twice, without any text. The hint is gone for good once a word was tapped. Below, the sun stands on the horizon as a flower, and it is the one button, "Begin". There is no "Maybe later", because whoever does not want to simply closes the app. The settings are at the top right.

**Your week.** The days you were here, from Monday to Sunday and no matter which program, in one of three ways: as a sentence ("You were here on Monday and Tuesday."), as little lights on the water, or not at all. Only days that happened are mentioned, empty days are never pointed out. Done days are still stored quietly when the week is hidden. After a break of at least two days the gentle restart line appears instead.

**Done screen.** The full flower from the icon in the sky, below it "Lovely. That was your morning. The rest of the day can take its time." and a fun fact that fits the program. "Back home" is a text link with an arrow, not a big button. Fun facts are short, friendly and positive and each has a checked source. They live in `content/funfacts.yaml`, one list per program, and the same fact does not come back until the others of that program were shown. They never talk about death or illness. A warm, slightly loose wording beats a precise but grim one.

**Reminder.** A quiet notification without sound at the chosen time on chosen weekdays. The time is picked on its own screen with two soft wheels for hours and minutes in five-minute steps. It shows a small single-colour flower and a rotating line such as "Good morning, sunshine." or "Hello, you. Bloom is here whenever you like." Tapping it opens the start screen, "Begin" starts Wake right away. If you have already practised that day there is no reminder, and there is never a second one.

**Onboarding.** Seven steps, all changeable later and each with "Skip": welcome (how the morning can feel, not what the app does), colours with live preview, how to see the week, reminder with time and days, quiet mode with the Android permission, voice choice between Bella and Nicole with a short sample each, and volume with separate samples for voice and gong. The sun rises a little with every step and is a full flower at the end. Each step continues with a text link and arrow at the bottom right instead of large buttons.

**Settings.** Groups without boxes, separated only by spacing. This is the one light, plain screen, so that it stays easy to read. Reminder, quiet mode, keep screen on, vibration, hold length, voice and volumes, colours, how the week is shown, the single steps of Wake, and for Settle the whole sequence as a list with durations on the left, switches for heartbeat and forehead, and the total below. A Grow group shows the current cycle with its three exercises and offers "Pick new exercises", which starts six new weeks only once "Start week 1" is tapped. Backup saves the settings, the done days and the Grow cycle as one file and restores them after asking. About Bloom shows the version, the licences, where the voices and routines come from, and a link to the source code.

## 6. Visual design

The icon is the space. Every screen is the same place: a sky, a horizon and water. The sky is made of flat colour rings around the sun, the water is one calm, deep colour with a few glints of light on it. Text is spoken in sentences and lies directly on the sky or the water, with as few boxes as possible.

The light follows what you do. Wake happens at dawn, Move, Grow and the done screen in a clear morning, Settle at dusk. During a Wake session the sun rises with the time that has passed, so the picture carries the progress and nobody has to read a clock. For everything with closed eyes (the meditation and Settle) the screen goes dark.

There are three palettes, picked during onboarding: Lavender, Rosé and Sky. Each has its own dawn, day, dusk and water. Text has a contrast of at least 4.5:1 in every palette and light, large headings at dusk at least 3:1, and a unit test checks this. All text is set in Alegreya Sans (SIL Open Font License), a humanist sans that looks a little handwritten. Sentences shrink to fit when a phone is small or the font size is large.

The icon is flower E, the same picture in small: big round petals rising over the horizon, three petals visible, with light on the water below. It should follow the chosen palette later, for now it is always lavender. There is a single-colour version for themed icons on Android 13 and later. The first drafts of the shape are in `design/icon/`.

Every exercise gets a small animated figure in style I, based on third-party stock reference images that are kept locally and never committed. She faces left in profile and is drawn from filled shapes with soft diagonal gradients and no outlines: slim long limbs, a bun, closed eyes, natural skin, a sports bra and high-waisted leggings with a slightly darker waistband. Hip and thigh are one organic shape, the far limbs are a shade darker than the near ones, and the palms meet above the head with a hint of fingers. Her outfit takes the palette, the hair stays a dark plum, and she stands on the horizon in front of the sun. Two reference drawings, Stretching Palms and a high lunge, are in `design/figure/` and already stand in the app. Exercises without a drawing show the breathing sun. Technically it will be a jointed puppet built from vector paths. Two to four poses per exercise describe the joint angles, and the app interpolates between them. The meditation and Settle show the breathing circle instead of a figure.

`design/app-screens.png` shows the screens of the app. The first design from October, with a beige ground and cards, is kept in `design/mockup/`.

## 7. Voice and audio

All spoken lines are generated ahead of time on a PC and shipped as audio files. The engine is Chatterbox (MIT) running on an RTX 5070 Ti. The voice references are short clips of the synthetic Kokoro voices af_bella and af_nicole (Apache-2.0), so no real person's voice is involved. Both voices are in the app and can be chosen in onboarding or settings, which adds roughly 5 to 8 MB to the APK. The chosen voice speaks in all four programs. There are three moods (calm, neutral, warm), and the takes are used raw without post-processing. Kokoro on its own sounded slightly uncanny and Orpheus sounded worse, so both were dropped.

The texts live in `content/programs/*.yaml`. The path to the finished app is:

1. `run_generate.sh` creates three takes per line and voice, six for very short lines.
2. `run_rank.sh` listens to every take with Whisper and suggests the best one per line.
3. On the review page (`review_takes.sh`) you pick a take per line, trim its start or end, or mark it as "redo" with a note. The page works in small batches of about ten lines and shows progress per voice.
4. `build_content.py` turns the YAML into JSON for the app and converts the chosen takes to Opus (mono, 32 kbit/s). Countdowns are generated as one sentence and cut into single numbers at their pauses at this point.

Some lines kept coming out wrong for one voice, for example with a word over-stressed or a short line split into two sentences. For these, `generate_audio.py` can use gentler settings (`TWEAKS`) or an alternative wording (`SPEAK_AS`) for a single line and voice without changing its key, and `squeeze_pauses.py` can shorten a long pause inside a take and save it as a new take.

The app synthesises the gong and countdown tones in code, so there are no sound files and no licensing questions. The gong uses the inharmonic partials of a gong or singing bowl rather than harmonic ones, which sound like a piano. Each partial is a pair of slightly detuned tones that beat slowly, the strike is soft and the upper partials bloom a moment later. `tools/gong.py` renders the same sound as a WAV file, so changes can be judged by ear before building. The app builds the gong in the background at start, so the first one of a session is on time.

## 8. Technology

- **Platform.** Kotlin, Jetpack Compose, a single activity. `minSdk` 31, `targetSdk` 36. Package `net.linyeir.bloom`, debug builds add `.debug`.
- **Architecture.** Hand-wired dependencies in an `AppContainer`, state through coroutines and StateFlow. The session lives in `SessionController`, outside the UI.
- **Content.** Programs consist of variants, sections and steps (`guided`, `hold`, `transition`, `stillness`, `interval`, `circuit`). Steps carry timed cues, pools and sounds. The format is described in `content/SCHEMA.md`.
- **Engine.** `PlanBuilder` turns a program and the settings into a sequence, `SessionEngine` is a testable state machine without its own clock. Time comes in from a monotonic clock. After the process dies, no session restarts by itself.
- **Grow.** `GrowPlanner` holds the rules of the six weeks (targets, adaptation, check-ins) without any Android code. `GrowPlanBuilder` turns the next session or check-in into a normal session plan, so Grow shares the background session, media controls, quiet mode and volume handling with the other programs. Set steps wait for "Done" instead of a timer. The cycle is stored as one JSON value in its own DataStore.
- **Storage.** Jetpack DataStore on the device, no cloud backup. A backup is one readable JSON file (done days as dates) that the user saves and opens through the system file picker. Missing fields keep their defaults, values out of range are brought back into range, so an older or hand-edited file cannot break the app.
- **Reminder.** `AlarmManager.setWindow` with a ten-minute window, no exact-alarm permission, rescheduled after reboot, time changes and updates.
- **Tests.** Unit tests for the engine, the planners, the week, on-screen sentences, colour contrast, reminder times, fun facts and backup. The UI is tested by hand on the Fairphone.
- **Building.** Locally without Android Studio through `tools/setup_android.sh` and `tools/build_apk.sh`. GitHub Actions tests and builds every push to `main` and every pull request.
- **Releases.** A merge from `main` into the branch `release` starts GitHub Actions, which raises the version, closes the changelog section, builds the signed APK, tags `vX.Y.Z` and publishes the release, which Obtainium picks up. Code under GPL-3.0, fonts under OFL, our own texts instead of quotes from the transcripts.

## Appendix A. Where the Wake exercises come from

| # | Part | Exercise | Length | Source |
|---|------|----------|--------|--------|
| 1 | Arrive | Stand, open palms, three deep breaths | 0:45 | Qigong 1:20 |
| 2 | Qigong | Warm-up: hip circles, opening the shoulders, swaying side to side | 2:00 | Qigong 1:20–3:35 |
| 3 | Qigong | Stretching Palms: fingers laced overhead, then lean left and right | 1:45 | Qigong 3:35–5:30 |
| 4 | Qigong | Circle Arms: a big arc from the floor up to the sky, then the other direction | 1:45 | Qigong 5:30–7:15 |
| 5 | Qigong | Bending Lower Back: hands on the lower back, lean back gently, then fold forward | 1:15 | Qigong 7:15–8:37 |
| 6 | Qigong | Self-massage: rub the hands, face, eyes, scalp, ears, tap arms and back | 2:30 | Qigong 8:37–11:00 |
| 7 | Qigong | Cleansing breath: breathe in with arms up onto the toes, breathe out with a sigh | 1:00 | Qigong 10:40–11:50 |
| 8 | Qigong | Closing: hands on heart and belly, belly breathing, a quiet thank you | 1:00 | Qigong 11:50–13:00 |
| 9 | Transition | Onto the mat | 0:20 | |
| 10 | Stretches | Pancake (wide-legged seated fold) | 1:00 | Stretches 0:54 |
| 11 | Stretches | Figure Four (on the back, ankle on knee), each side | 2 × 0:30 | Stretches 2:50 |
| 12 | Stretches | Hip Flexor (half kneeling, arm up), each side | 2 × 0:30 | Stretches 3:38 |
| 13 | Stretches | Chest Opener with a stick | 0:30 | Stretches 5:17 |
| 14 | Stretches | Lat Stretch with hands on a bench, each side | 2 × 0:30 | Stretches 6:08 |
| 15 | Transition | Sitting up for the meditation | 0:20 | |
| 16 | Stillness | Kaya Sthairyam: countdown, stillness, breath as refuge, second countdown | 8:00 | Meditation |
| 17 | Closing | Gong, one line, done screen | 0:15 | |

The Long variant adds the full morning yoga (spinal waves through child's pose, about 9:30) between 14 and 15.

## Appendix B. Source videos

| Video | Channel | Length | Chapters | Subtitles |
|-------|---------|--------|----------|-----------|
| [Qigong Daily Routine (Lower Back, Shoulders, Hips)](https://www.youtube.com/watch?v=O38rtX9Luds) | Qigong Meditation | 13:55 | Intro 0:00 · Warm-up 1:20 · Stretch 3:35 · Circle Arms 5:30 · Lower Back 7:15 · Massage 8:37 | yes |
| [Literally 5 Stretches is all you Need](https://www.youtube.com/watch?v=QaKuVOhikaY) | MovementbyDavid | 8:34 | Intro 0:00 · Pancake 0:54 · Figure four 2:50 · Hip flexor 3:38 · Chest opening 5:17 · Lat 6:08 · Recap 6:52 | no, chapters and stills were enough |
| [10 min Morning Yoga for Beginners](https://www.youtube.com/watch?v=VaoV1PrYft4) | SarahBethYoga | 10:00 | 15 chapters from spinal waves to child's pose | yes |
| [Kaya Sthairyam (Stillness of the body)](https://www.youtube.com/watch?v=yv2or8jPfLg) | Dr. K / HealthyGamerGG (re-upload) | 7:57 | none | yes |

Transcripts, metadata, videos and stills are kept locally by the project owner (`sources/`, not in git). To fetch the videos again, run this from the repository root:

```bash
mkdir -p sources/videos
for id in O38rtX9Luds QaKuVOhikaY VaoV1PrYft4 yv2or8jPfLg; do
  yt-dlp -f "bv*[height<=720]+ba/b[height<=720]" --merge-output-format mp4 \
         --sleep-requests 3 -o "sources/videos/%(id)s.%(ext)s" \
         "https://www.youtube.com/watch?v=$id"
  sleep 20
done
```

## Appendix C. Why Grow progresses the way it does

- The ACSM position stand "Progression Models in Resistance Training" (2009) recommends higher reps (about 10 to 25) with short rests for muscular endurance, and progressing once you beat the target by one or two reps.
- Grgic et al. (2022, meta-analysis) found no advantage of training to failure for strength or muscle growth compared with leaving a few reps in reserve, but more fatigue.
- Schoenfeld et al. (2017) and Pelland et al. (2025, meta-regressions) show that more weekly sets per muscle help, with diminishing returns. Five sets three times a week gives 15 sets per week and exercise, which is in a sensible range.
- With short rests, reps drop from set to set, so descending sets are realistic.

The well-known "Just 6 Weeks" pattern (for example 12-15-12-11-17+) fits this: set one eases in, set two is highest because you are warm and still fresh, sets three and four drop with fatigue, and set five ("as many as you can, at least X") measures progress. The pattern is plausible, but its exact numbers come from experience rather than studies.

| Block | Weeks | Sets 1 to 4 (share of the last tested maximum) | Set 5 |
|-------|-------|-----------------------------------------------|-------|
| 1 | 1 to 2 | from 50 · 55 · 50 · 45 % rising to 60 · 65 · 60 · 55 % | at least 55 to 65 % |
| Test | | new maximum | |
| 2 | 3 to 4 | the same steps on the new maximum, up to 70 % | at least 60 to 70 % |
| Test | | new maximum | |
| 3 | 5 to 6 | from 60 up to 75 % | at least 70 to 80 % |
| Final test | | before and after | |

Pull-ups are always offered and marked as needing a bar.
