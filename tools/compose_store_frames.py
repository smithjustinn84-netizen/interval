#!/usr/bin/env python3
"""Sets the transparent device renders of `render_store_frames.py` in the Track & Chalk studio.

Each render (a phone, two phones, a tablet and a phone, in portrait and landscape) is cut to its devices, stood
on a dark slate ground under a chalk glow, with the track's lanes as hairline arcs behind it and a headline in
Barlow Condensed, and written to `docs/assets/store/` at the render's own size.

    /Applications/Blender.app/Contents/MacOS/Blender --background --python tools/render_store_frames.py
    uv run --with pillow tools/compose_store_frames.py

Options: `--frames-dir` (the renders, `build/store_frames`), `--output-dir` (`docs/assets/store`), `--only`.
"""

from __future__ import annotations

import argparse
from dataclasses import dataclass
from pathlib import Path

from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageFont

REPO_ROOT = Path(__file__).resolve().parent.parent
FRAMES_DIR = REPO_ROOT / "build" / "store_frames"
OUTPUT_DIR = REPO_ROOT / "docs" / "assets" / "store"
FONTS = REPO_ROOT / "core" / "core" / "composeResources" / "font"

# The theme's colours (core/core/src/ui/Theme.kt).
PINE = (14, 23, 20)
SLATE_LIT = (27, 38, 35)
CHALK = (247, 243, 233)
GOLD = (229, 169, 16)
QUIET = (190, 196, 188)

SUPERSAMPLE = 2


@dataclass(frozen=True)
class Copy:
    eyebrow: str
    headline: tuple[str, ...]
    line: str


COPY: dict[str, Copy] = {
    "hero_timer": Copy(
        eyebrow="Conditioning",
        headline=("Every interval,", "on the dial"),
        line="Work, rest and rounds set in seconds. Called aloud, kept through sleep.",
    ),
    "dual_today_workout": Copy(
        eyebrow="Today",
        headline=("The day in order.", "Then the clock."),
        line="A coach's line, one Start, and a ring that counts the work down.",
    ),
    "companion_tablet_phone": Copy(
        eyebrow="Strength · Mobility",
        headline=("Phone and tablet,", "all on the device"),
        line="134 exercises drawn in motion. No account, no analytics, no ads.",
    ),
}


def font(name: str, size: float) -> ImageFont.FreeTypeFont:
    return ImageFont.truetype(str(FONTS / name), round(size))


def ground(width: int, height: int) -> Image.Image:
    """Dark slate: pine at the edges, a little lit toward the top, with a fine grain."""
    base = Image.new("RGB", (width, height), PINE)
    lit = Image.new("RGB", (width, height), SLATE_LIT)
    falloff = Image.linear_gradient("L").resize((width, height)).point(lambda v: round((255 - v) * 0.55))
    base.paste(lit, mask=falloff)
    grain = Image.effect_noise((width, height), 9).point(lambda v: round(128 + (v - 128) * 0.5))
    grained = ImageChops.overlay(base, Image.merge("RGB", (grain, grain, grain)))
    return Image.blend(base, grained, 0.35)


