#!/usr/bin/env python3
"""
Generates the 3D skill models (no vanilla particles): celestial dragon, dimensional crack, shockwave, sky shard,
black hole, universe, big bang, planet. One shared atlas for all fx (fx.png) and one for the dragon (dragon.png).
Model units are 1/16 block; the renderers scale them (see GodBossClientSetup).
"""
import json, math, os, random
import numpy as np
from PIL import Image, ImageDraw

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
ASSETS = os.path.join(ROOT, "src/main/resources/assets/godboss")
random.seed(2024)
rng0 = np.random.default_rng(7)

# ------------------------------------------------------------------ tiny model / atlas toolkit
class Model:
    def __init__(self, ident):
        self.ident, self.bones, self.order = ident, {}, []
    def bone(self, name, parent=None, pivot=(0, 0, 0), rot=None):
        b = {"name": name, "pivot": [round(v, 3) for v in pivot], "cubes": []}
        if parent: b["parent"] = parent
        if rot: b["rotation"] = list(rot)
        self.bones[name] = b; self.order.append(name)
    def cube(self, bone, mat, origin, size, rot=None, pivot=None):
        c = {"mat": mat, "origin": list(origin), "size": list(size)}
        if rot:
            c["rotation"] = list(rot)
            c["pivot"] = list(pivot) if pivot else [origin[i] + size[i] / 2 for i in range(3)]
        self.bones[bone]["cubes"].append(c)
    def box(self, bone, mat, cx, cy, cz, w, h, d, rot=None):
        self.cube(bone, mat, [cx - w / 2, cy - h / 2, cz - d / 2], [w, h, d], rot)
    def ncubes(self): return sum(len(b["cubes"]) for b in self.bones.values())

def ring_xy(m, bone, R, n, h, depth, mat, cx=0.0, cy=0.0, cz=0.0, spike_mat=None, spike_every=0, spike_len=0):
    """Ring in the XY plane; cube value z = +alpha is the verified clockwise convention."""
    chord = 2 * R * math.sin(math.pi / n) * 1.12 + 0.2
    for i in range(n):
        a = 360.0 * i / n; r = math.radians(a)
        x, y = cx + R * math.sin(r), cy + R * math.cos(r)
        m.cube(bone, mat, [x - chord / 2, y - h / 2, cz - depth / 2], [chord, h, depth], [0, 0, a], [x, y, cz])
        if spike_every and i % spike_every == 0:
            pr = R + h / 2 + spike_len / 2
            px, py = cx + pr * math.sin(r), cy + pr * math.cos(r)
            m.cube(bone, spike_mat or mat, [px - 0.9, py - spike_len / 2, cz - 0.9], [1.8, spike_len, 1.8], [0, 0, a], [px, py, cz])

def sphere(m, bone, R, mat_fn, layers=9, seg=16, thick=None):
    """Latitude/longitude 'sphere' made from tangent-aligned cubes."""
    thick = thick or max(1.2, R * 0.16)
    for j in range(layers):
        phi = math.radians(-90 + 180 * (j + 0.5) / layers)
        r, y = R * math.cos(phi), R * math.sin(phi)
        h = R * math.pi / layers * 1.3 + 0.3
        ch = max(1.0, 2 * r * math.sin(math.pi / seg) * 1.2 + 0.2)
        for i in range(seg):
            az = 2 * math.pi * i / seg
            x, z = r * math.sin(az), r * math.cos(az)
            m.cube(bone, mat_fn(j, i), [x - ch / 2, y - h / 2, z - thick / 2], [ch, h, thick], [0, math.degrees(az), 0], [x, y, z])

