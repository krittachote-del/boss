# God Boss (Forge 1.20.1)

บอสระดับเทพ "ผู้ไร้เทียมทาน" สำหรับ Minecraft 1.20.1 (Forge 47.x) ใช้ **GeckoLib 4** (โมเดล/แอนิเมชัน) และ **Pehkui** (ขนาดตัว x10)

A god-tier boss mod for Minecraft 1.20.1 Forge. Requires **GeckoLib 4** and **Pehkui** (both for Forge 1.20.1).

## Build เป็น .jar
ต้องมี JDK 17

```bash
./gradlew build          # Windows: gradlew.bat build
```
ไฟล์ผลลัพธ์: `build/libs/godboss-1.0.0.jar`  (ใส่ในโฟลเดอร์ `mods/` พร้อม GeckoLib และ Pehkui)

### ขึ้น GitHub + build อัตโนมัติ
```bash
git init && git add . && git commit -m "God Boss mod"
git remote add origin https://github.com/<you>/godboss.git && git push -u origin main
```
GitHub Actions (`.github/workflows/build.yml`) จะ build ให้ทุก push (ดาวน์โหลดจากแท็บ Actions → Artifacts)
ถ้า push tag เช่น `git tag v1.0.0 && git push --tags` จะสร้าง Release พร้อมไฟล์ .jar ให้เอง

## ใช้งานในเกม
- ไข่เสก "ผู้ไร้เทียมทาน" ใน Creative tab Spawn Eggs หรือ `/godboss spawn`
- `/godboss defeat` เล่นฉากพ่ายแพ้ (เป็นวิธีเดียวที่ลบบอสได้ — /kill, ดาเมจ, discard ถูกบล็อกหมด)
- Config: `config/godboss-common.toml` (ขนาด, ระยะสกิล, คูลดาวน์, เปิด/ปิดการลบผู้เล่น)
- Entity ที่ใส่ในแท็ก `godboss:erase_immune` จะไม่โดนลบ

## ไฟล์ Texture (ต้องนำไปวางที่ไหน)
```
src/main/resources/assets/godboss/textures/entity/boss.png           <- texture หลัก (2048x2048)
src/main/resources/assets/godboss/textures/entity/boss_glowmask.png  <- ส่วนที่เรืองแสง (ตา, วงแหวน, วงเวทย์)
```
- ชื่อต้องเป็น `<ชื่อ texture>_glowmask.png` เท่านั้น GeckoLib จึงโหลดให้อัตโนมัติ
- พิกเซลที่ **ไม่โปร่งใส** ใน glowmask = เรืองแสงเต็มที่แม้ในที่มืด
- ไฟล์ที่ให้มาเป็น placeholder ที่สร้างด้วยสคริปต์ — เปิด `geo/boss_model.geo.json` ใน Blockbench (File > Open) แล้วเพนท์ทับได้เลย
- วงเวทย์บนฟ้าอยู่มุมซ้ายบนของ atlas ขนาด 1536x1536 px (ผิวด้านบนและด้านล่างใช้ภาพเดียวกัน)

## สร้างโมเดล/แอนิเมชัน/texture ใหม่
```bash
pip install pillow numpy
python tools/generate_assets.py
```
แก้ค่าที่หัวไฟล์ (ขนาดวงแหวน, ความสูงวงเวทย์, ท่าทาง) แล้วรันซ้ำ จะได้ `geo`, `animations`, `textures` ใหม่

## ฟีเจอร์เพิ่มเติม
- รูปร่างกำยำ, ตาขาวเรืองแสง, ปีก 6 คู่ (12 กระดูก กระพือแยกกัน), วงแหวน 2 ชั้น + วงเวทย์แนวตั้งหมุนอยู่ด้านหลัง
- โดนตีเมื่อไหร่ ผู้โจมตีจะเห็นคำว่า **INFINITY** กระตุก/error บนหน้าจอ; HP, knockback, สถานะ และ teleport ไม่เปลี่ยนเลย
- ฉากตาย (`/godboss defeat`): วงเวทย์โผล่ใต้เท้า → พูดกับผู้เล่น 4 ประโยค (แก้ได้ใน `lang/*.json` คีย์ `godboss.speech.N`) → ค่อยๆ ล้มหงาย → สลายเป็นฝุ่น → ขึ้น `END???` → `TO BE CONTINUED`
- คำพูดยั่วระหว่างสู้คือคีย์ `godboss.taunt.N`

