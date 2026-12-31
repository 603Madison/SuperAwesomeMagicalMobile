#!/usr/bin/env python3
# Copyright (C) 2026 SuperAwesomeMagicalMobile. SPDX-License-Identifier: Apache-2.0
"""Crops the aurora photos for SAM Home on flip phones (apps/SamaFlip/home), 480x640 (twice the
TCL Flip 2's screen), and checks that the home screen's text can be read on each one.

  make-flip-backgrounds.py <repo> <wallpaper-sources>

Needs Pillow; run it in the sama-wallpapers image. Credits: apps/SamaFlip/home/BACKGROUND-CREDITS.md
"""
import sys
from pathlib import Path
from PIL import Image, ImageChops, ImageFilter, ImageOps

Image.MAX_IMAGE_PIXELS = None
SIZE = (480, 640)
# A light dark veil over everything. The home screen draws the picture as it is.
VEIL, VEIL_ALPHA = (0x14, 0x12, 0x1B), 0.18
# Palette.PICTURE in Ui.kt.
TEXT = {"text": (0xFF, 0xFF, 0xFF), "name": (0xD6, 0xCB, 0xFF), "date": (0xBF, 0xDF, 0xFF)}
# As bright as the picture may be behind the text (relative luminance): 4.5:1 with "name", and a bit.
BRIGHTEST = 0.085
PICTURES = {  # name: (source, what to keep in the middle)
    "bg_hot_spring": ("{src}/nature/nature-yellowstone-aurora-hot-spring.jpg", (0.5, 0.4)),
    "bg_trees": ("{repo}/rom/vendor/sama/branding/wallpaper-phone.jpg", (0.5, 0.35)),
    "bg_lake": ("{src}/nature/nature-thorsmork-aurora-reflection.jpg", (0.5, 0.5)),
    "bg_mountains": ("{src}/nature/nature-grand-teton-aurora.jpg", (0.5, 0.5)),
}


def luminance(rgb):
    lin = [(c / 255 / 12.92) if c / 255 <= 0.03928 else ((c / 255 + 0.055) / 1.055) ** 2.4 for c in rgb]
    return 0.2126 * lin[0] + 0.7152 * lin[1] + 0.0722 * lin[2]


def dim_behind_text(picture):
    """Darkens only what's too bright behind the text, softly, so the colours and the rest stay."""
    small = picture.resize((60, 80), Image.BOX)
    gain = Image.new("L", small.size)
    for y in range(80):
        # Full effect behind the text, fading out above and below it.
        k = max(0.0, min(1.0, (y - 4) / 8, (62 - y) / 6))
        for x in range(60):
            bright = max(luminance(small.getpixel((min(59, max(0, x + d)), y))) for d in (-1, 0, 1))
            # Luminance goes with about the 2.2th power of a pixel's value.
            g = min(1.0, (BRIGHTEST * 0.8 / max(bright, 1e-6)) ** (1 / 2.2))
            gain.putpixel((x, y), round(255 * (1 - k + k * g)))
    gain = gain.filter(ImageFilter.GaussianBlur(2.5)).resize(picture.size, Image.BICUBIC)
    return ImageChops.multiply(picture, Image.merge("RGB", (gain,) * 3))


def main(repo, src):
    out = Path(repo) / "apps/SamaFlip/home/src/main/res/drawable-nodpi"
    out.mkdir(parents=True, exist_ok=True)
    ok = True
    for name, (path, centre) in PICTURES.items():
        picture = Image.open(path.format(repo=repo, src=src)).convert("RGB")
        picture = ImageOps.fit(picture, SIZE, Image.LANCZOS, centering=centre)
        picture = Image.blend(picture, Image.new("RGB", SIZE, VEIL), VEIL_ALPHA)
        for _ in range(4):  # each round softens its own edges, so one isn't enough
            picture = dim_behind_text(picture)
        picture.save(out / f"{name}.jpg", quality=86, optimize=True, progressive=False)
        # Where the text is, a little blurred (single stars don't matter), at its brightest.
        area = picture.crop((24, 100, 400, 440)).resize((94, 85), Image.BOX)
        brightest = sorted(luminance(p) for p in area.getdata())[int(94 * 85 * 0.99)]
        ratios = {k: (luminance(c) + 0.05) / (brightest + 0.05) for k, c in TEXT.items()}
        ok &= min(ratios.values()) >= 4.5
        print(name, (out / f"{name}.jpg").stat().st_size // 1024, "KB", {k: round(v, 1) for k, v in ratios.items()})
    if not ok:
        sys.exit("Some text is harder to read than WCAG AA (4.5) allows.")


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
