#!/usr/bin/env python3
"""Make SAM Wallpapers' pack (D66): drawables, thumbnails, the picker's list and the credits.

    make-wallpaper-pack.py <out dir> <pack.json> <photo sources dir> [<LineageOS Backgrounds dir>]

Writes into <out dir>:
  res/drawable-nodpi/<name>.jpg and <name>_small.jpg   the wallpapers and the picker's thumbnails
  res/values/wallpapers.xml                            partner_wallpapers, the list the picker reads
  assets/CREDITS.txt                                   who made each one, and its licence

Three kinds of wallpaper:
  - drawn here: SAM "orbs" (soft glowing blobs over a gradient, in the style of
    SuperAwesomeMagicalLinux's orbs, but our own code) and calm gradients and waves, in
    portrait (1440x3200) so nothing is stretched;
  - photos and artwork listed in pack.json (public domain or CC0 only), read from the sources
    dir and checked against their SHA-256;
  - LineageOS's own Backgrounds (Apache-2.0), if their folder is given.
A wallpaper's name starts with its collection: orbs_, gradient_, nature_, space_, art_, lineage_.

Needs numpy and Pillow; build/build-wallpapers runs it in a throwaway container.
"""

import hashlib
import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image

W, H = 1440, 3200          # generated wallpapers: a phone's shape (20:9)
PHOTO_SHORT_SIDE = 2400    # photos keep their shape, scaled so the short side is at most this
PHOTO_LONG_SIDE = 4800
THUMB_WIDTH = 360
QUALITY = 88


def hex_rgb(h):
    h = h.lstrip("#")
    return np.array([int(h[i:i + 2], 16) / 255.0 for i in (0, 2, 4)])


# ------------------------------------------------------------------ drawn wallpapers

# name: (top colour, bottom colour, glow colours). The first two are SuperAwesomeMagicalLinux's
# own orbs colours (tools/wallpapers.py), the rest are new colourways in the same spirit.
ORBS = {
    "aurora": ("#140F2A", "#0B1220", ["#5B3FD1", "#0B7A4F", "#7B4FE0", "#2563EB", "#12A36A"]),
    "aurora_light": ("#EDE7FB", "#F5F7FB", ["#CFBDFF", "#9AF0C4", "#E2D6FF", "#B3CDFF", "#B8F5D6"]),
    "dusk": ("#1B1030", "#0E0B1A", ["#9B4FE0", "#E0559B", "#F28C4E", "#5B3FD1", "#C2417A"]),
    "ocean": ("#06162A", "#050B14", ["#1E6FD9", "#0EA5A4", "#2563EB", "#14B8A6", "#3B5BDB"]),
    "forest": ("#0A1A14", "#060E0B", ["#0B7A4F", "#12A36A", "#2F855A", "#3FBF8F", "#1E6B5C"]),
    "ember": ("#1F0F0A", "#120806", ["#E0632B", "#F2A54E", "#C2410C", "#E05A7A", "#9A3412"]),
    "midnight": ("#0B0E2A", "#05060F", ["#3B3FD1", "#7B4FE0", "#1E3A8A", "#5B3FD1", "#2563EB"]),
    "lagoon": ("#071A1F", "#0B1220", ["#0EA5A4", "#5B3FD1", "#14B8A6", "#2563EB", "#6EF2B0"]),
    "rose_light": ("#FBEFF4", "#F7F2FB", ["#F9C6D8", "#E2D6FF", "#FDDCC6", "#CFBDFF", "#F7B8CF"]),
    "mint_light": ("#ECFBF4", "#F2F7FB", ["#9AF0C4", "#B3E5FC", "#B8F5D6", "#CFE9FF", "#A7F3D0"]),
    "lavender_light": ("#F3EEFF", "#F8F6FF", ["#CFBDFF", "#E2D6FF", "#B3CDFF", "#D8C8FF", "#C4B5FD"]),
    "sunrise_light": ("#FFF4EA", "#FDF2F8", ["#FDD3A8", "#F9C6D8", "#FDE68A", "#FBCFE8", "#FED7AA"]),
}

# Where the glows sit (x, y as fractions of the screen) and how big they are (fraction of width).
ORB_LAYOUT = [(0.18, 0.16, 0.85), (0.86, 0.34, 0.75), (0.30, 0.58, 0.80), (0.78, 0.80, 0.85),
              (0.40, 0.95, 0.70)]

