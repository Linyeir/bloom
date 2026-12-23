"""Bloom figure: builds the character in Blender and renders her as a flat 2D illustration.

The body and skeleton come from MPFB (MakeHuman for Blender, CC0 output). Everything that makes the look is
here: proportions, the outfit painted onto the body, the hair, and shadeless two-tone materials.
The skeleton is MPFB's "default" rig, renamed on arrival to the names used here (see _rename).
Run through tools/figure/blender.sh. Units are metres, she faces -Y, the camera looks along -X, so she faces
left in the picture and her left side (+X, bones ending in _l) is the near side.
"""
import math
import os

import addon_utils
import bpy
import numpy as np
from mathutils import Matrix, Quaternion, Vector

MPFB = "bl_ext.user_default.mpfb"

# Palettes after app/src/main/java/net/linyeir/bloom/ui/theme/Theme.kt: out2 and out3 are t3 and strong, out1 a little lighter
# than t25. The rest belongs to them: the outfit's deepest shadow, its bands (multiplied), its light rim, the hair from deep
# to sheen, the hair tie. Linyeir has only seen lavender, the other two follow it by eye
PALETTES = {
    "lavender": {"out1": "CDBFEF", "out2": "B7A5E3", "out3": "6B579C", "shadow": "54437F", "trim": "BDB0D8", "rim": "E9E1FB",
                 "hair": ("2A2338", "40365A", "5F5186", "8B7BB8"), "hair_shadow": "1E1829", "tie": ("CDBFEF", "9A84D0")},
    "rose": {"out1": "F0C4CB", "out2": "E3A3AE", "out3": "984A5A", "shadow": "7C3A48", "trim": "D8B0B6", "rim": "FBE3E7",
             "hair": ("332227", "54373F", "7F4F5C", "B47C89"), "hair_shadow": "24171B", "tie": ("F0C4CB", "CC7F8D")},
    "sky": {"out1": "C3D9F3", "out2": "A5C3E8", "out3": "47629A", "shadow": "384F7F", "trim": "B0C2DB", "rim": "E2EEFC",
            "hair": ("1E2738", "324059", "4C6388", "7C9AC7"), "hair_shadow": "151C29", "tie": ("C3D9F3", "7B9FD2")},
}
SKIN, SKIN_SHADOW = ("D8937B", "EFB8A0", "FAD6C4"), "C47B68"      # dark, middle, light; where something covers it
LIGHT = 1.5         # how far the light runs from bright to dark across a body part
LEG_RUN = 0.55      # how much darker the leggings get from hip to shin

# Body proportions (MPFB macro sliders, 0..1) and detail shapes on top of them (0..1 each)
MACRO = {
    "gender": 0.0, "age": 0.5, "muscle": 0.5, "weight": 0.50, "proportions": 0.5, "height": 0.45,
    "cupsize": 0.68, "firmness": 0.7, "race": {"asian": 0.33, "caucasian": 0.34, "african": 0.33},
}
SHAPES = {
    # Close to natural adult proportions. Shortening the limbs further, to match the reference's head count,
    # made her read as a different body type instead of as a stylised figure
    # Round 17: shorter torso, longer legs, set by measuring a squat illustration and a squat photo (thigh about
    # 0.9 and shin about 0.88 of the torso, shoulder to hip, in the side view; between the two references)
    "torso/torso-scale-vert-decr": 0.5, "legs/lowerlegs-height-incr": 0.7,
    "legs/upperlegs-height-incr": 1.0,
    # Soft waist, modest hips, a thigh fuller than the shin, a visible calf
    "torso/measure-waist-circ-decr": 0.5, "buttocks/buttocks-volume-decr": 0.3,
    "legs/l-upperleg-fat-incr": 0.5, "legs/r-upperleg-fat-incr": 0.5, "legs/measure-calf-circ-incr": 0.3,
    # Longer, slimmer feet with a finer ankle, as the reference draws them
    "feet/l-foot-scale-depth-incr": 0.6, "feet/r-foot-scale-depth-incr": 0.6, "feet/measure-ankle-circ-decr": 0.4,
    # Short, sturdy neck
    "neck/neck-scale-vert-decr": 0.5, "neck/neck-scale-depth-incr": 0.4, "neck/neck-scale-horiz-incr": 0.4,
}
# Stylisation on the skeleton: a larger head and smaller hands than a real body has
BONE_SCALE = {"head": 1.05, "hand_l": 0.95, "hand_r": 0.95}
# How much longer the arms are than MPFB makes them. Without this, shoulder to wrist is 0.25 of her height, where
# about 0.32 is typical: standing, her fingertips ended just below the hip, and on all fours the hands hung in the air
ARM_LENGTH = {"upperarm": 1.28, "lowerarm": 1.22}
# Thigh and upper body against what MPFB makes with the shapes above. In the squat laid over the illustration at the
# same height, the lower legs fitted, but the bottom reached 15 % of a thigh too far back: the thigh was too long and
# the upper body too short. Her height stays the same
THIGH_LENGTH = 0.90
TORSO_LENGTH = 1.10


# The chest as the sports top holds it, see _shape_chest: centre (to the side, forward, above the third spine bone) and radii
CHEST = (0.078, -0.098, 0.078, 0.088, 0.084, 0.076)
FABRIC = 0.004      # thickness of the outfit in metres
HAIR_VOLUME = 0.034  # how far the hair stands off the head, in metres at head scale 1


def lin(hex_):
    """sRGB hex to the linear RGBA Blender shaders expect."""
    def f(c):
        c = c / 255.0
        return c / 12.92 if c <= 0.04045 else ((c + 0.055) / 1.055) ** 2.4
    return tuple(f(int(hex_[i:i + 2], 16)) for i in (0, 2, 4)) + (1.0,)


def reset():
    addon_utils.enable(MPFB, default_set=True)
    addon_utils.enable("cycles", default_set=True)
    for coll in (bpy.data.objects, bpy.data.meshes, bpy.data.armatures, bpy.data.materials, bpy.data.cameras, bpy.data.curves):
        for item in list(coll):
            coll.remove(item)


# ---------------------------------------------------------------- character

class Figure:
    def __init__(self, body, rig, parts):
        self.body, self.rig, self.parts = body, rig, parts
        bone = rig.data.bones
        self.joint_height = {"foot": bone["foot_l"].head_local.z, "hand": 0.03}
        self.rest_angle = {n: _angle(b.tail_local - b.head_local) for n, b in bone.items()}
        # Limb lengths between joints: thigh is knee to the hip end of its long bone, and so on
        joints = (("thigh", "calf"), ("calf", "foot"), ("upperarm", "lowerarm"), ("lowerarm", "hand"))
        self.length = {a: (bone[b + "_l"].head_local - bone[a + "_l"].head_local).length for a, b in joints}
        # ... and the whole upper segment, from the hip or shoulder joint itself (the short joint bone included)
        self.full = {a: (bone[b + "_l"].head_local - bone[a + "0_l"].head_local).length
                     for a, b in (("thigh", "calf"), ("upperarm", "lowerarm"))}
        for a, k in {**ARM_LENGTH, "thigh": THIGH_LENGTH}.items():   # the bones' own lengths do not include this
            self.length[a] *= k
            if a in self.full:
                self.full[a] *= k
        self.end_verts, self.wrist_verts = {}, {}
        for s in ("l", "r"):
            self.end_verts["foot_" + s] = _weights(body, lambda n, s=s: n in ("foot_" + s, "ball_" + s)) > 0.5
            self.wrist_verts[s] = _weights(body, lambda n, s=s: n.endswith("_" + s) and n.startswith(("lowerarm", "hand", "palm"))) > 0.4
            self.end_verts["hand_" + s] = _weights(body, lambda n, s=s: n.endswith("_" + s) and n.startswith(HAND_KEYS)) > 0.5


# MPFB's bone names and the names used in this file. Each limb segment has two bones there: the long one
# carries the name here, the short one at the joint gets a 0 (thigh0 at the hip, upperarm0 at the shoulder)
# and the far half a 1 (calf1, lowerarm1). "pelvis" is MPFB's root, which carries both legs and the spine.
CENTRE = {"root": "pelvis", "spine05": "pelvis_up", "spine04": "spine_01", "spine03": "spine_02", "spine02": "spine_03",
          "spine01": "spine_04", "neck01": "neck_01", "neck02": "neck_02", "neck03": "neck_03"}
SIDED = {"pelvis": "hipside", "upperleg01": "thigh0", "upperleg02": "thigh", "lowerleg01": "calf", "lowerleg02": "calf1",
         "foot": "foot", "toe1-1": "ball", "shoulder01": "shoulder", "upperarm01": "upperarm0", "upperarm02": "upperarm",
         "lowerarm01": "lowerarm", "lowerarm02": "lowerarm1", "wrist": "hand"}
