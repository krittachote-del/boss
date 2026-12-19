#!/usr/bin/env python3
"""
Generates the GodBoss assets: geo model, animations and placeholder textures.

  python tools/generate_assets.py

Units: 1 model unit = 1/16 block. Model is built for a 64-unit tall base body
(4 blocks). Pehkui scales it x10 in game -> 40 blocks tall.
Front of the model = -Z (north face). left_* bones are on +X.

Rotation conventions (verified from GeckoLib 4 source, file values are
negated on X/Y when baked):  arm forward = X -90, left arm outward = Z negative,
visually clockwise (seen from the front) = Z positive.
"""
import json, math, os, random
import numpy as np
from PIL import Image, ImageDraw

MOD_ID = "godboss"
ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
ASSETS = os.path.join(ROOT, "src/main/resources/assets", MOD_ID)
ATLAS = 2048
CIRCLE_PX = 1536
CIRCLE_SIZE = 102.4          # 64 blocks at scale x10
CIRCLE_Y = 105.0             # head top (65) + 25 blocks / 10 * 16
RING_C = (0.0, 46.0, 12.0)   # ring centre, behind the torso
R_OUT, R_IN = 31.0, 22.0
DISC_SIZE = 84.0              # vertical magic circle behind the boss
FLOOR_SIZE = 96.0             # magic circle that appears under the feet on death (60 blocks at x10)
random.seed(1337)

# ------------------------------------------------------------------ model
bones, order = {}, []

def add_bone(name, parent, pivot):
    bones[name] = {"name": name, "pivot": [round(v, 3) for v in pivot], "cubes": []}
    if parent:
        bones[name]["parent"] = parent
    order.append(name)

def cube(bone, mat, origin, size, rot=None, pivot=None):
    c = {"mat": mat, "origin": list(origin), "size": list(size)}
    if rot:
        c["rotation"] = list(rot)
        c["pivot"] = list(pivot) if pivot else [origin[i] + size[i] / 2 for i in range(3)]
    bones[bone]["cubes"].append(c)

def box(bone, mat, cx, y0, cz, w, h, d, rot=None, pivot=None):
    cube(bone, mat, [cx - w / 2, y0, cz - d / 2], [w, h, d], rot, pivot)

add_bone("root", None, (0, 0, 0))
add_bone("body", "root", (0, 36, 0))

# --- torso (muscular)
box("body", "cloth", 0, 29.5, 0, 14.5, 7, 7.4)               # hips
box("body", "gold", 0, 35.2, 0, 15.2, 1.8, 8.2)              # belt
box("body", "gold", 0, 34.9, -4.2, 3.6, 2.8, 0.8)            # buckle
box("body", "skin", 0, 36.8, 0, 11.6, 6.4, 6.6)              # abdomen core
for r in range(3):                                           # six-pack
    for sd in (-1, 1):
        box("body", "skin", sd * 2.1, 36.9 + r * 2.1, -3.45, 3.6, 1.9, 0.9)
box("body", "skin", 0, 42.4, 0, 17.6, 6.6, 8.2)              # ribcage
box("body", "skin", 0, 48.2, 0, 20.0, 4.8, 7.6)              # shoulder girdle
for sd in (-1, 1):
    box("body", "skin", sd * 4.9, 44.4, -4.3, 8.2, 5.8, 1.8, rot=[0, 0, sd * 3])    # pecs
    box("body", "skin", sd * 9.4, 40.0, 0.5, 3.4, 9.4, 6.8, rot=[0, 0, sd * 6])     # lats
    box("body", "skin", sd * 4.2, 51.0, 0.2, 6.0, 3.2, 5.4, rot=[0, 0, sd * 26])    # trapezius
    box("body", "gold", sd * 3.0, 50.4, -4.1, 5.2, 1.0, 1.4, rot=[0, 0, sd * 12])   # clavicle plate
box("body", "dark", 0, 45.5, 4.2, 10, 6, 1.0)                # back plate (wing mount)
box("body", "cloth", 0, 17.0, -4.6, 4.0, 18.5, 0.8)          # front sash
box("body", "gold", 0, 16.0, -4.8, 4.4, 1.2, 0.8)

# --- head
add_bone("head", "body", (0, 53.5, 0))
box("head", "skin", 0, 52.0, 0, 5.6, 3.8, 5.0)               # thick neck
box("head", "skin", 0, 55.2, 0, 8.6, 8.6, 8.6)               # skull
box("head", "skin", 0, 54.4, -0.6, 7.4, 2.4, 6.8)            # jaw
box("head", "skin", 0, 54.0, -2.7, 3.2, 1.6, 1.6)            # chin
box("head", "skin", 0, 57.6, -4.9, 1.6, 3.0, 1.4)            # nose
box("head", "skin", 0, 60.8, -4.6, 9.0, 1.1, 1.7)            # brow ridge
box("head", "dark", 0, 56.0, -4.4, 3.4, 0.5, 0.5)            # mouth
for sd in (-1, 1):
    box("head", "eye", sd * 2.4, 59.3, -4.8, 2.8, 1.2, 0.8, rot=[0, 0, sd * 6])
    box("head", "skin", sd * 4.6, 57.0, -0.8, 1.0, 3.2, 2.0)
box("head", "hair", 0, 60.6, 0.4, 9.4, 4.4, 9.8)
box("head", "hair", 0, 63.0, 0.6, 7.2, 2.0, 7.8)
for i in range(7):
    x = -4.2 + i * 1.4
    box("head", "hair", x, 43.0 + abs(i - 3) * 1.4, 4.6 + (3 - abs(i - 3)) * 0.3, 1.9, 19 - abs(i - 3) * 1.4, 1.6,
        rot=[-4 - (i % 3), 0, (i - 3) * 1.5])

