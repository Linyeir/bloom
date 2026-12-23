"""Movements: renders the frames of an exercise, from one pose to another.
    tools/figure/blender.sh --python tools/figure/animate.py -- <out dir> <squat|push_up|forward_fold> [palette]
Writes <out dir>/<movement>/000.png and so on, only the way down, plus order.txt: which frame is shown for how long,
down and back up again. film.sh makes a looping picture and a video from the two.
BLOOM_PART="2/4" renders the second of four shares of the frames, so four runs can work side by side.
BLOOM_RES sets the picture size, BLOOM_FPS the frames per second.
A movement gives a pose for every t from 0 (start) to 1 (deepest point), evenly in time: it eases in and out itself. Where hands and feet stay on the floor they are
pinned there, and a hand or foot that leaves its place is reported and makes the run fail, as in style_check.py.
"""
import json
import math
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import figlib as F  # noqa: E402
from poses import POSES, scaled  # noqa: E402


def between(a, b, t):
    """Between two numbers, or two aims: an angle or (angle, side)."""
    if isinstance(a, tuple) or isinstance(b, tuple):
        a, b = (v if isinstance(v, tuple) else (v, 0.0) for v in (a, b))
        return tuple(between(p, q, t) for p, q in zip(a, b))
    return a + (b - a) * t


def ease(t):
    t = max(0.0, min(1.0, t))
    return t * t * t * (t * (6 * t - 15) + 10)


def joint(fig, name):
    """(forward, up) of a joint as she is posed now."""
    p = fig.rig.matrix_world @ (fig.rig.pose.bones[name].tail if name == "pelvis" else fig.rig.pose.bones[name].head)
    return -p.y, p.z


def swing(centre, a, b):
    """A way from a to b on an arc around centre, as the hips take over the ankles when the legs stay straight."""
    (ra, wa), (rb, wb) = ((math.hypot(p[0] - centre[0], p[1] - centre[1]), math.atan2(p[1] - centre[1], p[0] - centre[0])) for p in (a, b))

    def at(t):
        r, w = between(ra, rb, t), between(wa, wb, t)
        return centre[0] + r * math.cos(w), centre[1] + r * math.sin(w)
    return at


def standing(fig, foot):
    """Where the hips are when she stands upright with her ankles `foot` metres in front of the middle: as in the plain
    standing pose, moved there. The legs are all but straight; fully straight, the knee would snap at the first movement."""
    F.pose(fig, *POSES["stand"])
    (hx, hz), (jx, jz), (ax, az) = (joint(fig, n) for n in ("pelvis", "thigh0_l", "foot_l"))
    leg = 0.9985 * (fig.full["thigh"] + fig.length["calf"])      # counts from the hip joint, hips from between the two
    print("STANDING leg %.4f, in the standing pose %.4f" % (leg, math.hypot(jx - ax, jz - az)))
    return foot + hx - ax, az + math.sqrt(leg ** 2 - (jx - ax) ** 2) + hz - jz


UPRIGHT = {n: 90 for n in ("pelvis", "spine_01", "spine_02", "spine_03", "spine_04", "neck_01", "head")}


def squat(fig):
    """Hips back and down, the fists come up in front of the chest."""
    low, low_hips, feet = POSES["squat"]
    low_hips, feet = scaled(fig, low_hips, feet)
    high = {**UPRIGHT, **POSES["stand"][0], "fist_l": 0.12, "fist_r": 0.12}
    # Standing on the squat's feet, which are not side by side: over the middle of the two
    middle = (feet["foot_l"][0] + feet["foot_r"][0]) / 2
    high_hips = standing(fig, middle)

    def state(t):
        t = ease(t)
        aims = {n: between(high[n], low[n], t) for n in low}
        # the hips lead backwards, so the knees do not shoot forward first
        return aims, (between(high_hips[0], low_hips[0], math.sin(t * math.pi / 2)), between(high_hips[1], low_hips[1], t)), feet
    return state


def push_up(fig):
    """The body as one straight line, turning around the toes. Elbows go back along the body.
    Not quite the plank's hands: those rest in front of the shoulders, and going down from there laid the forearms on
    the floor. Here they rest a little behind the shoulders, so that they are beside the chest at the bottom."""
    aims, hips, plant = POSES["plank"]
    F.pose(fig, aims, *scaled(fig, hips, plant))
    ankle, hip, shoulder = joint(fig, "foot_l"), joint(fig, "pelvis"), joint(fig, "upperarm0_l")
    reach, lean = math.hypot(hip[0] - ankle[0], hip[1] - ankle[1]), math.degrees(math.atan2(hip[1] - ankle[1], hip[0] - ankle[0]))
    plant = {k: (joint(fig, k)[0] if k.startswith("foot") else shoulder[0] - 0.05, 0.0) for k in plant}
    low = {**aims, "pelvis": 10, "spine_01": 7, "spine_02": 6, "spine_03": 6, "neck_01": 6, "head": 8}

    def state(t):
        t = ease(t)
        a = math.radians(between(lean, 7.5, t))
        return ({n: between(aims[n], low[n], t) for n in aims},
                (ankle[0] + reach * math.cos(a), ankle[1] + reach * math.sin(a)), plant)
    state.pinned = True
    return state