FINGER = {"1": "thumb", "2": "index", "3": "middle", "4": "ring", "5": "pinky"}
HAND_KEYS = ("hand", "palm", "thumb", "index", "middle", "ring", "pinky")
ARM_KEYS = ("upperarm", "lowerarm") + HAND_KEYS


def _rename(rig):
    """Gives MPFB's bones the names used here. Blender renames the matching vertex groups along with them."""
    for b in list(rig.data.bones):
        base, dot, side = b.name.rpartition(".")
        if not dot:
            b.name = CENTRE.get(b.name, b.name)
            continue
        if base in SIDED:
            base = SIDED[base]
        elif base.startswith("finger"):
            base = FINGER[base[6]] + "_0" + base[8]
        elif base.startswith("metacarpal"):
            base = "palm_0" + base[10]
        b.name = base + "_" + side.lower()


def _set_lengths(rig):
    """Stretches or shortens arms, thighs and upper body along their bones (ARM_LENGTH, THIGH_LENGTH, TORSO_LENGTH).
    The bones attached to them must not inherit that, or hands, shins, neck and shoulders would be stretched too."""
    factor = {name: TORSO_LENGTH for name in ("pelvis_up", "spine_01", "spine_02", "spine_03", "spine_04")}
    for s in ("_l", "_r"):
        factor.update({"upperarm0" + s: ARM_LENGTH["upperarm"], "upperarm" + s: ARM_LENGTH["upperarm"],
                       "lowerarm" + s: ARM_LENGTH["lowerarm"], "lowerarm1" + s: ARM_LENGTH["lowerarm"],
                       "thigh0" + s: THIGH_LENGTH, "thigh" + s: THIGH_LENGTH})
    for name, k in factor.items():
        rig.pose.bones[name].scale = (1.0, k, 1.0)
        for child in rig.data.bones[name].children:
            child.inherit_scale = "NONE"


def _family(rig, name):
    """A bone and everything attached below it, as a set of names."""
    return {name} | {c.name for c in rig.data.bones[name].children_recursive}


def _angle(v):
    return math.degrees(math.atan2(v.z, -v.y))


def build_character(palette="lavender", macro=None, shapes=None):
    import os
    from bl_ext.user_default.mpfb.services.humanservice import HumanService
    from bl_ext.user_default.mpfb.services.targetservice import TargetService
    import bl_ext.user_default.mpfb as mpfb
    m = dict(MACRO)
    m.update(macro or {})
    # MPFB: gender 0 is female
    body = HumanService.create_human(macro_detail_dict=m)
    targets = os.path.join(os.path.dirname(mpfb.__file__), "data", "targets")
    for name, weight in {**SHAPES, **(shapes or {})}.items():
        TargetService.load_target(body, os.path.join(targets, name + ".target.gz"), weight=weight, name=name.split("/")[1])
    HumanService.add_builtin_rig(body, "default_no_toes")
    rig = body.parent
    _rename(rig)
    for name, k in BONE_SCALE.items():
        rig.pose.bones[name].scale = (k, k, k)
    eye = _refine(body)
    _shape_chest(body, rig)
    scale = _paint_fields(body, rig, eye)
    # Hair volume: the scalp swells outwards, most at the crown, nothing at the hairline
    vol = body.modifiers.new("HairVolume", "DISPLACE")
    vol.vertex_group, vol.direction, vol.mid_level, vol.strength = "hairvol", "NORMAL", 0.0, HAIR_VOLUME * scale
    bpy.context.view_layer.objects.active = body
    while body.modifiers[0] != vol:
        bpy.ops.object.modifier_move_up(modifier=vol.name)
    # Deep bends: keep the volume at the joints and relax the skin back towards its rest shape, so hips,
    # knees and toes fold softly instead of collapsing. Head and hands are left alone
    for mod in body.modifiers:
        if mod.type == "ARMATURE":
            mod.use_deform_preserve_volume = os.environ.get("BLOOM_PV", "0") == "1"
    still = _family(rig, "neck_02")
    keep = _weights(body, lambda n: n in still or n.startswith(HAND_KEYS))
    group = body.vertex_groups.new(name="relax")
    for i, w in enumerate(np.clip(1.0 - keep * 1.5, 0.0, 1.0)):
        if w > 0:
            group.add([i], float(w), "REPLACE")
    relax = body.modifiers.new("Relax", "CORRECTIVE_SMOOTH")
    relax.factor, relax.iterations, relax.smooth_type = float(os.environ.get("BLOOM_RELAX", "0.7")), 20, "LENGTH_WEIGHTED"
    relax.rest_source, relax.vertex_group = "ORCO", "relax"
    # Hips: after posing, smooth the outline between waist and mid-thigh. At a deep hip bend plain skinning
    # leaves a sharp notch where belly meets thigh and a ball at the rear; smoothing fills the one and
    # flattens the other, which is what skin and muscle do on a real body
    co = np.array([v.co[:] for v in body.data.vertices])
    hip_z = rig.data.bones["thigh0_l"].head_local.z
    zone = np.clip((1.0 - np.abs(co[:, 2] - (hip_z - 0.13)) / 0.36) * 2.0, 0.0, 1.0)   # waist to knee
    zone = zone * zone * (3 - 2 * zone) * (_weights(body, lambda n: n.startswith(ARM_KEYS)) < 0.3)
    # ... at the front only: smoothing the back as well melted rear and thigh into one balloon and took away
    # the fold under the glute
    jy = rig.data.bones["thigh0_l"].head_local.y
    front = zone * np.clip((jy + 0.03 - co[:, 1]) / 0.06, 0.0, 1.0)
    group = body.vertex_groups.new(name="hipzone")
    for i, w in enumerate(front):
        if w > 0:
            group.add([i], float(w), "REPLACE")
    hips = body.modifiers.new("HipSmooth", "SMOOTH")
    hips.factor, hips.iterations, hips.vertex_group = 0.5, 200, "hipzone"
    # Smoothing also thins what it smooths, so the lost thickness is put back
    # ... on the thighs only. Adding it to the rear as well made the rear overhang the waist
    thigh = _weights(body, lambda n: n.startswith("thigh"))
    group = body.vertex_groups.new(name="thighfull")
    soft = np.clip(thigh, 0.0, 1.0) ** 1.5 if os.environ.get("BLOOM_SOFT") else np.clip(thigh * 1.5 - 0.25, 0.0, 1.0)
    for i, w in enumerate(zone * soft):
        if w > 0:
            group.add([i], float(w), "REPLACE")
    full = body.modifiers.new("HipFull", "DISPLACE")
    full.vertex_group, full.direction, full.mid_level = "thighfull", "NORMAL", 0.0
    full.strength = 0.0   # off: it thickened the thigh evenly and ended in a step; ThighTaper replaces it
    # The thigh tapers from the hip to the knee: extra fullness that is greatest at the hip joint and falls in a
    # straight line to nothing at the knee. (A fullness that ended part-way down read as two widths with a
    # step between them; thinning the lower thigh instead left a notch above every straight knee.)
    taper = np.zeros(len(co))
    for s in ("l", "r"):
        h = np.array(rig.data.bones["thigh0_" + s].head_local)      # hip joint
        t = np.array(rig.data.bones["calf_" + s].head_local)        # knee
        along = (co - h) @ (t - h) / np.dot(t - h, t - h)           # 0 at the hip joint, 1 at the knee
        side = co[:, 0] * (1 if s == "l" else -1) > 0
        on = _weights(body, lambda n, s=s: n in ("thigh_" + s, "thigh0_" + s))
        taper = np.maximum(taper, np.clip(1.0 - along, 0.0, 1.0) * side * np.clip(on, 0, 1))
    group = body.vertex_groups.new(name="thighTaper")
    for i, w in enumerate(taper):
        if w > 0:
            group.add([i], float(w), "REPLACE")
    tp = body.modifiers.new("ThighTaper", "DISPLACE")
    tp.vertex_group, tp.direction, tp.mid_level = "thighTaper", "NORMAL", 0.0
    tp.strength = 0.04
    _bend_volume(body, rig)
    _wrist_volume(body, rig)
    _fabric(body)
    sub = body.modifiers.new("Smooth", "SUBSURF")
    sub.levels = sub.render_levels = 1
    sub.show_viewport = False  # keeps the vertex order when the posed mesh is measured
    for p in body.data.polygons:
        p.use_smooth = True
    body.data.materials.clear()
    body.data.materials.append(_body_material(palette))
    parts = _hair(body, rig, palette, scale)
    _set_lengths(rig)               # after the bun, which is placed on the resting head
    b = rig.data.bones
    sh, hip, top = b["upperarm0_l"].head_local.z, b["thigh0_l"].head_local.z, max(v.co.z for v in body.data.vertices)
    arm = sum((b[n].tail_local - b[n].head_local).length for n in ("upperarm0_l", "upperarm_l", "lowerarm_l", "lowerarm1_l"))
    chin = min(v.co.z for v in body.data.vertices if v.co.z > b["head"].head_local.z - 0.03 and v.co.y < -0.08)
    print("PROPORTIONS height %.2f  heads %.1f  torso:leg %.2f  arm %.2f" % (top, top / ((top - chin) * BONE_SCALE["head"]), (sh - hip) / hip, arm))
    return Figure(body, rig, parts)


