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
import json, math, os, random, sys
import numpy as np
from PIL import Image, ImageDraw

MOD_ID = "godboss"
VARIANT = os.environ.get("GB_VARIANT", "p1")     # p1 = golden form, p2 = white form (python tools/generate_all.py builds both)
P2 = VARIANT == "p2"
SUF = "2" if P2 else ""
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

if P2:
    # small glowing magic circles that spin around the arms
    for side, sd in (("left", 1), ("right", -1)):
        cx = sd * 12.6
        add_bone(f"{side}_arm_circle", f"{side}_arm", (cx, 42.0, 0))
        cube(f"{side}_arm_circle", "circle", [cx - 13, 42.0, -13], [26, 0.3, 26])
        add_bone(f"{side}_forearm_circle", f"{side}_forearm", (cx, 31.0, 0))
        cube(f"{side}_forearm_circle", "circle", [cx - 10, 31.0, -10], [20, 0.3, 20])
    # the Minecraft world he holds and crushes in THE WORLD IS END (a tiny block-planet)
    add_bone("held_world", "body", (0, 50, -22))
    cube("held_world", "stone", [-8, 42, -30], [16, 5, 16])
    cube("held_world", "dirt", [-8, 47, -30], [16, 8, 16])
    cube("held_world", "grass", [-8.1, 55, -30.1], [16.2, 3, 16.2])
    cube("held_world", "water", [-5.5, 58.05, -27.5], [6, 0.3, 6])
    cube("held_world", "log", [2.2, 58, -23.5], [1.8, 5, 1.8])
    cube("held_world", "leaf", [0.2, 62, -25.5], [5.8, 4.5, 5.8])
    cube("held_world", "cloud", [-6, 66, -26], [9, 2, 5])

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
                    m = "clear"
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
                m = "clear" if c["mat"].startswith("circle") else c["mat"]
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
    "description": {"identifier": f"geometry.godboss.boss{SUF}", "texture_width": ATLAS, "texture_height": ATLAS,
                    "visible_bounds_width": 140, "visible_bounds_height": 140, "visible_bounds_offset": [0, 52, 0]},
    "bones": geo_bones}]}
os.makedirs(os.path.join(ASSETS, "geo"), exist_ok=True)
with open(os.path.join(ASSETS, f"geo/boss{SUF}_model.geo.json"), "w") as f:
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

def shatter_rings(a, t_min=0.4, t_rng=0.9, t_end=3.6):
    rnd = random.Random(99)
    for ring, n in (("back_ring_outer", N_OUT), ("back_ring_inner", N_IN)):
        for i in range(n):
            al = math.radians(360.0 * i / n)
            dx, dy = math.sin(al), math.cos(al)
            dist = rnd.uniform(45, 120)
            t0 = t_min + rnd.random() * t_rng
            end = [dx * dist, dy * dist - rnd.uniform(0, 50), rnd.uniform(-30, 70)]
            sn = f"{ring}_seg_{i:02d}"
            K_(a, sn, "position", [(0, [0, 0, 0]), (t0, [0, 0, 0]), (t_end, end, "easeOutCubic"), (t_end + 2.4, [end[0] * 1.1, end[1] - 40, end[2] * 1.1])])
            K_(a, sn, "rotation", [(0, [0, 0, 0]), (t0, [0, 0, 0]), (t_end, [rnd.uniform(-540, 540), rnd.uniform(-540, 540), rnd.uniform(-540, 540)], "easeOutCubic")])
            K_(a, sn, "scale", [(0, [1, 1, 1]), (t_end - 1.0, [1, 1, 1]), (t_end + 0.6, [0, 0, 0], "easeInQuad")])

def fade(a, bone, t0, t1):
    K_(a, bone, "scale", [(0, [1, 1, 1]), (t0, [1, 1, 1]), (t1, [0, 0, 0], "easeInCubic")])

def floor_circle(a, appear, vanish_from, length):
    K_(a, "floor_magic_circle", "scale", [(0, [0, 0, 0]), (appear, [1, 1, 1], "easeOutCubic"), (vanish_from, [1, 1, 1]), (length, [0, 0, 0], "easeInCubic")])
    K_(a, "floor_magic_circle", "rotation", [(0, [0, 0, 0]), (length, [0, -180, 0], "easeOutQuad")])

def scaled_copy(src, dst, factor, loop):
    import copy
    d = copy.deepcopy(anims[src])
    d["animation_length"] = d["animation_length"] * factor
    d["loop"] = loop
    for bn in d["bones"].values():
        for chan, frames in list(bn.items()):
            bn[chan] = {tk(float(t) * factor): v for t, v in frames.items()}
    anims[dst] = d