# --- arms (thick)
for side, sd in (("left", 1), ("right", -1)):
    cx = sd * 12.6
    add_bone(f"{side}_arm", "body", (cx, 51.0, 0))
    box(f"{side}_arm", "gold", cx + sd * 0.6, 49.0, 0, 9.2, 4.2, 9.2)                # pauldron
    box(f"{side}_arm", "gold", cx + sd * 0.8, 52.4, 0, 7.6, 2.0, 7.6)
    box(f"{side}_arm", "skin", cx, 46.0, 0, 7.4, 5.0, 7.0)                          # deltoid
    box(f"{side}_arm", "skin", cx, 38.6, 0, 6.2, 9.6, 6.0)                          # upper arm
    box(f"{side}_arm", "skin", cx, 41.4, -1.0, 6.8, 5.0, 4.2)                       # biceps
    box(f"{side}_arm", "skin", cx, 40.8, 1.8, 5.6, 6.4, 2.4)                        # triceps
    add_bone(f"{side}_forearm", f"{side}_arm", (cx, 38.6, 0))
    box(f"{side}_forearm", "skin", cx, 28.4, 0, 5.2, 10.4, 5.2)
    box(f"{side}_forearm", "skin", cx, 33.0, -0.2, 5.8, 5.0, 5.6)                   # forearm muscle
    box(f"{side}_forearm", "gold", cx, 29.6, 0, 6.2, 4.4, 6.2)                      # bracer
    box(f"{side}_forearm", "gold", cx, 37.6, 0, 6.4, 1.4, 6.4)
    add_bone(f"{side}_hand", f"{side}_forearm", (cx, 28.4, 0))
    box(f"{side}_hand", "skin", cx, 24.2, 0, 4.8, 4.2, 3.2)
    for i in range(4):
        box(f"{side}_hand", "skin", cx - 1.8 + i * 1.2, 19.8 + (0.6 if i in (1, 2) else 0), 0, 1.0, 4.6, 1.0)
    box(f"{side}_hand", "skin", cx - sd * 2.7, 23.6, -1.0, 1.1, 3.2, 1.1, rot=[0, 0, -sd * 20])

# --- legs (thick)
for side, sd in (("left", 1), ("right", -1)):
    cx = sd * 4.8
    add_bone(f"{side}_leg", "root", (cx, 34.0, 0))
    box(f"{side}_leg", "cloth", cx, 20.0, 0, 8.4, 14.4, 8.2)
    box(f"{side}_leg", "cloth", cx, 27.6, -0.4, 9.0, 6.4, 8.4)
    box(f"{side}_leg", "gold", cx, 18.6, -4.4, 5.6, 3.2, 1.0)
    add_bone(f"{side}_shin", f"{side}_leg", (cx, 20.0, 0))
    box(f"{side}_shin", "skin", cx, 5.8, 0, 6.4, 14.6, 6.4)
    box(f"{side}_shin", "skin", cx, 10.0, 1.8, 6.0, 5.8, 3.4)                       # calf
    box(f"{side}_shin", "gold", cx, 6.6, -0.4, 7.2, 8.0, 6.6)                       # greave
    box(f"{side}_shin", "gold", cx, 18.2, -0.3, 7.0, 1.6, 6.6)
    add_bone(f"{side}_foot", f"{side}_shin", (cx, 5.8, 0))
    box(f"{side}_foot", "skin", cx, 1.2, -1.6, 6.2, 4.2, 8.8)
    box(f"{side}_foot", "gold", cx, 0.0, -1.8, 6.8, 1.2, 9.8)
    for i in range(3):
        box(f"{side}_foot", "skin", cx - 1.9 + i * 1.9, 0.9, -6.6, 1.7, 1.6, 2.0)

# --- cloth
add_bone("robe", "body", (0, 34.0, 0))
for i in range(10):
    x = -9.0 + i * 2.0
    tilt = 3 + (i * 7 % 5)
    box("robe", "cloth", x, 12.5 + (i % 2) * 1.5, -4.6, 2.1, 21.5 - (i % 2) * 1.5, 0.7, rot=[-tilt, 0, 0], pivot=[x, 34, -4.6])
    box("robe", "cloth", x, 10.5 + (i % 3), 4.4, 2.1, 23.5 - (i % 3), 0.7, rot=[tilt, 0, 0], pivot=[x, 34, 4.4])

# --- six pairs of wings (each wing = shaft + 16 barbs, one bone per wing so every wing flaps on its own)
WING_ANGLES = [20, 38, 56, 74, 92, 110]      # degrees clockwise from "up" on the +X wing
WING_LEN = [46, 44, 41, 37, 33, 29]
for k in range(6):
    for side, sd in (("left", 1), ("right", -1)):
        name = f"wing_{side}_{k + 1}"
        rx, ry, rz = sd * 5.2, 48.0 - k * 0.7, 5.8 + k * 0.9
        add_bone(name, "body", (rx, ry, rz))
        L, al = WING_LEN[k], math.radians(WING_ANGLES[k])
        v = (sd * math.sin(al), math.cos(al))
        cube(name, "gold", [rx + v[0] * L / 2 - 1.2, ry + v[1] * L / 2 - L / 2, rz - 0.5], [2.4, L, 1.0],
             [0, 0, sd * WING_ANGLES[k]], [rx + v[0] * L / 2, ry + v[1] * L / 2, rz])
        for j in range(1, 9):
            t = L * (0.06 + 0.115 * j)
            px, py = rx + v[0] * t, ry + v[1] * t
            lb = 12.0 * (1 - 0.5 * t / L) + 3.0
            for sgn in (-1, 1):
                ab = WING_ANGLES[k] + sgn * 38
                abr = math.radians(ab)
                vb = (sd * math.sin(abr), math.cos(abr))
                cxb, cyb = px + vb[0] * lb / 2, py + vb[1] * lb / 2
                cz = rz + 0.32 * sgn
                cube(name, "wing", [cxb - 0.9, cyb - lb / 2, cz - 0.18], [1.8, lb, 0.36], [0, 0, sd * ab], [cxb, cyb, cz])

