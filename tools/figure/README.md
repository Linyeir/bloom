# Figure pipeline (work in progress)

Draws the exercise figure for Bloom: one 3D character is posed in Blender and rendered as a flat 2D
illustration. The app would later only play the rendered frames.

**Status on 23 December 2026:** Linyeir approved the look (round 22) and asked to see the first animations: squat,
push-up and forward fold (`animate.py`). She approved those too.

**Working on the figure as an agent: read `AGENTS.md` in this folder first.** It holds the rules for
judging renders (always against the references, through `compare.sh`, with a reviewer as the gate).

## Run it

```bash
tools/figure/setup.sh                                                    # once: installs MPFB into the pipeline's own Blender profile
tools/figure/blender.sh --python tools/figure/style_check.py -- <out dir> [palette] [pose ...]
```

Movements, then a looping picture and a video from the frames:

```bash
tools/figure/blender.sh --python tools/figure/animate.py -- <out dir> <squat|push_up|forward_fold> [palette]
tools/figure/film.sh <out dir>/<movement> <out file without ending>
```

**Her saved body is `character.blend`**, the one every accepted picture comes from. `saved.py` runs any of the scripts on
it, and then `setup.sh` and MPFB are not needed:

```bash
tools/figure/blender.sh tools/figure/character.blend --python tools/figure/saved.py -- style_check.py <out dir> [palette] [pose ...]
```

A movement takes several minutes. `BLOOM_PART=1/4` to `4/4` split its frames over four runs side by side.

Needs Blender 4.2 or newer (tried with 5.2.3). Palettes: `lavender`, `rose`, `sky`. Poses: `stand`,
`high_lunge`, `squat`, `forward_fold`, `plank`, `downward_dog`. One pose takes about 20 seconds on the CPU.

`blender.sh` exists for two reasons: it gives the pipeline its own Blender profile (`~/.cache/bloom-figure`, or
`$BLOOM_FIGURE_HOME`), and it trims `PATH`, because a Homebrew `python` on the PATH replaces Blender's Python
and then numpy is missing.

## How it works (`figlib.py`)

- **Body and skeleton** come from MPFB (MakeHuman for Blender, the characters it makes are CC0). `MACRO` and
  `SHAPES` at the top set the proportions, `BONE_SCALE` enlarges the head and feet and shrinks the hands. The
  skeleton is MPFB's `default` rig, renamed on arrival to the names used in the code (`_rename`): two bones per
  limb segment, five spine bones, three neck bones.
- **Outfit, hair and face are painted.** `_paint_fields` stores smooth fields on the vertices in the rest pose
  (leggings, top, trim, hair, eyelid and brow), and the material thresholds them. That gives clean edges that follow
  the body in every pose. The outfit is also 4 mm thicker than the skin (`_fabric`), with a sewn edge, stitches and a
  narrow shadow on the skin, and it rounds the chest (`_shape_chest`, `CHEST`).
- **Hair:** an outline drawn in her side view (`outline` in `_paint_fields`), pushed outwards by a Displace modifier.
  Painted strands run to the foot of the bun (`_scalp_color`). Bun, hair tie and loose strands are a mesh of their own
  (`_hair`), fixed to the head: the loose strands do not swing.
- **Shading** is unlit, all of it computed in the material (`_body_material`): an even run from light to dark across
  every body part, darker from hip to shin, a soft shadow where one part covers another, and a fold at the wrist that
  grows with the bend (`_wrist_bend`, set by `pose`). The far-side limbs are darker. No outlines, no lights. Rendered
  with Cycles on the CPU, orthographic, from the side, transparent background.
- **Posing** (`pose`): limbs are pointed along angles in her side view (0 forward, 90 up). For pelvis, spine,
  neck and head, 90 means her natural posture and the angle is a lean from there. Feet and hands listed under
  `plant` are solved from where they should rest and set down on the ground one by one. Hands count from the
  shoulder joint, feet from the middle of the figure. A limb too short for its spot rests closer in and is
  reported (`OUT OF REACH`). One that still misses the floor by more than 6 mm is reported too (`FLOOR MISSED`),
  and `style_check.py` then ends with an error. The pose tables are in `poses.py`.
