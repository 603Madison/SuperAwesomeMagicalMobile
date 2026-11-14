#!/usr/bin/env python3
"""Make the phone wallpaper from the aurora photo.

Reads  rom/vendor/sama/branding/aurora-3840x2160.jpg  (public domain, NPS; see
WALLPAPER-CREDITS.md) and writes  rom/vendor/sama/branding/wallpaper-phone.jpg.

The crop is a 9:16 slice: x 1320 to 2535 (1215 px wide) at full height (2160 px).
It shows the green aurora behind the trees with purple sky above. The slice is
scaled to 1440x2560 and saved as JPEG quality 88.

Run it in a throwaway container (needs only Pillow), from the repo root:

    podman run --rm --security-opt label=disable -v "$PWD":/r -w /r \\
        docker.io/library/python:3.12-slim \\
        bash -c "pip install -q pillow==11.0.0 && python3 tools/make-wallpaper.py"
"""

from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
BRANDING = ROOT / "rom" / "vendor" / "sama" / "branding"
SOURCE = BRANDING / "aurora-3840x2160.jpg"
OUTPUT = BRANDING / "wallpaper-phone.jpg"

# Crop box in source pixels: (left, top, right, bottom). 1215 x 2160 is exactly 9:16.
CROP = (1320, 0, 2535, 2160)
SIZE = (1440, 2560)
QUALITY = 88


def main() -> None:
    with Image.open(SOURCE) as src:
        if src.size != (3840, 2160):
            raise SystemExit(f"{SOURCE.name} is {src.size}, expected (3840, 2160)")
        phone = src.convert("RGB").crop(CROP).resize(SIZE, Image.Resampling.LANCZOS)
    phone.save(OUTPUT, "JPEG", quality=QUALITY, optimize=True, progressive=True)
    print(f"wrote {OUTPUT.relative_to(ROOT)} {phone.size[0]}x{phone.size[1]}")


if __name__ == "__main__":
    main()