# --- back rings (every segment is its own bone so the death animation can shatter them)
def build_ring(name, R, thick, depth, n, spike_every, spike_len):
    add_bone(name, "body", RING_C)
    cx, cy, cz = RING_C
    chord = 2 * R * math.sin(math.pi / n) * 1.10
    for i in range(n):
        a = 360.0 * i / n
        r = math.radians(a)
        sx, sy = cx + R * math.sin(r), cy + R * math.cos(r)
        sn = f"{name}_seg_{i:02d}"
        add_bone(sn, name, (sx, sy, cz))
        cube(sn, "ring", [sx - chord / 2, sy - thick / 2, cz - depth / 2], [chord, thick, depth], [0, 0, a], [sx, sy, cz])
        if spike_every and i % spike_every == 0:
            pr = R + thick / 2 + spike_len / 2
            px, py = cx + pr * math.sin(r), cy + pr * math.cos(r)
            cube(sn, "gold", [px - 0.9, py - spike_len / 2, cz - 0.9], [1.8, spike_len, 1.8], [0, 0, a], [px, py, cz])
build_ring("back_ring_outer", R_OUT, 4.0, 3.0, 32, 4, 5.0)
build_ring("back_ring_inner", R_IN, 3.0, 2.4, 28, 4, 3.5)
N_OUT, N_IN = 32, 28

# --- sky magic circle (separate top-level bone: stays in the sky while the boss descends)
add_bone("sky_magic_circle", None, (0, CIRCLE_Y, 0))
cube("sky_magic_circle", "circle", [-CIRCLE_SIZE / 2, CIRCLE_Y, -CIRCLE_SIZE / 2], [CIRCLE_SIZE, 0.4, CIRCLE_SIZE])

# --- vertical magic circle behind the boss (rotates together with the two rings)
add_bone("back_magic_disc", "body", RING_C)
cube("back_magic_disc", "circle_v", [-DISC_SIZE / 2, RING_C[1] - DISC_SIZE / 2, 14.3], [DISC_SIZE, DISC_SIZE, 0.4])

# --- magic circle under the feet (only visible during the death animation)
add_bone("floor_magic_circle", None, (0, 0.3, 0))
cube("floor_magic_circle", "circle", [-FLOOR_SIZE / 2, 0.2, -FLOOR_SIZE / 2], [FLOOR_SIZE, 0.3, FLOOR_SIZE])

# ------------------------------------------------------------------ atlas
class Packer:
    def __init__(self):
        self.free = [(CIRCLE_PX, 0, ATLAS - CIRCLE_PX, ATLAS), (0, CIRCLE_PX, CIRCLE_PX, ATLAS - CIRCLE_PX)]
        self.cache, self.rects = {}, []
    def alloc(self, mat, w, h):
        key = (mat, w, h)
        if key in self.cache:
            return self.cache[key]
        W, H = w + 2, h + 2
        best = None
        for i, (fx, fy, fw, fh) in enumerate(self.free):
            if W <= fw and H <= fh:
                waste = fw * fh - W * H
                if best is None or waste < best[0]:
                    best = (waste, i)
        if best is None:
            raise RuntimeError("atlas full")
        fx, fy, fw, fh = self.free.pop(best[1])
        self.free += [(fx + W, fy, fw - W, H), (fx, fy + H, fw, fh - H)]
        self.free = [r for r in self.free if r[2] > 0 and r[3] > 0]
        rect = (fx + 1, fy + 1, w, h)
        self.cache[key] = rect
        self.rects.append((fx, fy, W, H, mat))
        return rect

def face_dims(size):
    sx, sy, sz = size
    return {"north": (sx, sy), "south": (sx, sy), "east": (sz, sy), "west": (sz, sy), "up": (sx, sz), "down": (sx, sz)}

def is_circle_face(mat, f):
    return (mat == "circle" and f in ("up", "down")) or (mat == "circle_v" and f in ("north", "south"))

def try_pack(K):
    pk = Packer()
    needs = set()
    for b in bones.values():
        for c in b["cubes"]:
            for f, (a, bb) in face_dims(c["size"]).items():
                m = c["mat"]
                if is_circle_face(m, f):
                    continue
                if m.startswith("circle"):
                    m = "dark"
                needs.add((m, max(2, math.ceil(a * K)), max(2, math.ceil(bb * K))))
    for m, w, h in sorted(needs, key=lambda t: -t[1] * t[2]):
        pk.alloc(m, w, h)
    return pk

pk = None
for K in (12, 10, 8, 6, 5, 4):
    try:
        pk = try_pack(K); break
    except RuntimeError:
        continue
print("texture density:", K, "px per model unit;", len(pk.rects), "rects")

geo_bones = []
for name in order:
    b = bones[name]
    out = {"name": name, "pivot": b["pivot"]}
    if "parent" in b:
        out["parent"] = b["parent"]
    cubes = []
    for c in b["cubes"]:
        uv = {}
        for f, (a, bb) in face_dims(c["size"]).items():
            if is_circle_face(c["mat"], f):
                uv[f] = {"uv": [0, 0], "uv_size": [CIRCLE_PX, CIRCLE_PX]}
            else:
                m = "dark" if c["mat"].startswith("circle") else c["mat"]
                x, y, w, h = pk.alloc(m, max(2, math.ceil(a * K)), max(2, math.ceil(bb * K)))
                uv[f] = {"uv": [x, y], "uv_size": [w, h]}
        o = {"origin": [round(v, 3) for v in c["origin"]], "size": [round(v, 3) for v in c["size"]], "uv": uv}
        if "rotation" in c:
            o["pivot"] = [round(v, 3) for v in c["pivot"]]
            o["rotation"] = [round(v, 3) for v in c["rotation"]]
        cubes.append(o)
    if cubes:
        out["cubes"] = cubes
    geo_bones.append(out)

geo = {"format_version": "1.12.0", "minecraft:geometry": [{
    "description": {"identifier": "geometry.godboss.boss", "texture_width": ATLAS, "texture_height": ATLAS,
                    "visible_bounds_width": 140, "visible_bounds_height": 140, "visible_bounds_offset": [0, 52, 0]},
    "bones": geo_bones}]}
os.makedirs(os.path.join(ASSETS, "geo"), exist_ok=True)
with open(os.path.join(ASSETS, "geo/boss_model.geo.json"), "w") as f:
    json.dump(geo, f, separators=(",", ":"))