- **Moving** (`animate.py`): each movement is a function that gives a pose for every moment between start and deepest
  point. Planted hands and feet stay where they are (`pinned`), every frame is checked against the floor. Only the way
  down is rendered, the way up shows the same frames backwards.
- **Arm length** (`ARM_LENGTH`): the arm bones are stretched along their length, because MPFB's arms were too short
  for the body.
- **Joints:** a Corrective Smooth modifier relaxes the skin after posing. This removed the creased rear and
  the torn toes. Volume-preserving skinning made the rear balloon in a squat and is off
  (`BLOOM_PV=1` turns it on for a test, `BLOOM_RELAX` sets the smoothing factor).

## What was tried, round by round

Stills of rounds 1, 3, 6, 9, 10, 11, 12, 13, 15 and 17 are in `design/figure/pilot/`.

1. First still (high lunge). Anatomy fine, but slim and naturalistic, hair painted flat on the skull.
2. Curvier, bolder gradients, fuller hair, feet planted. The hips overshot and the hair became a helmet.
3. Six poses, hairline with a fringe, hands planted, softer contrast.
4. After a critique by a fresh sub-agent (see below): clean armhole, smaller rear, flatter shading, mitten
   hands, poses corrected.
5. Joint corrections added after Linyeir found detached toes and a deformed rear.
6. Hair pulled back with a low bun after `sources/yoga-poses/set-3.jpg`, squat as a chair pose. Rejected.
7. MPFB's fuller `default` rig. Sharing the hip bend between the two thigh bones made almost no difference
   to the squat (`SHARE`), so it is off.
8. A reviewer measured the gap to the stock figure. From that: head 14% larger, shorter neck, legs and arms,
   longer torso (shoulder to hip against hip to floor is now 0.62, the reference about 0.64), capri leggings,
   and the hair redrawn as a full mass that comes forward over the forehead with a lock in front of the ear.
9. Found that the pelvis had been tilted about 25 degrees forward in every pose since round 1, because the
   bone's resting lean was taken for upright. This was the main reason for the rear sticking out and the stiff
   back. Torso angles now count from the natural posture. Also larger feet, a sheen in the hair, flatter shading.

10. Linyeir on round 9: the hair on the head is fine, the bun too big, and the proportions read as a different
    body type (short limbs, big head). Round 8 had followed the reviewer's head count for the stock figure
    too literally. Back to natural limb lengths, the head only 5% enlarged, a smaller bun, leggings to the
    ankle again. Lesson: do not match the reference's head count on a realistically shaped body.

11. Linyeir accepted proportions and bun. Squat, forward fold and downward dog re-posed next to the matching
    reference poses. The squat's rear had been a pose error: the torso stayed upright with an arched lower
    back, where the reference hinges forward from the hips as one line. A reviewer judged squat and
    downward dog good enough; the fold was opened up afterwards so head and arms hang clear of the legs.

12. Linyeir on round 11: lunge and squat stiff, "like a wall-sit", and the fold's lower back arched. Compared
    with set-1 (lunge), set-6 (chair) and set-5 (fold): the lunge needs the hips well above the front knee
    with the pelvis tipped forward and the chest lifted; the squat bends at the knees, which travel forward
    over the toes; the fold rounds the whole back. Lesson: pose by matching a reference drawing limb by limb,
    not from a mental picture of the exercise, and never leave pelvis and torso bolt upright.

13. Linyeir: lunge and fold better, squat still bad, with a photo of a real deep squat as the guide. From the
    photo: thighs level, knees forward over the toes, rear and thigh one teardrop with a smooth underside.
    Tested rear and thigh shape, hip-bend sharing, skin relaxation and pelvis lean side by side. What
    mattered: a fuller thigh with a flatter rear (`SHAPES`), and the pelvis tucked under (leaning much less
    than the back), which removes the shelf below the waist. Hip-bend sharing and relaxation strength made
    no visible difference.