# name: (stops from top to bottom), or ("waves", base top, base bottom, wave colours)
GRADIENTS = {
    "twilight": ("#2B1B5A", "#141A3A", "#0B1220"),
    "lagoon": ("#0B4F3A", "#123A5A", "#0B1220"),
    "slate": ("#243047", "#141C2E", "#0B1220"),
    "dawn": ("#3B2A6B", "#7A4A86", "#E8946A"),
    "mist_light": ("#E0F2FE", "#EDE9FE", "#F5F3FF"),
    "blush_light": ("#FDE2F3", "#EDE7FB", "#E0E7FF"),
    "sand_light": ("#FEF3C7", "#FDE8E4", "#FCE7F3"),
    "aurora_waves": ("waves", "#0E1430", "#0B1220", ["#5B3FD1", "#12A36A", "#2563EB", "#7B4FE0"]),
    "deep_sea_waves": ("waves", "#0A1A33", "#050B14", ["#1E3A8A", "#2563EB", "#0EA5A4", "#1E6FD9"]),
    "lavender_waves_light": ("waves", "#F5F0FF", "#EEF2FF", ["#CFBDFF", "#B3CDFF", "#E2D6FF", "#C4B5FD"]),
}


def vertical(top, bottom):
    t = np.linspace(0.0, 1.0, H)[:, None, None]
    return hex_rgb(top) * (1 - t) + hex_rgb(bottom) * t * np.ones((1, W, 1))


def smooth_noise(rng, cells_x, cells_y):
    """Low-frequency value noise in 0..1, the size of the screen."""
    grid = rng.random((cells_y, cells_x)).astype(np.float32)
    img = Image.fromarray((grid * 255).astype(np.uint8)).resize((W, H), Image.BICUBIC)
    return np.asarray(img, dtype=np.float32)[..., None] / 255.0


def finish(img, rng, grain=0.010):
    img = img + rng.normal(0.0, grain, (H, W, 1))     # a little film grain
    return Image.fromarray((np.clip(img, 0, 1) * 255 + 0.5).astype(np.uint8))


def draw_orbs(name, top, bottom, glows, seed):
    rng = np.random.default_rng(seed)
    img = vertical(top, bottom)
    light = np.mean(hex_rgb(top)) > 0.5
    y = (np.arange(H, dtype=np.float32) / W)[:, None]   # both axes in widths, so glows stay round
    x = (np.arange(W, dtype=np.float32) / W)[None, :]
    for (cx, cy, size), colour in zip(ORB_LAYOUT, glows):
        cx += rng.uniform(-0.05, 0.05)
        cy += rng.uniform(-0.04, 0.04)
        r = size * rng.uniform(0.9, 1.1)
        d2 = ((x - cx) ** 2 + (y - cy * H / W) ** 2) / (r * r)
        a = (0.75 if light else 0.70) * np.exp(-2.2 * d2)[..., None]
        c = hex_rgb(colour)
        img = img * (1 - a) + c * a
    ripple = smooth_noise(rng, 6, 12) - 0.5
    img = img + ripple * (0.035 if not light else 0.02)
    return finish(img, rng)


@np.errstate(over="ignore")
def draw_gradient(name, spec, seed):
    rng = np.random.default_rng(seed)
    if spec[0] == "waves":
        _, top, bottom, colours = spec
        img = vertical(top, bottom)
        light = np.mean(hex_rgb(top)) > 0.5
        yy = np.arange(H, dtype=np.float32)[:, None]
        xx = np.arange(W, dtype=np.float32)[None, :]
        for i, colour in enumerate(colours):
            base = H * (0.30 + 0.17 * i)
            amp = H * rng.uniform(0.025, 0.045)
            wave = base + amp * np.sin(xx / W * np.pi * rng.uniform(1.2, 2.0) + rng.uniform(0, 6.28))
            band = 1.0 / (1.0 + np.exp((yy - wave) / (H * 0.012)))   # soft edge
            a = (0.30 if light else 0.42) * (1 - band)[..., None] * (0.55 + 0.45 * (i + 1) / len(colours))
            img = img * (1 - a) + hex_rgb(colour) * a
        return finish(img, rng, grain=0.006)
    stops = [hex_rgb(c) for c in spec]
    t = np.linspace(0.0, 1.0, H)[:, None]
    tilt = np.linspace(-0.06, 0.06, W)[None, :]          # a slight diagonal
    t = np.clip(t + tilt, 0, 1)[..., None]
    seg = t * (len(stops) - 1)
    i = np.clip(seg.astype(int), 0, len(stops) - 2)
    f = seg - i
    a = np.take(np.stack(stops), i[..., 0], axis=0)
    b = np.take(np.stack(stops), i[..., 0] + 1, axis=0)
    img = a * (1 - f) + b * f
    return finish(img, rng, grain=0.006)


