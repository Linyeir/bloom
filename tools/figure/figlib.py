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

# Palettes as in app/src/main/java/net/linyeir/bloom/ui/theme/Theme.kt (t25, t3, strong) plus hair
PALETTES = {
    "lavender": {"out1": "C8B9EC", "out2": "B7A5E3", "out3": "6B579C", "hair": "3E3550"},
    "rose": {"out1": "ECB8C1", "out2": "E3A3AE", "out3": "984A5A", "hair": "4A3338"},
    "sky": {"out1": "B9D2EF", "out2": "A5C3E8", "out3": "47629A", "hair": "2E3950"},
}
SKIN1, SKIN2, SKIN3 = "FAD8C6", "EFB8A0", "DE9F88"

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
        self.end_verts = {}
        for s in ("l", "r"):
            self.end_verts["foot_" + s] = _weights(body, lambda n, s=s: n in ("foot_" + s, "ball_" + s)) > 0.5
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
    scale = _paint_fields(body, rig, eye)
    # Hair volume: the scalp swells outwards, most at the crown, nothing at the hairline
    vol = body.modifiers.new("HairVolume", "DISPLACE")
    vol.vertex_group, vol.direction, vol.mid_level, vol.strength = "hairvol", "NORMAL", 0.0, 0.034 * scale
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
    sub = body.modifiers.new("Smooth", "SUBSURF")
    sub.levels = sub.render_levels = 1
    sub.show_viewport = False  # keeps the vertex order when the posed mesh is measured
    for p in body.data.polygons:
        p.use_smooth = True
    body.data.materials.clear()
    body.data.materials.append(_body_material(palette))
    parts = _hair(body, rig, palette, scale)
    b = rig.data.bones
    sh, hip, top = b["upperarm0_l"].head_local.z, b["thigh0_l"].head_local.z, max(v.co.z for v in body.data.vertices)
    arm = sum((b[n].tail_local - b[n].head_local).length for n in ("upperarm0_l", "upperarm_l", "lowerarm_l", "lowerarm1_l"))
    chin = min(v.co.z for v in body.data.vertices if v.co.z > b["head"].head_local.z - 0.03 and v.co.y < -0.08)
    print("PROPORTIONS height %.2f  heads %.1f  torso:leg %.2f  arm %.2f" % (top, top / ((top - chin) * BONE_SCALE["head"]), (sh - hip) / hip, arm))
    return Figure(body, rig, parts)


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
    waist = hip + 0.40 * (chest - hip) + 0.02          # leggings start at the hip
    under = chest + 0.14 * (neck - chest)               # lower edge of the top, on the ribs
    top = chest + 0.66 * (neck - chest)                 # neckline
    # Leggings: from above the ankle to the waist. Arms and hands stay bare
    knee = bone["calf_l"].head_local.z
    legs = np.minimum(waist - z, z - (ankle + 0.14 * (knee - ankle)))   # ends a little above the ankle
    legs = np.minimum(legs, (0.42 - arm) * 0.12)
    band = np.minimum(legs, z - (waist - 0.04))
    # Top: a band around the chest with two narrow straps, cut off where the arm begins
    strap = np.minimum(0.020 - np.abs(np.abs(x) - 0.082), neck + 0.03 - z)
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
    hem = np.minimum(bra, (under + 0.022) - z)
    # Hair, drawn as an outline in her side view: (in front of the back of the head, below the top), in units
    # of the head's scale. A full mass that comes forward over the forehead and temple, drops a lock in
    # front of the ear, leaves the ear free and runs behind it down to the nape
    sel = co[head > 0.9]
    tz, back = sel[:, 2].max(), sel[:, 1].max()
    s = (tz - eye[2]) / 0.115
    outline = [(-0.08, -0.08), (0.30, -0.08), (0.30, 0.058), (0.196, 0.064), (0.170, 0.086), (0.150, 0.112),
               (0.136, 0.142), (0.126, 0.162), (0.114, 0.144), (0.100, 0.122), (0.072, 0.118), (0.058, 0.150),
               (0.050, 0.196), (0.036, 0.226), (-0.08, 0.226)]
    u, d = (back - y) / s, (tz - z) / s
    hair = _inside(u, d, outline) * s
    ear = co[(head > 0.9) & (np.abs(x) > np.abs(sel[:, 0]).max() * 0.955)]
    hair = np.minimum(hair, np.hypot((y - ear[:, 1].mean()) / 0.9, (z - ear[:, 2].mean()) / 1.6) - 0.026 * s)
    hair = np.minimum(hair, (head - 0.35) * 0.1)
    group = body.vertex_groups.new(name="hairvol")
    for i, w in enumerate(np.clip(hair / (0.050 * s), 0.0, 1.0) ** 0.75):
        if w > 0:
            group.add([i], float(w), "REPLACE")
    # Closed eyes: a short arc under each eye centre
    r = np.hypot(y - eye[1], z - (eye[2] + 0.010 * s))
    lid = np.minimum(0.0017 * s - np.abs(r - 0.013 * s), 0.010 * s - np.abs(y - eye[1]))
    lid = np.minimum(lid, (eye[2] + 0.004 * s) - z)
    brow = np.minimum(0.0022 * s - np.abs(z - (eye[2] + 0.026 * s - 9.0 / s * (y - eye[1] + 0.002) ** 2)),
                      0.014 * s - np.abs(y - eye[1] + 0.002))
    lid = np.minimum(np.maximum(lid, brow), np.abs(x) - 0.012)
    fields = (("outfit", np.maximum(legs, bra)), ("trim", np.maximum(band, hem)), ("far", far), ("hair", hair), ("lid", lid))
    for name, values in fields:
        a = body.data.attributes.new(name, "FLOAT", "POINT")
        a.data.foreach_set("value", values.astype(np.float32))
    return s