14. Rounds 14 and 15 (12 November). Squat: Linyeir agreed the sharp belly-thigh notch, the short thigh and the
    ball rear were what looked wrong, and pointed out that in a squat the legs spread so the belly tucks
    between the thighs. Added: leg turn-out in `pose` (third value in `plant`, squat uses 30 degrees), a
    Smooth modifier from waist to knee after posing with the lost thickness put back on the thighs only
    (`HipSmooth`, `HipFull`), a longer thigh bone, longer slimmer feet, a crisp line between near and far
    leg. A strict reviewer gate failed 5 of 6 poses on round 14 and passed all 6 on round 15.
    Still named by that reviewer and NOT yet solved: the squat's front hip crease is a small hard corner.
    Tried without success: turn-out 36 and 40, pelvis lean 70, hips lower (0.43). Untested idea left in
    the code: `BLOOM_SOFT=1` softens the edge of the thigh fullness and seemed to smooth a small kink at
    the top of the hip in the downward dog; check it on all six poses before adopting it.
    Round 15 has NOT been shown to Linyeir as a finished round. Working rules agreed with her: fix every
    defect you can name before showing, and do not bring up animation until she approves the look herself.

16. Round 16 (13 November) rounded the outline of the finished picture around the hips. Linyeir: squat and
    downward dog got worse. Dropped; the code went back to round 15.

17. Round 17 (13 November), worked on step by step with Linyeir, each step shown. Base is round 15 plus,
    from a trial she liked ("g1 both"): buttock volume no longer cut to 20 % (`buttocks-volume-decr` 0.3) and
    the hip smoothing at the front only (smoothing the back melted rear and thigh into one balloon). Then:
    leggings start at the hip, more chest and a narrower waist, fists in front of the chest (`fist_l`/`fist_r`
    in `pose`), the far leg turned out less and set back so its thigh hides behind the near one, and a
    shallower squat. `BLOOM_VIEW="10,-5"` renders from 10 degrees above, turned 5 degrees.
    **Main finding:** an X-ray view (the skeleton drawn over the render, with named points) showed that the
    short top bone of the thigh (`thigh0`, hip joint to the start of the long thigh bone) was aimed at the
    foot, not the knee (since round 7, `SHARE`). With the leg straight that makes no difference; in a deep
    hip bend it put a kink into the thigh about 10 cm below the hip joint, so the thigh started far below the
    end of the back. That is why squat and lunge looked wrong round after round, and many earlier fixes to
    rear and hip only covered it up. It is now aimed at the knee (elbow for the arm), so the thigh is one
    straight line from hip to knee. Stand, fold, plank and dog hardly change.
    **Leg lengths** then re-set by measurement, one method for all three pictures (Linyeir's illustration,
    her photo, the render): a grid over each, shoulder, hip, knee and ankle of the near leg placed by eye
    (hip point as Linyeir placed it, in the middle of the glute and thigh mass), lengths divided by the
    torso (shoulder to hip). Illustration thigh 0.84, shin 0.78; photo 0.99, 0.98; render now 0.94, 0.88.
    Values in the skeleton itself come out higher than by eye; only the by-eye numbers compare.
    Shorter torso and longer legs: `torso-scale-vert-decr` 0.5, `upperlegs-height-incr` 1.0,
    `lowerlegs-height-incr` 0.7. This changes all poses.
    **Thigh taper** (`ThighTaper`): extra fullness that is greatest at the hip joint and falls in a straight
    line to nothing at the knee (0.04); the round-14 thickening (`HipFull`) is off. Checked in numbers: the
    thigh's thickness in slices from hip to knee was a tube without correction (15.0 to 12.2 cm), even with
    a drop at the end with `HipFull` (19.x, then 16.6, 14.3), and now falls about 1 cm per slice (20.7 to
    12.9). Tried and dropped: thinning the lower thigh (a notch above every straight knee, folded skin on a
    bent one) and a fullness that ended at two thirds (Linyeir: two widths, not a taper). 0.06 bulges at
    the front of the standing thigh.
    **Squat pose** (14 November): the knee was folded to about 40 degrees, with the shin lying flat and
    tucked under the thigh; photo and illustration show 65 to 70 (by eye, the same three points on each:
    hip, knee, ankle). Hips moved back and up (`(-0.195, 0.328)`), thigh about level: now about 70.
    Linyeir: the pose looks much better. The references and comparison pictures are kept in
    `sources/squat-refs/` of the worktree (git-ignored, third-party art, never commit).
    **Hip, knee and back of the squat** (14 November, each step shown before and after):
    the thigh's fullness now carries on above the hip joint over the glute and the side of the hip (back and
    side only, a quarter of a thigh length up) and the front of the thigh gets half. Before, it ended at the
    top of the thigh, so the thigh stood out from the hip as a part of its own with the glute a small cap.
    Reaching further up the back put a hump behind the waistband in the plank. The far leg is turned out
    like the near one (turned out less, its knee stuck out in front and made the knee blunt). Pelvis and
    back: tipping the pelvis further forward (35 and less) made the rear a flat shelf; pelvis 50 with a more
    upright back (52 to 58) gives a slanting waistband, a hollow at the waist and a rear that rounds up.
    Tried and dropped: smoothing the knee after posing (no visible change). Left: a faint crease where the
    thigh meets the shin at the bent knee.
    Note: scratch files in /tmp do not survive between sessions (Blender profile, reference crops, helper
    scripts were lost once). Re-run setup.sh, and ask Linyeir for the squat illustration and photo again.