def _bend_volume(body, rig):
    """The volume low on her bottom that only shows when hip and knee bend together, as in a squat: one Displace
    modifier per side, off here and set by pose (see _bent). It is centred a little below the hip joint, on the
    back, where the glute is pushed out and down. Place and amount are Linyeir's trial 3 of 14 November. It fades out
    further up than there (0.15 instead of 0.09), because the short fade left a corner below the waistband."""
    co = np.array([v.co[:] for v in body.data.vertices])
    back = np.clip(np.array([v.normal[1] for v in body.data.vertices]), 0.0, 1.0)
    for s, sign in (("l", 1.0), ("r", -1.0)):
        d = co[:, 2] - (rig.data.bones["thigh0_" + s].head_local.z - 0.045)
        fade = 0.5 * (1 + np.cos(np.pi * np.clip(np.where(d > 0, d / 0.15, -d / 0.13), 0.0, 1.0)))
        # ... and hip and waist above it, so that back and bottom are one line and not two parts. It runs out slowly
        # upwards: a short fade (0.075) left a ledge at the waistband
        centre, up, down, share = HIP_BEND
        d = co[:, 2] - (rig.data.bones["thigh0_" + s].head_local.z + centre)
        fade = fade + share * 0.5 * (1 + np.cos(np.pi * np.clip(np.where(d > 0, d / up, -d / down), 0.0, 1.0)))
        side = np.clip(co[:, 0] * sign / 0.025, 0.0, 1.0)      # her own side, soft at the middle
        side = side * (_weights(body, lambda n: n.startswith(ARM_KEYS)) < 0.3)
        group = body.vertex_groups.new(name="glutebend_" + s)
        for i, w in enumerate(np.clip(back * fade * side, 0.0, 1.0)):
            if w > 0:
                group.add([i], float(w), "REPLACE")
        mod = body.modifiers.new("GluteBend_" + s, "DISPLACE")
        mod.vertex_group, mod.direction, mod.mid_level, mod.strength = group.name, "NORMAL", 0.0, 0.0


def _wrist_volume(body, rig):
    """Thickness for the lower forearm and wrist. The arms were made longer (ARM_LENGTH) but not thicker, and a bent
    wrist squeezes the skin further: in the plank it was 3.6 cm across. Greatest just above the wrist, running
    out towards the elbow and into the hand."""
    co = np.array([v.co[:] for v in body.data.vertices])
    weight = np.zeros(len(co))
    for s in ("l", "r"):
        e = np.array(rig.data.bones["lowerarm_" + s].head_local)
        h = np.array(rig.data.bones["hand_" + s].head_local)
        along = (co - e) @ (h - e) / np.dot(h - e, h - e)           # 0 at the elbow, 1 at the wrist
        d = along - 0.95
        fade = 0.5 * (1 + np.cos(np.pi * np.clip(np.where(d > 0, d / 0.22, -d / 0.65), 0.0, 1.0)))
        on = _weights(body, lambda n, s=s: n.endswith("_" + s) and n.startswith(("lowerarm",) + HAND_KEYS))
        weight = np.maximum(weight, fade * np.clip(on, 0.0, 1.0))
    group = body.vertex_groups.new(name="wristfull")
    for i, w in enumerate(weight):
        if w > 0:
            group.add([i], float(w), "REPLACE")
    mod = body.modifiers.new("WristFull", "DISPLACE")
    mod.vertex_group, mod.direction, mod.mid_level, mod.strength = "wristfull", "NORMAL", 0.0, WRIST_FULL


def _refine(body):
    """Bakes the proportions, drops MPFB's helper geometry and subdivides once, so painted edges and joints
    get finer. Returns the centre of the left eye, which is taken from a helper."""
    import bmesh
    bpy.context.view_layer.objects.active = body
    for o in bpy.context.selected_objects:
        o.select_set(False)
    body.select_set(True)
    if body.data.shape_keys:
        bpy.ops.object.shape_key_remove(all=True, apply_mix=True)
    co = np.array([v.co[:] for v in body.data.vertices])
    gi = body.vertex_groups["joint-l-eye"].index
    eye = co[[v.index for v in body.data.vertices if any(g.group == gi for g in v.groups)]].mean(0)
    keep = body.vertex_groups["body"].index
    bm = bmesh.new()
    bm.from_mesh(body.data)
    layer = bm.verts.layers.deform.active
    bmesh.ops.delete(bm, geom=[v for v in bm.verts if keep not in v[layer]], context="VERTS")
    bm.to_mesh(body.data)
    bm.free()
    for mod in list(body.modifiers):
        if mod.type == "MASK":
            body.modifiers.remove(mod)
    sub = body.modifiers.new("Refine", "SUBSURF")
    sub.levels = 1
    while body.modifiers[0] != sub:
        bpy.ops.object.modifier_move_up(modifier=sub.name)
    bpy.ops.object.modifier_apply(modifier=sub.name)
    return eye


def _weights(body, pick):
    """Per vertex: summed weight of all vertex groups whose name passes pick."""
    idx = {g.index for g in body.vertex_groups if pick(g.name)}
    out = np.zeros(len(body.data.vertices))
    for v in body.data.vertices:
        out[v.index] = sum(g.weight for g in v.groups if g.group in idx)
    return out


def _inside(px, py, poly):
    """Signed distance to a polygon, positive inside. px, py are arrays, poly a list of corners."""
    dist = np.full(px.shape, np.inf)
    inside = np.zeros(px.shape, dtype=bool)
    for (ax, ay), (bx, by) in zip(poly, poly[1:] + poly[:1]):
        ex, ey = bx - ax, by - ay
        t = np.clip(((px - ax) * ex + (py - ay) * ey) / (ex * ex + ey * ey), 0.0, 1.0)
        dist = np.minimum(dist, np.hypot(px - (ax + t * ex), py - (ay + t * ey)))
        cross = ((ay > py) != (by > py)) & (px < (bx - ax) * (py - ay) / (by - ay + 1e-12) + ax)
        inside ^= cross
    return np.where(inside, dist, -dist)


def _behind(y, z, p, q):
    """Signed distance to the line p-q in the side view, positive on the back and top side of the head."""
    d = np.array([q[0] - p[0], q[1] - p[1]])
    n = np.array([-d[1], d[0]]) / np.hypot(*d)
    if n[0] < 0:
        n = -n
    return (y - p[0]) * n[0] + (z - p[1]) * n[1]


def _smoothstep(v, start, end):
    t = np.clip((v - start) / (end - start), 0.0, 1.0)
    return t * t * (3 - 2 * t)


def _neighbour_mean(body):
    """A function that gives, per vertex, the mean of a value (or point) over the vertices it shares an edge with."""
    edges = np.array([e.vertices[:] for e in body.data.edges])
    count = np.bincount(edges.ravel(), minlength=len(body.data.vertices))

    def mean(values):
        total = np.zeros_like(values)
        np.add.at(total, edges[:, 0], values[edges[:, 1]])
        np.add.at(total, edges[:, 1], values[edges[:, 0]])
        return total / (count if values.ndim == 1 else count[:, None])
    return mean


def _store(body, name, values):
    a = body.data.attributes.get(name) or body.data.attributes.new(name, "FLOAT", "POINT")
    a.data.foreach_set("value", np.asarray(values, dtype=np.float32))


def _group(body, name, weights):
    """A vertex group with these weights (one per vertex, zeros left out)."""
    group = body.vertex_groups.new(name=name)
    for i in np.flatnonzero(weights > 0):
        group.add([int(i)], float(weights[i]), "REPLACE")
    return group


