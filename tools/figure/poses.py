"""The exercise poses, used by the stills (style_check.py) and the movements (animate.py)."""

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
    }, (0.02, 0.535), {"foot_l": (0.41, 0.0), "foot_r": (-0.548, 0.0)}),
    # Squat: the hips a little higher than the knees and well behind the heels, so the knee opens to roughly 65-70
    # degrees as in the reference photo and illustration (a tighter fold tucks the shin under the thigh).
    # Fists in front of the chest, the legs turned out
    "squat": ({
        # The pelvis nearly upright under a back that leans: shoulder blade, waist and bottom make one almost straight
        # line and then one round curve, as Linyeir drew it on 23 December. With the pelvis tipped forward (50) the
        # back was hollow, and the bottom stuck out behind it as a part of its own
        "pelvis": 68, "spine_01": 58, "spine_02": 54, "spine_03": 52, "spine_04": 53, "neck_01": 75, "head": 95,
        # the far fist a little lower and further back, so the two fists read as two
        "upperarm_l": (-52, 0.15), "upperarm_r": (-60, -0.15), "lowerarm_l": 62, "lowerarm_r": 52,
        "hand_l": 78, "hand_r": 68, **BOTH(fist=1.0),
        # the far leg turned out less and set back, so seen from above its thigh hides behind the near one
    }, (-0.169, 0.393), {"foot_l": (0.0, 0.0, 25), "foot_r": (-0.052, 0.0, 5)}),
    # Forward fold: hips over the heels, the back rounded all the way, belly on the thighs, the arms hanging straight
    # down and the hands on the floor in front of the feet. Not bent back to the legs: Linyeir does not want that
    "forward_fold": ({
        "pelvis": -10, "spine_01": -32, "spine_02": -52, "spine_03": -66, "spine_04": -72, "neck_01": -76, "head": -70,
        **BOTH(hand=-15),
    }, (-0.065, 0.742), {"foot_l": (-0.015, 0.0), "foot_r": (-0.015, 0.0), "hand_l": (0.15, 0.0), "hand_r": (0.15, 0.0)}),
    "plank": ({
        "pelvis": 21, "spine_01": 17, "spine_02": 16, "spine_03": 16, "neck_01": 13, "head": 9,
        **BOTH(foot=-66, ball=-22, hand=0),
    }, (0.0, 0.355), {"foot_l": (-0.672, 0.0), "foot_r": (-0.672, 0.0), "hand_l": (0.11, 0.0), "hand_r": (0.11, 0.0)}),
    "downward_dog": ({
        "pelvis": -48, "spine_01": -48, "spine_02": -48, "spine_03": -48, "neck_01": -52, "head": -48,
        **BOTH(hand=0),
    }, (0.0, 0.64), {"foot_l": (-0.375, 0.0), "foot_r": (-0.375, 0.0), "hand_l": (0.38, 0.0), "hand_r": (0.38, 0.0)}),
}


def scaled(fig, hips, plant):
    """The pose tables were tuned for a leg of 0.602 m between hip bone and ankle. Scales hips and feet to her legs.
    The hands not: they count from the shoulder, in metres. Scaled with the legs, as they once were, they ended up out
    of reach of arms that had not grown."""
    k = (fig.length["thigh"] + fig.length["calf"]) / 0.602
    hips = hips and (hips[0] * k, hips[1] * k)
    plant = plant and {key: (v[0] * (k if key.startswith("foot") else 1),) + tuple(v[1:]) for key, v in plant.items()}
    return hips, plant