if not P2:
    # ---- PHASE-1 DEATH (10 s, hold): kneels on one knee, collapses forward, dissolves into the air
    a = new("animation.boss.death", 10.0, "hold_on_last_frame")
    shatter_rings(a)
    floor_circle(a, 1.6, 9.2, 10.0)
    K_(a, "back_magic_disc", "scale", [(0, [1, 1, 1]), (1.0, [1.1, 1.1, 1.1], SIN), (2.6, [0, 0, 0], "easeInCubic")])
    K_(a, "sky_magic_circle", "scale", [(0, [1, 1, 1]), (3.0, [1, 1, 1]), (5.0, [0, 0, 0], "easeInCubic")])
    K_(a, "sky_magic_circle", "rotation", [(0, [0, 0, 0]), (5, [0, 60, 0], "easeOutQuad")])
    K_(a, "root", "position", [(0, [0, 0, 0]), (2.5, [0, -19.6, 0], "easeInOutSine"), (4.2, [0, -19.6, 0]), (5.5, [0, 8, 0], "easeInQuad")])
    K_(a, "root", "rotation", [(0, [0, 0, 0]), (3.0, [4, 0, 0], SIN), (4.2, [30, 0, 0], "easeInQuad"), (5.5, [90, 0, 0], "easeInQuad")])
    K_(a, "left_leg", "rotation", [(0, [3, 0, 0]), (2.5, [-88, 0, 0], SIN)])          # left foot planted in front ...
    K_(a, "left_shin", "rotation", [(0, [-4, 0, 0]), (2.5, [88, 0, 0], SIN)])
    K_(a, "right_leg", "rotation", [(0, [3, 0, 0]), (2.5, [-6, 0, 0], SIN)])          # ... right knee on the ground
    K_(a, "right_shin", "rotation", [(0, [-4, 0, 0]), (2.5, [96, 0, 0], SIN)])
    K_(a, "left_arm", "rotation", [(0, [0, 0, -8]), (2.5, [-40, 0, -8], SIN), (4.2, [-60, 0, -10]), (5.5, [-125, 0, -12], "easeInQuad")])
    K_(a, "left_forearm", "rotation", [(0, [-8, 0, 0]), (2.5, [-50, 0, 0], SIN)])
    K_(a, "right_arm", "rotation", [(0, [0, 0, 8]), (2.5, [6, 0, 10], SIN), (4.2, [-60, 0, 10]), (5.5, [-125, 0, 12], "easeInQuad")])
    K_(a, "body", "rotation", [(0, [0, 0, 0]), (2.5, [14, 0, 0], SIN)])
    K_(a, "head", "rotation", [(0, [0, 0, 0]), (2.5, [32, 0, 0], SIN), (5.5, [10, 0, 0])])
    for name, k, s_ in WINGS:                                   # wings droop, then dissolve
        K_(a, name, "rotation", [(0, [0, 0, 0]), (3.5, [0, 0, s_ * (30 + k * 3)], SIN)])
        K_(a, name, "scale", [(0, [1, 1, 1]), (5.8 + k * 0.15, [1, 1, 1]), (7.8, [0, 0, 0], "easeInCubic")])
    fade(a, "head", 6.2, 8.2)
    for sd in ("left", "right"):
        fade(a, f"{sd}_arm", 6.4, 8.6); fade(a, f"{sd}_leg", 7.6, 9.8)
    fade(a, "body", 7.0, 9.6); fade(a, "robe", 6.8, 9.0)