def _shape_chest(body, rig):
    """Rounds the chest as a sports top does: the front of each side is drawn onto an ellipsoid (CHEST) and smoothed
    into its surroundings. Runs before the outfit is painted, on the resting body."""
    co = np.array([v.co[:] for v in body.data.vertices])
    arm = _weights(body, lambda n: n.startswith(ARM_KEYS))
    height = rig.data.bones["spine_03"].head_local.z
    radii = np.array(CHEST[3:])
    new, moved = co.copy(), np.zeros(len(co))
    for sign in (1, -1):
        centre = np.array([CHEST[0] * sign, CHEST[1], height + CHEST[2]])
        p = (co - centre) / radii
        n = np.maximum(np.linalg.norm(p, axis=1), 1e-6)
        on = (co[:, 0] * sign >= 0) & (n > 0.5) & (n < 1.7) & (arm < 0.3) & (co[:, 1] < -0.03)
        weight = np.where(on, _smoothstep(-p[:, 1] / n, 0.10, 0.50) * _smoothstep(-n, -1.6, -1.25), 0.0)
        new += ((centre + p / n[:, None] * radii) - co) * weight[:, None]
        moved = np.maximum(moved, weight)
    mean, soft = _neighbour_mean(body), np.clip(moved * 1.5, 0.0, 1.0)[:, None]
    for _ in range(40):
        new += (mean(new) - new) * 0.5 * soft
    body.data.vertices.foreach_set("co", new.astype(np.float32).ravel())
    body.data.update()


def _rounded(corners, times=2):
    """Cuts the corners of a closed outline, which leaves a soft curve."""
    for _ in range(times):
        cut = []
        for (ax, ay), (bx, by) in zip(corners, corners[1:] + corners[:1]):
            cut += [(0.75 * ax + 0.25 * bx, 0.75 * ay + 0.25 * by), (0.25 * ax + 0.75 * bx, 0.25 * ay + 0.75 * by)]
        corners = cut
    return corners


def _paint_fields(body, rig, eye):
    """Stores smooth fields on the vertices, taken in the rest pose. The material thresholds them, which gives
    clean edges for outfit, hair and eyelids that follow the body in any pose. Returns the head's scale."""
    co = np.array([v.co[:] for v in body.data.vertices])
    x, y, z = co[:, 0], co[:, 1], co[:, 2]
    bone = {b.name: b for b in rig.data.bones}
    arm = _weights(body, lambda n: n.startswith(ARM_KEYS))
    far = _weights(body, lambda n: n.endswith("_r"))
    # Legs: a crisp line between near and far leg instead of a soft fade across the crotch
    crotch = bone["thigh0_l"].head_local.z - 0.06
    legs_far = np.clip(0.5 - x / 0.012, 0.0, 1.0) * np.clip((crotch + 0.03 - z) / 0.03, 0.0, 1.0)
    far = np.where(z < crotch + 0.03, np.maximum(legs_far, far * np.clip((z - crotch) / 0.03, 0.0, 1.0)), far)
    skull = _family(rig, "head")
    head = _weights(body, lambda n: n in skull)
    ankle = bone["foot_l"].head_local.z
    hip = bone["thigh0_l"].head_local.z
    chest = bone["spine_03"].head_local.z
    neck = bone["neck_01"].head_local.z
    waist = hip + 0.61 * (chest - hip)                  # leggings: up to the waist, clear of the bottom
    under = chest - 0.003                               # lower edge of the top: on the ribs, below the chest
    top = chest + 0.66 * (neck - chest)                 # neckline
    # Leggings: from above the ankle to the waist. Arms and hands stay bare
    knee = bone["calf_l"].head_local.z
    legs = np.minimum(waist - z, z - (ankle + 0.14 * (knee - ankle)))   # ends a little above the ankle
    legs = np.minimum(legs, (0.42 - arm) * 0.12)
    band = np.minimum(legs, z - (waist - 0.036))
    # Top: a band around the chest with two straps, cut off where the arm or the neck begins
    strap = np.minimum(0.026 - np.abs(np.abs(x) - 0.083), neck + 0.06 - z)
    strap = np.minimum(strap, (0.9 - _weights(body, lambda n: n.startswith("neck_"))) * 0.10)
    bra = np.minimum(z - under, np.maximum(top - z, strap))
    ub = bone["upperarm0_l"]
    along = (bone["lowerarm_l"].head_local - ub.head_local).normalized()
    cut = ub.head_local - along * 0.035
    rel = np.stack([np.abs(x) - cut.x, y - cut.y, z - cut.z], axis=1)
    past = rel @ np.array(along)
    off_axis = np.linalg.norm(rel - np.outer(past, np.array(along)), axis=1)
    # The armhole is where a tube around the arm begins: a purely geometric and therefore clean edge
    bra = np.minimum(bra, -np.minimum(past, 0.088 - off_axis))
    bra = np.minimum(bra, (0.3 - head) * 0.1)
    hem = np.minimum(bra, (under + 0.024) - z)
    # Averaged over the neighbours, so that strap and armhole have calm edges. That shrinks them, hence the extra mm
    mean, upper = _neighbour_mean(body), z > chest + 0.02
    for _ in range(6):
        bra = np.where(upper, 0.5 * bra + 0.5 * mean(bra), bra)
    bra = bra + np.where(upper, 0.001, 0.0)
    outfit = np.maximum(legs, bra)
    _group(body, "cloth", np.clip((outfit + 0.002) / 0.007, 0.0, 1.0))             # where the fabric is, see _fabric
    _group(body, "strap", np.where(bra > -0.012, np.clip((z - neck + 0.10) / 0.05, 0.0, 1.0), 0.0))
    # Hair, drawn as an outline in her side view: (in front of the back of the head, below the top), in units
    # of the hair's scale, which is the resting head without BONE_SCALE. Combed back from the forehead, a small point in front of the ear, the ear free, and
    # behind it down to the nape
    sel = co[head > 0.9]
    tz, back = sel[:, 2].max(), sel[:, 1].max()
    s = (tz - eye[2]) / 0.115
    outline = [(-0.08, -0.08), (0.30, -0.08), (0.30, 0.036), (0.214, 0.044), (0.197, 0.066), (0.176, 0.086),
               (0.158, 0.103), (0.147, 0.124), (0.139, 0.150), (0.131, 0.153), (0.122, 0.134), (0.106, 0.117),
               (0.084, 0.112), (0.066, 0.124), (0.056, 0.148), (0.047, 0.174), (0.034, 0.198), (0.014, 0.212),
               (-0.08, 0.214)]
    h = s / BONE_SCALE["head"]
    u, d = (back - y) / h, (tz - z) / h
    hair = _inside(u, d, _rounded(outline)) * h
    ear = co[(head > 0.9) & (np.abs(x) > np.abs(sel[:, 0]).max() * 0.955)]
    hair = np.minimum(hair, np.hypot((y - ear[:, 1].mean()) / 0.9, (z - ear[:, 2].mean()) / 1.6) - 0.024 * h)
    hair = np.minimum(hair, (head - 0.35) * 0.1)
    _group(body, "hairvol", np.clip(hair / (0.060 * h), 0.0, 1.0) ** 0.8)
    # The strands all run to the foot of the bun: the direction towards it, and how far away it is
    knot_u, knot_d = -0.004, 0.140
    strand = np.arctan2(d - knot_d, np.maximum(u - knot_u, -0.03) + 0.012)
    # Closed eyes: a short arc under each eye centre
    r = np.hypot(y - eye[1], z - (eye[2] + 0.010 * s))
    lid = np.minimum(0.0017 * s - np.abs(r - 0.013 * s), 0.010 * s - np.abs(y - eye[1]))
    lid = np.minimum(lid, (eye[2] + 0.004 * s) - z)
    brow = np.minimum(0.0022 * s - np.abs(z - (eye[2] + 0.026 * s - 9.0 / s * (y - eye[1] + 0.002) ** 2)),
                      0.014 * s - np.abs(y - eye[1] + 0.002))
    lid = np.minimum(np.maximum(lid, brow), np.abs(x) - 0.012)
    fields = {"outfit": outfit, "trim": np.maximum(band, hem), "far": far, "hair": hair, "lid": lid,
              "leg_height": np.clip((z - ankle) / (hip - ankle), 0.0, 1.0),        # 0 at the ankle, 1 from the hip up
              "strand": strand, "strand_run": np.hypot(u - knot_u, d - knot_d), "below_crown": d}
    for name, values in fields.items():
        _store(body, name, values)
    return s


def _fabric(body):
    """The outfit as fabric: the strap lies calmly over the shoulder, and all of it is FABRIC thicker than the skin."""
    calm = body.modifiers.new("Strap", "SMOOTH")
    calm.factor, calm.iterations, calm.vertex_group = 0.5, 15, "strap"
    cloth = body.modifiers.new("Cloth", "DISPLACE")
    cloth.vertex_group, cloth.direction, cloth.mid_level, cloth.strength = "cloth", "NORMAL", 0.0, FABRIC


# ---------------------------------------------------------------- materials

