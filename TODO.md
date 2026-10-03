# Bloom · To do

Last updated 3 October 2026. New to the project? Read `HANDOVER.md` first. Done items get ticked and removed at the next cleanup. The concept behind all of this is in `PLAN.md`.

## Next up

- [ ] **Commit the current state.** The repository has a single `init` commit, and docs, figure, mockup export, take selections and tool changes since then are uncommitted.
- [ ] **Build the app and test it on the Fairphone.** A lot of code has been added since the first debug APK (28 September) that has never been compiled: background session with media controls, quiet mode, volume handling, settings, onboarding, reminder, Settle. Run `tools/build_apk.sh --install` and fix the errors.
- [ ] **Bring the audio into the app.** Takes are chosen for all 228 lines in both voices. `tools/build_apk.sh` calls `build_content.py`, which converts them to Opus in `app/src/main/assets/`. Watch for warnings about the countdown cuts, then commit the assets.
- [ ] **Back up the raw takes.** `content/audio/raw/` (about 360 MB) exists only on Linyeir's PC and is not in git.

## Check on the phone during the first test

- [ ] The session keeps running with the screen locked and cues arrive on time.
- [ ] Controls work from the lock screen, the notification and headphones.
- [ ] Quiet mode turns on and back off, also after ending early.
- [ ] Volume is set and restored, and a manual change is remembered.
- [ ] The reminder arrives on time and "Begin" starts Wake.
- [ ] The meditation countdowns sound cleanly cut.
- [ ] Onboarding works end to end, including both permissions.

## Texts to review (Claude drafts, Linyeir reviews)

- [ ] Settle: read draft 2 in `content/drafts/autogenic.md`.
- [ ] Grow: finish reviewing the lines in `content/drafts/grow.md`.
- [ ] Fun facts: go through the 25 entries in `content/drafts/funfacts.md`. Eight sources are already checked against the originals (Bandy & Irion, Ko et al., Stamatakis et al., Weitzberg & Lundberg, Grgic et al., Schoenfeld et al., Pelland et al., ACSM). Claude checks the rest before the first release. The goal is 30 to 50, plus some for Settle.
- [ ] Nicole's "Your hips thank you." (key `393f1866305f`) is a shortened-pause take that works but is not great. Try again later with a different wording through `SPEAK_AS` in `generate_audio.py`, or rephrase the line for both voices.
- [ ] Add more "begin again" lines for after a break. So far there is only "Today is a lovely place to begin again." (`strings.xml`, `fresh_start`).

## App features

- [ ] **Grow.** Exercise choice, starting test, planner with progression and adjustment, set screen with subtle + and −, switch countdown, last set, "How did today feel?", retests and the result after six weeks. Drafts and mockups exist.
- [ ] **Pull-up bar?** Decide whether pull-ups are offered by default.
- [ ] **Fun facts in the app.** Turn the draft into an asset file and show a fitting one on the done screen.
- [ ] **Voice per program** (decision Q74). Right now one voice is used everywhere.
- [ ] **Settle polish from the mockup.** The breathing circle takes the colour of the formula, small progress marks at the top.
- [ ] Let running cues fade out when ending early instead of cutting them off.
- [ ] Export and import of settings and done days.

## Visual design

- [ ] **Figures.** The refined style I is drawn (`design/figure/`). Next: split it into puppet parts with joints, then define two to four poses per exercise (about 16 for Wake, 12 for Move, 13 for Grow). Until then the app shows a breathing circle as a placeholder.
- [ ] **Icon follows the palette.** Three icon variants through activity aliases.

## Release

- [ ] Create a signing key (`keystore.properties`, stays on the PC).
- [ ] Upload script for Forgejo releases, tags `vX.Y.Z`.
- [ ] Set up Obtainium.
- [ ] License notes inside the app (GPL-3.0, OFL for the fonts, where the voices come from).
- [ ] Later: check whether F-Droid is an option.

## Later, maybe

- [ ] German translation of the interface.
- [ ] Translate the remaining German code comments, shell script comments and drafts to English.