# ------------------------------------------------------------------ animations
def tk(t): return repr(float(t))
anims = {}
def new(name, length, loop):
    anims[name] = {"loop": loop, "animation_length": length, "bones": {}}
    return anims[name]
def K_(a, bone, chan, frames):
    d = a["bones"].setdefault(bone, {}).setdefault(chan, {})
    for fr in frames:
        t, v = fr[0], [round(x, 3) for x in fr[1]]
        d[tk(t)] = {"vector": v, "easing": fr[2]} if len(fr) > 2 else v
def both(a, chan, f_left, f_right_sign_flip, bone_fmt, mirror_z=True):
    pass
OUT = {"left": -1.0, "right": 1.0}     # Z sign: arm outward
SIN = "easeInOutSine"

# ---- spawn (6 s)
a = new("animation.boss.spawn", 6.0, False)
K_(a, "sky_magic_circle", "scale", [(0, [0.05, 0.05, 0.05]), (1.5, [1, 1, 1], "easeOutCubic"), (6, [1, 1, 1])])
K_(a, "sky_magic_circle", "rotation", [(0, [0, 0, 0]), (6, [0, 30, 0])])
K_(a, "root", "position", [(0, [0, 92, 0]), (1.5, [0, 92, 0]), (5.2, [0, 0, 0], "easeOutCubic"), (6, [0, 0, 0])])
K_(a, "root", "scale", [(0, [0.05, 0.05, 0.05]), (1.5, [0.08, 0.08, 0.08]), (4.0, [1, 1, 1], "easeOutCubic"), (6, [1, 1, 1])])
K_(a, "head", "rotation", [(0, [25, 0, 0]), (5.2, [25, 0, 0]), (6, [0, 0, 0], SIN)])
for sd in ("left", "right"):
    K_(a, f"{sd}_arm", "rotation", [(0, [0, 0, OUT[sd] * 4]), (5.2, [0, 0, OUT[sd] * 4]), (6, [0, 0, OUT[sd] * 8], SIN)])
K_(a, "back_ring_outer", "scale", [(0, [0, 0, 0]), (2.0, [0.05, 0.05, 0.05]), (5.2, [1, 1, 1], "easeOutCubic"), (6, [1, 1, 1])])
K_(a, "back_ring_inner", "scale", [(0, [0, 0, 0]), (2.0, [0.05, 0.05, 0.05]), (5.2, [1, 1, 1], "easeOutCubic"), (6, [1, 1, 1])])
K_(a, "back_ring_outer", "rotation", [(0, [0, 0, 0]), (6, [0, 0, 360])])
K_(a, "back_ring_inner", "rotation", [(0, [0, 0, 0]), (6, [0, 0, -360])])

# ---- idle (8 s loop)
a = new("animation.boss.idle", 8.0, True)
K_(a, "root", "position", [(0, [0, 0, 0]), (4, [0, 2.6, 0], SIN), (8, [0, 0, 0], SIN)])
K_(a, "body", "rotation", [(0, [0, 0, 0]), (4, [1.2, 0, 0.6], SIN), (8, [0, 0, 0], SIN)])
K_(a, "head", "rotation", [(0, [0, 0, 0]), (3, [-2, 4, 0], SIN), (6, [1, -4, 0], SIN), (8, [0, 0, 0], SIN)])
for sd in ("left", "right"):
    K_(a, f"{sd}_arm", "rotation", [(0, [0, 0, OUT[sd] * 8]), (4, [0, 0, OUT[sd] * 11], SIN), (8, [0, 0, OUT[sd] * 8], SIN)])
    K_(a, f"{sd}_forearm", "rotation", [(0, [-8, 0, 0]), (4, [-14, 0, 0], SIN), (8, [-8, 0, 0], SIN)])
    K_(a, f"{sd}_hand", "rotation", [(0, [0, 0, 0]), (4, [-6, 0, 0], SIN), (8, [0, 0, 0], SIN)])
    K_(a, f"{sd}_leg", "rotation", [(0, [3, 0, 0]), (4, [6, 0, 0], SIN), (8, [3, 0, 0], SIN)])
    K_(a, f"{sd}_shin", "rotation", [(0, [-4, 0, 0]), (4, [-9, 0, 0], SIN), (8, [-4, 0, 0], SIN)])
K_(a, "robe", "rotation", [(0, [0, 0, 0]), (2, [3, 0, 1], SIN), (4, [0, 0, 0], SIN), (6, [-3, 0, -1], SIN), (8, [0, 0, 0], SIN)])
K_(a, "back_ring_outer", "rotation", [(0, [0, 0, 0]), (8, [0, 0, 360])])       # clockwise
K_(a, "back_ring_inner", "rotation", [(0, [0, 0, 0]), (8, [0, 0, -360])])      # counter-clockwise
K_(a, "sky_magic_circle", "rotation", [(0, [0, 0, 0]), (8, [0, 30, 0])])       # slow (circle has 12-fold symmetry)

# ---- spatial rip (3 s): arms spread, rings at max speed
a = new("animation.boss.attack_spatial", 3.0, False)
K_(a, "body", "rotation", [(0, [0, 0, 0]), (1.2, [-8, 0, 0], "easeOutCubic"), (2.2, [-8, 0, 0]), (3, [0, 0, 0], SIN)])
K_(a, "head", "rotation", [(0, [0, 0, 0]), (1.2, [-12, 0, 0], SIN), (2.2, [-12, 0, 0]), (3, [0, 0, 0], SIN)])
for sd in ("left", "right"):
    K_(a, f"{sd}_arm", "rotation", [(0, [0, 0, OUT[sd] * 8]), (1.2, [-18, 0, OUT[sd] * 88], "easeOutBack"), (2.2, [-18, 0, OUT[sd] * 88]), (3, [0, 0, OUT[sd] * 8], SIN)])
    K_(a, f"{sd}_forearm", "rotation", [(0, [-8, 0, 0]), (1.2, [0, 0, 0]), (2.2, [0, 0, 0]), (3, [-8, 0, 0])])
    K_(a, f"{sd}_hand", "rotation", [(0, [0, 0, 0]), (1.2, [-25, 0, 0]), (2.2, [-25, 0, 0]), (3, [0, 0, 0])])
