import os, math, wave, struct, zipfile, subprocess
from PIL import Image, ImageDraw, ImageFont

OUT_MEDIA = "module/system/product/media"
OUT_UI = os.path.join(OUT_MEDIA, "audio", "ui")
os.makedirs(OUT_UI, exist_ok=True)

# ---------- 1. One UI-style Boot Animation (720x1600 scaled cleanly to 1080x2400) ----------
W, H = 720, 1600
work = "build/bootanim"
p0 = os.path.join(work, "part0")
p1 = os.path.join(work, "part1")
os.makedirs(p0, exist_ok=True)
os.makedirs(p1, exist_ok=True)

def load_font(sz):
    for fp in [
        "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",
        "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf",
    ]:
        if os.path.exists(fp):
            return ImageFont.truetype(fp, sz)
    return ImageFont.load_default()

font_big = load_font(68)
font_sub = load_font(26)

def draw_frame(path, alpha, ring_scale, glow):
    img = Image.new("RGB", (W, H), (0, 0, 0))
    d = ImageDraw.Draw(img)
    cx, cy = W // 2, H // 2 - 40

    # Outer soft Samsung-blue ring
    r = int(135 * ring_scale)
    blue = (int(3 * glow), int(129 * glow), int(254 * glow))
    d.ellipse((cx - r, cy - r, cx + r, cy + r), outline=blue, width=8)

    # Inner accent ring
    r2 = max(10, int(105 * ring_scale))
    c2 = (int(62 * alpha), int(145 * alpha), int(255 * alpha))
    d.ellipse((cx - r2, cy - r2, cx + r2, cy + r2), outline=c2, width=3)

    # Center text
    t1 = "One UI"
    bb1 = d.textbbox((0, 0), t1, font=font_big)
    tc = (int(255 * alpha), int(255 * alpha), int(255 * alpha))
    d.text((cx - (bb1[2] - bb1[0]) // 2, cy + 175), t1, font=font_big, fill=tc)

    t2 = "CAMELLIA EDITION"
    bb2 = d.textbbox((0, 0), t2, font=font_sub)
    sc = (int(128 * alpha), int(191 * alpha), int(255 * alpha))
    d.text((cx - (bb2[2] - bb2[0]) // 2, cy + 265), t2, font=font_sub, fill=sc)

    img.save(path, "PNG")

# part0: 24-frame fade-in
for i in range(24):
    t = (i + 1) / 24.0
    ease = 1.0 - (1.0 - t) ** 2
    draw_frame(os.path.join(p0, f"{i:03d}.png"), ease, 0.72 + 0.28 * ease, ease)

# part1: 30-frame breathing loop
for i in range(30):
    wave_v = 0.5 + 0.5 * math.sin((2.0 * math.pi * i) / 30.0)
    draw_frame(os.path.join(p1, f"{i:03d}.png"), 0.88 + 0.12 * wave_v, 0.96 + 0.06 * wave_v, 0.72 + 0.28 * wave_v)

desc_path = os.path.join(work, "desc.txt")
with open(desc_path, "w") as f:
    f.write("1080 2400 30\np 1 0 part0\np 0 0 part1\n")

boot_zip = os.path.join(OUT_MEDIA, "bootanimation.zip")
# Android requires ZIP_STORED (uncompressed) for bootanimation.zip
with zipfile.ZipFile(boot_zip, "w", compression=zipfile.ZIP_STORED) as zf:
    zf.write(desc_path, "desc.txt")
    for part in ("part0", "part1"):
        pdir = os.path.join(work, part)
        for fn in sorted(os.listdir(pdir)):
            zf.write(os.path.join(pdir, fn), f"{part}/{fn}")

# ---------- 2. Synthesized UI Chimes (.ogg via ffmpeg) ----------
def make_ogg(name, notes, total_dur):
    sr = 44100
    n_samples = int(sr * total_dur)
    buf = [0.0] * n_samples
    for freq, start, dur, vol in notes:
        i0 = int(start * sr)
        n = int(dur * sr)
        for k in range(n):
            idx = i0 + k
            if idx >= n_samples:
                break
            t = k / sr
            env = max(0.0, math.sin(math.pi * k / max(1, n - 1))) ** 1.4
            buf[idx] += vol * env * math.sin(2.0 * math.pi * freq * t)
    wav_path = os.path.join(work, f"{name}.wav")
    ogg_path = os.path.join(OUT_UI, f"{name}.ogg")
    with wave.open(wav_path, "w") as wf:
        wf.setnchannels(1)
        wf.setsampwidth(2)
        wf.setframerate(sr)
        frames = bytearray()
        for s in buf:
            v = max(-32767, min(32767, int(s * 32767)))
            frames += struct.pack("<h", v)
        wf.writeframes(bytes(frames))
    subprocess.run(["ffmpeg", "-y", "-i", wav_path, "-c:a", "libvorbis", "-q:a", "4", ogg_path], check=True)

make_ogg("Lock", [(520, 0.0, 0.07, 0.25), (360, 0.03, 0.09, 0.20)], 0.14)
make_ogg("Unlock", [(380, 0.0, 0.06, 0.22), (590, 0.03, 0.09, 0.25)], 0.14)
make_ogg("ChargingStarted", [(523.25, 0.0, 0.18, 0.26), (659.25, 0.10, 0.22, 0.26), (783.99, 0.20, 0.38, 0.28)], 0.65)
print("Generated bootanimation.zip and UI OGG chimes.")
