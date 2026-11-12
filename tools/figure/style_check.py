"""Style check: stills of a few very different poses, to judge the look before anything is animated.
    tools/figure/blender.sh --python tools/figure/style_check.py -- <out dir> [palette] [pose ...]
Writes <out dir>/<pose>.png. Without pose names it renders all of them.
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import figlib as F  # noqa: E402

ARMS_DOWN = {
    "upperarm_l": (-86, 0.10), "lowerarm_l": (-80, 0.06), "hand_l": -80,
    "upperarm_r": (-86, -0.10), "lowerarm_r": (-80, -0.06), "hand_r": -80,
}
BOTH = lambda **kw: {k + s: v for k, v in kw.items() for s in ("_l", "_r")}  # noqa: E731

# name: (aims, hips, plant), see figlib.pose. Hips None keeps the standing height.
POSES = {
    "stand": (ARMS_DOWN, None, None),
    # High lunge: hips well above the front knee, the pelvis tipped forward so the back leg and the lower
    # back make one long line, the chest lifted
    "high_lunge": ({
        "pelvis": 80, "spine_01": 90, "spine_02": 97, "spine_03": 101, "spine_04": 100, "neck_01": 94, "head": 92,
        "foot_r": -52, "ball_r": -14,
        "clavicle_l": (70, 1.0), "upperarm_l": (108, 0.0), "lowerarm_l": (104, -0.10), "hand_l": (100, -0.10),
        "clavicle_r": (70, -1.0), "upperarm_r": (108, 0.0), "lowerarm_r": (104, 0.10), "hand_r": (100, 0.10),
    }, (0.02, 0.535), {"foot_l": (0.41, 0.0), "foot_r": (-0.62, 0.0)}),
    # Deep squat, posed after a photo: thighs level, knees forward over the toes and turned out, so the belly
    # drops between the thighs and the near thigh covers the hip crease. The pelvis tucks under and leans
    # much less than the back, which keeps the rear from forming a shelf below the waist
    "squat": ({
        "pelvis": 78, "spine_01": 72, "spine_02": 64, "spine_03": 57, "spine_04": 56, "neck_01": 74, "head": 92,
        **BOTH(upperarm=14, lowerarm=18, hand=18),
    }, (-0.18, 0.455), {"foot_l": (0.0, 0.0, 30), "foot_r": (0.0, 0.0, 30)}),
    # Forward fold: hips over the heels, the back rounded all the way, head towards the shins, hands by the feet
    "forward_fold": ({
        "pelvis": -4, "spine_01": -26, "spine_02": -50, "spine_03": -70, "spine_04": -78, "neck_01": -76, "head": -70,
        **BOTH(hand=-10),
    }, (-0.10, 0.74), {"foot_l": (0.0, 0.0), "foot_r": (0.0, 0.0), "hand_l": (0.19, 0.0), "hand_r": (0.19, 0.0)}),
    "plank": ({
        "pelvis": 19, "spine_01": 15, "spine_02": 14, "spine_03": 14, "neck_01": 12, "head": 8,
        **BOTH(foot=-66, ball=-22, hand=0),
    }, (0.0, 0.31), {"foot_l": (-0.77, 0.0), "foot_r": (-0.77, 0.0), "hand_l": (0.52, 0.0), "hand_r": (0.52, 0.0)}),
    "downward_dog": ({
        "pelvis": -46, "spine_01": -46, "spine_02": -46, "spine_03": -46, "neck_01": -44, "head": -40,
        **BOTH(hand=0),
    }, (0.0, 0.74), {"foot_l": (-0.42, 0.0), "foot_r": (-0.42, 0.0), "hand_l": (0.92, 0.0), "hand_r": (0.92, 0.0)}),
}

args = sys.argv[sys.argv.index("--") + 1:]
out = os.path.abspath(args[0])
palette = args[1] if len(args) > 1 else "lavender"
names = args[2:] or list(POSES)

F.reset()
fig = F.build_character(palette)
cam = F.setup_render()
# The pose tables were tuned for a leg of 0.602 m between hip bone and ankle. Scale them to her legs
k = (fig.length["thigh"] + fig.length["calf"]) / 0.602
for name in names:
    aims, hips, plant = POSES[name]
    hips = hips and (hips[0] * k, hips[1] * k)
    plant = plant and {key: (v[0] * k,) + tuple(v[1:]) for key, v in plant.items()}
    F.pose(fig, aims, hips, plant)
    front, back, top = F.extent(fig)
    cam.location.y = -(front + back) / 2      # centre her in the picture
    F.render(os.path.join(out, name + ".png"))
    print("WROTE", name, "front %.2f back %.2f top %.2f" % (front, back, top))