K_(a, "back_ring_outer", "rotation", [(0, [0, 0, 0]), (3, [0, 0, 1440], "easeOutQuad")])
K_(a, "back_ring_inner", "rotation", [(0, [0, 0, 0]), (3, [0, 0, -1440], "easeOutQuad")])
K_(a, "back_ring_outer", "scale", [(0, [1, 1, 1]), (1.5, [1.15, 1.15, 1.15], SIN), (3, [1, 1, 1], SIN)])
K_(a, "back_ring_inner", "scale", [(0, [1, 1, 1]), (1.5, [1.15, 1.15, 1.15], SIN), (3, [1, 1, 1], SIN)])
K_(a, "sky_magic_circle", "rotation", [(0, [0, 0, 0]), (3, [0, 180, 0], "easeInOutQuad")])

# ---- beam (3.5 s): right arm pointing forward, circle grows + spins up
a = new("animation.boss.attack_beam", 3.5, False)
K_(a, "body", "rotation", [(0, [0, 0, 0]), (0.8, [3, -12, 0], "easeOutCubic"), (2.8, [3, -12, 0]), (3.5, [0, 0, 0], SIN)])
K_(a, "head", "rotation", [(0, [0, 0, 0]), (0.8, [4, 12, 0]), (2.8, [4, 12, 0]), (3.5, [0, 0, 0], SIN)])
K_(a, "right_arm", "rotation", [(0, [0, 0, 8]), (0.8, [-90, 0, 4], "easeOutBack"), (2.8, [-90, 0, 4]), (3.5, [0, 0, 8], SIN)])
K_(a, "right_forearm", "rotation", [(0, [-8, 0, 0]), (0.8, [0, 0, 0]), (2.8, [0, 0, 0]), (3.5, [-8, 0, 0])])
K_(a, "right_hand", "rotation", [(0, [0, 0, 0]), (0.8, [-10, 0, 0]), (2.8, [-10, 0, 0]), (3.5, [0, 0, 0])])
K_(a, "left_arm", "rotation", [(0, [0, 0, -8]), (0.8, [12, 0, -34], SIN), (2.8, [12, 0, -34]), (3.5, [0, 0, -8], SIN)])
K_(a, "sky_magic_circle", "scale", [(0, [1, 1, 1]), (1.0, [1.5, 1, 1.5], "easeOutCubic"), (2.8, [1.5, 1, 1.5]), (3.5, [1, 1, 1], SIN)])
K_(a, "sky_magic_circle", "rotation", [(0, [0, 0, 0]), (3.5, [0, 720, 0], "easeInQuad")])
K_(a, "back_ring_outer", "rotation", [(0, [0, 0, 0]), (3.5, [0, 0, 720], "easeInQuad")])
K_(a, "back_ring_inner", "rotation", [(0, [0, 0, 0]), (3.5, [0, 0, -720], "easeInQuad")])

# ---- ultimate (5.5 s)
a = new("animation.boss.attack_ultimate", 5.5, False)
K_(a, "root", "position", [(0, [0, 0, 0]), (3.5, [0, 9, 0], "easeOutSine"), (4.0, [0, 9, 0]), (4.4, [0, -1, 0], "easeInCubic"), (5.5, [0, 0, 0], SIN)])
K_(a, "body", "rotation", [(0, [0, 0, 0]), (3.5, [-10, 0, 0], SIN), (4.0, [-10, 0, 0]), (4.4, [22, 0, 0], "easeInCubic"), (5.5, [0, 0, 0], SIN)])
K_(a, "head", "rotation", [(0, [0, 0, 0]), (3.5, [-28, 0, 0], SIN), (4.0, [-28, 0, 0]), (4.4, [18, 0, 0], "easeInCubic"), (5.5, [0, 0, 0], SIN)])
for sd in ("left", "right"):
    K_(a, f"{sd}_arm", "rotation", [(0, [0, 0, OUT[sd] * 8]), (1.6, [0, 0, OUT[sd] * 95], SIN), (3.5, [-6, 0, OUT[sd] * 160], SIN), (4.0, [-6, 0, OUT[sd] * 160]),
                                    (4.4, [-62, 0, OUT[sd] * 14], "easeInCubic"), (5.5, [0, 0, OUT[sd] * 8], SIN)])
    K_(a, f"{sd}_forearm", "rotation", [(0, [-8, 0, 0]), (3.5, [0, 0, 0]), (4.4, [-24, 0, 0]), (5.5, [-8, 0, 0])])
    K_(a, f"{sd}_hand", "rotation", [(0, [0, 0, 0]), (3.5, [-30, 0, 0]), (4.4, [20, 0, 0]), (5.5, [0, 0, 0])])
# rings overlap (inner scaled up to the outer radius) and spin up, then flare
SC = R_OUT / R_IN
K_(a, "back_ring_inner", "scale", [(0, [1, 1, 1]), (3.2, [SC, SC, SC], "easeInOutCubic"), (4.0, [SC * 1.25, SC * 1.25, SC * 1.25], "easeOutCubic"),
                                   (4.4, [SC * 1.4, SC * 1.4, SC * 1.4]), (5.5, [1, 1, 1], SIN)])
K_(a, "back_ring_outer", "scale", [(0, [1, 1, 1]), (3.2, [1, 1, 1]), (4.0, [1.25, 1.25, 1.25], "easeOutCubic"), (4.4, [1.4, 1.4, 1.4]), (5.5, [1, 1, 1], SIN)])
K_(a, "back_ring_outer", "rotation", [(0, [0, 0, 0]), (4.0, [0, 0, 1080], "easeInQuad"), (5.5, [0, 0, 1260], "easeOutQuad")])
K_(a, "back_ring_inner", "rotation", [(0, [0, 0, 0]), (4.0, [0, 0, -1080], "easeInQuad"), (5.5, [0, 0, -1260], "easeOutQuad")])
K_(a, "sky_magic_circle", "scale", [(0, [1, 1, 1]), (3.5, [1.3, 1, 1.3], SIN), (4.4, [1.6, 1, 1.6]), (5.5, [1, 1, 1], SIN)])
K_(a, "sky_magic_circle", "rotation", [(0, [0, 0, 0]), (5.5, [0, 360, 0], "easeInOutQuad")])
K_(a, "robe", "rotation", [(0, [0, 0, 0]), (4.0, [-8, 0, 0], SIN), (4.4, [16, 0, 0]), (5.5, [0, 0, 0], SIN)])