## เปิดโมเดลใน Blockbench
File > Open Model → เลือก `assets/godboss/geo/boss_model.geo.json` (ฟอร์แมต Bedrock Entity)
แล้วโหลดแอนิเมชันจาก `animations/boss.animation.json` (Animate mode > Animation > Import)

## 2 เฟส และท่าไม้ตายทั้งหมด
**Phase 1 (ทอง):** ตีแล้วขึ้น INFINITY ไม่เสียเลือด แต่ทุกวิธี "ตาย" (`/kill`, `discard`, HP=0, ดาเมจทะลุอมตะ) จะไม่ลบบอส
แต่เล่นคัตซีน คุกเข่า → ล้ม → สลายเป็นอากาศ → `IS DEATH??` → `NO!!!!` (จอสั่น) → ท้องฟ้ากลายเป็นอวกาศ → **Phase 2**

**Phase 2 (ขาว ตัวใหญ่ขึ้น):** วงเวทย์ดำด้านหลัง วงเวทย์เล็กเรืองแสงที่แขน หลอดเลือดดำ/ขาวสลับ ชื่ออ่านไม่ออก
| ท่า | สิ่งที่เกิด (ทั้งหมดเป็นโมเดล 3D ไม่ใช่ particle) |
|---|---|
| มังกรสวรรค์ | รอยแตกมิติบนฟ้า → มังกรขาว วงเวทย์ทองที่คอและมือ บินวน พุ่งใส่ผู้เล่น ไม่มี HP ลบทุกอย่างที่ลำตัวผ่าน |
| หมัดทะลวงอากาศ | ต่อยอากาศ คลื่นกระแทกทรงกลม ฟ้าร้าว เศษฟ้าร่วง ดาเมจ `∞` |
| จักรวาล | สร้างโลก หลุมดำ จักรวาล แล้วโยนใส่ Minecraft ต่อเนื่อง เกิด Big Bang นับไม่ถ้วน (ลบ entity จริง ไม่ทำลายบล็อก) |
| THE WORLD IS END | บีบโลก Minecraft ในมือจนระเบิด ความยากเป็น Peaceful + ลบ entity ทั้งหมด แล้วคืนความยากเดิมอัตโนมัติ (บันทึกในเซฟกันค้าง) ใช้สุ่ม และใช้ตอนโดนพยายามฆ่าใน Phase 2 |
| สวรรค์นิรันดร์กาล จักรวาลสูญสลาย | โดมขาวเหลืองคลุมพื้นที่ ภายในไม่มีอาวุธ ไอเทม บล็อก การรักษา ทีโทเท็ม เอฟเฟกต์ เทเลพอร์ต HUD หายหมด จบด้วยการลบทุกอย่างในโดม **โดมพังไม่ได้ เว้นแต่มีตัวตนที่อยู่เหนือกฎ** (แท็ก `godboss:beyond_domain`) จะแตกเป็นเศษกระจกเอง |

Phase 2 ตายจริง: ครั้งแรกที่ถูกพยายามฆ่า → THE WORLD IS END (ตั้งค่าได้ `phase2LastStands`) ครั้งต่อไป → `OH NO` → `THE END IS COMING` → ห้วงอวกาศ ดวงตาเปิด → `TO BE CONTINUE` → `TO BE END` → ตัดกลับ

## /godpower — ให้ผู้เล่นได้พลังของบอส
`/godpower` (OP) ให้พลังและเปิดวงล้อ (กด **G** เปิดซ้ำได้) · `/godpower off` ถอนพลัง
- **ป้องกัน:** ไม่รับดาเมจ/ไม่ตาย/ไม่กระเด็น/เอฟเฟกต์ร้ายหาย/หิวและอากาศเต็มเสมอ/บินได้ รอดจากการลบของบอสและกฎของโดม
- **วงล้อ:** แปลงร่าง Phase 1 / Phase 2 / กลับร่างเดิม, ท่าทั้ง 8 ของบอส (ร่ายผ่าน "อวตาร" ที่ผูกกับตัวคุณ เล็งด้วยสายตา), ดาบ THE SWORD OF COSMOS, และ ABSOLUTE ERASURE
- แถบหัวใจกลายเป็นคำว่า **GOD** แบบ error (ดำใน Phase 2)