class _Shader:
    """Shader maths in short: every method adds one node and returns its output."""

    def __init__(self, name):
        self.material = bpy.data.materials.new(name)
        self.material.use_nodes = True
        self.nt = self.material.node_tree
        self.nt.nodes.clear()

    def _put(self, socket, value):
        if isinstance(value, str):
            socket.default_value = lin(value)
        elif isinstance(value, (int, float)):
            socket.default_value = value
        else:
            self.nt.links.new(value, socket)

    def math(self, op, a, b=None, clamp=False):
        n = self.nt.nodes.new("ShaderNodeMath")
        n.operation, n.use_clamp = op, clamp
        self._put(n.inputs[0], a)
        if b is not None:
            self._put(n.inputs[1], b)
        return n.outputs[0]

    def add(self, a, b, clamp=False):
        return self.math("ADD", a, b, clamp)

    def sub(self, a, b, clamp=False):
        return self.math("SUBTRACT", a, b, clamp)

    def mul(self, a, *others):
        for b in others:
            a = self.math("MULTIPLY", a, b)
        return a

    def field(self, name):
        n = self.nt.nodes.new("ShaderNodeAttribute")
        n.attribute_name = name
        return n.outputs["Fac"]

    def step(self, value, start, end):
        """0 at start, 1 at end, smooth in between. start may be the larger one."""
        n = self.nt.nodes.new("ShaderNodeMapRange")
        n.interpolation_type = "SMOOTHSTEP"
        n.inputs["From Min"].default_value, n.inputs["From Max"].default_value = min(start, end), max(start, end)
        self._put(n.inputs["Value"], value)
        return n.outputs["Result"] if start < end else self.sub(1.0, n.outputs["Result"])

    def mask(self, name, soft=0.0015):
        return self.step(self.field(name), -soft, soft)

    def mix(self, share, a, b, blend="MIX"):
        n = self.nt.nodes.new("ShaderNodeMixRGB")
        n.blend_type = blend
        for socket, value in zip(("Fac", "Color1", "Color2"), (share, a, b)):
            self._put(n.inputs[socket], value)
        return n.outputs[0]

    def tones(self, value, dark, mid, light):
        """An even run over three colours."""
        n = self.nt.nodes.new("ShaderNodeValToRGB")
        n.color_ramp.interpolation = "LINEAR"
        first, last = n.color_ramp.elements
        first.position, first.color = 0.0, lin(dark)
        last.position, last.color = 1.0, lin(light)
        n.color_ramp.elements.new(0.5).color = lin(mid)
        self._put(n.inputs[0], value)
        return n.outputs["Color"]

    def facing(self):
        """-1..1: how much a spot faces the light, which comes from the upper left of the picture. Only the direction
        in the picture counts, so the light runs evenly across an arm or a leg instead of dropping at its edge."""
        geo = self.nt.nodes.new("ShaderNodeNewGeometry")
        cam = self.nt.nodes.new("ShaderNodeVectorTransform")
        cam.vector_type, cam.convert_from, cam.convert_to = "NORMAL", "WORLD", "CAMERA"
        self.nt.links.new(geo.outputs["Normal"], cam.inputs[0])
        dot = self.nt.nodes.new("ShaderNodeVectorMath")
        dot.operation = "DOT_PRODUCT"
        dot.inputs[1].default_value = Vector((-0.70, 0.71, 0.0)).normalized()
        self.nt.links.new(cam.outputs[0], dot.inputs[0])
        return dot.outputs["Value"]

    def covered(self, reach):
        """0..1: how much other body parts within reach (metres) cover a spot. This is where soft shadows go."""
        n = self.nt.nodes.new("ShaderNodeAmbientOcclusion")
        n.samples = 12
        n.inputs["Distance"].default_value = reach
        return self.sub(1.0, n.outputs["AO"])

    def noise(self, across, along, detail):
        at = self.nt.nodes.new("ShaderNodeCombineXYZ")
        self._put(at.inputs[0], across)
        self._put(at.inputs[1], along)
        n = self.nt.nodes.new("ShaderNodeTexNoise")
        n.inputs["Scale"].default_value, n.inputs["Detail"].default_value = 1.0, detail
        self.nt.links.new(at.outputs[0], n.inputs["Vector"])
        return n.outputs["Fac"]

    def emit(self, color):
        """The finished colour, unlit: what is computed here is exactly what the picture shows."""
        out = self.nt.nodes.new("ShaderNodeOutputMaterial")
        em = self.nt.nodes.new("ShaderNodeEmission")
        self.nt.links.new(color, em.inputs["Color"])
        self.nt.links.new(em.outputs[0], out.inputs["Surface"])
        return self.material


def _body_material(palette):
    p, g = PALETTES[palette], _Shader("Body")
    form = g.add(g.mul(g.facing(), 0.5), 0.5)
    far = g.field("far")
    shadow = g.add(g.mul(g.step(g.covered(0.16), 0.12, 0.75), 0.65), g.mul(g.step(g.covered(0.035), 0.10, 0.55), 0.60), clamp=True)

    def light(strength):
        return g.add(g.mul(form, strength), 0.52 - 0.5 * strength, clamp=True)

    # Skin, with a little less contrast than the fabric
    t = g.sub(g.sub(light(LIGHT * 0.8), g.mul(far, 0.16)), g.mul(shadow, 0.30), clamp=True)
    skin = g.mix(g.mul(shadow, 0.62), g.tones(t, *SKIN), SKIN_SHADOW)
    # The bend of the wrist: a shadow on the inside of the hand and a fine fold line, stronger the more it is bent.
    # The three fields change with every pose, see _wrist_bend
    past, inner, bent = g.field("wrist_past"), g.field("wrist_inner"), g.field("wrist_bent")
    hollow = g.mul(g.step(past, -0.0015, 0.0015), g.step(past, 0.034, 0.001), g.step(inner, -0.9, 0.5))
    fold = g.mul(g.step(past, -0.0030, -0.0004), g.step(past, 0.0034, 0.0006), g.step(inner, -0.35, 0.75))
    skin = g.mix(g.mul(hollow, g.mul(bent, 0.60)), skin, "CC826C")
    skin = g.mix(g.mul(fold, g.mul(bent, 0.75)), skin, "B56B58")
    # Fabric: also darker from hip to shin. The near leg never gets as dark as the far one, or they would merge
    run = g.mul(g.sub(g.field("leg_height"), 0.62), LEG_RUN)
    t = g.add(g.mul(g.add(light(LIGHT), run, clamp=True), 0.88), 0.09)
    t = g.sub(g.sub(t, g.mul(far, 0.42)), g.mul(shadow, 0.35), clamp=True)
    cloth = g.mix(g.mul(shadow, 0.60), g.tones(t, p["out3"], p["out2"], p["out1"]), p["shadow"])
    # How it is sewn: waistband and hem, a binding along every edge, stitches, a thin light rim
    edge, trim, trim_edge = g.field("outfit"), g.mask("trim"), g.field("trim")
    cloth = g.mix(trim, cloth, p["trim"], "MULTIPLY")
    binding = g.mul(g.step(edge, 0.0085, 0.0072), g.sub(1.0, trim))
    cloth = g.mix(g.mul(binding, 0.9), cloth, p["trim"], "MULTIPLY")
    stitches = g.mul(g.step(edge, 0.0066, 0.0080), g.step(edge, 0.0098, 0.0084), 0.6)
    band_seam = g.mul(g.step(trim_edge, -0.0016, -0.0002), g.step(trim_edge, 0.0014, 0.0002))
    cloth = g.mix(g.mul(g.math("MAXIMUM", stitches, band_seam), 0.55), cloth, p["out3"])
    rim = g.mul(g.step(edge, 0.0, 0.0008), g.step(edge, 0.0030, 0.0016))
    cloth = g.mix(g.mul(rim, 0.35), cloth, p["rim"])
    skin = g.mix(g.mul(g.step(edge, -0.007, 0.0), 0.50), skin, SKIN_SHADOW)       # the fabric's shadow on the skin
    color = g.mix(g.mask("outfit", 0.0009), skin, cloth)
    # Hair, with its own soft shadow on the skin and a hairline that is not ruler-straight
    hair, fine = _scalp_color(g, p, g.add(g.mul(form, 0.9), 0.05), shadow)
    color = g.mix(g.mul(g.step(g.field("hair"), -0.010, 0.0), 0.30), color, "C98A78")
    color = g.mix(g.step(g.add(g.field("hair"), g.mul(g.sub(fine, 0.5), 0.003)), -0.0012, 0.0016), color, hair)
    return g.emit(g.mix(g.mask("lid", 0.0005), color, "A8695A"))


def _hair_tone(g, p, tone, shadow):
    """The hair's colour for a tone: 0 deep between the strands, 1 and more the sheen."""
    deep, base, light, sheen = p["hair"]
    c = g.mix(g.step(tone, 0.05, 0.50), deep, base)
    c = g.mix(g.step(tone, 0.45, 0.85), c, light)
    c = g.mix(g.step(tone, 0.86, 1.15), c, sheen)
    return g.mix(g.mul(shadow, 0.45), c, p["hair_shadow"])