# ---- extra rigs for the new parts: wings (6 pairs), vertical magic disc, floor circle
WINGS = [(f"wing_{sd}_{k + 1}", k, s_) for k in range(6) for sd, s_ in (("left", 1), ("right", -1))]

def flap(a, length, period, amp, base=0.0, step=0.5, per=4):
    n = int(round(length / period * per))
    for name, k, s_ in WINGS:
        fr = [(length * i / n, [0, 0, s_ * (base + (amp + k * 1.2) * math.sin(2 * math.pi * (length * i / n) / period - k * step))], SIN) for i in range(n + 1)]
        K_(a, name, "rotation", fr)

def hold_floor(a):
    K_(a, "floor_magic_circle", "scale", [(0, [0, 0, 0])])

# spawn: wings unfold while flapping, disc grows with the rings
a = anims["animation.boss.spawn"]; hold_floor(a)
flap(a, 6.0, 2.0, 6.0, base=-6)
for name, k, s_ in WINGS:
    K_(a, name, "scale", [(0, [0, 0, 0]), (2.0 + k * 0.2, [0, 0, 0]), (5.2, [1, 1, 1], "easeOutCubic"), (6, [1, 1, 1])])
K_(a, "back_magic_disc", "scale", [(0, [0, 0, 0]), (2.0, [0.05, 0.05, 0.05]), (5.2, [1, 1, 1], "easeOutCubic"), (6, [1, 1, 1])])
K_(a, "back_magic_disc", "rotation", [(0, [0, 0, 0]), (6, [0, 0, 360])])
# idle
a = anims["animation.boss.idle"]; hold_floor(a)
flap(a, 8.0, 4.0, 9.0)
K_(a, "back_magic_disc", "rotation", [(0, [0, 0, 0]), (8, [0, 0, -30])])      # 12-fold symmetric -> seamless loop
# spatial: wings flare up
a = anims["animation.boss.attack_spatial"]; hold_floor(a)
for name, k, s_ in WINGS:
    K_(a, name, "rotation", [(0, [0, 0, 0]), (1.2, [0, 0, s_ * -(22 + k * 2)], "easeOutBack"), (2.2, [0, 0, s_ * -(22 + k * 2)]), (3, [0, 0, 0], SIN)])
K_(a, "back_magic_disc", "rotation", [(0, [0, 0, 0]), (3, [0, 0, 720], "easeOutQuad")])
# beam: fast flutter
a = anims["animation.boss.attack_beam"]; hold_floor(a)
flap(a, 3.5, 1.0, 7.0, base=-8)
K_(a, "back_magic_disc", "rotation", [(0, [0, 0, 0]), (3.5, [0, 0, -360], "easeInQuad")])
# ultimate: wings rise, snap down on the strike
a = anims["animation.boss.attack_ultimate"]; hold_floor(a)
for name, k, s_ in WINGS:
    K_(a, name, "rotation", [(0, [0, 0, 0]), (3.5, [0, 0, s_ * -(34 + k * 2)], SIN), (4.0, [0, 0, s_ * -(34 + k * 2)]), (4.4, [0, 0, s_ * 22], "easeInCubic"), (5.5, [0, 0, 0], SIN)])
K_(a, "back_magic_disc", "scale", [(0, [1, 1, 1]), (3.2, [1.2, 1.2, 1.2], SIN), (4.4, [1.45, 1.45, 1.45]), (5.5, [1, 1, 1], SIN)])
K_(a, "back_magic_disc", "rotation", [(0, [0, 0, 0]), (5.5, [0, 0, 1080], "easeInOutQuad")])

# ---- death (12 s, hold): circle appears under the feet, rings shatter, he falls back slowly and turns to dust
a = new("animation.boss.death", 12.0, "hold_on_last_frame")
rnd = random.Random(99)
for ring, n, R in (("back_ring_outer", N_OUT, R_OUT), ("back_ring_inner", N_IN, R_IN)):
    for i in range(n):
        al = math.radians(360.0 * i / n)
        dx, dy = math.sin(al), math.cos(al)
        dist = rnd.uniform(45, 120)
        t0 = 0.4 + rnd.random() * 0.9
        end = [dx * dist, dy * dist - rnd.uniform(0, 50), rnd.uniform(-30, 70)]
        sn = f"{ring}_seg_{i:02d}"
        K_(a, sn, "position", [(0, [0, 0, 0]), (t0, [0, 0, 0]), (3.6, end, "easeOutCubic"), (6, [end[0] * 1.1, end[1] - 40, end[2] * 1.1])])
        K_(a, sn, "rotation", [(0, [0, 0, 0]), (t0, [0, 0, 0]), (3.6, [rnd.uniform(-540, 540), rnd.uniform(-540, 540), rnd.uniform(-540, 540)], "easeOutCubic")])
        K_(a, sn, "scale", [(0, [1, 1, 1]), (2.6, [1, 1, 1]), (4.2, [0, 0, 0], "easeInQuad")])