def forward_fold(fig):
    """Rolling down: the head first, then the spine from top to bottom, the pelvis last. Legs straight, arms hanging."""
    low, low_hips, plant = POSES["forward_fold"]
    low_hips, plant = scaled(fig, low_hips, plant)
    feet = {k: v for k, v in plant.items() if k.startswith("foot")}
    F.pose(fig, low, low_hips, plant)
    spot = joint(fig, "foot_l")
    low_hips = joint(fig, "pelvis")
    # The arms are not solved for a spot on the floor on the way, they hang. Their end is where the finished fold has them
    low = dict(low)
    for s in ("_l", "_r"):
        for upper, lower in (("upperarm", "lowerarm"), ("lowerarm", "hand")):
            p, q = (fig.rig.matrix_world @ fig.rig.pose.bones[b + s].head for b in (upper, lower))
            d = q - p
            flat = math.hypot(d.y, d.z)
            low[upper + s] = (math.degrees(math.atan2(d.z, -d.y)), d.x / flat)
    hips = swing(spot, standing(fig, spot[0]), low_hips)
    high = {**UPRIGHT, **POSES["stand"][0]}
    order = ["head", "neck_01", "spine_04", "spine_03", "spine_02", "spine_01", "pelvis"]

    def state(t):
        aims = {}
        for n in low:
            part = ease(t)
            if n in order:                                       # each one starts a little after the one above it
                late = 0.25 * order.index(n) / (len(order) - 1)
                part = ease(t * 1.25 - late)
            elif n.startswith("hand"):                           # the hands lie down only when they reach the floor
                part = ease((t - 0.45) / 0.55)
            aims[n] = between(high[n], low[n], part)
        return aims, hips(ease(t)), feet
    return state


# movement: (the function, seconds at the start, down, at the deepest point; the way up takes as long as the way down)
MOVEMENTS = {"squat": (squat, 0.5, 1.7, 0.35), "push_up": (push_up, 0.3, 1.5, 0.2), "forward_fold": (forward_fold, 0.8, 3.2, 1.2)}

if __name__ == "__main__":
    args = sys.argv[sys.argv.index("--") + 1:]
    name, palette = args[1], args[2] if len(args) > 2 else "lavender"
    out = os.path.join(os.path.abspath(args[0]), name)
    fps = float(os.environ.get("BLOOM_FPS", "24"))
    part, parts = (int(v) for v in os.environ.get("BLOOM_PART", "1/1").split("/"))
    make, wait, down, stay = MOVEMENTS[name]
    os.makedirs(out, exist_ok=True)
    F.reset()
    fig = F.build_character(palette)
    cam = F.setup_render(size=(int(os.environ.get("BLOOM_RES", "720")),) * 2)
    state = make(fig)
    count = round(down * fps)
    reach = []
    for t in (0.0, 0.5, 1.0):                                    # one camera for all frames, she stays in the picture
        F.pose(fig, *state(t), pinned=getattr(state, "pinned", False))
        reach += F.extent(fig)[:2]
    cam.location.y = -(max(reach) + min(reach)) / 2
    missed = []
    for i in range(part - 1, count + 1, parts):
        aims, hips, plant = state(i / count)
        gaps = F.pose(fig, aims, hips, plant, pinned=getattr(state, "pinned", False))
        missed += ["frame %d %s" % (i, limb) for limb in gaps]
        under = F.lowest(fig)
        if under < -F.FLOOR_TOLERANCE:
            missed.append("frame %d %.1f cm in the floor" % (i, -under * 100))
        F.render(os.path.join(out, "%03d.png" % i))
        joints = {n: [round(v, 4) for v in joint(fig, n)] for n in
                  ("pelvis", "calf_l", "foot_l", "ball_l", "foot_r", "ball_r", "upperarm0_l", "lowerarm_l", "hand_l", "middle_01_l", "head")}
        print("FRAME", json.dumps({"i": i, "lowest": round(under, 4), **joints}))
    if part == 1:
        way = list(range(count + 1))
        shown = [(0, wait)] + [(i, 1 / fps) for i in way[1:-1]] + [(count, stay)] + [(i, 1 / fps) for i in way[-2:0:-1]]
        with open(os.path.join(out, "order.txt"), "w") as f:
            f.write("ffconcat version 1.0\n")
            for i, seconds in shown:
                f.write("file %03d.png\nduration %.5f\n" % (i, seconds))
    if missed:
        print("NOT ON THE FLOOR:", ", ".join(missed))
        sys.exit(1)