class Packer:
    def __init__(self, size, circle_px=0):
        self.size, self.circle_px, self.cache, self.rects = size, circle_px, {}, []
        c = circle_px
        self.free = [(c, 0, size - c, size), (0, c, c, size - c)] if c else [(0, 0, size, size)]
    def alloc(self, mat, w, h):
        key = (mat, w, h)
        if key in self.cache: return self.cache[key]
        W, H = w + 2, h + 2
        best = None
        for i, (fx, fy, fw, fh) in enumerate(self.free):
            if W <= fw and H <= fh:
                waste = fw * fh - W * H
                if best is None or waste < best[0]: best = (waste, i)
        if best is None: raise RuntimeError("atlas full")
        fx, fy, fw, fh = self.free.pop(best[1])
        self.free += [(fx + W, fy, fw - W, H), (fx, fy + H, fw, fh - H)]
        self.free = [r for r in self.free if r[2] > 0 and r[3] > 0]
        rect = (fx + 1, fy + 1, w, h); self.cache[key] = rect; self.rects.append((fx, fy, W, H, mat))
        return rect

def faces(size):
    sx, sy, sz = size
    return {"north": (sx, sy), "south": (sx, sy), "east": (sz, sy), "west": (sz, sy), "up": (sx, sz), "down": (sx, sz)}

def circle_face(mat, f): return (mat == "circle" and f in ("up", "down")) or (mat == "circle_v" and f in ("north", "south"))

def pack_and_write(models, atlas, circle_px, tex_name, paint, circle_fn=None, bounds=(200, 200, (0, 0, 0))):
    pk = None
    for K in (12, 10, 8, 6, 5, 4, 3):
        try:
            pk = Packer(atlas, circle_px); need = set()
            for m in models:
                for b in m.bones.values():
                    for c in b["cubes"]:
                        for f, (a, bb) in faces(c["size"]).items():
                            mt = c["mat"]
                            if circle_face(mt, f): continue
                            if mt.startswith("circle"): mt = "clear"
                            need.add((mt, max(2, math.ceil(a * K)), max(2, math.ceil(bb * K))))
            for mt, w, h in sorted(need, key=lambda t: -t[1] * t[2]): pk.alloc(mt, w, h)
            break
        except RuntimeError:
            pk = None
    assert pk, "atlas too small"
    for m in models:
        gb = []
        for name in m.order:
            b = m.bones[name]; out = {"name": name, "pivot": b["pivot"]}
            if "parent" in b: out["parent"] = b["parent"]
            if "rotation" in b: out["rotation"] = b["rotation"]
            cubes = []
            for c in b["cubes"]:
                uv = {}
                for f, (a, bb) in faces(c["size"]).items():
                    if circle_face(c["mat"], f):
                        uv[f] = {"uv": [0, 0], "uv_size": [circle_px, circle_px]}
                    else:
                        mt = "clear" if c["mat"].startswith("circle") else c["mat"]
                        x, y, w, h = pk.alloc(mt, max(2, math.ceil(a * K)), max(2, math.ceil(bb * K)))
                        uv[f] = {"uv": [x, y], "uv_size": [w, h]}
                o = {"origin": [round(v, 3) for v in c["origin"]], "size": [round(v, 3) for v in c["size"]], "uv": uv}
                if "rotation" in c:
                    o["pivot"] = [round(v, 3) for v in c["pivot"]]; o["rotation"] = [round(v, 3) for v in c["rotation"]]
                cubes.append(o)
            if cubes: out["cubes"] = cubes
            gb.append(out)
        geo = {"format_version": "1.12.0", "minecraft:geometry": [{"description": {
            "identifier": f"geometry.godboss.{m.ident}", "texture_width": atlas, "texture_height": atlas,
            "visible_bounds_width": bounds[0], "visible_bounds_height": bounds[1], "visible_bounds_offset": list(bounds[2])}, "bones": gb}]}
        os.makedirs(os.path.join(ASSETS, "geo"), exist_ok=True)
        with open(os.path.join(ASSETS, f"geo/{m.ident}.geo.json"), "w") as fh: json.dump(geo, fh, separators=(",", ":"))
    tex = Image.new("RGBA", (atlas, atlas), (0, 0, 0, 0)); glow = Image.new("RGBA", (atlas, atlas), (0, 0, 0, 0))
    if circle_fn:
        ci, cg = circle_fn(circle_px); tex.paste(ci, (0, 0)); glow.paste(cg, (0, 0))
    for i, (x, y, w, h, mat) in enumerate(pk.rects):
        rgba, g = paint(mat, w, h, i)
        tex.paste(Image.fromarray(rgba, "RGBA"), (x, y))
        if g.any(): glow.paste(Image.fromarray(g, "RGBA"), (x, y))
    os.makedirs(os.path.join(ASSETS, "textures/entity"), exist_ok=True)
    tex.save(os.path.join(ASSETS, f"textures/entity/{tex_name}.png")); glow.save(os.path.join(ASSETS, f"textures/entity/{tex_name}_glowmask.png"))
    print(tex_name, "density", K, "rects", len(pk.rects), "cubes", sum(m.ncubes() for m in models))

