#!/usr/bin/env python3
"""Static audit (no Minecraft jars needed): syntax via javac, project-symbol checks, resource references, JSON validity."""
import glob, json, os, re, subprocess, sys
ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
java = glob.glob(f"{ROOT}/src/main/java/**/*.java", recursive=True)
problems = []

# 1) syntax. javac when a JDK is installed (missing Minecraft jars are expected, only syntax errors count); otherwise a bracket check
import shutil
def strip(src):
    src = re.sub(r"/\*.*?\*/", "", src, flags=re.S)
    src = re.sub(r'"(?:\\.|[^"\\\n])*"', '""', src)
    src = re.sub(r"'(?:\\.|[^'\\\n])'", "''", src)
    return re.sub(r"//[^\n]*", "", src)
if shutil.which("javac"):
    out = subprocess.run(["javac", "-proc:none", "-Xmaxerrs", "10000", "-d", "/tmp/audit_out", *java], capture_output=True, text=True).stderr
    NOISE = ("cannot find symbol", "does not exist", "cannot be applied", "incompatible types", "cannot infer", "is not abstract", "does not override",
             "unreported exception", "no suitable", "bad operand", "cannot be dereferenced", "might not have been", "package ", "cannot access",
             "invalid method reference", "reference to", "unexpected type", "cyclic", "incomparable")
    for block in re.split(r"\n(?=\S+\.java:\d+: error:)", out):
        m = re.match(r"(\S+\.java):(\d+): error: (.*)", block)
        if m and not any(n in m.group(3) for n in NOISE):
            problems.append(f"SYNTAX {os.path.relpath(m.group(1), ROOT)}:{m.group(2)} {m.group(3)}")
else:
    for f in java:
        t = strip(open(f).read()); stack = []
        pairs = {")": "(", "]": "[", "}": "{"}
        for ch in t:
            if ch in "([{": stack.append(ch)
            elif ch in ")]}":
                if not stack or stack.pop() != pairs[ch]: problems.append(f"BRACKETS mismatch in {os.path.relpath(f, ROOT)}"); break
        else:
            if stack: problems.append(f"BRACKETS unclosed in {os.path.relpath(f, ROOT)}")
        for i, line in enumerate(t.splitlines(), 1):
            if re.search(r"\bpublic\s+\w+\s+\w+\s*\([^)]*\)\s*$", line) and not line.strip().endswith(("{", ";")) and "(" in line:
                pass

# 2) every constant X used as GodBossEntity.X / SkillFxEntity.X exists
decl = {}
for name in ("GodBossEntity", "SkillFxEntity", "CelestialDragonEntity", "ModEntities", "GodBossConfig"):
    f = glob.glob(f"{ROOT}/src/main/java/**/{name}.java", recursive=True)[0]
    src = open(f).read()
    decl[name] = set(re.findall(r"(?:static|final)[^;=(]*?\b([A-Za-z_][A-Za-z0-9_]*)\s*(?:=|;|\()", src)) | set(re.findall(r"\b(?:int|float|double|boolean|void|Vec3|String)\s+([A-Za-z_]\w*)\s*\(", src))
    decl[name] |= set(re.findall(r"\b([A-Z][A-Z0-9_]+)\s*(?:=|,|;)", src))
for f in java:
    s = open(f).read()
    for cls, names in decl.items():
        for use in re.findall(rf"\b{cls}\.([A-Za-z_][A-Za-z0-9_]*)", s):
            if use not in names and use not in ("class", "this") and not use[0].islower():
                problems.append(f"MISSING {cls}.{use} used in {os.path.relpath(f, ROOT)}")

# 3) project imports resolve
classes = {os.path.basename(f)[:-5] for f in java}
for f in java:
    s = open(f).read()
    for m in re.finditer(r"import com\.example\.godboss\.[\w.]*\.(\w+);", s):
        if m.group(1) not in classes: problems.append(f"IMPORT {m.group(1)} in {os.path.relpath(f, ROOT)}")

# 4) resources
res = f"{ROOT}/src/main/resources/assets/godboss"
for f in glob.glob(res + "/**/*.json", recursive=True) + glob.glob(f"{ROOT}/src/main/resources/data/**/*.json", recursive=True):
    try: json.load(open(f))
    except Exception as e: problems.append(f"JSON {f}: {e}")
allj = "\n".join(open(f).read() for f in java)
for rl in set(re.findall(r'"((?:geo|animations|textures/entity)/[\w/.]+)"', allj)):
    if not rl.endswith('_') and not os.path.exists(f"{res}/{rl}"): problems.append(f"RESOURCE missing {rl}")
fx = [os.path.basename(f) for f in glob.glob(res + "/geo/fx_*.geo.json")]
names = re.findall(r'NAMES = \{([^}]*)\}', open(glob.glob(f"{ROOT}/src/main/java/**/SkillFxEntity.java", recursive=True)[0]).read())[0]
for n in re.findall(r'"(\w+)"', names):
    if f"fx_{n}.geo.json" not in fx: problems.append(f"FX model missing for kind {n}")
    if f"fx.{n}" not in json.load(open(f"{res}/animations/fx.animation.json"))["animations"]: problems.append(f"FX animation missing for kind {n}")
# animations referenced by the boss exist in the phase-2 file
anims = set(json.load(open(f"{res}/animations/boss2.animation.json"))["animations"])
anims1 = set(json.load(open(f"{res}/animations/boss.animation.json"))["animations"])
boss = open(glob.glob(f"{ROOT}/src/main/java/**/GodBossEntity.java", recursive=True)[0]).read()
for a in re.findall(r'"(animation\.boss\.\w+)"', boss):
    if a not in anims: problems.append(f"ANIM {a} missing from boss2.animation.json")
for a in ("spawn", "idle", "attack_spatial", "attack_beam", "attack_ultimate", "death"):
    if f"animation.boss.{a}" not in anims1: problems.append(f"ANIM {a} missing from boss.animation.json")
# lang keys used in code
lang = json.load(open(f"{res}/lang/en_us.json"))
for k in set(re.findall(r'translatable\("([\w.]+)"', allj)):
    if k not in lang and not k.endswith('.') and not k.startswith('chat.'): problems.append(f"LANG missing {k}")
for k in range(1, 7):
    if f"godboss.taunt.{k}" not in lang: problems.append(f"LANG taunt {k}")
print("\n".join(problems) if problems else "AUDIT OK: no problems found")
sys.exit(1 if problems else 0)
