"""Generates original StarBloom HD launcher artwork (no external assets)."""
from __future__ import annotations

import math
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / "app" / "src" / "main" / "res"


def radial_glow(size: int, cx: float, cy: float, radius: float, rgb: tuple[int, int, int], alpha: float) -> Image.Image:
    y, x = np.mgrid[0:size, 0:size].astype(np.float32)
    d = np.sqrt((x - cx) ** 2 + (y - cy) ** 2) / radius
    a = np.clip(1.0 - d, 0.0, 1.0) ** 2 * alpha
    out = np.zeros((size, size, 4), dtype=np.uint8)
    out[..., 0], out[..., 1], out[..., 2] = rgb
    out[..., 3] = (a * 255).astype(np.uint8)
    return Image.fromarray(out, "RGBA")


def background(size: int) -> Image.Image:
    y, x = np.mgrid[0:size, 0:size].astype(np.float32)
    u = x / (size - 1)
    v = y / (size - 1)
    top = np.array([12, 43, 63], dtype=np.float32)
    bottom = np.array([5, 16, 32], dtype=np.float32)
    t = np.clip(0.25 * u + 0.75 * v, 0.0, 1.0)[..., None]
    arr = top * (1 - t) + bottom * t
    img = Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8), "RGB").convert("RGBA")
    img = Image.alpha_composite(img, radial_glow(size, size * 0.74, size * 0.25, size * 0.58, (76, 226, 208), 0.30))
    img = Image.alpha_composite(img, radial_glow(size, size * 0.20, size * 0.86, size * 0.50, (70, 132, 255), 0.22))
    return img


def star_polygon(cx: float, cy: float, outer: float, inner: float, rotation: float = 0.0) -> list[tuple[float, float]]:
    pts: list[tuple[float, float]] = []
    for i in range(8):
        angle = math.radians(rotation - 90 + i * 45)
        r = outer if i % 2 == 0 else inner
        pts.append((cx + math.cos(angle) * r, cy + math.sin(angle) * r))
    return pts


