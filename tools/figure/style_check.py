"""Style check: stills of a few very different poses, to judge the look before anything is animated.
    tools/figure/blender.sh --python tools/figure/style_check.py -- <out dir> [palette] [pose ...]
Writes <out dir>/<pose>.png. Without pose names it renders all of them.
BLOOM_VIEW="<degrees from above>,<turn>" changes the view, for example "10,-5": the camera 10 degrees above
her, and she turned 5 degrees so that a little of her back faces the viewer. BLOOM_RES sets the picture size.
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import figlib as F  # noqa: E402
from poses import POSES, scaled  # noqa: E402

args = sys.argv[sys.argv.index("--") + 1:]
out = os.path.abspath(args[0])
palette = args[1] if len(args) > 1 else "lavender"
names = args[2:] or list(POSES)

F.reset()
fig = F.build_character(palette)
cam = F.setup_render(size=(int(os.environ.get("BLOOM_RES", "900")),) * 2)
view = [float(v) for v in os.environ.get("BLOOM_VIEW", "0,0").split(",")]
missed = []
for name in names:
    aims, hips, plant = POSES[name]
    hips, plant = scaled(fig, hips, plant)
    missed += [name + " " + limb for limb in F.pose(fig, aims, hips, plant)]
    F.turn(fig, cam, *view)
    front, back, top = F.extent(fig)
    cam.location.y = -(front + back) / 2      # centre her in the picture
    F.render(os.path.join(out, name + ".png"))
    F.turn(fig, cam)
    print("WROTE", name, "front %.2f back %.2f top %.2f" % (front, back, top))
if missed:      # a hand or foot that hangs in the air is easy to overlook in the pictures, so the run fails
    print("NOT ON THE FLOOR:", ", ".join(missed))
    sys.exit(1)
