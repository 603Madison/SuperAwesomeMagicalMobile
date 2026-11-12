#!/usr/bin/env python3
"""Make the boot animation: rom/vendor/sama/branding/bootanimation.zip.

TL;DR: the SuperAwesomeMagical mark and wordmark on slate, with calm motion.

What plays (30 fps):
  part0, once, 1.2 s:   the big sparkle fades in while growing from 85% to 100%
                        (ease-out, no bounce). The small sparkle twinkles in a
                        little later. The wordmark fades in last.
  part1, loops, 2 s:    the small sparkle pulses gently (85% to 110%) and the big
                        sparkle breathes (brightness and glow, about 5%). The
                        loop is seamless and starts where part0 ends.

The mark's paths and colours are brand data shared with SuperAwesomeMagicalLinux's
mark (same as rom/vendor/sama/branding/logo.svg). This script is separate,
Apache-2.0 code: it flattens the paths itself and draws them with Pillow.

How to run it, from the repo root, in a throwaway container:

    podman run --rm --security-opt label=disable -v "$PWD":/r -w /r \\
        docker.io/library/python:3.12-slim bash -c \\
        "apt-get update -qq && apt-get install -y -qq libfribidi0 >/dev/null \\
         && pip install -q pillow==11.0.0 && python3 tools/make-bootanimation.py"

libfribidi0 turns on Pillow's full text layout, which applies Lexend's kerning
(for example between "A" and "w"). Without it the script still works and warns.

Format notes (frameworks/base/cmds/bootanimation/FORMAT.md and BootAnimation.cpp):
  - Frames are 720x900 PNGs, and desc.txt gives that same size. Without a
    trim.txt the player stretches every frame to the desc.txt size, then centres
    that box on the screen. The part lines paint the rest of the screen slate.
  - Every zip entry is STORED (the player skips compressed entries), with
    desc.txt first. Entry dates are fixed, so the same input gives the same zip.
"""

import io
import math
import re
import zipfile
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter, ImageFont, features

ROOT = Path(__file__).resolve().parent.parent
BRANDING = ROOT / "rom" / "vendor" / "sama" / "branding"
OUTPUT = BRANDING / "bootanimation.zip"
FONT = ROOT / "rom" / "vendor" / "sama" / "fonts" / "lexend" / "Lexend-VF.ttf"

# ---- Brand data (the mark is a 128x128 design; see logo.svg) ----------------
BIG_PATH = "M56 12 C61 56 72 67 116 72 C72 77 61 88 56 124 C51 88 40 77 4 72 C40 67 51 56 56 12 Z"
SMALL_PATH = "M106 4 C108 17 111 20 124 22 C111 24 108 27 106 40 C104 27 101 24 88 22 C101 20 104 17 106 4 Z"
GRADIENT_Y = (12.0, 124.0)  # vertical gradient on the big sparkle, in design units
GRADIENT_STOPS = [(0.0, "#CFBDFF"), (0.55, "#9F8CFF"), (1.0, "#6EF2B0")]  # aurora purple to green
SMALL_COLOUR = "#6EF2B0"  # aurora green
BACKGROUND = "#0B1220"  # slate
WORDMARK = "SuperAwesomeMagical"
WORDMARK_COLOUR = "#E6E9F2"
WORDMARK_WEIGHT = 700  # Lexend Bold, set on the variable font's wght axis

BIG_PIVOT = (60.0, 68.0)  # centre of the big sparkle's bounding box (4..116, 12..124)
SMALL_PIVOT = (106.0, 22.0)  # centre of the small sparkle
MARK_BOX = (4.0, 4.0, 124.0, 124.0)  # what the mark actually covers, in design units

# ---- Frame layout -----------------------------------------------------------
FPS = 30
FRAME_W, FRAME_H = 720, 900
UNIT = 336 / 128  # pixels per design unit: the 128-unit box is 336 px wide
WORDMARK_SIZE = 50  # px; the wordmark comes out about 585 px wide
GAP = 60  # px between the bottom of the mark and the top of the wordmark
SUPERSAMPLE = 8  # shapes and text are drawn this many times larger, then averaged down

