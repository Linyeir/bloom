# Figure pipeline (work in progress)

Draws the exercise figure for Bloom: one 3D character is posed in Blender and rendered as a flat 2D
illustration. The app would later only play the rendered frames.

**Status on 10 November 2026: the look is not approved.** Six test poses render from one character, but
Linyeir judged round 6 as not good enough: the hairstyle is not close to adequate and the body proportions do
not make sense. Nothing is animated, and nothing is in the app, which still shows the breathing circle.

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
  `SHAPES` at the top set the proportions. The skeleton is MPFB's `game_engine` rig, the simplest one: one
  bone per thigh, shin and foot, one for all toes.
- **Outfit, hair and face are painted, not modelled.** `_paint_fields` stores smooth fields on the vertices in
  the rest pose (leggings, top, trim, hair, eyelid and brow), and the material thresholds them. That gives
  clean edges that follow the body in every pose. The hair is the scalp itself, pushed outwards by a Displace
  modifier, plus one ellipsoid as the bun.
- **Shading** is shadeless: mostly one diagonal gradient across the picture, plus a little form shading. The
  far-side limbs are darker. No outlines, no lights. Rendered with Cycles on the CPU, orthographic, from the
  side, transparent background.
- **Posing** (`pose`): bones are pointed along angles in her side view (0 forward, 90 up). Feet and hands
  listed under `plant` are solved from where they should rest and set down on the ground one by one.
- **Joints:** a Corrective Smooth modifier relaxes the skin after posing. This removed the creased rear and
  the torn toes. Volume-preserving skinning made the rear balloon in a squat and is off
  (`BLOOM_PV=1` turns it on for a test, `BLOOM_RELAX` sets the smoothing factor).

## What was tried, round by round

Stills of rounds 1, 3 and 6 are in `design/figure/pilot/`.

1. First still (high lunge). Anatomy fine, but slim and naturalistic, hair painted flat on the skull.
2. Curvier, bolder gradients, fuller hair, feet planted. The hips overshot and the hair became a helmet.
3. Six poses, hairline with a fringe, hands planted, softer contrast.
4. After a critique by a fresh sub-agent (see below): clean armhole, smaller rear, flatter shading, mitten
   hands, poses corrected.
5. Joint corrections added after Linyeir found detached toes and a deformed rear.
6. Hair pulled back with a low bun after `sources/yoga-poses/set-3.jpg`, squat as a chair pose.

## Open problems

- **Hair.** Still reads as a cap. Painting the scalp and inflating it cannot make a real hairstyle. Next idea:
  model the hair as its own mesh (a shaped volume with a clear outline, parted and swept, bun at the nape),
  judged against set-3.
- **Proportions.** Linyeir: they do not make a lot of sense. Not yet pinned down which ones, so ask her, and
  compare against the stock figure limb by limb (head size, torso length, leg length, hip width).
- **Hips in deep bends.** A squat with level thighs still gives a rear that is too large. Next idea: MPFB's
  `default` rig, which has extra bones for the hip and twist bones in the limbs. It has different bone names
  (`upperleg01.L` and so on), so `pose`, `LIMBS` and the pose tables need adapting.
- Hands on the floor look stiff. The armhole is cut deep when the arm is raised. Feet may be too small.
- Whether MPFB is the right base at all is an open question. If the fuller rig does not fix the hips and the
  proportions, look for another base body.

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