else:
    # ---- PHASE-2 animations
    scaled_copy("animation.boss.spawn", "animation.boss.transform", 8.0 / 6.0, "hold_on_last_frame")
    for bn in ("left_arm_circle", "right_arm_circle", "left_forearm_circle", "right_forearm_circle"):
        K_(anims["animation.boss.transform"], bn, "scale", [(0, [0, 0, 0]), (4.5, [0, 0, 0]), (7.4, [1, 1, 1], "easeOutBack"), (8, [1, 1, 1])])

    # THE WORLD IS END (14 s): lifts the Minecraft world between his hands, crushes it at 10.0 s (= server tick 200)
    a = new("animation.boss.world_end", 14.0, False); hold_floor(a)
    IN = {"left": 1.0, "right": -1.0}
    for sd in ("left", "right"):
        K_(a, f"{sd}_arm", "rotation", [(0, [0, 0, OUT[sd] * 8]), (2.5, [-75, 0, IN[sd] * 12], "easeOutCubic"), (8.0, [-75, 0, IN[sd] * 12]),
                                        (10.0, [-78, 0, IN[sd] * 26], "easeInQuad"), (10.25, [-30, 0, OUT[sd] * 95], "easeOutBack"),
                                        (12.0, [-20, 0, OUT[sd] * 70], SIN), (14, [0, 0, OUT[sd] * 8], SIN)])
        K_(a, f"{sd}_forearm", "rotation", [(0, [-8, 0, 0]), (2.5, [-12, 0, 0]), (10.0, [-22, 0, 0]), (10.25, [0, 0, 0]), (14, [-8, 0, 0], SIN)])
        K_(a, f"{sd}_hand", "rotation", [(0, [0, 0, 0]), (2.5, [-20, 0, 0]), (10.0, [-48, 0, 0]), (10.25, [0, 0, 0]), (14, [0, 0, 0])])
    K_(a, "held_world", "scale", [(0, [0, 0, 0]), (1.5, [0.02, 0.02, 0.02]), (5.0, [1, 1, 1], "easeOutBack"), (8.0, [1, 1, 1]),
                                  (10.0, [0.72, 0.72, 0.72], "easeInQuad"), (10.2, [1.7, 1.7, 1.7], "easeOutQuad"), (10.4, [0, 0, 0], "easeInCubic"), (14, [0, 0, 0])])
    K_(a, "held_world", "rotation", [(0, [0, 0, 0]), (10, [0, 720, 0])])
    jr = random.Random(5)
    pos = [(0, [0, -8, 0]), (5.0, [0, 2, 0], "easeOutCubic"), (8.0, [0, 2, 0])]
    t = 8.1
    while t < 10.0:
        pos.append((t, [jr.uniform(-1.4, 1.4), 2 + jr.uniform(-1.2, 1.2), jr.uniform(-1.4, 1.4)])); t += 0.1
    pos.append((10.0, [0, 2, 0]))
    K_(a, "held_world", "position", pos)
    K_(a, "body", "rotation", [(0, [0, 0, 0]), (5, [8, 0, 0], SIN), (10, [14, 0, 0]), (10.25, [-14, 0, 0], "easeOutBack"), (14, [0, 0, 0], SIN)])
    K_(a, "head", "rotation", [(0, [0, 0, 0]), (4, [18, 0, 0], SIN), (10, [24, 0, 0]), (10.25, [-30, 0, 0], "easeOutBack"), (14, [0, 0, 0], SIN)])
    K_(a, "root", "position", [(0, [0, 0, 0]), (5, [0, 6, 0], SIN), (10, [0, 6, 0]), (10.25, [0, 4, 0]), (14, [0, 0, 0], SIN)])
    for name, k, s_ in WINGS:
        K_(a, name, "rotation", [(0, [0, 0, 0]), (5, [0, 0, s_ * -(20 + k * 2)], SIN), (10, [0, 0, s_ * -(30 + k * 2)]),
                                 (10.25, [0, 0, s_ * -(60 + k * 3)], "easeOutBack"), (14, [0, 0, 0], SIN)])
    K_(a, "back_ring_outer", "rotation", [(0, [0, 0, 0]), (14, [0, 0, 1440], "easeInOutQuad")])
    K_(a, "back_ring_inner", "rotation", [(0, [0, 0, 0]), (14, [0, 0, -1440], "easeInOutQuad")])
    K_(a, "back_magic_disc", "rotation", [(0, [0, 0, 0]), (14, [0, 0, 720], "easeInOutQuad")])
    K_(a, "sky_magic_circle", "rotation", [(0, [0, 0, 0]), (14, [0, 360, 0], "easeInOutQuad")])
    K_(a, "sky_magic_circle", "scale", [(0, [1, 1, 1]), (8, [1.3, 1, 1.3], SIN), (10.25, [1.8, 1, 1.8]), (14, [1, 1, 1], SIN)])

    # FINAL DEATH (12 s, hold): staggers, panics, rings shatter, dissolves into white sparks
    a = new("animation.boss.final_death", 12.0, "hold_on_last_frame")
    shatter_rings(a, 1.0, 1.5, 4.6)
    floor_circle(a, 1.6, 11.2, 12.0)
    K_(a, "back_magic_disc", "scale", [(0, [1, 1, 1]), (1.0, [1.15, 1.15, 1.15], SIN), (3.2, [0, 0, 0], "easeInCubic")])
    K_(a, "sky_magic_circle", "scale", [(0, [1, 1, 1]), (4.0, [1, 1, 1]), (6.0, [0, 0, 0], "easeInCubic")])
    K_(a, "root", "rotation", [(0, [0, 0, 0]), (1.5, [-4, 0, 3]), (3, [-10, 0, -3]), (5, [-18, 0, 2], SIN), (12, [-20, 0, 0])])
    K_(a, "root", "position", [(0, [0, 0, 0]), (5, [0, 10, 0], SIN), (12, [0, 22, 0], "easeInSine")])
    K_(a, "head", "rotation", [(0, [0, 0, 0]), (2, [-28, 0, 0], SIN)])
    K_(a, "body", "rotation", [(0, [0, 0, 0]), (3, [-10, 0, 0], SIN)])
    tr = random.Random(11)
    for sd in ("left", "right"):
        fr = [(0, [0, 0, OUT[sd] * 8])]
        t = 0.25
        while t < 5.0:
            fr.append((t, [-20 + tr.uniform(-8, 8), 0, OUT[sd] * (60 + tr.uniform(-18, 18))])); t += 0.25
        K_(a, f"{sd}_arm", "rotation", fr)
        fade(a, f"{sd}_arm", 7.5, 10.0); fade(a, f"{sd}_leg", 9.0, 11.8)
    flap(a, 6.0, 0.6, 16, base=-10)
    for name, k, s_ in WINGS:
        K_(a, name, "scale", [(0, [1, 1, 1]), (6.0 + k * 0.15, [1, 1, 1]), (8.0, [0, 0, 0], "easeInCubic")])
    fade(a, "head", 7.0, 9.5); fade(a, "body", 8.0, 11.4); fade(a, "robe", 8.0, 10.5)
    for bn in ("left_arm_circle", "right_arm_circle", "left_forearm_circle", "right_forearm_circle"):
        K_(a, bn, "scale", [(0, [1, 1, 1]), (6.0, [1, 1, 1]), (8.5, [0, 0, 0], "easeInCubic")])

    # ---- three new phase-2 powers
    def wings_pose(a, t_in, t_hold, t_out, amp, extra=2):
        for name, k, s_ in WINGS:
            K_(a, name, "rotation", [(0, [0, 0, 0]), (t_in, [0, 0, s_ * -(amp + k * extra)], SIN), (t_hold, [0, 0, s_ * -(amp + k * extra)]), (t_out, [0, 0, 0], SIN)])
    def spin_all(a, L, turns_out=6, turns_in=-6, turns_disc=3):
        K_(a, "back_ring_outer", "rotation", [(0, [0, 0, 0]), (L, [0, 0, 360 * turns_out], "easeInOutQuad")])
        K_(a, "back_ring_inner", "rotation", [(0, [0, 0, 0]), (L, [0, 0, 360 * turns_in], "easeInOutQuad")])
        K_(a, "back_magic_disc", "rotation", [(0, [0, 0, 0]), (L, [0, 0, 360 * turns_disc], "easeInOutQuad")])
        K_(a, "sky_magic_circle", "rotation", [(0, [0, 0, 0]), (L, [0, 360 * turns_disc, 0], "easeInOutQuad")])

    # 1) summon the celestial dragon (20 s): arms to the sky while the rift opens and the dragon flies
    a = new("animation.boss.summon_dragon", 20.0, "hold_on_last_frame"); hold_floor(a)
    for sd in ("left", "right"):
        K_(a, f"{sd}_arm", "rotation", [(0, [0, 0, OUT[sd] * 8]), (2.0, [-10, 0, OUT[sd] * 150], "easeOutCubic"), (16.0, [-10, 0, OUT[sd] * 150]), (19.0, [0, 0, OUT[sd] * 8], SIN), (20, [0, 0, OUT[sd] * 8])])
        K_(a, f"{sd}_forearm", "rotation", [(0, [-8, 0, 0]), (2.0, [0, 0, 0]), (16.0, [0, 0, 0]), (19.0, [-8, 0, 0], SIN)])
        K_(a, f"{sd}_hand", "rotation", [(0, [0, 0, 0]), (2.0, [-30, 0, 0]), (16.0, [-30, 0, 0]), (19.0, [0, 0, 0], SIN)])
    K_(a, "body", "rotation", [(0, [0, 0, 0]), (2.0, [-10, 0, 0], SIN), (16.0, [-10, 0, 0]), (19.0, [0, 0, 0], SIN)])
    K_(a, "head", "rotation", [(0, [0, 0, 0]), (2.0, [-32, 0, 0], SIN), (16.0, [-32, 0, 0]), (19.0, [0, 0, 0], SIN)])
    K_(a, "root", "position", [(0, [0, 0, 0]), (3.0, [0, 5, 0], SIN), (16.0, [0, 5, 0]), (19.0, [0, 0, 0], SIN)])
    wings_pose(a, 3.0, 16.0, 19.0, 36)
    spin_all(a, 20.0, 5, -5, 2)
    K_(a, "sky_magic_circle", "scale", [(0, [1, 1, 1]), (3.0, [1.4, 1, 1.4], SIN), (16.0, [1.4, 1, 1.4]), (19.0, [1, 1, 1], SIN)])

    # 2) air punch (7 s): the fist lands at 2.0 s (= server tick 40)
    a = new("animation.boss.air_punch", 7.0, "hold_on_last_frame"); hold_floor(a)
    K_(a, "right_arm", "rotation", [(0, [0, 0, 8]), (1.7, [55, 0, 18], "easeOutCubic"), (1.8, [55, 0, 18]), (2.0, [-95, 0, 2], "easeInQuad"), (3.2, [-95, 0, 2]), (5.0, [-20, 0, 8], SIN), (7, [0, 0, 8], SIN)])
    K_(a, "right_forearm", "rotation", [(0, [-8, 0, 0]), (1.7, [-95, 0, 0]), (2.0, [0, 0, 0], "easeInQuad"), (3.2, [0, 0, 0]), (5.0, [-8, 0, 0], SIN)])
    K_(a, "right_hand", "rotation", [(0, [0, 0, 0]), (1.7, [-40, 0, 0]), (2.0, [-10, 0, 0]), (5.0, [0, 0, 0])])
    K_(a, "left_arm", "rotation", [(0, [0, 0, -8]), (1.7, [-60, 0, -20], SIN), (3.5, [-60, 0, -20]), (5.5, [0, 0, -8], SIN)])
    K_(a, "left_forearm", "rotation", [(0, [-8, 0, 0]), (1.7, [-80, 0, 0], SIN), (3.5, [-80, 0, 0]), (5.5, [-8, 0, 0], SIN)])
    K_(a, "body", "rotation", [(0, [0, 0, 0]), (1.7, [2, -28, 0], "easeOutCubic"), (2.0, [8, 24, 0], "easeInQuad"), (3.2, [8, 24, 0]), (5.0, [0, 0, 0], SIN)])
    K_(a, "head", "rotation", [(0, [0, 0, 0]), (1.7, [4, -20, 0]), (2.0, [10, 20, 0], "easeInQuad"), (5.0, [0, 0, 0], SIN)])
    K_(a, "root", "position", [(0, [0, 0, 0]), (1.7, [0, 0, 4]), (2.0, [0, 0, -10], "easeInQuad"), (3.2, [0, 0, -10]), (5.0, [0, 0, 0], SIN)])
    K_(a, "left_leg", "rotation", [(0, [3, 0, 0]), (1.7, [-14, 0, 0], SIN), (3.2, [-14, 0, 0]), (5.0, [3, 0, 0], SIN)])
    K_(a, "right_leg", "rotation", [(0, [3, 0, 0]), (1.7, [12, 0, 0], SIN), (3.2, [12, 0, 0]), (5.0, [3, 0, 0], SIN)])
    for name, k, s_ in WINGS:
        K_(a, name, "rotation", [(0, [0, 0, 0]), (1.7, [0, 0, s_ * (10 + k)], SIN), (2.0, [0, 0, s_ * -(50 + k * 3)], "easeOutBack"), (3.2, [0, 0, s_ * -(50 + k * 3)]), (5.0, [0, 0, 0], SIN)])
    spin_all(a, 7.0, 3, -3, 1)

    # 3) cosmos (28 s): creates a world, a black hole and universes, then throws them at Minecraft
    a = new("animation.boss.cosmos", 28.0, "hold_on_last_frame"); hold_floor(a)
    IN = {"left": 1.0, "right": -1.0}
    for sd in ("left", "right"):
        fr = [(0, [0, 0, OUT[sd] * 8]), (2.5, [-70, 0, IN[sd] * 14], "easeOutCubic")]
        t = 3.25
        while t < 9.0:
            fr.append((t, [-70 + (12 if int(t / 0.75) % 2 else -12), 0, IN[sd] * (14 + (10 if int(t / 0.75) % 2 else -4))], SIN)); t += 0.75
        t0 = 9.0 if sd == "right" else 9.6
        while t0 < 23.5:
            fr += [(t0, [-25, 0, IN[sd] * 10], SIN), (t0 + 0.2, [-112, 0, IN[sd] * 4], "easeInQuad"), (t0 + 0.7, [-70, 0, IN[sd] * 14], SIN)]
            t0 += 1.2
        fr.sort(key=lambda f: f[0])
        clean = []
        for f in fr:
            if not clean or f[0] > clean[-1][0] + 1e-6: clean.append(f)
        clean += [(25.0, [-20, 0, OUT[sd] * 20], SIN), (28.0, [0, 0, OUT[sd] * 8], SIN)]
        K_(a, f"{sd}_arm", "rotation", clean)
        K_(a, f"{sd}_forearm", "rotation", [(0, [-8, 0, 0]), (2.5, [-25, 0, 0]), (9.0, [-25, 0, 0]), (24.0, [-25, 0, 0]), (28, [-8, 0, 0], SIN)])
        K_(a, f"{sd}_hand", "rotation", [(0, [0, 0, 0]), (2.5, [-35, 0, 0]), (24.0, [-35, 0, 0]), (28, [0, 0, 0], SIN)])
    twist = [(0, [0, 0, 0]), (3.0, [0, 0, 0])]
    for i, t in enumerate([9.2 + 0.6 * j for j in range(25)]): twist.append((t, [4, 14 if i % 2 else -14, 0], SIN))
    twist.append((28, [0, 0, 0], SIN)); K_(a, "body", "rotation", twist)
    K_(a, "head", "rotation", [(0, [0, 0, 0]), (3.0, [-14, 0, 0], SIN), (24.0, [-14, 0, 0]), (28, [0, 0, 0], SIN)])
    K_(a, "root", "position", [(0, [0, 0, 0]), (4.0, [0, 8, 0], SIN), (24.0, [0, 8, 0]), (27, [0, 0, 0], SIN)])
    wings_pose(a, 4.0, 24.0, 27.0, 42)
    spin_all(a, 28.0, 8, -8, 4)
    K_(a, "sky_magic_circle", "scale", [(0, [1, 1, 1]), (4.0, [1.5, 1, 1.5], SIN), (24.0, [1.5, 1, 1.5]), (27.0, [1, 1, 1], SIN)])

    # 4) ETERNAL HEAVEN domain (36 s hold): arms spread wide, palms up, the dome opens around him
    a = new("animation.boss.domain", 36.0, "hold_on_last_frame"); hold_floor(a)
    for sd in ("left", "right"):
        sway = [(0, [0, 0, OUT[sd] * 8]), (2.5, [-5, 0, OUT[sd] * 115], "easeOutCubic")]
        t = 5.5
        while t < 33.0:
            sway.append((t, [-5 + (6 if int(t / 3) % 2 else -2), 0, OUT[sd] * (115 + (8 if int(t / 3) % 2 else -6))], SIN)); t += 3.0
        sway += [(33.0, [-5, 0, OUT[sd] * 115]), (36.0, [0, 0, OUT[sd] * 8], SIN)]
        K_(a, f"{sd}_arm", "rotation", sway)
        K_(a, f"{sd}_forearm", "rotation", [(0, [-8, 0, 0]), (2.5, [0, 0, 0]), (33, [0, 0, 0]), (36, [-8, 0, 0], SIN)])
        K_(a, f"{sd}_hand", "rotation", [(0, [0, 0, 0]), (2.5, [-50, 0, 0]), (33, [-50, 0, 0]), (36, [0, 0, 0], SIN)])
    K_(a, "body", "rotation", [(0, [0, 0, 0]), (3, [-12, 0, 0], SIN), (33, [-12, 0, 0]), (36, [0, 0, 0], SIN)])
    K_(a, "head", "rotation", [(0, [0, 0, 0]), (3, [-36, 0, 0], SIN), (33, [-36, 0, 0]), (36, [0, 0, 0], SIN)])
    K_(a, "root", "position", [(0, [0, 0, 0]), (4, [0, 10, 0], SIN), (7, [0, 12, 0], SIN), (10, [0, 10, 0], SIN), (33, [0, 10, 0]), (36, [0, 0, 0], SIN)])
    wings_pose(a, 4.0, 33.0, 36.0, 46, 1)
    spin_all(a, 36.0, 4, -4, 2)
    K_(a, "sky_magic_circle", "scale", [(0, [1, 1, 1]), (4.0, [1.6, 1, 1.6], SIN), (33.0, [1.6, 1, 1.6]), (36.0, [1, 1, 1], SIN)])

    # when the domain breaks he is shaken, not hurt (5 s hold)
    a = new("animation.boss.domain_break", 5.0, "hold_on_last_frame"); hold_floor(a)
    K_(a, "body", "rotation", [(0, [0, 0, 0]), (1.0, [18, 0, 0], "easeOutCubic"), (5, [10, 0, 0], SIN)])
    K_(a, "head", "rotation", [(0, [0, 0, 0]), (1.0, [34, 0, 0], "easeOutCubic"), (5, [20, 0, 0], SIN)])
    for sd in ("left", "right"):
        K_(a, f"{sd}_arm", "rotation", [(0, [0, 0, OUT[sd] * 115]), (1.2, [-10, 0, OUT[sd] * 24], "easeOutCubic"), (5, [0, 0, OUT[sd] * 12], SIN)])
    for name, k, s_ in WINGS:
        K_(a, name, "rotation", [(0, [0, 0, s_ * -(46 + k)]), (1.5, [0, 0, s_ * (24 + k * 2)], "easeOutCubic"), (5, [0, 0, s_ * (10 + k)], SIN)])

    import copy
    anims["animation.boss.death"] = copy.deepcopy(anims["animation.boss.final_death"])

    # spinning arm circles in every phase-2 animation, held world hidden unless it is used
    CIRCLES = ("left_arm_circle", "right_arm_circle", "left_forearm_circle", "right_forearm_circle")
    for an, d in anims.items():
        length = d["animation_length"]
        turns = max(1, round(length / 4))
        for i, bn in enumerate(CIRCLES):
            if "rotation" not in d["bones"].get(bn, {}):
                K_(d, bn, "rotation", [(0, [0, 0, 0]), (length, [0, 360 * turns * (1 if i % 2 == 0 else -1), 0])])
        if "held_world" not in d["bones"]:
            K_(d, "held_world", "scale", [(0, [0, 0, 0])])