# Glows are soft blurred copies of each sparkle drawn underneath it.
BIG_GLOW_RADIUS, BIG_GLOW_STRENGTH = 22, 0.42
SMALL_GLOW_RADIUS, SMALL_GLOW_STRENGTH = 9, 0.45

# ---- Timing -----------------------------------------------------------------
PART0_FRAMES = 36  # 1.2 s
PART1_FRAMES = 60  # 2.0 s loop
BIG_IN = (0.0, 0.80)  # (start, duration) in seconds
SMALL_IN = (0.35, 0.60)
WORDMARK_IN = (0.60, 0.55)
SMALL_TWINKLE_TURN = -30.0  # degrees the small sparkle turns through as it appears
PULSE_MIN, PULSE_MAX = 0.85, 1.10  # small sparkle scale range in part1
BREATH = 0.05  # big sparkle brightness swing in part1 (+-5%)
GLOW_BREATH = 0.10  # big glow strength swing in part1 (+-10% of a faint glow)


# ---- Small helpers ----------------------------------------------------------
def hex_rgb(value: str) -> tuple[int, int, int]:
    value = value.lstrip("#")
    return tuple(int(value[i : i + 2], 16) for i in (0, 2, 4))


def clamp01(x: float) -> float:
    return 0.0 if x < 0.0 else 1.0 if x > 1.0 else x


def progress(t: float, window: tuple[float, float]) -> float:
    start, duration = window
    return clamp01((t - start) / duration)


def ease_out_cubic(x: float) -> float:
    return 1.0 - (1.0 - x) ** 3


def ease_out_quad(x: float) -> float:
    return 1.0 - (1.0 - x) ** 2


def smoothstep(x: float) -> float:
    return x * x * (3.0 - 2.0 * x)


def brighten(rgb, amount: float) -> tuple[float, float, float]:
    """Positive amount mixes toward white, negative darkens; 0.05 is 5%."""
    if amount >= 0:
        return tuple(c + (255 - c) * amount for c in rgb)
    return tuple(c * (1.0 + amount) for c in rgb)


# ---- Paths: parse M/C/Z, transform, flatten the cubic curves ---------------
def parse_path(d: str):
    """Return the path's outlines as (start point, [(ctrl1, ctrl2, end), ...])."""
    tokens = re.findall(r"[MCZ]|-?\d+(?:\.\d+)?", d)
    outlines, i, current = [], 0, None
    while i < len(tokens):
        cmd = tokens[i]
        i += 1
        if cmd == "M":
            current = ((float(tokens[i]), float(tokens[i + 1])), [])
            outlines.append(current)
            i += 2
        elif cmd == "C":
            # One or more curves of three points each, until the next command letter.
            while i < len(tokens) and tokens[i] not in ("M", "C", "Z"):
                nums = [float(v) for v in tokens[i : i + 6]]
                current[1].append(((nums[0], nums[1]), (nums[2], nums[3]), (nums[4], nums[5])))
                i += 6
        elif cmd == "Z":
            pass  # outlines are closed when filled
        else:
            raise ValueError(f"unsupported path command {cmd!r}")
    return outlines


BIG = parse_path(BIG_PATH)
SMALL = parse_path(SMALL_PATH)


class Layout:
    """Where the mark and the wordmark sit inside the frame (fixed for all frames)."""

    def __init__(self, wordmark_top: float, wordmark_height: float):
        mark_h = (MARK_BOX[3] - MARK_BOX[1]) * UNIT
        group_h = mark_h + GAP + wordmark_height
        top = (FRAME_H - group_h) / 2
        mark_centre_x = (MARK_BOX[0] + MARK_BOX[2]) / 2
        self.mark_x = FRAME_W / 2 - mark_centre_x * UNIT  # frame px of design x = 0
        self.mark_y = top - MARK_BOX[1] * UNIT  # frame px of design y = 0
        # Baseline sits so the top of the tallest letter is GAP below the mark.
        self.baseline = top + mark_h + GAP - wordmark_top


