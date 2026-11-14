# Figure pipeline (work in progress)

Draws the exercise figure for Bloom: one 3D character is posed in Blender and rendered as a flat 2D
illustration. The app would later only play the rendered frames.

**Status on 13 November 2026: the look is not approved yet.** Round 16 renders six test poses from one
character and waits for Linyeir's verdict on all six. Round 6 was rejected by Linyeir (hairstyle not close to adequate, body proportions make no sense).
Rounds 7 to 10 changed the skeleton, the hair, the proportions and the posture in answer to that. She
accepted the hair on the head in round 9. In round 10 she accepted the bun and the proportions. Round 11 fixes the squat
and the forward fold and is waiting for her verdict. Nothing is animated, and nothing is in the app, which still shows the breathing circle.

## Run it

```bash
tools/figure/setup.sh                                                    # once: installs MPFB into the pipeline's own Blender profile
tools/figure/blender.sh --python tools/figure/style_check.py -- <out dir> [palette] [pose ...]
```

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
- **Outfit, hair and face are painted, not modelled.** `_paint_fields` stores smooth fields on the vertices in
  the rest pose (capri leggings, top, trim, hair, eyelid and brow), and the material thresholds them. That
  gives clean edges that follow the body in every pose. The hair is an outline drawn in her side view
  (`outline` in `_paint_fields`): everything on the head inside it is hair and is pushed outwards by a Displace
  modifier, with a notch around the ear, plus one ellipsoid as the bun.
- **Shading** is shadeless: mostly one diagonal gradient across the picture, plus a little form shading. The
  far-side limbs are darker. No outlines, no lights. Rendered with Cycles on the CPU, orthographic, from the
  side, transparent background.
- **Posing** (`pose`): limbs are pointed along angles in her side view (0 forward, 90 up). For pelvis, spine,
  neck and head, 90 means her natural posture and the angle is a lean from there. Feet and hands listed under
  `plant` are solved from where they should rest and set down on the ground one by one.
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
    Note: scratch files in /tmp do not survive between sessions (Blender profile, reference crops, helper
    scripts were lost once). Re-run setup.sh, and ask Linyeir for the squat illustration and photo again.

## Open problems

- **Accepted for now (13 November), as rendered in round 15:** stand, forward fold, plank, downward dog. They
  are the baseline: any change that alters them is shown to Linyeir before and after, side by side.
- **Squat, 14 November:** proportions, taper (0.04) and pose are fine for Linyeir. Agreed and still open:
  the widest part must be the glute, not the thigh below it; the top line of the thigh must run smoothly
  into the hip (the thigh reads as a separate part); the thigh ends at the knee like a sausage. Then the
  hollow lower back and the glute fold. The taper left a slight bulge at the front of the standing thigh
  below the waistband. High lunge after that. Round 16 was dropped.
- **Plank and downward dog no longer fit the longer legs and shorter torso** (bent arms, head near the
  floor in the dog); the forward fold's hands float. Their pose tables need re-tuning for the new body.
- Round 17 changes the body for all poses (chest, waist, leggings, leg and torso length): the four accepted poses
  need her look before and after.
- **Way of working from here, agreed with Linyeir:** one pose at a time. First a visual analysis only (the
  render next to a reference photo, what looks wrong in plain words, her problem first), and only once the
  look to change is clearly defined, the technical options.
- **Squat, agreed visual definition (13 November)**, against a stock squat illustration from the side
  (panel B, deep squat with fists at the chest; Linyeir has it, not in the repo):
  1. The thigh tapers: wide at the hip, narrow at the knee (now a tube of even thickness).
  2. The glute is a mass of its own, with a visible fold where it meets the back of the thigh (now rear and
     thigh are one round balloon).
  3. The lower back is hollow, so the rear sits higher and further back (now flat or tucked under).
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
- **Hair colour** comes from the app palette (a muted plum) and is duller than the reference's indigo.
- The face has no lips or nose detail, on purpose so far.
- Reviewers contradict each other on details and tend to over-literal fixes (see round 8 and 10). Treat their
  notes as a list of things to look at, not as instructions.

## Working method that helped

Linyeir's idea: give a smaller model, as a sub-agent with no knowledge of the pipeline, only the stock
reference sheets and the rendered poses, and ask for defects per pose, the gap to the reference, anything
uncanny, and its top five changes. It is reliable for defects, less so for taste. Linyeir stays the judge of
the look. Render several very different poses each round, a single pose hides most problems.

The stock images in `sources/yoga-poses/` are third-party. Look at them, never trace or commit them.

## Still to do after the look is approved

Three pilot animations (`stretching_palms`, `push_up`, `jumping_jack`), then a comparison of two ways to ship
them: a flip book of WebP frames tinted by the app, or one animated WebP per clip and palette. After that the
player in the app and the remaining poses, about 45 in all.