def glow(size: tuple[int, int], box: tuple[int, int, int, int], alpha: float) -> Image.Image:
    """A chalk radial glow about [box], as an RGBA layer the size of the picture."""
    left, top, right, bottom = box
    reach = round(max(right - left, bottom - top) * 1.5)
    spot = Image.radial_gradient("L").resize((reach, reach)).point(lambda v: round((255 - v) ** 2 / 255 * alpha))
    mask = Image.new("L", size, 0)
    mask.paste(spot, ((left + right - reach) // 2, (top + bottom - reach) // 2))
    layer = Image.new("RGBA", size, CHALK + (0,))
    layer.putalpha(mask)
    return layer


def lanes(size: tuple[int, int], center: tuple[float, float], first: float, gap: float) -> Image.Image:
    """The track's lanes: hairline arcs about [center], one of them gold, fading toward the picture's foot."""
    width, height = size
    big = Image.new("RGBA", (width * SUPERSAMPLE, height * SUPERSAMPLE), (0, 0, 0, 0))
    draw = ImageDraw.Draw(big)
    cx, cy = center[0] * SUPERSAMPLE, center[1] * SUPERSAMPLE
    for lane in range(9):
        radius = (first + gap * lane) * SUPERSAMPLE
        ink = GOLD + (120,) if lane == 3 else CHALK + (34,)
        draw.ellipse((cx - radius, cy - radius, cx + radius, cy + radius), outline=ink, width=SUPERSAMPLE)
    layer = big.resize(size, Image.LANCZOS)
    fade = Image.linear_gradient("L").resize(size).point(lambda v: 255 - round(v * 0.8))
    layer.putalpha(ImageChops.multiply(layer.getchannel("A"), fade))
    return layer


def shadow(devices: Image.Image, blur: float, drop: int) -> Image.Image:
    """The devices' soft shadow on the ground, to paste where they go."""
    pad = round(blur * 3)
    alpha = Image.new("L", (devices.width + pad * 2, devices.height + pad * 2 + drop), 0)
    alpha.paste(devices.getchannel("A"), (pad, pad + drop))
    alpha = alpha.filter(ImageFilter.GaussianBlur(blur)).point(lambda v: round(v * 0.6))
    layer = Image.new("RGBA", alpha.size, (0, 0, 0, 0))
    layer.putalpha(alpha)
    return layer


def fitted(devices: Image.Image, region: tuple[int, int, int, int]) -> tuple[Image.Image, tuple[int, int]]:
    """[devices] scaled to fit [region], never up, and where its corner goes to sit in the middle of it."""
    left, top, right, bottom = region
    scale = min((right - left) / devices.width, (bottom - top) / devices.height, 1.0)
    if scale < 1.0:
        devices = devices.resize((round(devices.width * scale), round(devices.height * scale)), Image.LANCZOS)
    return devices, ((left + right - devices.width) // 2, (top + bottom - devices.height) // 2)


def headline(picture: Image.Image, copy: Copy, origin: tuple[int, int], unit: float, width: int) -> None:
    """The eyebrow, the headline's lines and the line under them, set from [origin] at [unit] px a headline line."""
    draw = ImageDraw.Draw(picture)
    x, y = origin
    trial = font("barlow_condensed_extrabold.ttf", unit)
    widest = max(draw.textlength(line.upper(), font=trial) for line in copy.headline)
    unit = min(unit, unit * width / widest)
    draw.rectangle((x, y, x + unit * 0.5, y + max(3, unit * 0.045)), fill=GOLD)
    y += unit * 0.22
    draw.text((x, y), copy.eyebrow.upper(), font=font("barlow_condensed_semibold.ttf", unit * 0.3), fill=GOLD)
    y += unit * 0.5
    display = font("barlow_condensed_extrabold.ttf", unit)
    for line in copy.headline:
        draw.text((x, y), line.upper(), font=display, fill=CHALK)
        y += unit * 0.98
    y += unit * 0.34
    body = font("barlow_regular.ttf", unit * 0.31)
    words, row = copy.line.split(), ""
    for word in words:
        if row and draw.textlength(f"{row} {word}", font=body) > width:
            draw.text((x, y), row, font=body, fill=QUIET)
            y += unit * 0.42
            row = word
        else:
            row = f"{row} {word}".strip()
    draw.text((x, y), row, font=body, fill=QUIET)


def compose(name: str, fmt: str, frames_dir: Path, output_dir: Path) -> Path:
    render = Image.open(frames_dir / f"{name}_{fmt}.png").convert("RGBA")
    width, height = render.size
    devices = render.crop(render.getbbox())
    if fmt == "portrait":
        margin = round(width * 0.075)
        unit = width * 0.128
        text_at, text_width = (margin, round(height * 0.07)), width - margin * 2
        region = (margin // 2, round(height * 0.29), width - margin // 2, height - round(height * 0.045))
        arcs = lanes(render.size, (width * 1.05, height * 0.02), width * 0.5, width * 0.085)
    else:
        margin = round(width * 0.06)
        unit = height * 0.118
        text_at, text_width = (margin, round(height * 0.29)), round(width * 0.35)
        region = (round(width * 0.46), round(height * 0.07), width - margin // 2, height - round(height * 0.07))
        arcs = lanes(render.size, (width * 0.02, height * 1.25), height * 0.62, height * 0.07)
    devices, at = fitted(devices, region)
    box = (at[0], at[1], at[0] + devices.width, at[1] + devices.height)

    picture = ground(width, height).convert("RGBA")
    picture.alpha_composite(arcs)
    picture.alpha_composite(glow(render.size, box, 0.16))
    blur = width * 0.022
    cast = shadow(devices, blur, round(blur * 0.9))
    picture.alpha_composite(cast, (at[0] - round(blur * 3), at[1] - round(blur * 3)))
    picture.alpha_composite(devices, at)
    headline(picture, COPY[name], text_at, unit, text_width)

    output_dir.mkdir(parents=True, exist_ok=True)
    out = output_dir / f"{name}_{fmt}.png"
    picture.convert("RGB").save(out, optimize=True)
    return out


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--frames-dir", type=Path, default=FRAMES_DIR)
    parser.add_argument("--output-dir", type=Path, default=OUTPUT_DIR)
    parser.add_argument("--only", nargs="+", choices=list(COPY), default=list(COPY))
    args = parser.parse_args()
    for name in args.only:
        for fmt in ("portrait", "landscape"):
            out = compose(name, fmt, args.frames_dir, args.output_dir)
            print(f"{out.relative_to(REPO_ROOT)} ({out.stat().st_size // 1024} KB)")


if __name__ == "__main__":
    main()
