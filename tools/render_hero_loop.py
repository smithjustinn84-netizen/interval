#!/usr/bin/env python3
"""Draws the docs landing page's hero as a short loop: chalk dust adrift over `docs/hero.png`, its light breathing.

Every mote lives one loop, fading in and out as it drifts, each from its own moment, so the last frame meets the
first; the still is the poster, which the clip only ever adds a little light to. Needs ffmpeg on the path.

    uv run --with pillow tools/render_hero_loop.py        # writes docs/assets/hero.mp4
"""

from __future__ import annotations

import math
import random
import subprocess
import tempfile
from pathlib import Path

from PIL import Image, ImageChops, ImageDraw, ImageFilter

REPO_ROOT = Path(__file__).resolve().parent.parent
POSTER = REPO_ROOT / "docs" / "hero.png"
OUTPUT = REPO_ROOT / "docs" / "assets" / "hero.mp4"

SECONDS = 6
FPS = 24
MOTES = 420
CHALK = (247, 243, 233)
# Where the still's own chalk lies (beside the bell), as shares of the picture: most motes rise from there.
DUST_AT = (0.74, 0.66)
DUST_SPREAD = (0.13, 0.16)
BREATH = 0.05
QUALITY = 27


def motes(rng: random.Random) -> list[tuple[float, ...]]:
    """Each mote's start (as shares of the picture), drift, radius in px, brightness and moment in the loop."""
    made = []
    for index in range(MOTES):
        if index % 5 == 0:
            x, y = rng.random(), rng.random()
        else:
            x, y = rng.gauss(DUST_AT[0], DUST_SPREAD[0]), rng.gauss(DUST_AT[1], DUST_SPREAD[1])
        drift = (rng.uniform(-0.05, -0.012), rng.uniform(-0.045, 0.01))
        made.append((x, y, *drift, rng.uniform(0.5, 1.7), rng.uniform(0.1, 0.5), rng.random()))
    return made


def frame(poster: Image.Image, light: Image.Image, dust: list[tuple[float, ...]], at: float) -> Image.Image:
    width, height = poster.size
    layer = Image.new("L", poster.size, 0)
    draw = ImageDraw.Draw(layer)
    for x, y, dx, dy, radius, bright, moment in dust:
        life = (at + moment) % 1.0
        cx, cy = (x + dx * life) * width, (y + dy * life) * height
        alpha = round(255 * bright * math.sin(math.pi * life) ** 2)
        draw.ellipse((cx - radius, cy - radius, cx + radius, cy + radius), fill=alpha)
    layer = layer.filter(ImageFilter.GaussianBlur(0.6))
    breath = BREATH * (0.5 - 0.5 * math.cos(2 * math.pi * at))
    lit = ImageChops.add(layer, light.point(lambda v: round(v * breath)))
    out = poster.copy()
    out.paste(Image.new("RGB", poster.size, CHALK), mask=lit)
    return out


def main() -> None:
    poster = Image.open(POSTER).convert("RGB")
    width, height = poster.size
    reach = round(width * 0.9)
    spot = Image.radial_gradient("L").resize((reach, reach)).point(lambda v: 255 - v)
    light = Image.new("L", poster.size, 0)
    light.paste(spot, (round(width * 0.8) - reach // 2, round(height * 0.35) - reach // 2))
    dust = motes(random.Random(15))
    count = SECONDS * FPS
    with tempfile.TemporaryDirectory() as frames:
        for index in range(count):
            frame(poster, light, dust, index / count).save(Path(frames) / f"{index:04d}.png")
        subprocess.run(
            [
                "ffmpeg", "-y", "-loglevel", "error", "-framerate", str(FPS), "-i", f"{frames}/%04d.png",
                "-c:v", "libx264", "-preset", "slow", "-crf", str(QUALITY), "-pix_fmt", "yuv420p",
                "-movflags", "+faststart", "-an", str(OUTPUT),
            ],
            check=True,
        )
    print(f"{OUTPUT.relative_to(REPO_ROOT)} ({OUTPUT.stat().st_size // 1024} KB, {SECONDS} s)")


if __name__ == "__main__":
    main()
