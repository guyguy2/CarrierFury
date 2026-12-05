#!/usr/bin/env python3
"""
Post-process Carrier Fury backdrops and #FF00FF chroma-keyed sprites:
- Backdrops -> 1024x576 RGB PNGs (0.80x brightness attenuation + subtle edge vignette)
- Sprites -> corner BFS flood-fill alpha-cut, interior magenta cutout, 2px despill,
  tight-crop + aspect-preserving LANCZOS resize to target width in app/src/main/assets/sprites/
- Derived prop frames -> plane_hellhawk_2 & enemy_zero_2 derived deterministically
  from plane_hellhawk_1 & enemy_zero_1 for zero fuselage jitter at 18 Hz
- Contact sheet -> dark checkerboard (#1C1412 / #2C201C) visual QA sheet in scratch dir.
"""

from __future__ import annotations

import argparse
import glob
import math
import os
import re
from collections import deque
import numpy as np
from PIL import Image, ImageDraw, ImageEnhance

DEFAULT_ART_DIR = "/Users/guy/.gemini/antigravity-cli/brain/b74a3820-2235-482f-bcd8-7da136cb3bcc"
REPO_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT_DIR = os.path.join(REPO_ROOT, "app", "src", "main", "assets", "sprites")

BACKDROPS = [
    "bg_pacific_dawn",
    "bg_pacific_sunset",
    "bg_pacific_storm",
    "bg_pacific_night",
]

# Target widths in px (aspect preserved)
SPRITES = {
    "plane_hellhawk_1": 160,
    "plane_hellhawk_2": 160,
    "plane_hellhawk_gear": 160,
    "carrier_dauntless": 640,
    "enemy_zero_1": 144,
    "enemy_zero_2": 144,
    "enemy_val": 152,
    "enemy_kate": 168,
    "island_palm_ridge": 768,
    "island_cliff_atoll": 768,
    "struct_barracks": 144,
    "struct_barracks_ruin": 144,
    "struct_bunker": 144,
    "struct_bunker_ruin": 144,
    "struct_radar_depot": 144,
    "turret_light_aa": 108,
    "turret_heavy_flak": 124,
    "infantry_patrol": 64,
    "infantry_surrender": 68,
    "ship_gunboat": 200,
    "ship_destroyer": 300,
    "ship_cruiser": 380,
    "ship_battleship": 460,
    "ship_enemy_carrier": 560,
    "ord_bomb": 48,
    "ord_rocket": 72,
    "ord_torpedo": 84,
    "cloud_bank_1": 280,
    "cloud_bank_2": 280,
    "fx_flak_1": 112,
    "fx_flak_2": 112,
    "fx_explosion_1": 112,
    "fx_explosion_2": 128,
    "fx_explosion_3": 144,
    "fx_water_splash_1": 112,
    "fx_water_splash_2": 128,
}

DERIVED_PROP_FRAMES = {
    "plane_hellhawk_2": ("plane_hellhawk_1", True),
    "enemy_zero_2": ("enemy_zero_1", False),
}

FLIP_X_SPRITES: set[str] = set()


def find_latest(art_dir: str, name: str) -> str:
    pat = re.compile(rf"^{re.escape(name)}_\d+\.jpg$")
    matches = sorted(
        p for p in glob.glob(os.path.join(art_dir, f"{name}_*.jpg"))
        if pat.match(os.path.basename(p))
    )
    if matches:
        return matches[-1]
    exact = os.path.join(art_dir, f"{name}.jpg")
    if os.path.isfile(exact):
        return exact
    raise FileNotFoundError(f"Missing generated image for {name} in {art_dir}")


def process_backdrop(art_dir: str, name: str) -> Image.Image:
    img = Image.open(find_latest(art_dir, name)).convert("RGB")
    img = img.resize((1024, 576), Image.Resampling.LANCZOS)
    img = ImageEnhance.Brightness(img).enhance(0.80)
    arr = np.array(img, dtype=np.float32)
    h, w, _ = arr.shape
    yy, xx = np.mgrid[0:h, 0:w]
    nx = (xx / w - 0.5) * 2.0
    ny = (yy / h - 0.5) * 2.0
    vig = np.clip(1.0 - 0.24 * (nx * nx * 0.55 + ny * ny * 0.45), 0.60, 1.0)[..., None]
    out = Image.fromarray(np.clip(arr * vig, 0, 255).astype(np.uint8), mode="RGB")
    os.makedirs(OUT_DIR, exist_ok=True)
    out.save(os.path.join(OUT_DIR, f"{name}.png"), optimize=True)
    print(f"  {name}: {out.width}x{out.height}, RGB backdrop")
    return out