os.makedirs(os.path.join(ASSETS, "animations"), exist_ok=True)
with open(os.path.join(ASSETS, f"animations/boss{SUF}.animation.json"), "w") as f:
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

PAL = {
    "skin":  ((242, 242, 248), (214, 216, 228)) if P2 else ((236, 206, 168), (214, 176, 134)),
    "cloth": ((252, 252, 255), (226, 228, 240)) if P2 else ((250, 246, 230), (226, 218, 192)),
    "gold":  ((236, 238, 248), (150, 154, 176)) if P2 else ((250, 220, 120), (170, 122, 40)),
    "wing":  ((255, 255, 255), (214, 220, 240)) if P2 else ((255, 250, 232), (240, 205, 120)),
    "ring":  ((26, 26, 36), (8, 8, 12)) if P2 else ((246, 212, 104), (168, 120, 38)),
}
TRIM = (40, 40, 56) if P2 else (222, 178, 74)
HAIR = (252, 252, 255) if P2 else (252, 238, 176)
DARK = (10, 10, 14) if P2 else (52, 42, 36)
GROOVE = (200, 180, 255) if P2 else (255, 240, 170)

def paint(mat, w, h, seed):
    rng = np.random.default_rng(seed)
    n = fbm(w, h, rng)
    yy, xx = np.mgrid[0:h, 0:w].astype(np.float32)
    ty = yy / max(1, h - 1)
    rgba = np.zeros((h, w, 4), np.float32)
    rgba[..., 3] = 255
    glow = np.zeros((h, w, 4), np.float32)
    noise = ((n - .5) * 28)[..., None]
    if mat == "clear":
        return np.zeros((h, w, 4), np.uint8), np.zeros((h, w, 4), np.uint8)
    if mat == "skin":
        rgb = lerp(*PAL["skin"], ty) + noise
    elif mat == "cloth":
        weave = (((xx // 2 + yy // 2) % 2) * 6)[..., None]
        rgb = lerp(*PAL["cloth"], ty) + noise * .8 - weave
        edge = np.minimum(np.minimum(xx, w - 1 - xx), np.minimum(yy, h - 1 - yy)) < max(2, min(w, h) * .06)
        rgb[edge] = TRIM
    elif mat == "gold":
        rgb = lerp(*PAL["gold"], ty) + noise * 1.3 + (np.sin(xx * .35) * 6)[..., None]
    elif mat == "wing":
        rgb = lerp(*PAL["wing"], ty) + noise * .9 + (np.sin(xx * 1.3) * 6)[..., None]
    elif mat == "hair":
        rgb = np.array(HAIR, np.float32)[None, None, :] + noise + (np.sin(xx * .8) * 10)[..., None]
    elif mat == "dark":
        rgb = np.array(DARK, np.float32)[None, None, :] + noise * .5
    elif mat == "eye":
        rgb = np.full((h, w, 3), 255, np.float32)
        glow[..., :3] = 255; glow[..., 3] = 255
    elif mat in ("stone", "dirt", "grass", "log", "leaf", "water", "cloud"):
        base = {"stone": (125, 125, 130), "dirt": (121, 85, 58), "grass": (96, 160, 62), "log": (102, 78, 48),
                "leaf": (52, 128, 44), "water": (50, 100, 220), "cloud": (250, 250, 252)}[mat]
        blocky = np.kron(rng.random((max(1, h // 6 + 1), max(1, w // 6 + 1))), np.ones((6, 6)))[:h, :w]
        rgb = np.array(base, np.float32)[None, None, :] + ((blocky - .5) * 40)[..., None]
    elif mat == "ring":
        rgb = lerp(*PAL["ring"], ty) + noise * (.5 if P2 else 1.2)
        im = Image.fromarray(np.clip(rgb, 0, 255).astype("uint8")).convert("RGBA")
        gl = Image.new("RGBA", (w, h), (0, 0, 0, 0))
        d, g = ImageDraw.Draw(im), ImageDraw.Draw(gl)
        g.rectangle([0, int(h * .42), w, int(h * .58)], fill=GROOVE + (230,))      # glowing groove (colour comes from the base texture)
        d.rectangle([0, int(h * .42), w, int(h * .58)], fill=GROOVE + (255,))
        for _ in range(max(3, w // 14)):                                            # engraved runes
            x = random.randint(0, max(1, w - 3)); yv = random.choice((int(h * .15), int(h * .75)))
            d.line([x, yv, x + random.randint(2, 6), yv + random.randint(-4, 4)], fill=(120, 80, 20, 255) if not P2 else (150, 130, 220, 255), width=max(1, h // 30))
        return np.asarray(im, np.uint8), np.asarray(gl, np.uint8)
    else:
        rgb = np.full((h, w, 3), 128, np.float32)
    rgba[..., :3] = rgb
    return np.clip(rgba, 0, 255).astype("uint8"), np.clip(glow, 0, 255).astype("uint8")

def circle_img():
    """12-fold symmetric magic circle. Hard (aliased) alpha only: the entity render type is 'cutout', which cannot blend."""
    S = CIRCLE_PX * 2
    c = S // 2
    shapes = []
    def pt(r, a): return (c + r * math.sin(a), c - r * math.cos(a))
    def E(r, wd): shapes.append(("e", [c - r, c - r, c + r, c + r], wd))
    def L(p, q, wd): shapes.append(("l", [*p, *q], wd))
    def O(p, rad, wd): shapes.append(("e", [p[0] - rad, p[1] - rad, p[0] + rad, p[1] + rad], wd))
    for r, wd in ((1500, 26), (1440, 8), (1380, 14), (1140, 8), (1100, 20), (780, 12), (560, 10), (300, 14)):
        E(r, wd)
    for k in range(12):
        a = math.radians(k * 30)
        for r0, r1, off in ((1180, 1340, 0), (1220, 1300, 26), (1220, 1300, -26)):
            L(pt(r0, a + math.radians(off / 10)), pt(r1, a + math.radians(off / 10)), 14)
        O(pt(1260, a), 22, 8)
        L(pt(300, a + math.radians(15)), pt(780, a + math.radians(15)), 8)
        O(pt(540, a), 40, 8)
        p1, p2 = pt(1100, a), pt(1100, a + math.radians(150))
        L(p1, p2, 10)                                       # {12/5} star
        L(pt(1100, a), pt(1100, a + math.radians(30)), 10)  # 12-gon
    shapes.append(("e", [c - 120, c - 70, c + 120, c + 70], 12))
    shapes.append(("f", [c - 36, c - 36, c + 36, c + 36], 0))

    def render(im, col, scale):
        d = ImageDraw.Draw(im)
        for kind, a, wd in shapes:
            w = max(2, int(wd * scale))
            if kind == "e": d.ellipse(a, outline=col, width=w)
            elif kind == "l": d.line(a, fill=col, width=w)
            else: d.ellipse(a, fill=col)

    im = Image.new("RGBA", (S, S), (0, 0, 0, 0)); gl = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    if P2:
        ImageDraw.Draw(im).ellipse([c - 1510, c - 1510, c + 1510, c + 1510], fill=(4, 4, 8, 255))   # solid black disc
        render(im, (170, 150, 255, 255), 1.0)               # violet-white rim lines ...
        render(im, (4, 4, 8, 255), 0.55)                    # ... with a black core, so the circle reads as black with glowing edges
        render(gl, (210, 190, 255, 255), 1.0)
        ImageDraw.Draw(gl).ellipse([c - 1480, c - 1480, c + 1480, c + 1480], fill=(0, 0, 0, 0))
        render(gl, (210, 190, 255, 255), 1.0)
    else:
        render(im, (255, 208, 70, 255), 1.0)
        render(gl, (255, 240, 160, 255), 1.0)
    out = []
    for img in (im, gl):
        img = img.resize((CIRCLE_PX, CIRCLE_PX), Image.LANCZOS)
        arr = np.asarray(img).copy()
        solid = arr[..., 3] > 96                              # binarise alpha: no semi-transparent edge pixels
        arr[..., 3] = np.where(solid, 255, 0)
        colour = np.array((170, 150, 255) if P2 else (255, 208, 70), np.uint8)
        arr[~solid, :3] = colour                               # colour-bleed: transparent texels never darken an edge
        out.append(Image.fromarray(arr, "RGBA"))
    return out[0], out[1]

tex = Image.new("RGBA", (ATLAS, ATLAS), (0, 0, 0, 0)); glow = Image.new("RGBA", (ATLAS, ATLAS), (0, 0, 0, 0))
ci, cg = circle_img(); tex.paste(ci, (0, 0)); glow.paste(cg, (0, 0))
for i, (x, y, w, h, mat) in enumerate(pk.rects):
    rgba, g = paint(mat, w, h, i)
    tex.paste(Image.fromarray(rgba, "RGBA"), (x, y))
    if g.any():
        glow.paste(Image.fromarray(g, "RGBA"), (x, y))
os.makedirs(os.path.join(ASSETS, "textures/entity"), exist_ok=True)
tex.save(os.path.join(ASSETS, f"textures/entity/boss{SUF}.png"))
glow.save(os.path.join(ASSETS, f"textures/entity/boss{SUF}_glowmask.png"))
print(VARIANT, "bones:", len(order), "cubes:", sum(len(b['cubes']) for b in bones.values()), "density:", K)