## THE SWORD OF COSMOS
ชื่อ ดาเมจ และความเร็วโจมตีเป็น `???` ที่กระพริบ ขาว/ดำ/เทา ตัวอักษรเปลี่ยนไปมา ตีแล้วไม่ใช้ดาเมจ จึงไม่โดนระบบป้องกัน HP ใดๆ เป้าหมายจะถูก "ลบ" ผ่านบันไดการลบด้านล่าง
(บอสนี้เองจะถูกนับเป็นการพยายามฆ่า เข้าสู่ขั้นตอนเฟส) ไม่มี cooldown

## บันไดการลบ (`ForceErase`) ใช้กับดาบ, ABSOLUTE ERASURE และท่าลบทุกท่าของบอส
1. `setInvulnerable(false)` + ล้างเอฟเฟกต์/absorption  2. เจาะค่า `DATA_HEALTH_ID` ผ่าน reflection เป็น 0 แล้ว `setHealth(0)`
3. เข้าคิว ลบตอนท้าย tick ของ level (ไม่ลบกลางลูป)  4. `kill()` → Mixin `godboss$forceErase()` = `setRemoved(KILLED)` ข้าม override ของคลาสลูก
5. `invalidateCaps()`  6. ถ้ายังค้างในระบบ level เรียก `EntityInLevelCallback.onRemove(KILLED)` (1.20.1 เก็บเอนทิตีใน section storage ไม่ใช่ใน chunk จึงไม่มี `chunk.removeEntity`)
7. Anti-respawn: ชนิดเดียวกันห้ามเข้าโลกแถวนั้น 10 วินาที (กันบอสที่เสกตัวเองใหม่)
Mixin ยังปิดช่องที่ Java override ทำไม่ได้: `Entity.setRemoved` เป็น `final` ตอนนี้บอสของเรากันได้แม้ม็อดอื่นเรียกตรงๆ
(ตั้งค่าใน `build.gradle`/`settings.gradle`/`godboss.mixins.json`)

## คำสั่ง (OP)
`/godboss spawn` · `/godboss defeat` (เหมือน /kill) · `/godboss phase2` · `/godboss cast <spatial|beam|ultimate|dragon|punch|cosmos|worldend|domain>` · `/godboss forceremove` (ข้ามทุกอย่างเมื่อเซฟค้าง)

## อัปเดต GitHub จากเวอร์ชันก่อน
แตกซิปใหม่ แล้วอัปโหลดทับ (Add file → Upload files) ไฟล์ชื่อเดิมจะถูกแทนที่ ไม่มีไฟล์ไหนถูกลบ/เปลี่ยนชื่อ
ตรวจก่อน build: `python tools/audit.py` (ตรวจ import / ทรัพยากร / ภาษา / แอนิเมชันที่อ้างถึง)

## ข้อจำกัดที่ควรรู้
- **ยังไม่เคย compile หรือรันในเกมจริง** (เครื่องที่สร้างเข้า maven ของ Forge ไม่ได้) ผมตรวจ API ของ GeckoLib/Forge จากซอร์สแล้ว และมีสคริปต์ audit แต่รอบแรกอาจมี compile error เล็กน้อย
- Mixin เพิ่งเปิดใช้ (MixinGradle 0.7) ถ้า build พังที่ขั้นตอน mixin ส่ง log มาได้เลย
- เอฟเฟกต์ทั้งหมดเป็นลูกบาศก์ซ้อนกัน (GeckoLib ไม่รองรับพื้นผิวโค้ง) หน้าตาเป็นแบบ low-poly ที่ปรับแต่งได้ใน `tools/generate_fx.py`
- HP สูงสุดของ vanilla ถูกจำกัดที่ **1024** (`Float.MAX_VALUE` ใช้ไม่ได้) ความอมตะมาจากการ override `hurt/kill/remove/setHealth` ไม่ใช่จากค่า HP
- ผู้เล่นไม่ถูก `discard()` (จะทำให้ session พัง) แต่ถูกฆ่าด้วยดาเมจที่ทะลุ Creative/Totem/เกราะ
- Pehkui ถูกเรียกผ่าน reflection (`PehkuiCompat`) เพื่อไม่ผูกกับพิกัด Maven; ถ้าบอสเรนเดอร์เล็กทั้งที่ hitbox ใหญ่ ให้เปิด `renderScaleFallback = true`
- ถ้าท่าแขนกางผิดทิศ ให้พลิกเครื่องหมายใน `tools/generate_assets.py` (ค่า `OUT`) แล้วรันซ้ำ