def is_magenta_bg(r: int, g: int, b: int, ref_r: float, ref_g: float, ref_b: float) -> bool:
    dist = math.sqrt((r - ref_r) ** 2 + (g - ref_g) ** 2 + (b - ref_b) ** 2)
    if dist <= 78.0:
        return True
    return r > 150 and b > 150 and g < min(r, b) * 0.65 and abs(r - b) < 90


def process_sprite(art_dir: str, name: str, target_w: int) -> Image.Image:
    arr = np.array(Image.open(find_latest(art_dir, name)).convert("RGBA"), dtype=np.uint8)
    h, w, _ = arr.shape

    corners = [arr[2, 2, :3], arr[2, w - 3, :3], arr[h - 3, 2, :3], arr[h - 3, w - 3, :3]]
    ref_r, ref_g, ref_b = [float(np.median([c[i] for c in corners])) for i in range(3)]

    bg_mask = np.zeros((h, w), dtype=bool)
    visited = np.zeros((h, w), dtype=bool)
    q: deque[tuple[int, int]] = deque()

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

    # Interior pure-magenta pass for enclosed cutouts
    r_ch, g_ch, b_ch = arr[:, :, 0].astype(np.int16), arr[:, :, 1].astype(np.int16), arr[:, :, 2].astype(np.int16)
    min_rb = np.minimum(r_ch, b_ch)
    bg_mask |= (r_ch > 180) & (b_ch > 180) & (g_ch < min_rb * 0.55) & (np.abs(r_ch - b_ch) < 85)

    nbr_bg = (
        np.roll(bg_mask, -1, axis=0) | np.roll(bg_mask, 1, axis=0)
        | np.roll(bg_mask, -1, axis=1) | np.roll(bg_mask, 1, axis=1)
    )
    bg_mask |= nbr_bg & (r_ch > 165) & (b_ch > 165) & (g_ch < min_rb * 0.68) & (np.abs(r_ch - b_ch) < 95)
    arr[bg_mask, 3] = 0

    # 2-pixel edge despill to remove pink JPEG anti-aliasing halos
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
    if name in FLIP_X_SPRITES:
        out = out.transpose(Image.Transpose.FLIP_LEFT_RIGHT)
    if out.width > 0:
        nh = max(1, int(round(out.height * (target_w / float(out.width)))))
        out = out.resize((target_w, nh), Image.Resampling.LANCZOS)
    os.makedirs(OUT_DIR, exist_ok=True)
    out.save(os.path.join(OUT_DIR, f"{name}.png"), optimize=True)
    print_sprite_summary(name, out)
    return out


def derive_prop_frame(base_img: Image.Image, facing_right: bool) -> Image.Image:
    """
    Create frame 2 of a prop plane directly from frame 1 so the fuselage/wings/canopy
    stay 100% pixel-identical while alternating a clean spinning prop shimmer at the nose.
    """
    arr = np.array(base_img.convert("RGBA"), dtype=np.uint8)
    h, w, _ = arr.shape
    x0, x1 = (max(0, w - 10), w) if facing_right else (0, min(w, 10))

    # Flip the outer prop blade columns vertically around the spinner centerline and
    # gently brighten semi-transparent motion arcs so 18 Hz alternation reads smoothly.
    prop_slice = arr[:, x0:x1].copy()
    flipped = prop_slice[::-1, :, :]
    is_blade = (prop_slice[:, :, 3] > 24) | (flipped[:, :, 3] > 24)
    # Only touch columns outside the solid cowling/spinner core (outermost 6px)
    outer_slice = slice(w - 6, w) if facing_right else slice(0, 6)
    arr[:, outer_slice] = np.where(
        is_blade[:, (outer_slice.start - x0):(outer_slice.stop - x0), None],
        flipped[:, (outer_slice.start - x0):(outer_slice.stop - x0)],
        arr[:, outer_slice],
    )
    outer_arr = arr[:, outer_slice].astype(np.int16)
    glow_mask = outer_arr[:, :, 3] > 40
    outer_arr[glow_mask, 0] = np.clip(outer_arr[glow_mask, 0] + 22, 0, 255)
    outer_arr[glow_mask, 1] = np.clip(outer_arr[glow_mask, 1] + 24, 0, 255)
    outer_arr[glow_mask, 2] = np.clip(outer_arr[glow_mask, 2] + 28, 0, 255)
    arr[:, outer_slice] = outer_arr.astype(np.uint8)
    return Image.fromarray(arr, mode="RGBA")