18. Round 18 (22 December): **arm length and floor contact.** Measured: shoulder to wrist was 0.25 of her height,
    where about 0.32 is typical, and since the longer legs of round 17 the hands hung in the air (fold 17 cm,
    plank 6 cm, downward dog 19 cm, its feet 5 cm). The pose tables were scaled with the legs, hands included, and
    a limb that could not reach was stretched towards its spot without a word. Now: upper arm 1.28 and forearm 1.22
    times as long, hands placed from the shoulder, and a report when something misses the floor. Fold, plank and
    downward dog have new positions: fingertips on the floor in the fold (torso angles as accepted), the torso in
    the dog 10 degrees steeper so that the legs stay steep. In the squat the arms are raised, because the longer
    upper arm sank into the thigh. In the lunge the back foot rests 9 cm closer, where the leg really reaches.
    Tested on the saved character (`sources/figure-blend/`), not yet on one freshly built with MPFB, which was
    not installed. Linyeir's verdict is open.

    Linyeir accepted stand, forward fold, plank and downward dog of this round. Their stills are in
    `design/figure/accepted/` and `compare.sh --baseline` compares with them.

19. Round 19 (22 December): **hip volume that depends on the bend** (`_bend_volume`, `_bent`, `GLUTE_BEND`). 5 cm of
    volume low on the bottom that is there in a deep squat and gone when she stands. It needs hip and knee to
    bend: the downward dog bends the hip 111 degrees, almost as much as the squat with 123, but with straight
    knees. Place and amount are Linyeir's trial 3 of 14 November, with a softer fade towards the waistband. The
    four accepted poses are pixel for pixel the same. Taken out again: the fullness of the thigh taper above the
    hip joint and the turned-out far leg described under round 17 ("Hip, knee and back"), which Linyeir had
    rejected on 14 November. The more upright back stayed, she had approved it. Linyeir did not accept
    this squat: the bottom stuck out behind a hollow back.

20. Round 20 (23 December): **one line from shoulder blade to thigh**, after Linyeir's drawing over the
    illustration: an almost straight back with a slight bend at the waist, one round curve, then straight forward
    under the thigh. This replaces the hollow lower back asked for on 13 November. Squat only: hips 5 cm higher, so
    that they sit slightly above the knees; pelvis 68 instead of 50; and the bend-dependent volume now also fills
    hip and waist (`HIP_BEND`). Measured against the illustration with the hip joints on each other, the back line
    is off by 1.4 cm on average (root mean square), before 3.8 cm. Linyeir: starts to look
    good now.

21. Round 21 (23 December): **shorter thigh, longer upper body**, Linyeir's idea from the squat laid over the
    illustration at the same height: the lower legs fitted, the bottom reached 14.6 % of a thigh length too far back.
    `THIGH_LENGTH` 0.90 and `TORSO_LENGTH` 1.10 scale the bones like `ARM_LENGTH` does (`_set_lengths`); shins, feet, arms,
    head and her total height stay. The bottom is now within 1 %. She saw this as a trial and asked to build it in.
    It changes every pose. Re-posed for it: squat hips, plank and downward dog (upper body a little flatter, so that
    the arms stay straight) and the **forward fold**: a longer upper body brings the shoulders closer to the floor,
    so straight arms only fit with the hands flatter and a little further forward. Tried and rejected by Linyeir:
    arms bent back with the hands beside the feet, as in the reference. The arms hang straight down.
    **Wrist** (`WristFull`, `WRIST_FULL` 0.005): Linyeir saw that the wrist is too thin in the plank. The arms had been made
    longer but not thicker, and bending the wrist squeezed it further, to 3.6 cm. Now thicker towards the wrist in all poses.
    Linyeir accepted all of them, squat included, on 23 December;
    they are in `design/figure/accepted/`.