# ------------------------------------------------------------------ output

def save(img, out, name):
    drawable = out / "res" / "drawable-nodpi"
    img = img.convert("RGB")
    img.save(drawable / f"{name}.jpg", "JPEG", quality=QUALITY, optimize=True, progressive=True)
    thumb = img.copy()
    thumb.thumbnail((THUMB_WIDTH, THUMB_WIDTH * 4), Image.LANCZOS)
    thumb.save(drawable / f"{name}_small.jpg", "JPEG", quality=80, optimize=True)


def fit_photo(img):
    w, h = img.size
    scale = min(1.0, PHOTO_SHORT_SIDE / min(w, h), PHOTO_LONG_SIDE / max(w, h))
    if scale < 1.0:
        img = img.resize((round(w * scale), round(h * scale)), Image.LANCZOS)
    return img


def pad_to_phone(img):
    """Keeps the whole image (a planet on black) by extending its background to a phone's shape."""
    w, h = img.size
    target_h = max(h, round(w * H / W))
    if target_h == h:
        return img
    corner = img.getpixel((0, 0))
    canvas = Image.new("RGB", (w, target_h), corner)
    canvas.paste(img, (0, (target_h - h) // 2))
    return canvas


def sha256(path):
    h = hashlib.sha256()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


def main():
    out, pack_json, sources = Path(sys.argv[1]), Path(sys.argv[2]), Path(sys.argv[3])
    lineage = Path(sys.argv[4]) if len(sys.argv) > 4 else None
    (out / "res" / "drawable-nodpi").mkdir(parents=True, exist_ok=True)
    (out / "res" / "values").mkdir(parents=True, exist_ok=True)
    (out / "assets").mkdir(parents=True, exist_ok=True)
    names, credits = [], []

    for i, (name, (top, bottom, glows)) in enumerate(ORBS.items()):
        save(draw_orbs(name, top, bottom, glows, seed=11 + i), out, f"orbs_{name}")
        names.append(f"orbs_{name}")
    for i, (name, spec) in enumerate(GRADIENTS.items()):
        save(draw_gradient(name, spec, seed=101 + i), out, f"gradient_{name}")
        names.append(f"gradient_{name}")
    credits.append("SAM orbs and calm gradients\nMade for SuperAwesomeMagicalMobile by "
                   "tools/make-wallpaper-pack.py (Apache-2.0). The orbs follow the style and "
                   "colours of SuperAwesomeMagicalLinux's orbs wallpapers.")

    pack = json.loads(pack_json.read_text())
    for item in pack["wallpapers"]:
        src = sources / item["file"]
        if not src.exists():
            sys.exit(f"missing source image {src} (see {pack_json})")
        if sha256(src) != item["sha256"]:
            sys.exit(f"{src} doesn't match its SHA-256 in {pack_json}")
        with Image.open(src) as img:
            img = img.convert("RGB")
            if item.get("fit") == "pad":
                img = pad_to_phone(img)
            save(fit_photo(img), out, item["name"])
        names.append(item["name"])
        credits.append(f"{item['title']}\n{item['creator']}. {item['license']}.\n{item['source']}")

    if lineage and lineage.is_dir():
        for jpg in sorted(lineage.glob("*.jpg")):
            if jpg.stem.endswith("_small"):
                continue
            name = "lineage_" + jpg.stem
            with Image.open(jpg) as img:
                save(img.convert("RGB"), out, name)
            names.append(name)
        credits.append("LineageOS designs\nThe LineageOS Project. Apache-2.0.\n"
                       "https://github.com/LineageOS/android_packages_apps_Backgrounds")

    items = "\n".join(f"        <item>{n}</item>" for n in names)
    (out / "res" / "values" / "wallpapers.xml").write_text(
        '<?xml version="1.0" encoding="utf-8"?>\n'
        "<!-- Generated by tools/make-wallpaper-pack.py. The list the system wallpaper picker "
        "reads. -->\n<resources>\n"
        f'    <array name="partner_wallpapers" translatable="false">\n{items}\n    </array>\n'
        "</resources>\n")
    (out / "assets" / "CREDITS.txt").write_text(
        "Every wallpaper here is ours, public domain, CC0 or Apache-2.0.\n\n"
        + "\n\n".join(credits) + "\n")
    print(f"{len(names)} wallpapers")


if __name__ == "__main__":
    main()