# ------------------------------------------------------------------ painting
def fbm(w, h, rng):
    out = np.zeros((h, w), np.float32)
    for s, amp in ((3, .5), (12, .3), (48, .2)):
        g = rng.random((h // s + 2, w // s + 2)).astype(np.float32)
        out += amp * np.asarray(Image.fromarray((g * 255).astype("uint8")).resize((w, h), Image.BICUBIC), np.float32) / 255
    return out

def lerp(c1, c2, t):
    return np.array(c1, np.float32)[None, None, :] * (1 - t[..., None]) + np.array(c2, np.float32)[None, None, :] * t[..., None]

SOLID = {  # material -> (colour A, colour B, glows?)
    "hole": ((0, 0, 0), (0, 0, 0), False), "disc_a": ((255, 150, 40), (255, 245, 210), True), "jet": ((150, 120, 255), (230, 220, 255), True),
    "uni_core": ((30, 20, 90), (110, 60, 190), False), "star": ((255, 250, 220), (255, 255, 255), True), "arm": ((190, 160, 255), (255, 230, 255), True),
    "bang": ((255, 255, 255), (255, 250, 230), True), "bang2": ((255, 220, 110), (255, 250, 200), True), "wire": ((170, 215, 255), (255, 255, 255), True),
    "ocean": ((28, 84, 200), (60, 130, 230), False), "land": ((52, 150, 64), (120, 180, 70), False), "ice": ((230, 245, 255), (255, 255, 255), False),
    "cloud": ((245, 248, 255), (255, 255, 255), False), "edge": ((255, 235, 190), (255, 255, 255), True),
    "scale": ((246, 246, 252), (214, 218, 232), False), "belly": ((255, 244, 214), (240, 220, 180), False), "gold": ((255, 214, 92), (186, 136, 40), False),
    "horn": ((255, 238, 176), (214, 176, 90), False), "claw": ((255, 220, 110), (200, 150, 50), False), "mane": ((255, 226, 120), (255, 246, 190), True),
    "heaven": ((255, 250, 214), (255, 228, 150), True), "glass": ((214, 242, 255), (245, 252, 255), False),
    "eye": ((255, 255, 255), (255, 255, 255), True), "dark": ((30, 24, 30), (50, 40, 46), False), "tooth": ((255, 255, 250), (235, 235, 225), False),
}

def paint(mat, w, h, seed):
    rng = np.random.default_rng(seed)
    if mat == "clear": return np.zeros((h, w, 4), np.uint8), np.zeros((h, w, 4), np.uint8)
    n = fbm(w, h, rng); yy, xx = np.mgrid[0:h, 0:w].astype(np.float32); ty = yy / max(1, h - 1)
    rgba = np.zeros((h, w, 4), np.float32); rgba[..., 3] = 255; glow = np.zeros((h, w, 4), np.float32)
    if mat == "void":
        rgb = np.full((h, w, 3), 3, np.float32) + (n[..., None] * 14)
        stars = rng.random((h, w)) > 0.985
        rgb[stars] = 255; glow[stars, :3] = 255; glow[stars, 3] = 255
    elif mat == "shard":
        rgb = lerp((38, 28, 74), (110, 80, 190), ty) + ((n - .5) * 40)[..., None]
        edge = np.minimum(np.minimum(xx, w - 1 - xx), np.minimum(yy, h - 1 - yy)) < max(1, min(w, h) * .12)
        rgb[edge] = (255, 240, 255); glow[edge, :3] = 255; glow[edge, 3] = 255
    elif mat == "glass":
        rgb = lerp((200, 232, 250), (250, 254, 255), np.clip(ty * .5 + n * .7, 0, 1))
        edge = np.minimum(np.minimum(xx, w - 1 - xx), np.minimum(yy, h - 1 - yy)) < max(1, min(w, h) * .1)
        rgb[edge] = (255, 255, 255); glow[edge, :3] = 255; glow[edge, 3] = 255
    elif mat == "heaven":
        rgb = lerp((255, 252, 224), (255, 226, 140), np.clip(ty * .5 + n * .8, 0, 1))
        rays = (np.sin(xx * .35 + yy * .12) > .93)
        rgb[rays] = (255, 255, 255)
        glow[..., :3] = rgb; glow[..., 3] = 255                        # the whole dome is emissive white-gold
    elif mat in SOLID:
        a, b, g = SOLID[mat]
        rgb = lerp(a, b, np.clip(ty * .6 + n * .6, 0, 1))
        if mat == "scale":
            rgb -= (((xx % 6 < 1) | (yy % 6 < 1)) * 10)[..., None]
        if g: glow[..., :3] = rgb; glow[..., 3] = 255
        if mat == "mane": glow[..., 3] = 150
    else:
        rgb = np.full((h, w, 3), 128, np.float32)
    rgba[..., :3] = rgb
    return np.clip(rgba, 0, 255).astype("uint8"), np.clip(glow, 0, 255).astype("uint8")

def gold_circle(size):
    S = size * 2; c = S // 2; k = S / 3072.0
    im = Image.new("RGBA", (S, S), (0, 0, 0, 0)); gl = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    def pt(r, a): return (c + r * k * math.sin(a), c - r * k * math.cos(a))
    def draw(d, col):
        for r, wd in ((1500, 28), (1380, 14), (1100, 22), (780, 14), (300, 16)):
            d.ellipse([c - r * k, c - r * k, c + r * k, c + r * k], outline=col, width=max(2, int(wd * k)))
        for i in range(12):
            a = math.radians(i * 30)
            d.line([*pt(1180, a), *pt(1340, a)], fill=col, width=max(2, int(16 * k)))
            d.line([*pt(1100, a), *pt(1100, a + math.radians(150))], fill=col, width=max(2, int(11 * k)))
            d.line([*pt(300, a + .26), *pt(780, a + .26)], fill=col, width=max(2, int(9 * k)))
            x, y = pt(540, a); d.ellipse([x - 40 * k, y - 40 * k, x + 40 * k, y + 40 * k], outline=col, width=max(2, int(9 * k)))
        d.ellipse([c - 36 * k, c - 36 * k, c + 36 * k, c + 36 * k], fill=col)
    draw(ImageDraw.Draw(im), (255, 214, 92, 255)); draw(ImageDraw.Draw(gl), (255, 244, 180, 255))
    out = []
    for img in (im, gl):
        arr = np.asarray(img.resize((size, size), Image.LANCZOS)).copy()
        solid = arr[..., 3] > 96; arr[..., 3] = np.where(solid, 255, 0); arr[~solid, :3] = (255, 214, 92)
        out.append(Image.fromarray(arr, "RGBA"))
    return out[0], out[1]

# ------------------------------------------------------------------ FX models
def build_fx():
    ms = []
    # crack in space-time: black void with star specks, glowing white-gold rim, branching fissures
    m = Model("fx_crack"); m.bone("root"); y, x = -90.0, 0.0
    while y < 90:
        h = random.uniform(9, 16); x = max(-9, min(9, x + random.uniform(-3, 3)))
        w = random.uniform(2.0, 6.5) * (1 - abs(y) / 130) + 1.5; ang = random.uniform(-22, 22)
        m.box("root", "edge", x, y + h / 2, 0, w + 3.2, h + 0.8, 0.9, rot=[0, 0, ang])
        m.box("root", "void", x, y + h / 2, 0.2, w, h, 2.4, rot=[0, 0, ang])
        if random.random() < 0.55:
            side = random.choice((-1, 1)); L = random.uniform(12, 34)
            m.box("root", "edge", x + side * L / 2, y + h / 2, 0, L, 1.6, 0.9, rot=[0, 0, side * random.uniform(5, 35)])
        y += h * 0.9
    ms.append(m)
    # shock wave: three crossing great-circle rings + spikes = a glowing wire sphere
    m = Model("fx_shockwave"); m.bone("root")
    for i, rot in enumerate(([0, 0, 0], [90, 0, 0], [0, 90, 0])):
        m.bone(f"ring{i}", "root", (0, 0, 0), rot); ring_xy(m, f"ring{i}", 40, 36, 2.4, 2.4, "wire", spike_mat="bang", spike_every=6, spike_len=6)
    ms.append(m)
    # sky shard: tall dark crystal with glowing edges
    m = Model("fx_shard"); m.bone("root"); yy = -30.0
    for i, (w, h) in enumerate(((11, 10), (9, 10), (7.5, 10), (6, 9), (4.5, 8), (3, 7), (1.8, 6))):
        m.box("root", "shard", random.uniform(-.6, .6), yy + h / 2, 0, w, h, w * .8, rot=[random.uniform(-6, 6), random.uniform(0, 45), random.uniform(-6, 6)])
        m.box("root", "edge", 0, yy + h / 2, 0, w + 1.0, h * .96, 0.6, rot=[0, random.uniform(0, 90), 0]); yy += h * .9
    ms.append(m)
    # black hole: black sphere, glowing accretion disc, lensing halo, polar jets
    m = Model("fx_blackhole"); m.bone("root"); m.bone("core", "root"); m.bone("disc", "root"); m.bone("halo", "root"); m.bone("jets", "root")
    sphere(m, "core", 14, lambda j, i: "hole", 9, 14)
    for R in (21, 26, 31, 37, 43, 50):
        n = max(12, int(2 * math.pi * R / 4.5)); chord = 2 * R * math.sin(math.pi / n) * 1.15 + .2
        for i in range(n):
            az = 2 * math.pi * i / n; x, z = R * math.sin(az), R * math.cos(az)
            m.cube("disc", "disc_a" if (i + int(R)) % 3 else "star", [x - chord / 2, -0.5, z - 1.6], [chord, 1.0, 3.2], [0, math.degrees(az), 0], [x, 0, z])
    m.bone("halo_r", "halo", (0, 0, 0), [90, 0, 0]); ring_xy(m, "halo_r", 24, 30, 1.2, 1.2, "wire")
    m.box("jets", "jet", 0, 48, 0, 3, 70, 3); m.box("jets", "jet", 0, -48, 0, 3, 70, 3); ms.append(m)
    # universe: nebula core, spiral galaxy, orbiting worlds
    m = Model("fx_universe"); m.bone("root"); m.bone("core", "root"); m.bone("galaxy", "root"); m.bone("orbit0", "root"); m.bone("orbit1", "root"); m.bone("orbit2", "root")
    sphere(m, "core", 10, lambda j, i: "uni_core", 8, 12)
    for arm in range(3):
        for k in range(20):
            t = k / 19.0; r = 8 + 32 * t; a = arm * 2.094 + 3.6 * t
            x, z = r * math.sin(a), r * math.cos(a); s = 2.4 - 1.2 * t
            m.box("galaxy", "star" if k % 3 == 0 else "arm", x, random.uniform(-1.2, 1.2), z, s, s * .6, s, rot=[0, math.degrees(a), 0])
    for i, (R, mt) in enumerate(((22, "ocean"), (30, "ice"), (38, "land"))):
        m.box(f"orbit{i}", mt, 0, 0, R, 4.2, 4.2, 4.2)
    ms.append(m)
    # big bang: blinding sphere, shells, axis spikes
    m = Model("fx_bigbang"); m.bone("root"); m.bone("core", "root"); m.bone("shell", "root"); m.bone("spikes", "root")
    sphere(m, "core", 28, lambda j, i: "bang", 10, 18)
    for i, rot in enumerate(([0, 0, 0], [90, 0, 0], [0, 90, 0])):
        m.bone(f"sh{i}", "shell", (0, 0, 0), rot); ring_xy(m, f"sh{i}", 42, 36, 2.4, 2.4, "bang2")
    for ax in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1)):
        m.box("spikes", "bang2", ax[0] * 52, ax[1] * 52, ax[2] * 52, 3 + 25 * abs(ax[0]), 3 + 25 * abs(ax[1]), 3 + 25 * abs(ax[2]))
    ms.append(m)
    # eternal heaven domain: a huge hollow white-gold sphere seen from inside, with golden great-circle bands
    m = Model("fx_domain"); m.bone("root"); m.bone("shell", "root"); m.bone("bands", "root")
    sphere(m, "shell", 40, lambda j, i: "heaven", 14, 28, thick=3.2)
    for i, rot in enumerate(([90, 0, 0], [0, 0, 0], [0, 90, 0])):
        m.bone(f"band{i}", "bands", (0, 0, 0), rot); ring_xy(m, f"band{i}", 38.5, 48, 3.2, 3.2, "bang2", spike_mat="bang", spike_every=4, spike_len=5)
    ms.append(m)
    # glass shard (the broken domain)
    m = Model("fx_glass"); m.bone("root")
    for k in range(4):
        m.box("root", "glass", random.uniform(-3, 3), random.uniform(-4, 4), random.uniform(-2, 2), random.uniform(6, 10), random.uniform(9, 16), 0.7,
              rot=[random.uniform(-40, 40), random.uniform(0, 180), random.uniform(-40, 40)])
    ms.append(m)
    # planet (the world he creates)
    m = Model("fx_planet"); m.bone("root"); m.bone("globe", "root"); m.bone("moon", "root")
    prng = random.Random(3)
    def planet_mat(j, i):
        if j in (0, 8): return "ice"
        v = math.sin(i * .9 + j * 1.7) + math.sin(i * .35 - j * .8) + prng.uniform(-.3, .3)
        return "land" if v > .25 else ("cloud" if v < -1.15 else "ocean")
    sphere(m, "globe", 20, planet_mat, 9, 18); m.box("moon", "ice", 0, 0, 34, 5, 5, 5); ms.append(m)
    return ms