def transform(layout: Layout, pivot, scale: float, turn_deg: float = 0.0):
    """Design units -> frame pixels, scaling (and turning) the shape about its pivot."""
    ca, sa = math.cos(math.radians(turn_deg)), math.sin(math.radians(turn_deg))

    def apply(point):
        x, y = point[0] - pivot[0], point[1] - pivot[1]
        x, y = (x * ca - y * sa) * scale + pivot[0], (x * sa + y * ca) * scale + pivot[1]
        return (layout.mark_x + x * UNIT, layout.mark_y + y * UNIT)

    return apply


def flatten(outlines, tf):
    """Turn each outline into a polygon in frame pixels (segments of about 1/4 px)."""
    polygons = []
    for start, curves in outlines:
        p0 = tf(start)
        points = [p0]
        for c1, c2, end in curves:
            p1, p2, p3 = tf(c1), tf(c2), tf(end)
            hull = math.dist(p0, p1) + math.dist(p1, p2) + math.dist(p2, p3)
            steps = max(8, math.ceil(hull * 4))
            for k in range(1, steps + 1):
                t = k / steps
                u = 1.0 - t
                a, b, c, d = u * u * u, 3 * u * u * t, 3 * u * t * t, t * t * t
                points.append(
                    (
                        a * p0[0] + b * p1[0] + c * p2[0] + d * p3[0],
                        a * p0[1] + b * p1[1] + c * p2[1] + d * p3[1],
                    )
                )
            p0 = p3
        polygons.append(points)
    return polygons


def coverage(polygons) -> Image.Image:
    """Anti-aliased coverage mask (mode L, frame size) of polygons in frame pixels."""
    xs = [x for poly in polygons for x, _ in poly]
    ys = [y for poly in polygons for _, y in poly]
    x0, y0 = max(0, math.floor(min(xs)) - 1), max(0, math.floor(min(ys)) - 1)
    x1, y1 = min(FRAME_W, math.ceil(max(xs)) + 1), min(FRAME_H, math.ceil(max(ys)) + 1)
    ss = SUPERSAMPLE
    big = Image.new("L", ((x1 - x0) * ss, (y1 - y0) * ss), 0)
    draw = ImageDraw.Draw(big)
    for poly in polygons:
        # Pillow puts sample points on integer coordinates; shift by half a sample so
        # each frame pixel averages the samples that lie inside it.
        draw.polygon([((x - x0) * ss - 0.5, (y - y0) * ss - 0.5) for x, y in poly], fill=255)
    mask = Image.new("L", (FRAME_W, FRAME_H), 0)
    mask.paste(big.reduce(ss), (x0, y0))
    return mask


# ---- Wordmark ---------------------------------------------------------------
def load_font(size: int) -> ImageFont.FreeTypeFont:
    if features.check("raqm"):
        font = ImageFont.truetype(str(FONT), size, layout_engine=ImageFont.Layout.RAQM)
    else:
        print("warning: Pillow has no raqm text layout (install libfribidi0); the wordmark is not kerned")
        font = ImageFont.truetype(str(FONT), size, layout_engine=ImageFont.Layout.BASIC)
    axes = font.get_variation_axes()
    values = [WORDMARK_WEIGHT if axis["name"] in (b"Weight", "Weight") else axis["default"] for axis in axes]
    if WORDMARK_WEIGHT not in values:
        raise SystemExit(f"{FONT.name} has no Weight axis")
    font.set_variation_by_axes(values)
    return font