def render_emblem(px: int, foreground_only: bool) -> Image.Image:
    """Design space is a 108dp canvas; render at 4x and downsample."""
    ss = 4
    work = px * ss
    u = work / 108.0
    cx = work / 2.0
    cy = work / 2.0
    layer = Image.new("RGBA", (work, work), (0, 0, 0, 0))

    # Soft aurora halo.
    halo = radial_glow(work, cx, cy, 43 * u, (102, 236, 218), 0.30 if foreground_only else 0.38)
    layer = Image.alpha_composite(layer, halo)

    # Orbital ring, rotated around the canvas centre.
    ring = Image.new("RGBA", (work, work), (0, 0, 0, 0))
    rd = ImageDraw.Draw(ring)
    rx, ry = 33.5 * u, 11.8 * u
    rd.ellipse((cx - rx, cy - ry + 1.5 * u, cx + rx, cy + ry + 1.5 * u), outline=(255, 226, 159, 235), width=max(2, int(round(2.15 * u))))
    ring = ring.rotate(-24, resample=Image.BICUBIC, center=(cx, cy))
    layer = Image.alpha_composite(layer, ring)

    # Planet body with diagonal gradient and shading.
    planet_r = 20.5 * u
    pcx, pcy = cx - 1.5 * u, cy + 3.0 * u
    yy, xx = np.mgrid[0:work, 0:work].astype(np.float32)
    dx, dy = xx - pcx, yy - pcy
    dist = np.sqrt(dx * dx + dy * dy)
    inside = np.clip((planet_r - dist) / max(1.0, 1.2 * u), 0.0, 1.0)
    gx = np.clip((dx / planet_r) * 0.46 + 0.50 + (dy / planet_r) * 0.18, 0.0, 1.0)
    gy = np.clip((dy / planet_r) * 0.48 + 0.48, 0.0, 1.0)
    c1 = np.array([128, 247, 222], dtype=np.float32)
    c2 = np.array([58, 158, 246], dtype=np.float32)
    mix = np.clip(0.58 * gx + 0.42 * gy, 0.0, 1.0)[..., None]
    rgb = c1 * (1 - mix) + c2 * mix
    light = np.clip(1.0 - np.sqrt((dx + planet_r * 0.34) ** 2 + (dy + planet_r * 0.38) ** 2) / (planet_r * 1.15), 0.0, 1.0)
    rgb = rgb + light[..., None] * 34.0
    shade = np.clip((dy + dx * 0.25) / planet_r, 0.0, 1.0)
    rgb = rgb * (1.0 - 0.22 * shade[..., None])
    planet_arr = np.zeros((work, work, 4), dtype=np.uint8)
    planet_arr[..., :3] = np.clip(rgb, 0, 255).astype(np.uint8)
    planet_arr[..., 3] = (inside * 255).astype(np.uint8)
    planet = Image.fromarray(planet_arr, "RGBA")
    layer = Image.alpha_composite(layer, planet)

    # Cute cloud band accents on the planet.
    band = Image.new("RGBA", (work, work), (0, 0, 0, 0))
    bd = ImageDraw.Draw(band)
    for bx, by, bw, bh, alpha in [(-8.5, 2.2, 10.0, 2.1, 96), (1.5, 7.2, 11.0, 2.3, 78), (-4.0, -7.3, 8.2, 1.8, 68)]:
        bd.rounded_rectangle(
            (pcx + bx * u, pcy + by * u, pcx + (bx + bw) * u, pcy + (by + bh) * u),
            radius=bh * u / 2,
            fill=(235, 255, 252, alpha),
        )
    band.putalpha(Image.composite(band.getchannel("A"), Image.new("L", (work, work), 0), planet.getchannel("A")))
    layer = Image.alpha_composite(layer, band)

    # Main North-Star sparkle, overlapping the planet's upper-right edge.
    sparkle = Image.new("RGBA", (work, work), (0, 0, 0, 0))
    sd = ImageDraw.Draw(sparkle)
    sx, sy = cx + 12.6 * u, cy - 12.0 * u
    sd.polygon(star_polygon(sx, sy, 16.5 * u, 4.15 * u, rotation=8), fill=(255, 243, 207, 255))
    sd.polygon(star_polygon(sx, sy, 11.2 * u, 2.25 * u, rotation=8), fill=(255, 255, 244, 255))
    layer = Image.alpha_composite(layer, sparkle)

    # Smaller companion stars.
    dots = Image.new("RGBA", (work, work), (0, 0, 0, 0))
    dd = ImageDraw.Draw(dots)
    for (dxp, dyp, ro, ri, rot, col) in [
        (-24.5, -16.0, 4.6, 1.15, 0, (255, 225, 150, 255)),
        (25.0, 16.5, 3.4, 0.9, 10, (133, 239, 255, 235)),
        (-29.0, 12.5, 2.1, 0.7, 0, (255, 244, 214, 210)),
    ]:
        dd.polygon(star_polygon(cx + dxp * u, cy + dyp * u, ro * u, ri * u, rot), fill=col)
    # Tiny moon riding the orbit at upper right.
    dd.ellipse((cx + 24.0 * u, cy - 12.2 * u, cx + 28.2 * u, cy - 8.0 * u), fill=(255, 237, 185, 245))
    layer = Image.alpha_composite(layer, dots)

    if foreground_only:
        return layer.resize((px, px), Image.LANCZOS)

    # Legacy / round icon: rounded-square gradient background.
    bg = background(work)
    mask = Image.new("L", (work, work), 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, work - 1, work - 1), radius=24.5 * u, fill=255)
    bg.putalpha(mask)
    full = Image.alpha_composite(bg, layer).resize((px, px), Image.LANCZOS)
    return full


def save(img: Image.Image, path: Path) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    img.save(path, format="PNG", optimize=True)


def main() -> None:
    densities = {"mdpi": 1.0, "hdpi": 1.5, "xhdpi": 2.0, "xxhdpi": 3.0, "xxxhdpi": 4.0}
    for name, scale in densities.items():
        legacy_px = int(round(48 * scale))
        foreground_px = int(round(108 * scale))
        save(render_emblem(legacy_px, foreground_only=False), RES / f"mipmap-{name}" / "ic_launcher.png")
        save(render_emblem(foreground_px, foreground_only=True), RES / f"mipmap-{name}" / "ic_launcher_fg.png")
    # Higher-resolution store / documentation art.
    save(render_emblem(512, foreground_only=False), ROOT / "docs" / "assets" / "app_icon_512.png")
    # Raster drawable used inside Compose (adaptive-icon XML cannot be loaded by painterResource).
    save(render_emblem(256, foreground_only=False), RES / "drawable-nodpi" / "ic_brand.png")
    print("icons generated")


if __name__ == "__main__":
    main()
