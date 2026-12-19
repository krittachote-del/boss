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

## ข้อจำกัดที่ควรรู้
- HP สูงสุดของ vanilla ถูกจำกัดที่ **1024** (`Float.MAX_VALUE` ใช้ไม่ได้) ความอมตะมาจากการ override `hurt/kill/remove/setHealth` ไม่ใช่จากค่า HP
- ผู้เล่นไม่ถูก `discard()` (จะทำให้ session พัง) แต่ถูกฆ่าด้วยดาเมจที่ทะลุ Creative/Totem/เกราะ
- Pehkui ถูกเรียกผ่าน reflection (`PehkuiCompat`) เพื่อไม่ผูกกับพิกัด Maven; ถ้าบอสเรนเดอร์เล็กทั้งที่ hitbox ใหญ่ ให้เปิด `renderScaleFallback = true`
- ถ้าท่าแขนกางผิดทิศ ให้พลิกเครื่องหมายใน `tools/generate_assets.py` (ค่า `OUT`) แล้วรันซ้ำ