K_(a, "back_magic_disc", "scale", [(0, [1, 1, 1]), (1.0, [1.1, 1.1, 1.1]), (2.6, [0, 0, 0], "easeInCubic")])
# the circle under his feet
K_(a, "floor_magic_circle", "scale", [(0, [0, 0, 0]), (1.6, [1, 1, 1], "easeOutCubic"), (11.2, [1, 1, 1]), (12, [0, 0, 0], "easeInCubic")])
K_(a, "floor_magic_circle", "rotation", [(0, [0, 0, 0]), (12, [0, -180, 0], "easeOutQuad")])
# falling: knees buckle, then the whole body tips backwards (root pivots at the feet) and lies on the circle
K_(a, "root", "rotation", [(0, [0, 0, 0]), (2.0, [-3, 0, 0], SIN), (3.6, [-14, 0, 0], "easeInQuad"), (4.6, [-45, 0, 0], "easeInQuad"), (5.6, [-90, 0, 0], "easeInQuad")])
K_(a, "root", "position", [(0, [0, 0, 0]), (2.2, [0, -4, 0], SIN), (4.6, [0, -4, 0]), (5.6, [0, 7, 0], "easeInQuad")])
for sd in ("left", "right"):
    s_ = 1 if sd == "left" else -1
    K_(a, f"{sd}_leg", "rotation", [(0, [3, 0, 0]), (2.2, [-34, 0, 0], SIN)])
    K_(a, f"{sd}_shin", "rotation", [(0, [-4, 0, 0]), (2.2, [60, 0, 0], SIN)])
    K_(a, f"{sd}_arm", "rotation", [(0, [0, 0, OUT[sd] * 8]), (3.0, [-8, 0, OUT[sd] * 30], SIN), (5.6, [10, 0, OUT[sd] * 46], "easeOutCubic")])
    K_(a, f"{sd}_forearm", "rotation", [(0, [-8, 0, 0]), (3.0, [-30, 0, 0], SIN)])
    K_(a, f"{sd}_hand", "rotation", [(0, [0, 0, 0]), (3.0, [-20, 0, 0], SIN)])
K_(a, "body", "rotation", [(0, [0, 0, 0]), (2.0, [-8, 0, 0], SIN), (4.0, [-4, 0, 0], SIN)])
K_(a, "head", "rotation", [(0, [0, 0, 0]), (2.0, [-22, 0, 4], SIN), (5.6, [-30, 0, 10], "easeOutCubic")])
for name, k, s_ in WINGS:                                   # wings droop, then vanish before he lies down
    K_(a, name, "rotation", [(0, [0, 0, 0]), (3.0, [0, 0, s_ * (28 + k * 3)], SIN)])
    K_(a, name, "scale", [(0, [1, 1, 1]), (2.6 + k * 0.18, [1, 1, 1]), (4.6, [0, 0, 0], "easeInCubic")])
K_(a, "sky_magic_circle", "scale", [(0, [1, 1, 1]), (3.0, [1, 1, 1]), (5.0, [0, 0, 0], "easeInCubic")])
K_(a, "sky_magic_circle", "rotation", [(0, [0, 0, 0]), (5, [0, 60, 0], "easeOutQuad")])
# dust: every part shrinks to nothing, head first (server spawns the particles at the same time)
def fade(bone, t0, t1):
    K_(a, bone, "scale", [(0, [1, 1, 1]), (t0, [1, 1, 1]), (t1, [0, 0, 0], "easeInCubic")])
fade("head", 7.0, 9.0)
for sd in ("left", "right"):
    fade(f"{sd}_arm", 7.2, 9.4); fade(f"{sd}_leg", 8.8, 11.6)
fade("body", 8.0, 11.0); fade("robe", 8.0, 10.4)

os.makedirs(os.path.join(ASSETS, "animations"), exist_ok=True)
with open(os.path.join(ASSETS, "animations/boss.animation.json"), "w") as f:
    json.dump({"format_version": "1.8.0", "animations": anims}, f, separators=(",", ":"))