def _scalp_color(g, p, light, shadow):
    """Strands combed back to the bun, broad ones and fine ones, with a sheen across the crown. Also returns the fine
    strands on their own, for the hairline."""
    angle, run = g.field("strand"), g.field("strand_run")
    broad = g.noise(g.mul(angle, 7.0), g.mul(run, 5.0), 1.0)
    fine = g.noise(g.mul(angle, 34.0), g.mul(run, 7.0), 3.0)
    strands = g.add(g.mul(g.sub(broad, 0.5), 1.25), g.mul(g.sub(fine, 0.5), 0.95))
    sheen = g.mul(g.step(run, 0.085, 0.130), g.step(run, 0.185, 0.135), g.step(g.field("below_crown"), 0.120, 0.030))
    tone = g.add(g.add(g.add(0.20, g.mul(light, 0.34)), g.mul(strands, 0.62)), g.mul(sheen, g.add(0.22, g.mul(strands, 0.7))))
    return _hair_tone(g, p, tone, shadow), fine


def _bun_material(palette):
    p, g = PALETTES[palette], _Shader("Bun")
    facing = g.facing()
    shadow = g.mul(g.step(g.covered(0.03), 0.15, 0.8), 0.8)
    hair = _hair_tone(g, p, g.add(g.mul(facing, 0.17), g.field("tone")), shadow)
    tie = g.mix(g.add(g.mul(facing, -0.5), 0.5), *p["tie"])
    return g.emit(g.mix(g.field("tie"), hair, tie))


# ---------------------------------------------------------------- hair that is a mesh: bun, hair tie, loose strands

class _HairMesh:
    def __init__(self, to_local):
        self.to_local = to_local                # from a point on the resting head to the bun object's own space
        self.verts, self.faces, self.tone, self.tie = [], [], [], []

    def add(self, verts, faces, tone, tie=0.0):
        n = len(self.verts)
        self.verts += [tuple(map(float, v)) for v in verts]
        self.faces += [[n + i for i in f] for f in faces]
        self.tone += list(tone)
        self.tie += [tie] * len(verts)

    def bun(self, around=160, down=80):
        """One thick strand wound up to a slightly uneven ball."""
        verts, tone = [], []
        for j in range(down + 1):
            for i in range(around):
                a, b = 2 * np.pi * i / around, np.pi * j / down
                p = np.array([np.cos(b), np.sin(b) * np.cos(a), np.sin(b) * np.sin(a)])
                r = np.sin(b) if p[0] > 0 else 1.0
                wound = np.mod(2 * np.pi * 1.35 * r - a + 0.6, 2 * np.pi)
                groove = np.exp(-((wound - np.pi) / 0.34) ** 2)
                fine = 0.5 * np.sin(23 * r + 2 * np.sin(a * 2 + 1) + 1.7 * np.sin(3 * a))
                size = 1.0 + 0.045 * np.sin(2 * a + 0.8) + 0.03 * np.sin(3 * a + 2.0) - 0.10 * groove * (r > 0.25)
                verts.append(p * size * np.array([0.9, 1.12, 1.08]))
                tone.append(np.clip(0.36 + 0.30 * np.sin(wound / 2) + 0.16 * fine
                                    - 0.50 * groove * np.clip((r - 0.15) / 0.2, 0, 1), 0, 1))
        self.add(verts, [[j * around + i, j * around + (i + 1) % around, (j + 1) * around + (i + 1) % around, (j + 1) * around + i]
                         for j in range(down) for i in range(around)], tone)

    def strand(self, points, radius, tone, ring=False, sides=8):
        """A strand through these points, thin at both ends. ring closes it at an even thickness: the hair tie."""
        p = np.array(points, float)
        if not ring:
            at = np.linspace(0, len(p) - 1, len(p) * 8)
            p = np.stack([np.interp(at, range(len(p)), p[:, c]) for c in range(3)], axis=1)
            for _ in range(12):
                p[1:-1] = 0.5 * p[1:-1] + 0.25 * (p[:-2] + p[2:])
        m, verts = len(p), []
        for i in range(m):
            way = p[(i + 1) % m] - p[i - 1] if ring else p[min(i + 1, m - 1)] - p[max(i - 1, 0)]
            way = way / np.linalg.norm(way)
            a = np.cross(way, [0.3, 0.2, 1.0])
            a /= np.linalg.norm(a)
            b = np.cross(way, a)
            r = radius if ring else radius * np.sin(np.pi * min(1.0, 0.12 + 0.88 * (1 - i / (m - 1)))) ** 0.6
            verts += [self.to_local(p[i] + r * (np.cos(q) * a + np.sin(q) * b)) for q in 2 * np.pi * np.arange(sides) / sides]
        self.add(verts, [[i * sides + q, i * sides + (q + 1) % sides, ((i + 1) % m) * sides + (q + 1) % sides, ((i + 1) % m) * sides + q]
                         for i in range(m if ring else m - 1) for q in range(sides)], [tone] * len(verts), float(ring))

    def mesh(self, name):
        me = bpy.data.meshes.new(name)
        me.from_pydata(self.verts, [], self.faces)
        me.update()
        for q in me.polygons:
            q.use_smooth = True
        for field in ("tone", "tie"):
            me.attributes.new(field, "FLOAT", "POINT").data.foreach_set("value", np.array(getattr(self, field), dtype=np.float32))
        return me


def _hair(body, rig, palette, scale):
    """The scalp itself carries the hair (see _paint_fields). Added here: a twisted bun low on the back of the head, its
    hair tie and a few loose strands. The strands are fixed to the head, they do not swing.
    Call it before _set_lengths: the bun is put where the resting head is."""
    skull = _family(rig, "head")
    head = _weights(body, lambda n: n in skull)
    co = np.array([v.co[:] for v in body.data.vertices])
    sel = co[head > 0.9]
    top, back = sel[:, 2].max(), sel[:, 1].max()
    h = scale / BONE_SCALE["head"]           # everything is drawn in the hair's scale, see _paint_fields ...

    def bun_at(k):
        return np.array([0.0, back + 0.066 * k, top - 0.142 * k]), 0.043 * k * np.array([0.9, 1.0, 0.95])
    (centre, size), (place, full) = bun_at(h), bun_at(scale)     # ... and the finished bun put on the enlarged head
    pivot = np.array(rig.data.bones["head"].head_local)
    u, d = (back - co[:, 1]) / h, (top - co[:, 2]) / h
    volume = np.zeros(len(co))
    group = body.vertex_groups["hairvol"].index
    for v in body.data.vertices:
        volume[v.index] = sum(g.weight for g in v.groups if g.group == group)

    def at(u_, d_, x):                      # in front of the back of the head, below the top, to her left
        return np.array([x, back - u_ * h, top - d_ * h])

    def on_skin(u_, d_):                    # the same, lying on the near side of the face or on the hair there
        near = (np.hypot(u - u_, d - d_) < 0.012) & (co[:, 0] > 0) & (head > 0.5)
        return at(u_, d_, co[near, 0].max() + volume[near].max() * HAIR_VOLUME * h + 0.0015)

    hair = _HairMesh(lambda p: (pivot + BONE_SCALE["head"] * (p - pivot) - centre) / size)
    hair.bun()
    knot = at(-0.020, 0.140, 0.0)
    hair.strand([knot + h * np.array([0.024 * np.cos(a), 0.002 * np.sin(2 * a), 0.024 * np.sin(a)])
                 for a in np.linspace(0, 2 * np.pi, 40, endpoint=False)], 0.0062 * h, 1.0, ring=True)
    mm = 0.0011 * h
    # Two in front of the ear, two at the nape, one end slipping out of the bun. Each starts inside the hair
    hair.strand([on_skin(*p) for p in ((0.132, 0.092), (0.143, 0.112), (0.147, 0.136), (0.142, 0.160), (0.133, 0.182))], 2.3 * mm, 0.42)
    hair.strand([on_skin(*p) for p in ((0.128, 0.100), (0.138, 0.122), (0.139, 0.146), (0.133, 0.166))], 1.5 * mm, 0.30)
    hair.strand([at(*p, 0.012) for p in ((0.050, 0.176), (0.034, 0.200), (0.024, 0.220), (0.021, 0.238))], 1.5 * mm, 0.3)
    hair.strand([at(*p, 0.004) for p in ((0.040, 0.180), (0.024, 0.202), (0.012, 0.218))], 1.2 * mm, 0.3)
    hair.strand([at(*p, 0.004) for p in ((-0.050, 0.120), (-0.074, 0.098), (-0.094, 0.094), (-0.108, 0.102))], 1.2 * mm, 0.3)
    bun = bpy.data.objects.new("HairBun", hair.mesh("HairBun"))
    bun.data.materials.append(_bun_material(palette))
    bpy.context.scene.collection.objects.link(bun)
    bun.location, bun.scale = place, full
    bpy.context.view_layer.update()
    world = bun.matrix_world.copy()
    bun.parent, bun.parent_type, bun.parent_bone = rig, "BONE", "head"
    bpy.context.view_layer.update()
    bun.matrix_world = world
    bpy.context.view_layer.update()
    return [bun]


