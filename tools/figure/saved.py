"""Runs a script of this folder on the saved character instead of building one with MPFB, which then is not needed:
    tools/figure/blender.sh tools/figure/character.blend --python tools/figure/saved.py -- <script> <its arguments>
for example  ... saved.py -- style_check.py <out dir> lavender squat
character.blend is the body all accepted pictures come from. It was saved in November, so build() removes what the
pipeline did differently then (hair, volumes, colours) and puts the present look on, with the code of figlib.py.
"""
import os
import sys

import bpy
import numpy as np
from mathutils import Quaternion

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
sys.dont_write_bytecode = True
import figlib as F  # noqa: E402


def lid(co, eye, ez, s):
    """The painted eyelid and brow, for an eye at `eye` (how far forward)."""
    y, z = co[:, 1], co[:, 2]
    a = np.minimum(.0017 * s - np.abs(np.hypot(y - eye, z - (ez + .010 * s)) - .013 * s), .010 * s - np.abs(y - eye))
    a = np.minimum(a, (ez + .004 * s) - z)
    b = np.minimum(.0022 * s - np.abs(z - (ez + .026 * s - 9.0 / s * (y - eye + .002) ** 2)), .014 * s - np.abs(y - eye + .002))
    return np.minimum(np.maximum(a, b), np.abs(co[:, 0]) - .012)


def find_eye(body, rig, s):
    """The eye's place is not stored, but the painted lid is: find the place that paints the same lid."""
    co = np.array([v.co[:] for v in body.data.vertices])
    skull = F._family(rig, "head")
    head = F._weights(body, lambda n: n in skull) > .9
    ez = co[head][:, 2].max() - .115 * s
    want = np.empty(len(co), dtype=np.float32)
    body.data.attributes["lid"].data.foreach_get("value", want)

    def error(eye):
        return float(np.abs(lid(co, eye, ez, s) - want)[head].mean())
    front = co[head][:, 1].min()
    eye = min(np.arange(front, front + .08, .001), key=error)
    eye = min(np.arange(eye - .001, eye + .001, .00002), key=error)
    return np.array([0, eye, ez])


def build(palette="lavender"):
    """Stands in for figlib.build_character."""
    body, rig = bpy.data.objects["Body"], bpy.data.objects["Skeleton"]
    for ob in (body, rig):
        ob.animation_data_clear()
    rig.rotation_euler = rig.location = (0, 0, 0)
    for bone in rig.pose.bones:
        bone.rotation_mode, bone.rotation_quaternion, bone.location = "QUATERNION", Quaternion(), (0, 0, 0)
        bone.scale = (F.BONE_SCALE.get(bone.name, 1.0),) * 3
    bpy.data.objects.remove(bpy.data.objects["HairBun"])
    eye = find_eye(body, rig, body.modifiers["HairVolume"].strength / 0.034)
    body.vertex_groups.remove(body.vertex_groups["hairvol"])
    for m in list(body.modifiers):
        if m.name in ("GluteLow", "GluteMid", "GluteHigh", "HipSide", "ThighFront", "BackHollow", "Smooth"):
            body.modifiers.remove(m)
        elif m.name == "ThighTaper":
            m.strength = 0.04
    F._shape_chest(body, rig)
    scale = F._paint_fields(body, rig, eye)
    body.modifiers["HairVolume"].vertex_group = "hairvol"
    body.modifiers["HairVolume"].strength = F.HAIR_VOLUME * scale
    F._bend_volume(body, rig)
    F._wrist_volume(body, rig)
    F._fabric(body)
    smooth = body.modifiers.new("Smooth", "SUBSURF")
    smooth.levels = smooth.render_levels = 1
    smooth.show_viewport = False
    body.data.materials.clear()
    body.data.materials.append(F._body_material(palette))
    parts = F._hair(body, rig, palette, scale)
    F._set_lengths(rig)
    return F.Figure(body, rig, parts)


F.reset = lambda: None      # would empty the opened file
F.build_character = build
script = os.path.join(HERE, sys.argv.pop(sys.argv.index("--") + 1))
with open(script) as f:
    exec(compile(f.read(), script, "exec"), {"__file__": script, "__name__": "__main__"})