def _soft_light(nt, light=(-0.50, 0.50, 0.70)):
    """0..1: how light a spot is. Two parts, as in flat illustration: how much the surface faces a soft light
    from the upper left front, and a diagonal gradient across the whole picture (light top left)."""
    n = nt.nodes
    geo = n.new("ShaderNodeNewGeometry")
    cam = n.new("ShaderNodeVectorTransform")
    cam.vector_type, cam.convert_from, cam.convert_to = "NORMAL", "WORLD", "CAMERA"
    nt.links.new(geo.outputs["Normal"], cam.inputs[0])
    dot = n.new("ShaderNodeVectorMath")
    dot.operation = "DOT_PRODUCT"
    lv = Vector(light).normalized()
    # Blender's camera space for this node has +Z pointing away from the viewer
    dot.inputs[1].default_value = (lv.x, lv.y, -lv.z)
    nt.links.new(cam.outputs[0], dot.inputs[0])
    ramp = n.new("ShaderNodeMapRange")
    ramp.interpolation_type = "SMOOTHERSTEP"
    ramp.inputs["From Min"].default_value, ramp.inputs["From Max"].default_value = -0.40, 0.85
    nt.links.new(dot.outputs["Value"], ramp.inputs["Value"])
    pos = n.new("ShaderNodeVectorTransform")
    pos.vector_type, pos.convert_from, pos.convert_to = "POINT", "WORLD", "CAMERA"
    nt.links.new(geo.outputs["Position"], pos.inputs[0])
    grad = n.new("ShaderNodeVectorMath")
    grad.operation = "DOT_PRODUCT"
    grad.inputs[1].default_value = (-0.36, 0.30, 0.0)
    nt.links.new(pos.outputs[0], grad.inputs[0])
    mix = n.new("ShaderNodeMath")
    mix.operation = "MULTIPLY_ADD"       # ramp * 0.62 + gradient
    mix.inputs[1].default_value = 0.20
    nt.links.new(ramp.outputs["Result"], mix.inputs[0])
    nt.links.new(grad.outputs["Value"], mix.inputs[2])
    out = n.new("ShaderNodeMath")
    out.operation = "ADD"
    out.use_clamp = True
    out.inputs[1].default_value = 0.41
    nt.links.new(mix.outputs[0], out.inputs[0])
    return out.outputs[0]


def _three_tone(nt, t, dark, mid, light, far=None, far_shift=-0.42):
    """Mixes dark, mid and light by t. Far limbs slide towards the dark end."""
    n = nt.nodes
    if far is not None:
        sub = n.new("ShaderNodeMath")
        sub.operation = "MULTIPLY_ADD"
        sub.inputs[1].default_value, sub.inputs[2].default_value = far_shift, 0.0
        nt.links.new(far, sub.inputs[0])
        add = n.new("ShaderNodeMath")
        add.operation = "ADD"
        add.use_clamp = True
        nt.links.new(t, add.inputs[0])
        nt.links.new(sub.outputs[0], add.inputs[1])
        t = add.outputs[0]
    cr = n.new("ShaderNodeValToRGB")
    cr.color_ramp.interpolation = "EASE"
    e = cr.color_ramp.elements
    e[0].position, e[0].color = 0.0, lin(dark)
    e[1].position, e[1].color = 1.0, lin(light)
    mid_e = e.new(0.5)
    mid_e.color = lin(mid)
    nt.links.new(t, cr.inputs[0])
    return cr.outputs["Color"]


