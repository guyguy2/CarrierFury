#!/usr/bin/env python3
"""
Post-process Carrier Fury backdrops and #FF00FF chroma-keyed sprites:
- Backdrops -> 1024x576 RGB PNGs (0.78x brightness attenuation + subtle edge vignette)
- Sprites -> corner BFS flood-fill alpha-cut, interior magenta cutout, 2px despill,
  tight-crop + aspect-preserving resize to target width in app/src/main/assets/sprites/
- Contact sheet -> dark checkerboard (#1C1412 / #2C201C) visual QA sheet in scratch dir.
"""

from __future__ import annotations

import glob
import math
import os
import re
from collections import deque
import numpy as np
from PIL import Image, ImageDraw, ImageEnhance

ART_DIR = "/Users/guy/.gemini/antigravity-cli/brain/ad3dedd1-a2a6-40d0-801c-3a40227b4d5c"
REPO_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT_DIR = os.path.join(REPO_ROOT, "app", "src", "main", "assets", "sprites")
CONTACT_PATH = os.path.join(ART_DIR, "scratch", "sprite_contact_sheet.png")

BACKDROPS = [
    "bg_pacific_dawn",
    "bg_pacific_sunset",
    "bg_pacific_storm",
    "bg_pacific_night",
]

# Target widths in px (aspect preserved)
SPRITES = {
    "plane_hellhawk_1": 84,
    "plane_hellhawk_2": 84,
    "plane_hellhawk_gear": 84,
    "carrier_dauntless": 480,
    "enemy_zero_1": 74,
    "enemy_zero_2": 74,
    "enemy_val": 78,
    "enemy_kate": 86,
    "island_palm_ridge": 700,
    "island_cliff_atoll": 700,
    "struct_barracks": 72,
    "struct_barracks_ruin": 72,
    "struct_bunker": 72,
    "struct_bunker_ruin": 72,
    "struct_radar_depot": 72,
    "turret_light_aa": 54,
    "turret_heavy_flak": 62,
    "infantry_patrol": 32,
    "infantry_surrender": 34,
    "ship_gunboat": 110,
    "ship_destroyer": 164,
    "ship_cruiser": 212,
    "ship_battleship": 256,
    "ship_enemy_carrier": 320,
    "ord_bomb": 24,
    "ord_rocket": 36,
    "ord_torpedo": 44,
    "cloud_bank_1": 180,
    "cloud_bank_2": 180,
    "fx_flak_1": 64,
    "fx_flak_2": 64,
    "fx_explosion_1": 64,
    "fx_explosion_2": 72,
    "fx_explosion_3": 80,
    "fx_water_splash_1": 56,
    "fx_water_splash_2": 64,
}


def find_latest(name: str) -> str:
    pat = re.compile(rf"^{re.escape(name)}_\d+\.jpg$")
    matches = sorted(
        p for p in glob.glob(os.path.join(ART_DIR, f"{name}_*.jpg"))
        if pat.match(os.path.basename(p))
    )
    if not matches:
        raise FileNotFoundError(f"Missing generated image for {name} in {ART_DIR}")
    return matches[-1]


def process_backdrop(name: str) -> Image.Image:
    img = Image.open(find_latest(name)).convert("RGB")
    img = img.resize((1024, 576), Image.Resampling.LANCZOS)
    img = ImageEnhance.Brightness(img).enhance(0.78)
    arr = np.array(img, dtype=np.float32)
    h, w, _ = arr.shape
    yy, xx = np.mgrid[0:h, 0:w]
    nx = (xx / w - 0.5) * 2.0
    ny = (yy / h - 0.5) * 2.0
    vig = np.clip(1.0 - 0.26 * (nx * nx * 0.55 + ny * ny * 0.45), 0.58, 1.0)[..., None]
    out = Image.fromarray(np.clip(arr * vig, 0, 255).astype(np.uint8), mode="RGB")
    os.makedirs(OUT_DIR, exist_ok=True)
    out.save(os.path.join(OUT_DIR, f"{name}.png"), optimize=True)
    return out


def is_magenta_bg(r: int, g: int, b: int, ref_r: float, ref_g: float, ref_b: float) -> bool:
    dist = math.sqrt((r - ref_r) ** 2 + (g - ref_g) ** 2 + (b - ref_b) ** 2)
    if dist <= 78.0:
        return True
    return r > 150 and b > 150 and g < min(r, b) * 0.65 and abs(r - b) < 90