# ---------------------------------------------------------------- posing

def direction(angle, side=0.0):
    """A direction in her side view. 0 is forward (the way she faces), 90 up, 180 back, -90 down.
    side leans it towards her left (+) or right (-)."""
    a = math.radians(angle)
    return Vector((side, -math.cos(a), math.sin(a))).normalized()


def _aim(pb, want, have=None):
    """Turns a bone so that it points along want. have overrides which way the bone counts as pointing now."""
    m = pb.matrix.copy()
    if have is None:
        have = (m.to_3x3() @ Vector((0, 1, 0))).normalized()
    turn = have.rotation_difference(want).to_matrix().to_4x4()
    pos = Matrix.Translation(m.translation)
    pb.matrix = pos @ turn @ pos.inverted() @ m
    bpy.context.view_layer.update()


LIMBS = {"foot": ("thigh", "calf", 1.0), "hand": ("upperarm", "lowerarm", -1.0)}  # upper, lower, bend side
TORSO = ("spine_", "neck_", "head")
FLOOR_TOLERANCE = 0.006  # metres a planted hand or foot may miss the floor by before pose reports it
WRIST_FULL = 0.005  # metres of thickness added all round just above the wrist, see _wrist_volume
GLUTE_BEND = 0.05   # metres of volume low on her bottom at a full squat, see _bend_volume
HIP_BEND = (0.125, 0.20, 0.11, 0.7)  # the hip above it: centre over the hip joint, reach up and down, share of GLUTE_BEND
SHARE = {"thigh0": 1.0, "upperarm0": 1.0}  # how much of a limb's swing its short joint bone takes


def pose(fig, aims, hips=None, plant=None, fingers=True, pinned=False):
    """Poses her. aims maps a bone name to an angle, or to (angle, side); other bones keep their rest rotation
    relative to their parent. For "pelvis" (the lean of the lower back), spine, neck and head, 90 means her natural
    upright posture, less leans forward, more leans back. hips is (forward, height) of the point
    between the hip joints in metres. plant maps "foot_l", "hand_r" and so on to (forward, lift): where the
    ankle or wrist is and how far that foot or hand is off the ground. For a hand, forward counts from the
    shoulder joint, so it stays right when the legs or the torso change; with pinned it counts from the middle of the
    figure like the feet do, so that a hand stays where it is while the body moves over it. Those limbs are solved so that it
    really rests there, and a limb too short to get there is reported (see below). A third value turns a leg out by that many degrees, knee and foot together, as the
    legs do in a squat; forward is still measured in her side view. Without plant, the whole figure is set down on its lowest point.
    Returns the planted hands and feet that miss their height by more than FLOOR_TOLERANCE, with the distance in
    metres (positive: hanging in the air), and prints a line for each. Empty means everything rests where it should."""
    target = {}
    for k, v in (plant or {}).items():
        out = math.radians(v[2]) if len(v) > 2 else 0.0          # turn-out: knee and foot point outwards
        target[k] = [v[0], fig.joint_height[k.split("_")[0]] + v[1], v[1], out if k.endswith("_l") else -out, v[0]]
    for _ in range(5 if target else 1):
        fig.body.hide_viewport = True          # the skin does not have to follow every single bone
        _apply(fig, aims, hips, target, fingers, pinned)
        fig.body.hide_viewport = False
        bpy.context.view_layer.update()
        co = posed(fig) if target else None
        for k, t in target.items():
            # From where the ankle or wrist really is, not from where it was asked to be: at full stretch the two
            # differ, and correcting the request crept along without ever setting the limb down
            t[1] = (fig.rig.matrix_world @ fig.rig.pose.bones[k].head).z + t[2] - lowest(fig, fig.end_verts[k], co)
    if not target:
        fig.rig.location.z -= lowest(fig)
        bpy.context.view_layer.update()
    for s in ("l", "r"):
        fig.body.modifiers["GluteBend_" + s].strength = GLUTE_BEND * _bent(fig, s)
    bpy.context.view_layer.update()
    _wrist_bend(fig)
    co = posed(fig)
    missed = {k: lowest(fig, fig.end_verts[k], co) - t[2] for k, t in target.items()}
    missed = {k: gap for k, gap in missed.items() if abs(gap) > FLOOR_TOLERANCE}
    for k, gap in missed.items():
        print("FLOOR MISSED: %s is %.1f cm %s" % (k, abs(gap) * 100, "in the air" if gap > 0 else "in the floor"))
    for k, t in target.items():
        short = abs(t[0] + (fig.rig.matrix_world @ fig.rig.pose.bones[k].head).y)
        if short > 0.02:
            print("OUT OF REACH: %s rests %.1f cm from where it was asked to be" % (k, short * 100))
    return missed


def _bent(fig, s):
    """How much leg s is folded up as in a squat: 0 with a straight knee or an open hip, 1 in a deep squat, and
    smooth in between. The knee has to count: a downward dog bends the hip almost as far as a squat, but with
    straight legs the glute is stretched flat instead of pushed out."""
    bones, rest = fig.rig.pose.bones, fig.rig.data.bones
    hip, knee, ankle = (bones[n + "_" + s].head for n in ("thigh0", "calf", "foot"))
    lean = (rest["pelvis_up"].tail_local - rest["pelvis_up"].head_local).rotation_difference(_way(bones["pelvis_up"]))
    stood = lean @ (rest["calf_" + s].head_local - rest["thigh0_" + s].head_local)   # the thigh if she stood
    thigh = knee - hip
    hip_bend = math.degrees(stood.angle(thigh))
    if (lean @ Vector((0, -1, 0))).dot(thigh.normalized() - stood.normalized()) < 0:
        hip_bend = 0.0                                          # the leg is stretched back, not bent forward
    knee_bend = 180 - math.degrees((hip - knee).angle(ankle - knee))

    def ramp(x, start, end):
        t = max(0.0, min(1.0, (x - start) / (end - start)))
        return t * t * (3 - 2 * t)
    return ramp(hip_bend, 40, 115) * ramp(knee_bend, 20, 100)


def _wrist_bend(fig):
    """Tells the material where the wrists are and how far they are bent now: per vertex the distance past the wrist,
    how far on the inside of the bend it lies, and 0 for a hand up to 25 degrees, 1 from 70."""
    co = posed(fig)
    past, inner, bent = np.full(len(co), -1.0), np.zeros(len(co)), np.zeros(len(co))
    for s in ("l", "r"):
        elbow, wrist, knuckle = (np.array(fig.rig.matrix_world @ fig.rig.pose.bones[n + "_" + s].head)
                                 for n in ("lowerarm", "hand", "middle_01"))
        arm, hand = ((v / np.linalg.norm(v)) for v in (wrist - elbow, knuckle - wrist))
        angle = math.degrees(math.acos(max(-1.0, min(1.0, float(arm @ hand)))))
        if angle < 3:
            continue
        across, inwards = arm + hand, hand - arm
        rel = co - wrist
        on = fig.wrist_verts[s] & (np.linalg.norm(rel, axis=1) < 0.09)
        past[on] = rel[on] @ (across / np.linalg.norm(across))
        inner[on] = np.clip(rel[on] @ (inwards / np.linalg.norm(inwards)) / 0.022, -1.0, 1.0)
        bent[on] = _smoothstep(angle, 25, 70)
    for name, values in (("wrist_past", past), ("wrist_inner", inner), ("wrist_bent", bent)):
        _store(fig.body, name, values)
    fig.body.data.update()


def _turned(angle, out):
    """direction(angle), swung outwards around the vertical by out (radians, positive to her left)."""
    a = math.radians(angle)
    return Vector((math.cos(a) * math.sin(out), -math.cos(a) * math.cos(out), math.sin(a))).normalized()


def _within(f, z, length):
    """The spot (forward, up) from the hip or shoulder, moved so that a limb of this length gets there. A spot too
    far away keeps its height and comes closer, so that the foot or hand still rests on the floor."""
    if math.hypot(f, z) <= length:
        return f, z
    if abs(z) >= length:                                     # too high or too low even straight above or below
        k = length / math.hypot(f, z)
        return f * k, z * k
    return math.copysign(math.sqrt(length ** 2 - z ** 2), f), z


def _way(pb):
    return (pb.matrix.to_3x3() @ Vector((0, 1, 0))).normalized()


def _want(a):
    return direction(*a) if isinstance(a, tuple) else direction(a)