def _mask(nt, attr, soft=0.0015):
    n = nt.nodes
    a = n.new("ShaderNodeAttribute")
    a.attribute_name = attr
    r = n.new("ShaderNodeMapRange")
    r.interpolation_type = "SMOOTHSTEP"
    r.inputs["From Min"].default_value, r.inputs["From Max"].default_value = -soft, soft
    nt.links.new(a.outputs["Fac"], r.inputs["Value"])
    return r.outputs["Result"]


def _emit(nt, color):
    out = nt.nodes.new("ShaderNodeOutputMaterial")
    em = nt.nodes.new("ShaderNodeEmission")
    nt.links.new(color, em.inputs["Color"])
    nt.links.new(em.outputs[0], out.inputs["Surface"])


def _body_material(palette):
    p = PALETTES[palette]
    mat = bpy.data.materials.new("Body")
    mat.use_nodes = True
    nt = mat.node_tree
    nt.nodes.clear()
    light = _soft_light(nt)
    fa = nt.nodes.new("ShaderNodeAttribute")
    fa.attribute_name = "far"
    far = fa.outputs["Fac"]
    skin = _three_tone(nt, light, SKIN3, SKIN2, SKIN1, far, -0.16)
    cloth = _three_tone(nt, light, p["out3"], p["out2"], p["out1"], far)
    mix = nt.nodes.new("ShaderNodeMixRGB")
    nt.links.new(_mask(nt, "outfit"), mix.inputs["Fac"])
    nt.links.new(skin, mix.inputs["Color1"])
    nt.links.new(cloth, mix.inputs["Color2"])
    # Waistband and hem: a touch darker
    dark = nt.nodes.new("ShaderNodeMixRGB")
    dark.blend_type = "MULTIPLY"
    dark.inputs["Color2"].default_value = lin("C9BEDD")
    nt.links.new(_mask(nt, "trim"), dark.inputs["Fac"])
    nt.links.new(mix.outputs[0], dark.inputs["Color1"])
    hair = nt.nodes.new("ShaderNodeMixRGB")
    nt.links.new(_mask(nt, "hair"), hair.inputs["Fac"])
    nt.links.new(dark.outputs[0], hair.inputs["Color1"])
    nt.links.new(_hair_color(nt, light, palette), hair.inputs["Color2"])
    lid = nt.nodes.new("ShaderNodeMixRGB")
    lid.inputs["Color2"].default_value = lin("A8695A")
    nt.links.new(_mask(nt, "lid", 0.0005), lid.inputs["Fac"])
    nt.links.new(hair.outputs[0], lid.inputs["Color1"])
    _emit(nt, lid.outputs[0])
    return mat


def _hair_color(nt, light, palette):
    """Dark at the nape, the palette's hair tone in the middle, a sheen towards the outfit colour on top."""
    h, o = PALETTES[palette]["hair"], PALETTES[palette]["out3"]
    ch = lambda x, i: int(x[i:i + 2], 16)  # noqa: E731
    dark = "".join(f"{int(ch(h, i) * 0.80):02X}" for i in (0, 2, 4))
    sheen = "".join(f"{int(ch(h, i) * 0.45 + ch(o, i) * 0.55):02X}" for i in (0, 2, 4))
    return _three_tone(nt, light, dark, h, sheen)


def _hair_material(palette):
    mat = bpy.data.materials.new("Hair")
    mat.use_nodes = True
    nt = mat.node_tree
    nt.nodes.clear()
    _emit(nt, _hair_color(nt, _soft_light(nt), palette))
    return mat


def _ellipsoid(name, center, radii, mat, parent_rig, bone):
    bpy.ops.mesh.primitive_uv_sphere_add(segments=48, ring_count=24, radius=1.0, location=center)
    o = bpy.context.active_object
    o.name = name
    o.scale = radii
    bpy.ops.object.shade_smooth()
    o.data.materials.append(mat)
    bpy.context.view_layer.update()
    world = o.matrix_world.copy()
    o.parent, o.parent_type, o.parent_bone = parent_rig, "BONE", bone
    bpy.context.view_layer.update()
    o.matrix_world = world
    bpy.context.view_layer.update()
    return o