def process_sprite(name: str, target_w: int) -> Image.Image:
    arr = np.array(Image.open(find_latest(name)).convert("RGBA"), dtype=np.uint8)
    h, w, _ = arr.shape

    corners = [arr[2, 2, :3], arr[2, w - 3, :3], arr[h - 3, 2, :3], arr[h - 3, w - 3, :3]]
    ref_r, ref_g, ref_b = [float(np.median([c[i] for c in corners])) for i in range(3)]

    bg_mask = np.zeros((h, w), dtype=bool)
    visited = np.zeros((h, w), dtype=bool)
    q = deque()

    for x in range(w):
        for y in (0, h - 1):
            r, g, b = int(arr[y, x, 0]), int(arr[y, x, 1]), int(arr[y, x, 2])
            if is_magenta_bg(r, g, b, ref_r, ref_g, ref_b):
                visited[y, x] = True
                q.append((y, x))
    for y in range(h):
        for x in (0, w - 1):
            if not visited[y, x]:
                r, g, b = int(arr[y, x, 0]), int(arr[y, x, 1]), int(arr[y, x, 2])
                if is_magenta_bg(r, g, b, ref_r, ref_g, ref_b):
                    visited[y, x] = True
                    q.append((y, x))

    while q:
        cy, cx = q.popleft()
        bg_mask[cy, cx] = True
        for dy, dx in ((-1, 0), (1, 0), (0, -1), (0, 1)):
            ny, nx = cy + dy, cx + dx
            if 0 <= ny < h and 0 <= nx < w and not visited[ny, nx]:
                visited[ny, nx] = True
                r, g, b = int(arr[ny, nx, 0]), int(arr[ny, nx, 1]), int(arr[ny, nx, 2])
                if is_magenta_bg(r, g, b, ref_r, ref_g, ref_b):
                    q.append((ny, nx))

    r_ch, g_ch, b_ch = arr[:, :, 0].astype(np.int16), arr[:, :, 1].astype(np.int16), arr[:, :, 2].astype(np.int16)
    min_rb = np.minimum(r_ch, b_ch)
    bg_mask |= (r_ch > 180) & (b_ch > 180) & (g_ch < min_rb * 0.55) & (np.abs(r_ch - b_ch) < 85)

    nbr_bg = (
        np.roll(bg_mask, -1, axis=0) | np.roll(bg_mask, 1, axis=0)
        | np.roll(bg_mask, -1, axis=1) | np.roll(bg_mask, 1, axis=1)
    )
    bg_mask |= nbr_bg & (r_ch > 165) & (b_ch > 165) & (g_ch < min_rb * 0.68) & (np.abs(r_ch - b_ch) < 95)
    arr[bg_mask, 3] = 0

    # 2-pixel edge despill
    dilated = bg_mask.copy()
    for _ in range(2):
        dilated = (
            dilated | np.roll(dilated, -1, axis=0) | np.roll(dilated, 1, axis=0)
            | np.roll(dilated, -1, axis=1) | np.roll(dilated, 1, axis=1)
        )
    ys, xs = np.where(dilated & (~bg_mask))
    for y, x in zip(ys, xs):
        r, g, b = int(arr[y, x, 0]), int(arr[y, x, 1]), int(arr[y, x, 2])
        if r > g + 28 and b > g + 28:
            lum = int(0.3 * r + 0.59 * g + 0.11 * b)
            arr[y, x, 0] = min(r, max(g, lum))
            arr[y, x, 2] = min(b, max(g, lum))
            if g < min(r, b) * 0.78 and (r + b) > 260:
                arr[y, x, 3] = 64

    out = Image.fromarray(arr, mode="RGBA")
    bbox = out.getbbox()
    if bbox:
        out = out.crop((max(0, bbox[0] - 2), max(0, bbox[1] - 2), min(w, bbox[2] + 2), min(h, bbox[3] + 2)))
    if out.width > 0:
        nh = max(1, int(round(out.height * (target_w / float(out.width)))))
        out = out.resize((target_w, nh), Image.Resampling.NEAREST)
    os.makedirs(OUT_DIR, exist_ok=True)
    out.save(os.path.join(OUT_DIR, f"{name}.png"), optimize=True)
    return out


def build_contact_sheet(bgs: list[tuple[str, Image.Image]], sprites: list[tuple[str, Image.Image]]) -> None:
    os.makedirs(os.path.dirname(CONTACT_PATH), exist_ok=True)
    cols = 6
    cell_w, cell_h = 220, 150
    bg_rows = 1
    sp_rows = (len(sprites) + cols - 1) // cols
    total_w = cols * cell_w
    total_h = (bg_rows + sp_rows) * cell_h
    sheet = Image.new("RGB", (total_w, total_h), (28, 20, 18))
    draw = ImageDraw.Draw(sheet)

    # Dark checkerboard cells
    sq = 16
    for y in range(0, total_h, sq):
        for x in range(0, total_w, sq):
            col = (28, 20, 18) if ((x // sq + y // sq) % 2 == 0) else (44, 32, 28)
            draw.rectangle([x, y, x + sq - 1, y + sq - 1], fill=col)

    for i, (name, im) in enumerate(bgs):
        x0 = i * cell_w + 10
        y0 = 8
        thumb = im.resize((200, 112), Image.Resampling.LANCZOS)
        sheet.paste(thumb, (x0, y0))
        draw.text((x0, y0 + 118), name, fill=(248, 250, 252))

    for i, (name, im) in enumerate(sprites):
        r = bg_rows + i // cols
        c = i % cols
        x0 = c * cell_w
        y0 = r * cell_h
        max_w, max_h = cell_w - 20, cell_h - 32
        scale = min(max_w / max(1, im.width), max_h / max(1, im.height))
        dw = max(1, int(round(im.width * scale)))
        dh = max(1, int(round(im.height * scale)))
        thumb = im.resize((dw, dh), Image.Resampling.NEAREST)
        px = x0 + (cell_w - dw) // 2
        py = y0 + (cell_h - 24 - dh) // 2
        sheet.paste(thumb, (px, py), thumb)
        draw.text((x0 + 8, y0 + cell_h - 20), name, fill=(248, 250, 252))

    sheet.save(CONTACT_PATH, optimize=True)
    print(f"wrote contact sheet: {CONTACT_PATH}")


def main() -> None:
    bgs = [(name, process_backdrop(name)) for name in BACKDROPS]
    sprites = [(name, process_sprite(name, tw)) for name, tw in SPRITES.items()]
    build_contact_sheet(bgs, sprites)


if __name__ == "__main__":
    main()
