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
    "high_lunge": ({
        "pelvis": 90, "spine_01": 92, "spine_02": 92, "spine_03": 90, "neck_01": 80, "head": 88,
        "foot_r": -52, "ball_r": -14,
        "clavicle_l": (70, 1.0), "upperarm_l": (103, 0.0), "lowerarm_l": (100, -0.10), "hand_l": (97, -0.10),
        "clavicle_r": (70, -1.0), "upperarm_r": (103, 0.0), "lowerarm_r": (100, 0.10), "hand_r": (97, 0.10),
    }, (0.03, 0.52), {"foot_l": (0.36, 0.0), "foot_r": (-0.52, 0.0)}),
    # Chair pose: the torso hinges forward from the hips as one line, the hips sit back behind the heels
    "squat": ({
        "pelvis": 58, "spine_01": 60, "spine_02": 60, "spine_03": 60, "neck_01": 72, "head": 88,
        **BOTH(upperarm=8, lowerarm=12, hand=12),
    }, (-0.27, 0.60), {"foot_l": (0.0, 0.0), "foot_r": (0.0, 0.0)}),
    # Full fold: belly towards the thighs, head hanging by the shins, hands on the floor by the feet
    "forward_fold": ({
        "pelvis": -40, "spine_01": -52, "spine_02": -60, "spine_03": -66, "neck_01": -70, "head": -80,
        **BOTH(hand=-10),
    }, (-0.13, 0.74), {"foot_l": (0.0, 0.0), "foot_r": (0.0, 0.0), "hand_l": (0.34, 0.0), "hand_r": (0.34, 0.0)}),
    "plank": ({
        "pelvis": 14, "spine_01": 14, "spine_02": 14, "spine_03": 14, "neck_01": 12, "head": 8,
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
    plant = plant and {key: (f * k, lift) for key, (f, lift) in plant.items()}
    F.pose(fig, aims, hips, plant)
    front, back, top = F.extent(fig)
    cam.location.y = -(front + back) / 2      # centre her in the picture
    F.render(os.path.join(out, name + ".png"))
    print("WROTE", name, "front %.2f back %.2f top %.2f" % (front, back, top))