def _hair(body, rig, palette, scale):
    """The scalp itself carries the hair (see _paint_fields). Added here: a bun low on the back of the head."""
    skull = _family(rig, "head")
    head_w = _weights(body, lambda n: n in skull)
    co = np.array([v.co[:] for v in body.data.vertices])
    sel = co[head_w > 0.9]
    top_z, back = sel[:, 2].max(), sel[:, 1].max()
    r = 0.043 * scale
    bun = _ellipsoid("HairBun", (0, back + 0.066 * scale, top_z - 0.142 * scale), (r * 0.9, r, r * 0.95), _hair_material(palette), rig, "head")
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
SHARE = {"thigh0": 1.0, "upperarm0": 1.0}  # how much of a limb's swing its short joint bone takes


def pose(fig, aims, hips=None, plant=None, fingers=True):
    """Poses her. aims maps a bone name to an angle, or to (angle, side); other bones keep their rest rotation
    relative to their parent. For "pelvis" (the lean of the lower back), spine, neck and head, 90 means her natural
    upright posture, less leans forward, more leans back. hips is (forward, height) of the point
    between the hip joints in metres. plant maps "foot_l", "hand_r" and so on to (forward, lift): where the
    ankle or wrist is and how far that foot or hand is off the ground. Those limbs are solved so that it
    really rests there. A third value turns a leg out by that many degrees, knee and foot together, as the
    legs do in a squat; forward is still measured in her side view. Without plant, the whole figure is set down on its lowest point."""
    target = {}
    for k, v in (plant or {}).items():
        out = math.radians(v[2]) if len(v) > 2 else 0.0          # turn-out: knee and foot point outwards
        target[k] = [v[0], fig.joint_height[k.split("_")[0]] + v[1], v[1], out if k.endswith("_l") else -out]
    for _ in range(5 if target else 1):
        _apply(fig, aims, hips, target, fingers)
        for k, t in target.items():
            t[1] += t[2] - lowest(fig, fig.end_verts[k])
    if not target:
        fig.rig.location.z -= lowest(fig)
        bpy.context.view_layer.update()


def _turned(angle, out):
    """direction(angle), swung outwards around the vertical by out (radians, positive to her left)."""
    a = math.radians(angle)
    return Vector((math.cos(a) * math.sin(out), -math.cos(a) * math.cos(out), math.sin(a))).normalized()


def _way(pb):
    return (pb.matrix.to_3x3() @ Vector((0, 1, 0))).normalized()


def _want(a):
    return direction(*a) if isinstance(a, tuple) else direction(a)


def _apply(fig, aims, hips, target, fingers):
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
                l1, l2 = fig.full[long], fig.length[LIMBS[end][1]]
                f, z = (t[0] + at.y) / math.cos(t[3]), t[1] - at.z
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
            f, z = (t[0] + at.y) / math.cos(t[3]), t[1] - at.z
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


def extent(fig):
    """(front, back, top) of the posed body in metres: how far forward and back it reaches, and how high."""
    dg = bpy.context.evaluated_depsgraph_get()
    ev = fig.body.evaluated_get(dg)
    mesh = ev.to_mesh()
    co = np.empty(len(mesh.vertices) * 3)
    mesh.vertices.foreach_get("co", co)
    w = (np.array(ev.matrix_world)[:3, :3] @ co.reshape(-1, 3).T).T + np.array(ev.matrix_world.translation)
    ev.to_mesh_clear()
    return float(-w[:, 1].min()), float(-w[:, 1].max()), float(w[:, 2].max())


def lowest(fig, verts=None):
    """Height of the lowest point of the posed body, or of the vertices picked by the mask verts."""
    dg = bpy.context.evaluated_depsgraph_get()
    ev = fig.body.evaluated_get(dg)
    mesh = ev.to_mesh()
    co = np.empty(len(mesh.vertices) * 3)
    mesh.vertices.foreach_get("co", co)
    z = (np.array(ev.matrix_world)[:3, :3] @ co.reshape(-1, 3).T).T[:, 2] + ev.matrix_world.translation.z
    ev.to_mesh_clear()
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