def wordmark_mask(font: ImageFont.FreeTypeFont, baseline: float) -> Image.Image:
    """Wordmark coverage mask, centred across the frame with its baseline at `baseline`."""
    ss = SUPERSAMPLE
    left, top, right, bottom = (v / ss for v in font.getbbox(WORDMARK, anchor="ls"))
    pen_x = FRAME_W / 2 - (left + right) / 2
    x0, y0 = math.floor(pen_x + left) - 1, math.floor(baseline + top) - 1
    x1, y1 = math.ceil(pen_x + right) + 1, math.ceil(baseline + bottom) + 1
    if x0 < 0 or y0 < 0 or x1 > FRAME_W or y1 > FRAME_H:
        raise SystemExit("the wordmark does not fit in the frame")
    big = Image.new("L", ((x1 - x0) * ss, (y1 - y0) * ss), 0)
    ImageDraw.Draw(big).text(
        ((pen_x - x0) * ss, (baseline - y0) * ss), WORDMARK, font=font, fill=255, anchor="ls"
    )
    mask = Image.new("L", (FRAME_W, FRAME_H), 0)
    mask.paste(big.reduce(ss), (x0, y0))
    return mask


# ---- Drawing one frame ------------------------------------------------------
def gradient_fill(layout: Layout, scale: float, brightness: float) -> Image.Image:
    """The big sparkle's gradient, moved and scaled with the sparkle, as an RGB image."""
    stops = [(pos, brighten(hex_rgb(colour), brightness)) for pos, colour in GRADIENT_STOPS]
    column = []
    for row in range(FRAME_H):
        y_now = (row + 0.5 - layout.mark_y) / UNIT  # design y at this row, after scaling
        y = BIG_PIVOT[1] + (y_now - BIG_PIVOT[1]) / scale  # design y before scaling
        t = clamp01((y - GRADIENT_Y[0]) / (GRADIENT_Y[1] - GRADIENT_Y[0]))
        for (p_a, c_a), (p_b, c_b) in zip(stops, stops[1:]):
            if t <= p_b:
                f = (t - p_a) / (p_b - p_a)
                column.append(tuple(round(a + (b - a) * f) for a, b in zip(c_a, c_b)))
                break
    img = Image.new("RGB", (1, FRAME_H))
    img.putdata(column)
    return img.resize((FRAME_W, FRAME_H), Image.Resampling.NEAREST)


def paint(canvas: Image.Image, colour, mask: Image.Image, opacity: float) -> Image.Image:
    """Composite a colour (RGB tuple or image) through mask * opacity onto canvas."""
    if opacity <= 0:
        return canvas
    layer = colour.convert("RGBA") if isinstance(colour, Image.Image) else Image.new("RGBA", canvas.size, colour)
    layer.putalpha(mask.point([round(v * min(opacity, 1.0)) for v in range(256)]))
    return Image.alpha_composite(canvas, layer)


def render(layout, word_mask, big_scale, big_alpha, big_bright, big_glow,
           small_scale, small_turn, small_alpha, word_alpha) -> Image.Image:
    canvas = Image.new("RGBA", (FRAME_W, FRAME_H), hex_rgb(BACKGROUND) + (255,))

    if big_alpha > 0:
        big_mask = coverage(flatten(BIG, transform(layout, BIG_PIVOT, big_scale)))
        fill = gradient_fill(layout, big_scale, big_bright)
        glow = big_mask.filter(ImageFilter.GaussianBlur(BIG_GLOW_RADIUS * big_scale))
        canvas = paint(canvas, fill, glow, big_alpha * big_glow)
    if small_alpha > 0:
        small_mask = coverage(flatten(SMALL, transform(layout, SMALL_PIVOT, small_scale, small_turn)))
        small_glow = small_mask.filter(ImageFilter.GaussianBlur(SMALL_GLOW_RADIUS * small_scale))
        canvas = paint(canvas, hex_rgb(SMALL_COLOUR), small_glow, small_alpha * SMALL_GLOW_STRENGTH)
    if big_alpha > 0:
        canvas = paint(canvas, fill, big_mask, big_alpha)
    if small_alpha > 0:
        canvas = paint(canvas, hex_rgb(SMALL_COLOUR), small_mask, small_alpha)
    canvas = paint(canvas, hex_rgb(WORDMARK_COLOUR), word_mask, word_alpha)
    return canvas.convert("RGB")