# ------------------------------------------------------------------ textures (placeholders)
def fbm(w, h, rng):
    out = np.zeros((h, w), np.float32)
    for s, amp in ((3, .5), (12, .3), (48, .2)):
        g = rng.random((h // s + 2, w // s + 2)).astype(np.float32)
        im = Image.fromarray((g * 255).astype("uint8")).resize((w, h), Image.BICUBIC)
        out += amp * np.asarray(im, np.float32) / 255
    return out

def lerp(c1, c2, t):
    return np.array(c1, np.float32)[None, None, :] * (1 - t[..., None]) + np.array(c2, np.float32)[None, None, :] * t[..., None]

def paint(mat, w, h, seed):
    rng = np.random.default_rng(seed)
    n = fbm(w, h, rng)
    yy, xx = np.mgrid[0:h, 0:w].astype(np.float32)
    ty = yy / max(1, h - 1)
    rgba = np.zeros((h, w, 4), np.float32)
    rgba[..., 3] = 255
    glow = np.zeros((h, w, 4), np.float32)
    if mat == "skin":
        rgb = lerp((236, 206, 168), (214, 176, 134), ty) + ((n - .5) * 28)[..., None]
    elif mat == "cloth":
        weave = (((xx // 2 + yy // 2) % 2) * 6)[..., None]
        rgb = lerp((250, 246, 230), (226, 218, 192), ty) + ((n - .5) * 22)[..., None] - weave
        edge = np.minimum(np.minimum(xx, w - 1 - xx), np.minimum(yy, h - 1 - yy)) < max(2, min(w, h) * .06)
        rgb[edge] = (222, 178, 74)
    elif mat == "gold":
        rgb = lerp((250, 220, 120), (170, 122, 40), ty) + ((n - .5) * 36)[..., None]
        rgb += (np.sin(xx * .35) * 6)[..., None]
    elif mat == "wing":
        rgb = lerp((255, 250, 232), (240, 205, 120), ty) + ((n - .5) * 24)[..., None] + (np.sin(xx * 1.3) * 6)[..., None]
    elif mat == "hair":
        rgb = np.array((252, 238, 176), np.float32)[None, None, :] + ((n - .5) * 30)[..., None] + (np.sin(xx * .8) * 10)[..., None]
    elif mat == "dark":
        rgb = np.array((52, 42, 36), np.float32)[None, None, :] + ((n - .5) * 16)[..., None]
    elif mat == "eye":
        rgb = np.full((h, w, 3), 255, np.float32)
        glow[..., :3] = 255; glow[..., 3] = 255
    elif mat == "ring":
        rgb = lerp((246, 212, 104), (168, 120, 38), ty) + ((n - .5) * 34)[..., None]
        im = Image.fromarray(np.clip(rgb, 0, 255).astype("uint8")).convert("RGBA")
        gl = Image.new("RGBA", (w, h), (0, 0, 0, 0))
        d, g = ImageDraw.Draw(im), ImageDraw.Draw(gl)
        g.rectangle([0, int(h * .42), w, int(h * .58)], fill=(255, 226, 120, 230))      # glowing groove
        d.rectangle([0, int(h * .42), w, int(h * .58)], fill=(255, 240, 170, 255))
        for _ in range(max(3, w // 14)):                                                  # engraved runes
            x = random.randint(0, max(1, w - 3)); yv = random.choice((int(h * .15), int(h * .75)))
            d.line([x, yv, x + random.randint(2, 6), yv + random.randint(-4, 4)], fill=(120, 80, 20, 255), width=max(1, h // 30))
        return np.asarray(im, np.uint8), np.asarray(gl, np.uint8)
    else:
        rgb = np.full((h, w, 3), 128, np.float32)
    rgba[..., :3] = rgb
    return np.clip(rgba, 0, 255).astype("uint8"), np.clip(glow, 0, 255).astype("uint8")

def circle_img():
    S = CIRCLE_PX * 2
    im = Image.new("RGBA", (S, S), (0, 0, 0, 0)); gl = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    c = S // 2
    gold, bright = (255, 208, 70, 255), (255, 240, 160, 255)
    def both(fn):
        fn(ImageDraw.Draw(im), gold); fn(ImageDraw.Draw(gl), bright)
    def circ(r, wd):
        both(lambda d, col: d.ellipse([c - r, c - r, c + r, c + r], outline=col, width=wd))
    def pt(r, a): return (c + r * math.sin(a), c - r * math.cos(a))
    ImageDraw.Draw(im).ellipse([c - 1480, c - 1480, c + 1480, c + 1480], fill=(255, 200, 60, 34))
    for r, wd in ((1500, 26), (1440, 8), (1380, 14), (1140, 8), (1100, 20), (780, 12), (560, 10), (300, 14)):
        circ(r, wd)
    for k in range(12):                                   # 12 identical runes -> 12-fold symmetry
        a = math.radians(k * 30)
        def rune(d, col, a=a):
            for r0, r1, off in ((1180, 1340, 0), (1220, 1300, 26), (1220, 1300, -26)):
                pa = (pt(r0, a + math.radians(off / 10)), pt(r1, a + math.radians(off / 10)))
                d.line([*pa[0], *pa[1]], fill=col, width=14)
            d.ellipse([*(v - 22 for v in pt(1260, a)), *(v + 22 for v in pt(1260, a))], outline=col, width=8)
        both(rune)
    pts = [pt(1100, math.radians(k * 30)) for k in range(12)]
    def star(d, col):
        for k in range(12):
            d.line([*pts[k], *pts[(k + 5) % 12]], fill=col, width=10)
        d.polygon(pts, outline=col)
    both(star)
    def inner(d, col):
        for k in range(12):
            a = math.radians(k * 30 + 15)
            d.line([*pt(300, a), *pt(780, a)], fill=col, width=8)
            x, y = pt(540, math.radians(k * 30))
            d.ellipse([x - 40, y - 40, x + 40, y + 40], outline=col, width=8)
        d.ellipse([c - 120, c - 70, c + 120, c + 70], outline=col, width=12)
        d.ellipse([c - 36, c - 36, c + 36, c + 36], fill=col)
    both(inner)
    return im.resize((CIRCLE_PX, CIRCLE_PX), Image.LANCZOS), gl.resize((CIRCLE_PX, CIRCLE_PX), Image.LANCZOS)

tex = Image.new("RGBA", (ATLAS, ATLAS), (0, 0, 0, 0)); glow = Image.new("RGBA", (ATLAS, ATLAS), (0, 0, 0, 0))
ci, cg = circle_img(); tex.paste(ci, (0, 0)); glow.paste(cg, (0, 0))
for i, (x, y, w, h, mat) in enumerate(pk.rects):
    rgba, g = paint(mat, w, h, i)
    tex.paste(Image.fromarray(rgba, "RGBA"), (x, y))
    if g.any():
        glow.paste(Image.fromarray(g, "RGBA"), (x, y))
os.makedirs(os.path.join(ASSETS, "textures/entity"), exist_ok=True)
tex.save(os.path.join(ASSETS, "textures/entity/boss.png"))
glow.save(os.path.join(ASSETS, "textures/entity/boss_glowmask.png"))

# ------------------------------------------------------------------ quick front-view preview (debug)
def preview(path):
    S, sc = 900, 7.0
    im = Image.new("RGB", (S, S), (24, 20, 30)); d = ImageDraw.Draw(im)
    def P(x, y): return (S / 2 + x * sc * 0.55, S - 20 - y * sc * 0.55 + 0)
    cols = {"skin": (230, 200, 160), "cloth": (240, 235, 215), "gold": (230, 180, 60), "ring": (255, 215, 90), "hair": (250, 235, 170),
            "eye": (255, 255, 255), "dark": (60, 50, 45), "circle": (255, 210, 80)}
    items = []
    for b in bones.values():
        for c in b["cubes"]:
            items.append(c)
    items.sort(key=lambda c: -(c["origin"][2] + c["size"][2] / 2))      # back first
    for c in items:
        o, s = c["origin"], c["size"]
        pts = [(o[0], o[1]), (o[0] + s[0], o[1]), (o[0] + s[0], o[1] + s[1]), (o[0], o[1] + s[1])]
        if "rotation" in c:
            pv, ang = c["pivot"], -math.radians(c["rotation"][2])        # file-space angle = -value
            pts = [(pv[0] + (x - pv[0]) * math.cos(ang) - (y - pv[1]) * math.sin(ang), pv[1] + (x - pv[0]) * math.sin(ang) + (y - pv[1]) * math.cos(ang)) for x, y in pts]
        if c["mat"].startswith("circle"):
            continue
        d.polygon([P(x, y) for x, y in pts], fill=cols.get(c["mat"], (200, 200, 200)), outline=(40, 30, 20))
    im.save(path)
preview(os.path.join(ROOT, "tools/preview_front.png"))
print("bones:", len(order), "cubes:", sum(len(b['cubes']) for b in bones.values()))
print("done")