def _apply(fig, aims, hips, target, fingers, pinned=False):
    rig = fig.rig
    for pb in rig.pose.bones:
        pb.rotation_mode = "QUATERNION"
        pb.rotation_quaternion = Quaternion()
        pb.location = (0, 0, 0)
    rig.location = (0, 0, 0)
    bpy.context.view_layer.update()
    bones = rig.pose.bones
    # The pelvis first: lean it, then put the point between the hip joints where it should be
    if "pelvis" in aims:
        _aim(bones["pelvis"], direction(fig.rest_angle["pelvis_up"] + aims["pelvis"] - 90), _way(bones["pelvis_up"]))
    if hips:
        centre = rig.matrix_world @ bones["pelvis"].tail
        rig.location = (0.0, -hips[0] - centre.y, hips[1] - centre.z)
        bpy.context.view_layer.update()
    order = [b.name for b in rig.data.bones]  # parents come first
    for name in order:
        part, _, side = name.rpartition("_")
        pb = bones[name]
        long = part[:-1] if part in SHARE else part
        end = next((e for e, (up, low, _) in LIMBS.items() if long in (up, low) and e + "_" + side in target), None)
        if name in ("pelvis", "pelvis_up"):
            continue
        if part in SHARE:
            # The short bone at the hip or shoulder takes part of the swing, which spreads the bend
            if end:
                # Aimed at where the knee (or elbow) will be, so that both bones of the thigh form one straight
                # line from the hip joint to the knee. Aiming it at the foot, as before round 17, put a kink
                # into the thigh right below the hip in every deep hip bend
                t = target[end + "_" + side]
                at = rig.matrix_world @ pb.head
                if end == "hand" and not pinned:
                    t[0] = t[4] - at.y                       # pb.head is the shoulder joint here
                l1, l2 = fig.full[long], fig.length[LIMBS[end][1]]
                f, z = _within((t[0] + at.y) / math.cos(t[3]), t[1] - at.z, l1 + l2)
                d = min(math.hypot(f, z), l1 + l2 - 1e-4)
                bend = math.acos(max(-1.0, min(1.0, (l1 ** 2 + d ** 2 - l2 ** 2) / (2 * l1 * d))))
                swing = _turned(math.degrees(math.atan2(z, f) + LIMBS[end][2] * bend), t[3])
            elif long + "_" + side in aims:
                swing = _want(aims[long + "_" + side])
            else:
                continue
            _aim(pb, _way(pb).slerp(swing, SHARE[part]))
        elif end and part == LIMBS[end][0]:
            low, bend_side = bones[LIMBS[end][1] + "_" + side], LIMBS[end][2]
            l1, l2 = fig.length[part], fig.length[LIMBS[end][1]]
            t = target[end + "_" + side]
            at = rig.matrix_world @ pb.head
            f, z = _within((t[0] + at.y) / math.cos(t[3]), t[1] - at.z, l1 + l2)
            d = min(math.hypot(f, z), l1 + l2 - 1e-4)
            bend = math.acos(max(-1.0, min(1.0, (l1 ** 2 + d ** 2 - l2 ** 2) / (2 * l1 * d))))
            up = math.atan2(z, f) + bend_side * bend          # knees bend forward, elbows back
            _aim(pb, _turned(math.degrees(up), t[3]), (low.head - pb.head).normalized())
            at = rig.matrix_world @ low.head
            nxt = bones[end + "_" + side]
            down = math.degrees(math.atan2(t[1] - at.z, f - math.cos(up) * l1))
            _aim(low, _turned(down, t[3]), (nxt.head - low.head).normalized())
        elif end:
            continue                                         # the lower bone was solved with the upper one
        elif name in aims and name.startswith(TORSO):
            # Torso angles count from her natural posture: 90 leaves the bone's own resting lean alone
            _aim(pb, direction(fig.rest_angle[name] + aims[name] - 90))
        elif name in aims:
            have = None
            if part == "hand":  # the hand bone is a stub: a hand points from the wrist to the middle finger
                have = (bones["middle_01_" + side].head - pb.head).normalized()
            elif part in ("thigh", "calf", "upperarm", "lowerarm"):  # joint to joint, not the bone's own axis
                nxt = {"thigh": "calf", "calf": "foot", "upperarm": "lowerarm", "lowerarm": "hand"}[part]
                have = (bones[nxt + "_" + side].head - pb.head).normalized()
            _aim(pb, _want(aims[name]), have)
        elif part in ("foot", "ball") and "foot_" + side in target:
            _aim(pb, _turned(fig.rest_angle[name], target["foot_" + side][3]))
    if fingers:
        for side in ("l", "r"):
            hand = rig.pose.bones["hand_" + side]
            d = (rig.pose.bones["middle_01_" + side].head - hand.head).normalized()
            tip = hand.head + d * 0.26
            fist = aims.get("fist_" + side, 0.0)
            # Across the knuckles, from index to pinky: the axis a fist curls around
            across = (rig.pose.bones["pinky_01_" + side].head - rig.pose.bones["index_01_" + side].head).normalized()
            sign = 1.0 if side == "l" else -1.0
            for name in order:
                if name.endswith("_" + side) and any(k in name for k in ("index", "middle", "ring", "pinky")):
                    pb = rig.pose.bones[name]
                    if fist:
                        # each joint of the finger bends further: a closed hand
                        bend = {"01": 75.0, "02": 170.0, "03": 250.0}[name[-4:-2]] * fist
                        _aim(pb, Quaternion(across, math.radians(bend) * sign) @ d)
                    else:
                        _aim(pb, (tip - pb.head).normalized() if name[-4:-2] == "01" else d)
    bpy.context.view_layer.update()


def posed(fig):
    """The points of the body as it is posed now, in metres."""
    ev = fig.body.evaluated_get(bpy.context.evaluated_depsgraph_get())
    mesh = ev.to_mesh()
    co = np.empty(len(mesh.vertices) * 3)
    mesh.vertices.foreach_get("co", co)
    ev.to_mesh_clear()
    world = np.array(ev.matrix_world)
    return co.reshape(-1, 3) @ world[:3, :3].T + world[:3, 3]


def extent(fig):
    """(front, back, top) of the posed body in metres: how far forward and back it reaches, and how high."""
    co = posed(fig)
    return float(-co[:, 1].min()), float(-co[:, 1].max()), float(co[:, 2].max())


def lowest(fig, verts=None, co=None):
    """Height of the lowest point of the posed body, or of the vertices picked by the mask verts. co: the result of
    posed, if it is at hand already."""
    z = (posed(fig) if co is None else co)[:, 2]
    return float((z if verts is None else z[verts]).min())


# ---------------------------------------------------------------- rendering

def setup_render(size=(900, 900), width_m=2.3, center=(0.0, 0.98), samples=48):
    """Orthographic side view. center is (forward, up) in metres of the picture's middle."""
    sc = bpy.context.scene
    sc.render.engine = "CYCLES"
    sc.cycles.device = "CPU"
    sc.cycles.samples = samples
    sc.cycles.use_denoising = False
    sc.cycles.max_bounces = 0
    sc.cycles.pixel_filter_type = "BLACKMAN_HARRIS"
    sc.render.film_transparent = True
    sc.render.dither_intensity = 0.0
    sc.render.resolution_x, sc.render.resolution_y = size
    sc.render.resolution_percentage = 100
    sc.render.image_settings.file_format = "PNG"
    sc.render.image_settings.color_mode = "RGBA"
    sc.view_settings.view_transform = "Standard"
    sc.view_settings.look = "None"
    if sc.world is None:
        sc.world = bpy.data.worlds.new("World")
    cam = bpy.data.cameras.new("Cam")
    cam.type = "ORTHO"
    cam.ortho_scale = width_m
    ob = bpy.data.objects.new("Cam", cam)
    sc.collection.objects.link(ob)
    ob.location = (10.0, -center[0], center[1])
    ob.rotation_euler = (math.radians(90), 0, math.radians(90))
    sc.camera = ob
    return ob


def turn(fig, cam, above=0.0, turn=0.0):
    """Looks at her from `above` degrees higher than the side view, with her turned by `turn` degrees around
    the vertical (negative: a little of her back towards the viewer). Call after pose, and with no angles
    to go back to the plain side view before the next pose, since pose expects her unturned."""
    fig.rig.rotation_euler.z = math.radians(turn)
    e = math.radians(above)
    height = cam.get("height", cam.location.z)
    cam["height"] = height
    cam.rotation_euler = (math.radians(90) - e, 0, math.radians(90))
    cam.location.x, cam.location.z = 10 * math.cos(e), height + 10 * math.sin(e)
    bpy.context.view_layer.update()


def render(path):
    bpy.context.scene.render.filepath = path
    bpy.ops.render.render(write_still=True)
