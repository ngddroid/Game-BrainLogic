"""Turns the Godot renders in art/out into Android launcher icons, the store icon and store skin previews.
Run after:  tools/godot/bin/Godot.app/Contents/MacOS/Godot --path godot --resolution 1024x1024 --script res://tools/art.gd -- $(pwd)/art/out
"""
import os, sys
from PIL import Image, ImageDraw, ImageFilter
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "art", "out")
RES = os.path.join(ROOT, "app", "src", "main", "res")
STORE = os.path.join(ROOT, "store")
os.makedirs(STORE, exist_ok=True)

bg = Image.open(os.path.join(OUT, "icon_bg.png")).convert("RGBA")
fg = Image.open(os.path.join(OUT, "icon_fg.png")).convert("RGBA")
full = Image.open(os.path.join(OUT, "icon_full.png")).convert("RGBA")

dens = {"mdpi": 1, "hdpi": 1.5, "xhdpi": 2, "xxhdpi": 3, "xxxhdpi": 4}
for d, k in dens.items():
    folder = os.path.join(RES, "mipmap-" + d)
    os.makedirs(folder, exist_ok=True)
    for f in os.listdir(folder):
        if f.startswith("ic_launcher"): os.remove(os.path.join(folder, f))
    s = int(108 * k)
    bg.resize((s, s), Image.LANCZOS).save(os.path.join(folder, "ic_launcher_background.webp"), "WEBP", quality=92)
    fg.resize((s, s), Image.LANCZOS).save(os.path.join(folder, "ic_launcher_foreground.webp"), "WEBP", quality=95)
    # Legacy (pre-26) square-ish and round icons.
    l = int(48 * k)
    sq = full.resize((l, l), Image.LANCZOS)
    m = Image.new("L", (l, l), 0); ImageDraw.Draw(m).rounded_rectangle([0, 0, l - 1, l - 1], radius=int(l * 0.22), fill=255)
    a = Image.new("RGBA", (l, l), (0, 0, 0, 0)); a.paste(sq, (0, 0), m); a.save(os.path.join(folder, "ic_launcher.webp"), "WEBP", quality=92)
    m2 = Image.new("L", (l, l), 0); ImageDraw.Draw(m2).ellipse([0, 0, l - 1, l - 1], fill=255)
    r = Image.new("RGBA", (l, l), (0, 0, 0, 0)); r.paste(sq, (0, 0), m2); r.save(os.path.join(folder, "ic_launcher_round.webp"), "WEBP", quality=92)

# Themed (monochrome) icon: the 2x2 silhouette from the foreground alpha.
alpha = fg.split()[3].point(lambda v: 255 if v > 150 else 0).filter(ImageFilter.MinFilter(5))
mono = Image.new("RGBA", fg.size, (255, 255, 255, 0)); mono.putalpha(alpha)
nodpi = os.path.join(RES, "drawable-nodpi"); os.makedirs(nodpi, exist_ok=True)
mono.resize((432, 432), Image.LANCZOS).save(os.path.join(nodpi, "ic_launcher_mono.png"))

anydpi = os.path.join(RES, "mipmap-anydpi-v26"); os.makedirs(anydpi, exist_ok=True)
xml = """<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@mipmap/ic_launcher_background" />
    <foreground android:drawable="@mipmap/ic_launcher_foreground" />
    <monochrome android:drawable="@drawable/ic_launcher_mono" />
</adaptive-icon>
"""
for n in ("ic_launcher.xml", "ic_launcher_round.xml"):
    open(os.path.join(anydpi, n), "w").write(xml)
for old in ("ic_launcher_foreground.xml", "ic_launcher_background.xml"):
    p = os.path.join(RES, "drawable", old)
    if os.path.exists(p): os.remove(p)

# Store assets.
full.convert("RGB").resize((512, 512), Image.LANCZOS).save(os.path.join(STORE, "icon_512.png"))
Image.open(os.path.join(OUT, "feature_graphic.png")).convert("RGB").save(os.path.join(STORE, "feature_graphic_1024x500.png"))

# Store skin previews.
for f in os.listdir(OUT):
    if f.startswith("skin_") and f.endswith(".png"):
        Image.open(os.path.join(OUT, f)).convert("RGBA").resize((300, 300), Image.LANCZOS).save(
            os.path.join(nodpi, f.replace(".png", ".webp")), "WEBP", quality=90)
print("icons, store assets and skin previews written")