# ------------------------------------------------------------------ dragon
def build_dragon():
    m = Model("dragon"); m.bone("root")
    N, STEP = 28, 10.0
    def width(i): return 21 * (1 - 0.78 * (i / (N - 1)) ** 1.15) + 2.5
    # body chain: each segment is a child of the previous one, so a travelling wave bends the whole serpent
    for i in range(N):
        z = 6 + i * STEP; w = width(i); h = w * .86
        m.bone(f"seg_{i}", "root" if i == 0 else f"seg_{i-1}", (0, 0, z))
        m.box(f"seg_{i}", "scale", 0, 0, z + STEP / 2, w, h, STEP + .6)
        m.box(f"seg_{i}", "belly", 0, -h / 2 + .4, z + STEP / 2, w * .72, 1.2, STEP + .4)
        m.box(f"seg_{i}", "gold", 0, h / 2 + 1.4, z + STEP / 2, 1.6, 3.0 + w * .22, STEP * .7, rot=[random.uniform(-6, 6), 0, 0])
        if i < 12 and i % 2 == 0:                                   # flowing mane
            for sd in (-1, 1):
                m.box(f"seg_{i}", "mane", sd * (w / 2 + 2.4), h * .15, z + STEP / 2, 1.0, 9 - i * .3, 5.5, rot=[0, 0, sd * 28])
    # tail fin
    last = N - 1; zt = 6 + N * STEP
    for k, sd in enumerate((-1, 1)):
        m.box(f"seg_{last}", "mane", sd * 3, 0, zt + 5, 1.0, 10, 14, rot=[0, 0, sd * 35])
    m.box(f"seg_{last}", "gold", 0, 0, zt + 8, 1.2, 14, 12)
    # head
    m.bone("head", "root", (0, 0, 0))
    m.box("head", "scale", 0, 0, -9, 17, 13, 17)                                  # skull
    m.box("head", "scale", 0, -1.5, -22, 11, 7, 12)                               # snout
    m.box("head", "belly", 0, -5.4, -20, 9.4, 2.4, 13)                            # jaw
    for sd in (-1, 1):
        m.box("head", "eye", sd * 7.1, 2.6, -13, 1.0, 3.0, 3.6)                    # glowing white eyes
        m.box("head", "dark", sd * 2.6, 0.2, -28.2, 1.6, 1.6, 0.8)                 # nostrils
        for k in range(3):
            m.box("head", "tooth", sd * (2.2 + k * 1.6), -3.6, -26 + k * 3.2, 0.9, 2.6, 0.9)
        for k, (L, ang) in enumerate(((16, 22), (13, 40), (9, 58))):               # curved horns
            m.box("head", "horn", sd * (4.2 + k * 1.2), 8.2 + k * 2.2, -4 + k * 5.0, 2.0 - k * .4, 2.0 - k * .4, L, rot=[-ang * .5, sd * 10, 0])
        for k in range(2):                                                          # long whiskers
            m.box("head", "mane", sd * (9 + k * 3), -2 + k * 2, -26 - k * 4, 0.8, 0.8, 34, rot=[0, sd * (16 + k * 12), 0])
    m.box("head", "mane", 0, 9, -8, 3, 5, 14)
    # magic circle around the neck
    m.bone("neck_circle", "seg_3", (0, 0, 6 + 3 * STEP + 5))
    m.cube("neck_circle", "circle_v", [-22, -22, 6 + 3 * STEP + 4.8], [44, 44, 0.4])
    # front arms with claws and a magic circle around each hand
    for side, sd in (("l", 1), ("r", -1)):
        px, pz = sd * (width(2) / 2 + 1), 6 + 2 * STEP
        m.bone(f"arm_{side}", "seg_2", (px, -3, pz))
        m.box(f"arm_{side}", "scale", px + sd * 4, -5, pz - 4, 4.6, 4.6, 13, rot=[-14, sd * -22, 0])
        m.bone(f"fore_{side}", f"arm_{side}", (px + sd * 7, -8, pz - 12))
        m.box(f"fore_{side}", "scale", px + sd * 10, -8.5, pz - 19, 4.0, 4.0, 12, rot=[10, sd * -12, 0])
        m.box(f"fore_{side}", "claw", px + sd * 12, -9, pz - 27, 5.4, 3.4, 5.4)
        for k in range(3):
            m.box(f"fore_{side}", "claw", px + sd * 12 + (k - 1) * 2.0, -9.2, pz - 32, 1.0, 1.0, 6, rot=[0, (k - 1) * 8, 0])
        m.bone(f"hand_circle_{side}", f"fore_{side}", (px + sd * 12, -9, pz - 27))
        m.cube(f"hand_circle_{side}", "circle_v", [px + sd * 12 - 11, -9 - 11, pz - 33.2], [22, 22, 0.4])
    return m

