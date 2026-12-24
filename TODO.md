# Bloom · To do

Last updated 24 December 2026. New to the project? Read `HANDOVER.md` first, it also says where things stand. Done items are removed, so this list only shows what is open. The concept behind all of this is in `PLAN.md`.

## User defined

- [ ] Check if the UI can be tested automatically with [Espresso](https://developer.android.com/training/testing/espresso/) or Compose UI tests.

## Next up

- [ ] **Push.** Make sure the forge has the latest `main` (on 10 November the commit `98f146c` was only local).
- [ ] **Check the fixes from the first phone test.** The debug APK builds and the unit tests pass. Run `tools/build_apk.sh --install` and check:
  - [ ] The reminder time opens its own screen with two wheels, in onboarding step 4 and in the settings.
  - [ ] Touch feedback follows the shape of round buttons and rounded cards: sample buttons, day circles, switches, the two halves of the sun and the session controls.
  - [ ] The gong sounds like a gong and not like a piano. It rings longer than before, so listen to it against the first spoken line after it. To tune it, change `tools/gong.py`, listen to the WAV, then carry the values over to `ToneSynth.kt`.
- [ ] **Look at the new design on the phone.** So far it was only seen as rendered pictures.
  - [ ] "Begin" and "Maybe later" are easy to tell apart and to hit, and so are the underlined words.
  - [ ] The sun rises smoothly during a Wake session, and the breathing circle runs without stutter.
  - [ ] Status bar and navigation bar icons are readable on every screen.
  - [ ] Settle and the meditation are dark enough for a dark room.
  - [ ] The launcher icon looks right, also as a themed icon.
- [ ] **Try Grow on the phone.**
  - [ ] Grow is in the program menu. The first "Begin" opens "Pick your three", then "Your starting point", and "Start week 1" begins the session.
  - [ ] Warm-up, then fifteen sets: the big number with + and −, "Done" (also from headphones or the lock screen), the switch countdown with three ticks, "Ready" to skip it.
  - [ ] The voice names each exercise, says a start line before the first set and "Last round." before the last round.
  - [ ] Plank or wall sit: the timer counts down in sets one to four and ends with the gong, counts up in the last set.
  - [ ] "How did today feel?" appears while the closing line plays. Afterwards the start screen shows the next day.
  - [ ] Ending a session early leaves the plan as it is.
  - [ ] A check-in shows "Squats  18 → 26". After the last one, "Six weeks. Look how far you've come." with "Another round" and "New exercises".
- [ ] **Check Settle and the done screen.** The formula in large type with marks at the top, the colour per formula, a fun fact after each session, and a line fading out when ending early. The check button ends Settle early and goes straight to coming back.
- [ ] **Check the new settings.**
  - [ ] Grow shows the current cycle and "Pick new exercises". Picking and backing out leaves the cycle as it was.
  - [ ] "Save a backup" writes `bloom-backup-<date>.json`. "Restore a backup" asks first and brings back the settings, done days and Grow. Try it once with a file from another app too.
  - [ ] About Bloom shows the version and opens the source code link.
- [ ] **Back up the raw takes.** `content/audio/raw/` (about 360 MB) exists only on the project owner's PC. The Opus files are in git now, so the app itself is safe, but trims and new picks need the raw takes.

## Still to check on the phone

- [ ] Controls work from the lock screen, the notification and headphones.
- [ ] Pausing turns quiet mode off (the Do Not Disturb icon disappears) and resuming turns it on again.
- [ ] An alarm set in the clock app stays silent during a session, and rings while the session is paused.
- [ ] Quiet mode ends within about ten minutes when Bloom is killed during a session (`adb shell run-as net.linyeir.bloom.debug sh -c 'kill -9 $(pidof net.linyeir.bloom.debug)'`).
- [ ] Skipping while paused stays silent, and the new step's line comes after resuming.
- [ ] Changing the volume during a session keeps the balance of voice and gong the next time.
- [ ] Start music in another app during a session, then resume Bloom: the music stops.
- [ ] The reminder arrives on time and "Begin" starts Wake.
- [ ] The meditation countdowns sound cleanly cut.

## Texts to review (Claude drafts, Linyeir reviews)

Lines with a chosen take count as approved. Claude only asks about lines it is unsure of.

- [ ] Nicole's "Your hips thank you." (key `393f1866305f`) is a shortened-pause take that works but is not great. Linyeir picks a wording for Nicole, Claude puts it into `SPEAK_AS` in `generate_audio.py`, then Linyeir marks the line "redo" for Nicole on the review page and runs `tools/tts/run_generate.sh --redo`.
- [ ] Add more "begin again" lines for after a break. So far there is only "Today is a lovely place to begin again." (`strings.xml`, `fresh_start`). Claude sent five candidates, Linyeir picks. On screen only, no takes needed.
- [ ] Fun facts: 35 live in `content/funfacts.yaml`, 28 of them still `checked: false`. The study pages were blocked from Claude's side on 3 October, so the citations are confirmed but not the claims. Before the first release, check them against the papers (Claude again, or Linyeir with a library login). The goal is 30 to 50, so more are optional.

- [ ] The on-screen texts of the new look (start sentences, "Maybe later", done screen, onboarding, settings) in `strings.xml`. Linyeir reads them once for tone.

## App features

- [ ] A debug-only shortcut that jumps straight to a Grow check-in, to test it without waiting two weeks. Waiting for Linyeir's yes or no.

## Visual design

- [ ] **Figures.** The refined style I is drawn (`design/figure/`), and its two poses are in the app. Next: split it into puppet parts with joints, then define two to four poses per exercise (about 16 for Wake, 12 for Move, 13 for Grow). Until then the other exercises show the breathing sun.
- [ ] **Icon follows the palette.** Three icon variants through activity aliases.

## Tooling

- [ ] CI on Forgejo Actions: run `./gradlew testDebugUnitTest assembleDebug` on every push.

## Release

- [ ] Create a signing key (`keystore.properties`, stays on the PC).
- [ ] Create a Forgejo token with repository read and write access and save it in `~/.config/bloom/forgejo-token`.
- [ ] First release with `tools/release.sh 0.1.0` (try `--dry-run` first).
- [ ] Set up Obtainium.

## Later, maybe

- [ ] F-Droid. Nothing to prepare now beyond the existing rules: no Google, only free software, and the audio committed so the app builds without a GPU. Worth knowing before the first release: F-Droid signs apps with its own key unless the build is reproducible, so people could not switch between the Obtainium and the F-Droid version without reinstalling.
- [ ] German translation of the interface.
- [ ] The review page `tools/tts/review_takes.html` is still German. It is a local tool, so this only matters if someone else generates voice lines.