def part0_frame(layout, word_mask, n: int) -> Image.Image:
    t = n / FPS
    big = progress(t, BIG_IN)
    small = progress(t, SMALL_IN)
    word = progress(t, WORDMARK_IN)
    return render(
        layout,
        word_mask,
        big_scale=0.85 + 0.15 * ease_out_cubic(big),
        big_alpha=ease_out_quad(big),
        big_bright=0.0,
        big_glow=BIG_GLOW_STRENGTH,
        small_scale=0.4 + 0.6 * ease_out_cubic(small),
        small_turn=SMALL_TWINKLE_TURN * (1.0 - ease_out_cubic(small)),
        small_alpha=ease_out_quad(small),
        word_alpha=smoothstep(word),
    )


# The pulse is a plain sine wave between PULSE_MIN and PULSE_MAX, shifted so the
# loop starts at scale 1.0 (where part0 leaves the small sparkle).
PULSE_MID = (PULSE_MIN + PULSE_MAX) / 2
PULSE_AMP = (PULSE_MAX - PULSE_MIN) / 2
PULSE_PHASE = math.asin((1.0 - PULSE_MID) / PULSE_AMP)


def part1_frame(layout, word_mask, n: int) -> Image.Image:
    angle = 2 * math.pi * n / PART1_FRAMES  # frame PART1_FRAMES would equal frame 0
    breath = math.sin(angle)
    return render(
        layout,
        word_mask,
        big_scale=1.0,
        big_alpha=1.0,
        big_bright=BREATH * breath,
        big_glow=BIG_GLOW_STRENGTH * (1.0 + GLOW_BREATH * breath),
        small_scale=PULSE_MID + PULSE_AMP * math.sin(angle + PULSE_PHASE),
        small_turn=0.0,
        small_alpha=1.0,
        word_alpha=1.0,
    )


# ---- Zip --------------------------------------------------------------------
def png_bytes(image: Image.Image) -> bytes:
    buf = io.BytesIO()
    image.save(buf, "PNG", optimize=True)
    return buf.getvalue()


def stored_entry(name: str) -> zipfile.ZipInfo:
    info = zipfile.ZipInfo(name, date_time=(2026, 1, 1, 0, 0, 0))
    info.compress_type = zipfile.ZIP_STORED
    info.external_attr = 0o644 << 16
    return info


def main() -> None:
    font = load_font(WORDMARK_SIZE * SUPERSAMPLE)
    _, word_top, _, _ = (v / SUPERSAMPLE for v in font.getbbox(WORDMARK, anchor="ls"))
    layout = Layout(wordmark_top=word_top, wordmark_height=-word_top)
    word_mask = wordmark_mask(font, layout.baseline)

    bg = BACKGROUND.upper()
    desc = f"{FRAME_W} {FRAME_H} {FPS}\nc 1 0 part0 {bg}\nc 0 0 part1 {bg}\n"
    parts = [("part0", PART0_FRAMES, part0_frame), ("part1", PART1_FRAMES, part1_frame)]

    with zipfile.ZipFile(OUTPUT, "w", zipfile.ZIP_STORED) as zf:
        zf.writestr(stored_entry("desc.txt"), desc)
        for name, count, make in parts:
            for n in range(count):
                zf.writestr(stored_entry(f"{name}/{n:05d}.png"), png_bytes(make(layout, word_mask, n)))
            print(f"{name}: {count} frames")
    size_mb = OUTPUT.stat().st_size / 1e6
    print(f"wrote {OUTPUT.relative_to(ROOT)} ({size_mb:.2f} MB)")


if __name__ == "__main__":
    main()