def anim_json():
    A = {}
    def new(name, length, loop): A[name] = {"loop": loop, "animation_length": length, "bones": {}}; return A[name]
    def K(a, bone, chan, frames):
        d = a["bones"].setdefault(bone, {}).setdefault(chan, {})
        for fr in frames:
            t, v = fr[0], [round(x, 3) for x in fr[1]]
            d[repr(float(t))] = {"vector": v, "easing": fr[2]} if len(fr) > 2 else v
    SIN = "easeInOutSine"
    spin = lambda a, bone, ax, turns, L: K(a, bone, "rotation", [(0, [0, 0, 0]), (L, [360 * turns if ax == 0 else 0, 360 * turns if ax == 1 else 0, 360 * turns if ax == 2 else 0])])
    a = new("fx.crack", 3.0, "hold_on_last_frame")
    K(a, "root", "scale", [(0, [0.03, 0.2, 1]), (0.6, [0.12, 1, 1], "easeOutCubic"), (2.2, [1, 1, 1], "easeOutBack"), (3.0, [1, 1, 1])])
    a = new("fx.shockwave", 4.0, True)
    for i in range(3): spin(a, f"ring{i}", i % 3, 1 if i != 1 else -1, 4.0)
    a = new("fx.shard", 4.0, True); K(a, "root", "rotation", [(0, [0, 0, 0]), (4, [90, 360, 45])])
    a = new("fx.blackhole", 4.0, True)
    spin(a, "disc", 1, 2, 4.0); spin(a, "halo", 1, -1, 4.0)
    K(a, "jets", "scale", [(0, [1, 1, 1]), (1, [1, 1.12, 1], SIN), (2, [1, 0.94, 1], SIN), (3, [1, 1.1, 1], SIN), (4, [1, 1, 1], SIN)])
    a = new("fx.universe", 6.0, True)
    spin(a, "galaxy", 1, 1, 6.0); spin(a, "core", 1, -1, 6.0)
    for i in range(3): spin(a, f"orbit{i}", 1, 1 + i, 6.0)
    a = new("fx.bigbang", 3.0, True)
    spin(a, "shell", 1, 1, 3.0); spin(a, "core", 1, -1, 3.0)
    a = new("fx.planet", 8.0, True); spin(a, "globe", 1, 1, 8.0); spin(a, "moon", 1, 2, 8.0)
    a = new("fx.domain", 20.0, True)
    K(a, "shell", "rotation", [(0, [0, 0, 0]), (20, [0, 25.714, 0])])                 # 2 of 28 segments: seamless loop
    for i in range(3): spin(a, f"band{i}", [0, 1, 2][i], 1 if i != 1 else -1, 20.0)
    a = new("fx.glass", 3.0, True); K(a, "root", "rotation", [(0, [0, 0, 0]), (3, [360, 540, 180])])
    # ---- dragon: a travelling wave runs down the body (horizontal + smaller vertical component)
    a = new("dragon.fly", 4.0, True); N = 28; S = 8
    for i in range(N):
        K(a, f"seg_{i}", "rotation", [(4.0 * k / S, [3.2 * math.sin(2 * math.pi * k / S - i * 0.5 + 1.2), 6.5 * math.sin(2 * math.pi * k / S - i * 0.5), 0], SIN) for k in range(S + 1)])
    K(a, "head", "rotation", [(4.0 * k / S, [2.5 * math.sin(2 * math.pi * k / S + 0.6), 5 * math.sin(2 * math.pi * k / S + 0.9), 0], SIN) for k in range(S + 1)])
    K(a, "neck_circle", "rotation", [(0, [0, 0, 0]), (4, [0, 0, 360])])
    for side, sd in (("l", 1), ("r", -1)):
        K(a, f"hand_circle_{side}", "rotation", [(0, [0, 0, 0]), (4, [0, 0, -360 * sd])])
        K(a, f"arm_{side}", "rotation", [(4.0 * k / S, [6 * math.sin(2 * math.pi * k / S + sd), 0, sd * 5 * math.sin(2 * math.pi * k / S)], SIN) for k in range(S + 1)])
        K(a, f"fore_{side}", "rotation", [(4.0 * k / S, [8 * math.sin(2 * math.pi * k / S + 1.5 + sd), 0, 0], SIN) for k in range(S + 1)])
    return A

if __name__ == "__main__":
    pack_and_write(build_fx(), 1024, 0, "fx", paint, bounds=(300, 300, (0, 0, 0)))
    pack_and_write([build_dragon()], 2048, 768, "dragon", paint, circle_fn=gold_circle, bounds=(400, 120, (0, 0, 150)))
    os.makedirs(os.path.join(ASSETS, "animations"), exist_ok=True)
    A = anim_json()
    fx = {k: v for k, v in A.items() if k.startswith("fx.")}; dr = {k: v for k, v in A.items() if k.startswith("dragon.")}
    json.dump({"format_version": "1.8.0", "animations": fx}, open(os.path.join(ASSETS, "animations/fx.animation.json"), "w"), separators=(",", ":"))
    json.dump({"format_version": "1.8.0", "animations": dr}, open(os.path.join(ASSETS, "animations/dragon.animation.json"), "w"), separators=(",", ":"))
    print("fx/dragon animations written")
