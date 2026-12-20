#!/usr/bin/env python3
"""Render Android launcher icons and the Android TV banner from the project logos."""

from __future__ import annotations

from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / "android" / "app" / "src" / "main" / "res"
TILE_SOURCE = ROOT / "fulllogo.png"
POSTER_SOURCE = ROOT / "logo.png"

# Opaque cream tile inside fulllogo.png, excluding its drop shadow.
TILE_BOX = (24, 33, 867, 876)
CREAM = (252, 245, 226, 255)

DENSITIES = {"mdpi": 1.0, "hdpi": 1.5, "xhdpi": 2.0, "xxhdpi": 3.0, "xxxhdpi": 4.0}
LEGACY_DP = 48
ADAPTIVE_DP = 108
# Adaptive icons only show the central 72dp; size the tile so its art fills that window.
ADAPTIVE_TILE_DP = 84

BANNER_SIZES = {"drawable": (320, 180), "drawable-xhdpi": (640, 360)}
BANNER_TOP = (255, 247, 224)
BANNER_BOTTOM = (246, 214, 140)


def load_tile() -> Image.Image:
    return Image.open(TILE_SOURCE).convert("RGBA").crop(TILE_BOX)


def resized(image: Image.Image, size: int) -> Image.Image:
    return image.resize((size, size), Image.LANCZOS)


def centered(canvas_size: int, art: Image.Image) -> Image.Image:
    canvas = Image.new("RGBA", (canvas_size, canvas_size), (0, 0, 0, 0))
    offset = (canvas_size - art.width) // 2
    canvas.alpha_composite(art, (offset, offset))
    return canvas


def circle_mask(size: int) -> Image.Image:
    scale = 4
    mask = Image.new("L", (size * scale, size * scale), 0)
    ImageDraw.Draw(mask).ellipse((0, 0, size * scale - 1, size * scale - 1), fill=255)
    return mask.resize((size, size), Image.LANCZOS)


def write_launcher_icons(tile: Image.Image) -> None:
    for density, factor in DENSITIES.items():
        folder = RES / f"mipmap-{density}"
        folder.mkdir(parents=True, exist_ok=True)

        legacy = round(LEGACY_DP * factor)
        art = resized(tile, round(legacy * 0.92))
        centered(legacy, art).save(folder / "ic_launcher.png", optimize=True)

        round_icon = Image.new("RGBA", (legacy, legacy), CREAM)
        zoomed = resized(tile, round(legacy * ADAPTIVE_TILE_DP / 72))
        round_icon.alpha_composite(zoomed, ((legacy - zoomed.width) // 2, (legacy - zoomed.height) // 2))
        round_icon.putalpha(circle_mask(legacy))
        round_icon.save(folder / "ic_launcher_round.png", optimize=True)

        layer = round(ADAPTIVE_DP * factor)
        foreground = resized(tile, round(ADAPTIVE_TILE_DP * factor))
        centered(layer, foreground).save(folder / "ic_launcher_foreground.png", optimize=True)


def gradient(width: int, height: int) -> Image.Image:
    image = Image.new("RGBA", (width, height))
    draw = ImageDraw.Draw(image)
    for y in range(height):
        t = y / max(1, height - 1)
        color = tuple(round(a + (b - a) * t) for a, b in zip(BANNER_TOP, BANNER_BOTTOM))
        draw.line([(0, y), (width, y)], fill=color + (255,))
    return image


def write_banners() -> None:
    poster = Image.open(POSTER_SOURCE).convert("RGBA")
    poster = poster.crop(poster.getchannel("A").getbbox())
    for folder, (width, height) in BANNER_SIZES.items():
        banner = gradient(width, height)
        target_height = round(height * 0.94)
        target_width = round(poster.width * target_height / poster.height)
        art = poster.resize((target_width, target_height), Image.LANCZOS)
        shadow = Image.new("RGBA", art.size, (0, 0, 0, 0))
        shadow.putalpha(art.getchannel("A").point(lambda a: a * 0.25))
        shadow = shadow.filter(ImageFilter.GaussianBlur(height / 60))
        x = (width - art.width) // 2
        y = (height - art.height) // 2
        banner.alpha_composite(shadow, (x, y + round(height / 90)))
        banner.alpha_composite(art, (x, y))
        out = RES / folder
        out.mkdir(parents=True, exist_ok=True)
        banner.convert("RGB").save(out / "tv_banner.png", optimize=True)


def main() -> None:
    tile = load_tile()
    write_launcher_icons(tile)
    write_banners()
    print("Wrote launcher icons and TV banners")


if __name__ == "__main__":
    main()