22. Round 22 (23 December): **shading, outfit and hair**, three trials with Linyeir's corrections in between, poses
    unchanged. First trial: right direction, but the shading stayed bright for long and then dropped, the bands sat too
    low (leggings across the bottom, the top's band around the breasts), and the chest was pointed. Second: even
    shading, bands at the waist and on the ribs, round chest; the bands overcorrected, the chest too flat, the hair "a
    geometric blob". Third: bands 1 cm back, chest 1.5 cm fuller, hair combed back with strands, a twisted bun, a hair
    tie and loose strands. She approved that one and asked to build it in.
    The palettes rose and sky have matching colours, chosen by eye. Linyeir has not seen them.
    Fixed on the way: a character built from scratch would have had its bun 5 cm too low, because the upper body was made
    longer before the bun was placed.

## Open problems

- **State (23 December), round 22:** look approved; stand, forward fold, plank, downward dog and squat are accepted
  (`design/figure/accepted/`). The high lunge has not been worked on with Linyeir yet.
- All of this ran on the saved character (`character.blend`). One built from scratch with MPFB is untested, MPFB is
  not installed.
- Small flaws left: the strap over the shoulder is slightly wavy in squat and plank, the leggings have no creases at the
  knee, and the loose strands keep their shape when she hangs head down.
- Still different from the illustration in the squat: the head is more upright and further back, the fists higher.
- **Way of working from here, agreed with Linyeir:** one pose at a time. First a visual analysis only (the
  render next to a reference photo, what looks wrong in plain words, her problem first), and only once the
  look to change is clearly defined, the technical options.
- **Squat, agreed visual definition (13 November)**, against a stock squat illustration from the side
  (panel B, deep squat with fists at the chest; Linyeir has it, not in the repo):
  1. The thigh tapers: wide at the hip, narrow at the knee (now a tube of even thickness).
  2. The glute is a mass of its own, with a visible fold where it meets the back of the thigh (now rear and
     thigh are one round balloon).
  3. (Replaced on 23 December, see round 20: one almost straight line down the back, then one round curve.)
  4. Waist curve: a slightly bigger chest so one sees where the stomach starts, a narrow waist, hips that
     widen.
  5. The leggings start lower, at the hip.
  6. A smaller, sharper knee.
  7. Pose: deeper, leaning further forward, shins tilted forward, and the arms as in the illustration
     (fists in front of the chest).
  Points 4 and 5 change all poses: show the four accepted ones before and after.
  Squat renders for her from now on: camera 10 degrees from above, figure turned -5 degrees (a little of
  her back towards the viewer).
- Hair on the head, bun and proportions are accepted.
- Feet read small and blunt at the ankle, hands on the floor are flat paddles (both from the last reviewer).
- The forward fold is readable but looser than the reference's tight fold, with the legs leaning.
- The face has no lips or nose detail, on purpose so far.
- Reviewers contradict each other on details and tend to over-literal fixes (see round 8 and 10). Treat their
  notes as a list of things to look at, not as instructions.

## Working method that helped

Linyeir's idea: give a smaller model, as a sub-agent with no knowledge of the pipeline, only the stock
reference sheets and the rendered poses, and ask for defects per pose, the gap to the reference, anything
uncanny, and its top five changes. It is reliable for defects, less so for taste. Linyeir stays the judge of
the look. Render several very different poses each round, a single pose hides most problems.

The stock images in `sources/yoga-poses/` are third-party. Look at them, never trace or commit them.

## Still to do

Linyeir's verdict on the first animations, then a comparison of two ways to ship them: a flip book of WebP frames tinted
by the app, or one animated WebP per clip and palette. After that the player in the app and the remaining poses, about
45 in all.