def print_sprite_summary(name: str, im: Image.Image) -> None:
    arr = np.array(im.convert("RGBA"), dtype=np.uint8)
    opaque_pct = 100.0 * float(np.mean(arr[:, :, 3] > 24))
    print(f"  {name}: {im.width}x{im.height}, opaque={opaque_pct:.1f}%")


def build_contact_sheet(
    contact_path: str,
    bgs: list[tuple[str, Image.Image]],
    sprites: list[tuple[str, Image.Image]],
) -> None:
    os.makedirs(os.path.dirname(contact_path), exist_ok=True)
    cols = 6
    cell_w, cell_h = 220, 150
    bg_rows = 1
    sp_rows = (len(sprites) + cols - 1) // cols
    total_w = cols * cell_w
    total_h = (bg_rows + sp_rows) * cell_h
    sheet = Image.new("RGB", (total_w, total_h), (28, 20, 18))
    draw = ImageDraw.Draw(sheet)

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
        thumb = im.resize((dw, dh), Image.Resampling.LANCZOS)
        px = x0 + (cell_w - dw) // 2
        py = y0 + (cell_h - 24 - dh) // 2
        sheet.paste(thumb, (px, py), thumb)
        draw.text((x0 + 8, y0 + cell_h - 20), name, fill=(248, 250, 252))

    sheet.save(contact_path, optimize=True)
    print(f"wrote contact sheet: {contact_path}")


def main() -> None:
    parser = argparse.ArgumentParser(description="Process Carrier Fury backdrops & sprites")
    parser.add_argument(
        "--art-dir",
        default=os.environ.get("CARRIER_FURY_ART_DIR", DEFAULT_ART_DIR),
        help="Directory containing generated raw .jpg files",
    )
    parser.add_argument(
        "--only",
        default="",
        help="Comma-separated list of asset names to re-process (all others loaded from OUT_DIR)",
    )
    args = parser.parse_args()

    art_dir = args.art_dir
    contact_path = os.path.join(art_dir, "scratch", "sprite_contact_sheet.png")
    only_set = {s.strip() for s in args.only.split(",") if s.strip()} if args.only else None

    bgs: list[tuple[str, Image.Image]] = []
    for name in BACKDROPS:
        if only_set is None or name in only_set:
            bgs.append((name, process_backdrop(art_dir, name)))
        else:
            bgs.append((name, Image.open(os.path.join(OUT_DIR, f"{name}.png")).convert("RGB")))

    sprites_map: dict[str, Image.Image] = {}
    for name, tw in SPRITES.items():
        if name in DERIVED_PROP_FRAMES:
            continue
        if only_set is None or name in only_set:
            sprites_map[name] = process_sprite(art_dir, name, tw)
        else:
            sprites_map[name] = Image.open(os.path.join(OUT_DIR, f"{name}.png")).convert("RGBA")

    for name, (base_name, facing_right) in DERIVED_PROP_FRAMES.items():
        if only_set is None or name in only_set or base_name in only_set:
            derived = derive_prop_frame(sprites_map[base_name], facing_right=facing_right)
            derived.save(os.path.join(OUT_DIR, f"{name}.png"), optimize=True)
            print_sprite_summary(name, derived)
            sprites_map[name] = derived
        else:
            sprites_map[name] = Image.open(os.path.join(OUT_DIR, f"{name}.png")).convert("RGBA")

    sprites = [(name, sprites_map[name]) for name in SPRITES]
    build_contact_sheet(contact_path, bgs, sprites)


if __name__ == "__main__":
    main()
