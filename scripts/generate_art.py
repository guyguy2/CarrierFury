#!/usr/bin/env python3
"""
Handcrafted procedural 16-bit Amiga/SNES Pacific pixel-art generator for Carrier Fury.
Generates:
- 4 widescreen 16:9 horizon backdrops (1024x576)
- 36 isolated pixel-art sprites on flat #FF00FF magenta with crisp dark outlines,
  16-bit multi-tone shading, generous margins, and zero pink/magenta on subjects.
Outputs raw .jpg files into the artifact dir so scripts/process_sprites.py handles
alpha-cut, despill, resize, and dark checkerboard contact-sheet QA identically
to image-generator outputs.
"""

from __future__ import annotations

import os
import numpy as np
from PIL import Image, ImageDraw

ART_DIR = "/Users/guy/.gemini/antigravity-cli/brain/ad3dedd1-a2a6-40d0-801c-3a40227b4d5c"
MAGENTA = (255, 0, 255)
OUTLINE = (16, 20, 32)

BAYER_4X4 = np.array([
    [0, 8, 2, 10],
    [12, 4, 14, 6],
    [3, 11, 1, 9],
    [15, 7, 13, 5],
], dtype=np.float32) / 16.0 - 0.5


def save_raw(name: str, img: Image.Image) -> None:
    os.makedirs(ART_DIR, exist_ok=True)
    out = os.path.join(ART_DIR, f"{name}_0001.jpg")
    # Save high-quality JPG so process_sprites.py mimics image-generator output cleanly
    img.convert("RGB").save(out, quality=98, subsampling=0)


# ---------------------------------------------------------------------------
# 4 Widescreen 16-Bit Pacific Sky/Horizon Backdrops (1024x576)
# ---------------------------------------------------------------------------

def draw_dither_sky(w: int, h: int, stops: list[tuple[float, tuple[int, int, int]]], seed: int) -> np.ndarray:
    # Render at 256x144 pixel grid and nearest-upscale 4x for authentic 16-bit Amiga banding
    pw, ph = 256, 144
    y_norm = np.linspace(0.0, 1.0, ph)[:, None]
    arr = np.zeros((ph, pw, 3), dtype=np.float32)
    bayer = np.tile(BAYER_4X4, (ph // 4 + 1, pw // 4 + 1))[:ph, :pw]

    for idx in range(len(stops) - 1):
        t0, c0 = stops[idx]
        t1, c1 = stops[idx + 1]
        mask = (y_norm >= t0) & (y_norm <= t1)
        u = np.clip((y_norm - t0) / max(t1 - t0, 1e-4), 0.0, 1.0)
        # Ordered Bayer dithered step between 16-bit palette bands
        quant = np.clip(u + bayer * 0.16, 0.0, 1.0)
        quant = np.round(quant * 6.0) / 6.0
        for ch in range(3):
            col = c0[ch] * (1.0 - quant) + c1[ch] * quant
            arr[:, :, ch] = np.where(mask, col, arr[:, :, ch])
    return np.clip(arr, 0, 255).astype(np.uint8)


def add_pixel_clouds(arr: np.ndarray, cloud_hi: tuple[int, int, int], cloud_mid: tuple[int, int, int], cloud_sh: tuple[int, int, int], seed: int, count: int = 7) -> None:
    ph, pw, _ = arr.shape
    img = Image.fromarray(arr, mode="RGB")
    draw = ImageDraw.Draw(img)
    rng = np.random.default_rng(seed)
    for i in range(count):
        cx = int(rng.integers(12, pw - 12))
        cy = int(rng.integers(12, 46))
        rx = int(rng.integers(18, 36))
        ry = int(rng.integers(6, 12))
        # Shadow base
        draw.ellipse([cx - rx, cy - ry + 2, cx + rx, cy + ry + 2], fill=cloud_sh)
        draw.ellipse([cx - rx + 4, cy - ry, cx + rx - 4, cy + ry], fill=cloud_mid)
        draw.ellipse([cx - rx + 8, cy - ry - 1, cx + rx - 10, cy + ry - 3], fill=cloud_hi)
    arr[:] = np.array(img, dtype=np.uint8)


def build_backdrop(name: str) -> Image.Image:
    pw, ph = 256, 144
    if name == "bg_pacific_dawn":
        arr = draw_dither_sky(pw, ph, [
            (0.0, (24, 58, 108)),
            (0.40, (44, 114, 158)),
            (0.76, (108, 178, 186)),
            (0.92, (238, 188, 112)),
            (1.0, (246, 212, 134)),
        ], 11)
        add_pixel_clouds(arr, (250, 224, 174), (218, 176, 142), (124, 128, 152), 11, 7)
        img = Image.fromarray(arr, mode="RGB")
        d = ImageDraw.Draw(img)
        # Soft morning sun glow on far horizon
        d.ellipse([188, 118, 212, 142], fill=(252, 232, 154))
        d.rectangle([0, 134, pw, ph], fill=(32, 92, 126))
        for x in range(180, 220, 4):
            d.line([x, 136, x + 2, 136], fill=(246, 214, 136))
    elif name == "bg_pacific_sunset":
        arr = draw_dither_sky(pw, ph, [
            (0.0, (34, 24, 68)),
            (0.35, (98, 42, 74)),
            (0.72, (194, 78, 56)),
            (0.92, (242, 148, 52)),
            (1.0, (250, 198, 86)),
        ], 22)
        add_pixel_clouds(arr, (248, 168, 86), (186, 86, 72), (88, 42, 68), 22, 7)
        img = Image.fromarray(arr, mode="RGB")
        d = ImageDraw.Draw(img)
        d.ellipse([44, 114, 72, 142], fill=(252, 210, 96))
        d.rectangle([0, 134, pw, ph], fill=(42, 34, 68))
        for x in range(42, 76, 3):
            d.line([x, 136, x + 1, 136], fill=(248, 162, 68))
    elif name == "bg_pacific_storm":
        arr = draw_dither_sky(pw, ph, [
            (0.0, (20, 28, 48)),
            (0.45, (36, 52, 78)),
            (0.82, (58, 78, 102)),
            (1.0, (74, 98, 118)),
        ], 33)
        add_pixel_clouds(arr, (108, 126, 148), (64, 80, 104), (32, 42, 64), 33, 9)
        img = Image.fromarray(arr, mode="RGB")
        d = ImageDraw.Draw(img)
        # Subtle distant rain shafts near edges
        for x in range(8, 54, 9):
            d.line([x, 42, x - 14, 134], fill=(76, 98, 124))
        for x in range(202, 250, 9):
            d.line([x, 38, x - 14, 134], fill=(76, 98, 124))
        d.rectangle([0, 134, pw, ph], fill=(24, 42, 66))
    else:  # bg_pacific_night
        arr = draw_dither_sky(pw, ph, [
            (0.0, (8, 12, 32)),
            (0.45, (14, 24, 56)),
            (0.85, (24, 42, 82)),
            (1.0, (34, 58, 96)),
        ], 44)
        img = Image.fromarray(arr, mode="RGB")
        d = ImageDraw.Draw(img)
        rng = np.random.default_rng(44)
        for _ in range(36):
            sx = int(rng.integers(4, pw - 4))
            sy = int(rng.integers(4, 75))
            d.point((sx, sy), fill=(214, 228, 250))
        # Crescent moon top-right
        d.ellipse([204, 14, 224, 34], fill=(240, 236, 198))
        d.ellipse([209, 12, 228, 31], fill=(12, 20, 48))
        # Subtle horizon searchlight beams far off
        d.polygon([(38, 134), (62, 68), (72, 68), (44, 134)], fill=(44, 72, 114))
        d.polygon([(190, 134), (168, 72), (176, 72), (196, 134)], fill=(44, 72, 114))
        d.rectangle([0, 134, pw, ph], fill=(12, 24, 52))

    return img.resize((1024, 576), Image.Resampling.NEAREST)


# ---------------------------------------------------------------------------
# Crisp Pixel-Grid Sprite Canvas Helper (auto dark outline + #FF00FF bg)
# ---------------------------------------------------------------------------

class PixelCanvas:
    def __init__(self, w: int, h: int) -> None:
        self.w = w
        self.h = h
        self.img = Image.new("RGBA", (w, h), (0, 0, 0, 0))
        self.d = ImageDraw.Draw(self.img)

    def finalize_on_magenta(self, scale: int = 4, pad_px: int = 16) -> Image.Image:
        arr = np.array(self.img, dtype=np.uint8)
        alpha = arr[:, :, 3] > 128
        # Add 1px dark outline around non-transparent pixels where alpha is 0
        padded = np.pad(alpha, 1, mode="constant", constant_values=False)
        nbr = (
            padded[:-2, 1:-1] | padded[2:, 1:-1]
            | padded[1:-1, :-2] | padded[1:-1, 2:]
        )
        outline_mask = nbr & (~alpha)
        arr[outline_mask, 0] = OUTLINE[0]
        arr[outline_mask, 1] = OUTLINE[1]
        arr[outline_mask, 2] = OUTLINE[2]
        arr[outline_mask, 3] = 255

        # Composite onto square #FF00FF canvas with generous margins
        fg = Image.fromarray(arr, mode="RGBA").resize((self.w * scale, self.h * scale), Image.Resampling.NEAREST)
        side = max(fg.width, fg.height) + pad_px * 2
        bg = Image.new("RGBA", (side, side), (*MAGENTA, 255))
        ox = (side - fg.width) // 2
        oy = (side - fg.height) // 2
        bg.paste(fg, (ox, oy), fg)
        return bg


def rect(c: PixelCanvas, x0: int, y0: int, x1: int, y1: int, col: tuple[int, int, int, int]) -> None:
    c.d.rectangle([x0, y0, x1, y1], fill=col)


def poly(c: PixelCanvas, pts: list[tuple[int, int]], col: tuple[int, int, int, int]) -> None:
    c.d.polygon(pts, fill=col)


# ---------------------------------------------------------------------------
# Sprite Definitions
# ---------------------------------------------------------------------------

def draw_hellhawk(prop_blur: bool = False, gear_down: bool = False) -> Image.Image:
    c = PixelCanvas(44, 24)
    navy = (42, 82, 146, 255)
    navy_hi = (88, 138, 206, 255)
    belly = (168, 192, 216, 255)
    cowl = (212, 74, 42, 255)
    canopy = (232, 244, 252, 255)
    canopy_sh = (118, 178, 218, 255)
    star = (242, 246, 252, 255)

    # Tail fin (left)
    poly(c, [(4, 9), (7, 3), (11, 3), (12, 9)], navy)
    rect(c, 7, 4, 9, 8, navy_hi)
    # Fuselage facing RIGHT
    poly(c, [(4, 10), (35, 8), (37, 13), (12, 14), (4, 12)], navy)
    rect(c, 12, 9, 34, 10, navy_hi)
    rect(c, 14, 13, 34, 14, belly)
    # Cowling ring
    rect(c, 33, 8, 37, 13, cowl)
    rect(c, 35, 9, 36, 12, (242, 144, 62, 255))
    # Cockpit canopy
    poly(c, [(17, 8), (20, 5), (26, 5), (28, 8)], canopy)
    rect(c, 19, 6, 25, 7, canopy_sh)
    # Wing root & roundel bar
    poly(c, [(19, 11), (29, 11), (27, 14), (18, 14)], (32, 64, 118, 255))
    rect(c, 12, 10, 16, 11, star)
    # Propeller
    if prop_blur:
        rect(c, 38, 4, 39, 17, (172, 190, 208, 255))
        rect(c, 39, 6, 40, 15, (226, 236, 246, 255))
    else:
        rect(c, 38, 3, 39, 9, (186, 198, 210, 255))
        rect(c, 38, 12, 39, 18, (186, 198, 210, 255))
        rect(c, 38, 10, 40, 11, (226, 186, 68, 255))
    if gear_down:
        # Main landing strut + wheel + tailhook
        c.d.line([(26, 14), (27, 19)], fill=(180, 192, 206, 255))
        rect(c, 25, 19, 29, 21, (32, 36, 44, 255))
        rect(c, 26, 20, 28, 20, (148, 160, 174, 255))
        c.d.line([(8, 13), (5, 19)], fill=(214, 172, 64, 255))
        rect(c, 4, 19, 6, 20, (238, 206, 94, 255))
    return c.finalize_on_magenta(scale=4, pad_px=16)


def draw_carrier_dauntless() -> Image.Image:
    c = PixelCanvas(160, 48)
    hull = (54, 70, 94, 255)
    hull_dk = (34, 46, 66, 255)
    hull_hi = (88, 108, 134, 255)
    deck = (96, 106, 120, 255)
    deck_hi = (132, 144, 160, 255)
    stripe = (242, 214, 112, 255)
    tower = (74, 90, 112, 255)
    tower_hi = (114, 132, 156, 255)

    # Lower hull
    poly(c, [(6, 28), (152, 28), (144, 43), (12, 43)], hull)
    rect(c, 12, 38, 144, 43, hull_dk)
    rect(c, 10, 30, 148, 32, hull_hi)
    # Red waterline stripe
    rect(c, 12, 42, 144, 44, (176, 56, 48, 255))
    # Flight deck (long flat top)
    poly(c, [(4, 24), (154, 24), (152, 28), (6, 28)], deck)
    rect(c, 6, 24, 152, 25, deck_hi)
    # Centerline dashes & arrestor wires
    for x in range(12, 146, 12):
        rect(c, x, 25, x + 6, 25, stripe)
    for x in range(20, 72, 12):
        rect(c, x, 24, x + 1, 26, (238, 162, 54, 255))
    # Island superstructure on right half (matches CARRIER_ISLAND_MIN_X = 455..510)
    rect(c, 112, 10, 130, 24, tower)
    rect(c, 114, 12, 128, 14, (224, 240, 252, 255)) # bridge glass
    rect(c, 115, 6, 125, 10, tower_hi)
    # Mast & radar
    c.d.line([(120, 2), (120, 6)], fill=(186, 198, 212, 255))
    rect(c, 117, 2, 123, 3, (232, 180, 66, 255))
    return c.finalize_on_magenta(scale=3, pad_px=12)


def draw_enemy_plane(kind: str, prop_blur: bool = False) -> Image.Image:
    c = PixelCanvas(44, 24)
    # Facing LEFT
    if kind == "zero":
        body = (162, 48, 42, 255)
        hi = (212, 86, 68, 255)
        belly = (196, 196, 184, 255)
        canopy = (232, 244, 252, 255)
        roundel = (242, 242, 242, 255)
    elif kind == "val":
        body = (104, 112, 74, 255)
        hi = (144, 154, 104, 255)
        belly = (176, 180, 156, 255)
        canopy = (224, 240, 248, 255)
        roundel = (204, 52, 44, 255)
    else:  # kate
        body = (76, 98, 68, 255)
        hi = (116, 142, 98, 255)
        belly = (164, 174, 158, 255)
        canopy = (228, 242, 252, 255)
        roundel = (212, 54, 46, 255)

    # Tail fin (right)
    poly(c, [(33, 9), (36, 3), (40, 3), (39, 9)], body)
    # Fuselage facing LEFT
    poly(c, [(7, 9), (39, 9), (39, 13), (9, 14), (6, 12)], body)
    rect(c, 9, 9, 34, 10, hi)
    rect(c, 9, 13, 33, 14, belly)
    # Nose cowling
    rect(c, 6, 9, 9, 13, (36, 42, 54, 255))
    # Canopy
    poly(c, [(15, 8), (18, 5), (25, 5), (27, 8)], canopy)
    # Roundel insignia
    rect(c, 28, 10, 31, 12, roundel)
    if kind == "val":
        # Fixed spatted dive gear
        rect(c, 13, 14, 16, 18, body)
        rect(c, 12, 18, 17, 19, (36, 40, 48, 255))
    if kind == "kate":
        # Belly torpedo silhouette
        rect(c, 14, 15, 29, 18, (64, 82, 98, 255))
        rect(c, 12, 16, 14, 17, (214, 78, 48, 255))
    # Propeller at nose (left)
    if prop_blur:
        rect(c, 4, 4, 5, 17, (186, 202, 218, 255))
        rect(c, 3, 6, 4, 15, (224, 234, 244, 255))
    else:
        rect(c, 4, 4, 5, 9, (186, 198, 210, 255))
        rect(c, 4, 12, 5, 17, (186, 198, 210, 255))
        rect(c, 3, 10, 5, 11, (226, 186, 68, 255))
    return c.finalize_on_magenta(scale=4, pad_px=16)


def draw_island(variant: int) -> Image.Image:
    c = PixelCanvas(160, 48)
    sand = (224, 194, 122, 255)
    sand_hi = (242, 218, 154, 255)
    grass = (64, 138, 68, 255)
    grass_hi = (98, 174, 86, 255)
    rock = (96, 86, 76, 255)
    trunk = (118, 76, 46, 255)
    palm = (46, 122, 54, 255)

    # Island mound
    poly(c, [(4, 44), (24, 30), (136, 30), (156, 44)], sand)
    rect(c, 24, 32, 136, 35, sand_hi)
    poly(c, [(22, 32), (38, 24), (122, 24), (138, 32)], grass)
    rect(c, 40, 24, 120, 26, grass_hi)
    if variant == 1:
        poly(c, [(46, 26), (58, 15), (78, 15), (90, 26)], rock)
        rect(c, 58, 15, 76, 18, (132, 120, 106, 255))
    # Palm trees on flanks
    for px in ([18, 140] if variant == 0 else [16, 142]):
        c.d.line([(px, 32), (px + 2, 14)], fill=trunk)
        c.d.line([(px + 1, 32), (px + 3, 14)], fill=trunk)
        for dx, dy in [(-8, -2), (8, -2), (-6, -5), (6, -5), (0, -6)]:
            c.d.line([(px + 2, 14), (px + 2 + dx, 14 + dy)], fill=palm)
            c.d.line([(px + 2, 15), (px + 2 + dx, 15 + dy)], fill=grass_hi)
    return c.finalize_on_magenta(scale=3, pad_px=12)


def draw_structure(kind: str) -> Image.Image:
    c = PixelCanvas(36, 32)
    if kind == "barracks":
        rect(c, 4, 12, 31, 29, (164, 142, 104, 255))
        poly(c, [(2, 12), (18, 4), (33, 12)], (126, 62, 46, 255))
        rect(c, 15, 19, 20, 29, (68, 52, 38, 255))
        rect(c, 7, 17, 11, 22, (236, 214, 134, 255))
        rect(c, 24, 17, 28, 22, (236, 214, 134, 255))
    elif kind == "barracks_ruin":
        poly(c, [(4, 29), (6, 16), (14, 21), (22, 14), (31, 22), (31, 29)], (88, 76, 66, 255))
        rect(c, 9, 24, 25, 29, (48, 42, 38, 255))
    elif kind == "bunker":
        poly(c, [(3, 29), (7, 12), (28, 12), (32, 29)], (118, 126, 134, 255))
        rect(c, 7, 12, 28, 15, (158, 168, 178, 255))
        rect(c, 10, 17, 25, 21, (22, 26, 32, 255))
        rect(c, 15, 9, 20, 12, (82, 90, 98, 255))
    elif kind == "bunker_ruin":
        poly(c, [(3, 29), (7, 18), (15, 23), (22, 16), (32, 29)], (76, 82, 88, 255))
        rect(c, 10, 23, 24, 29, (38, 42, 46, 255))
    elif kind == "radar_depot":
        rect(c, 5, 16, 22, 29, (184, 132, 48, 255))
        rect(c, 7, 18, 20, 21, (236, 182, 68, 255))
        rect(c, 24, 12, 30, 29, (112, 126, 142, 255))
        poly(c, [(22, 6), (32, 4), (29, 12), (24, 12)], (196, 214, 228, 255))
    elif kind == "light_aa":
        rect(c, 8, 21, 27, 29, (86, 98, 74, 255))
        rect(c, 12, 15, 23, 21, (118, 132, 98, 255))
        c.d.line([(16, 15), (9, 5)], fill=(58, 66, 74, 255))
        c.d.line([(17, 15), (10, 5)], fill=(124, 136, 148, 255))
    elif kind == "heavy_flak":
        poly(c, [(5, 29), (9, 18), (26, 18), (30, 29)], (76, 84, 92, 255))
        rect(c, 12, 13, 23, 18, (112, 122, 132, 255))
        c.d.line([(15, 14), (7, 4)], fill=(168, 178, 190, 255))
        c.d.line([(18, 14), (10, 4)], fill=(168, 178, 190, 255))
    return c.finalize_on_magenta(scale=4, pad_px=12)


def draw_infantry(surrender: bool = False) -> Image.Image:
    c = PixelCanvas(24, 24)
    uniform = (108, 118, 68, 255)
    helmet = (84, 94, 52, 255)
    skin = (224, 184, 142, 255)
    # Head & helmet
    rect(c, 9, 5, 13, 8, helmet)
    rect(c, 10, 8, 12, 10, skin)
    # Torso & legs
    rect(c, 9, 11, 13, 16, uniform)
    rect(c, 9, 17, 10, 21, uniform)
    rect(c, 12, 17, 13, 21, uniform)
    if surrender:
        # Raised arm & crisp white flag
        c.d.line([(14, 12), (16, 6)], fill=uniform)
        c.d.line([(16, 12), (16, 2)], fill=(142, 118, 86, 255))
        rect(c, 17, 2, 22, 7, (248, 250, 252, 255))
    else:
        # Rifle held forward
        rect(c, 5, 12, 14, 13, (78, 56, 38, 255))
    return c.finalize_on_magenta(scale=4, pad_px=12)


def draw_ship(kind: str) -> Image.Image:
    specs = {
        "gunboat": (56, 24, (74, 88, 108, 255), 1),
        "destroyer": (84, 28, (64, 78, 98, 255), 2),
        "cruiser": (108, 34, (58, 72, 92, 255), 3),
        "battleship": (132, 40, (52, 64, 84, 255), 4),
        "enemy_carrier": (156, 44, (64, 72, 84, 255), 4),
    }
    w, h, hull, turrets = specs[kind]
    c = PixelCanvas(w, h)
    hull_hi = (104, 120, 142, 255)
    dk = (36, 46, 62, 255)
    # Facing LEFT: pointed bow on left
    base_y = h - 4
    deck_y = h - 13
    poly(c, [(3, deck_y), (w - 4, deck_y), (w - 6, base_y), (10, base_y)], hull)
    rect(c, 6, deck_y, w - 6, deck_y + 2, hull_hi)
    rect(c, 10, base_y - 2, w - 6, base_y, (166, 52, 46, 255))

    if kind == "enemy_carrier":
        # Flight deck + small island tower
        rect(c, 2, deck_y - 3, w - 3, deck_y, (96, 104, 116, 255))
        rect(c, 4, deck_y - 3, w - 5, deck_y - 2, (236, 210, 118, 255))
        rect(c, int(w * 0.62), deck_y - 13, int(w * 0.72), deck_y - 3, hull_hi)
        c.d.line([(int(w * 0.67), deck_y - 19), (int(w * 0.67), deck_y - 13)], fill=hull_hi)
    else:
        # Superstructure bridge
        bx0 = int(w * 0.42)
        bx1 = int(w * 0.68)
        rect(c, bx0, deck_y - 10, bx1, deck_y, hull)
        rect(c, bx0 + 3, deck_y - 14, bx1 - 4, deck_y - 10, hull_hi)
        # Smokestack
        rect(c, bx1 - 6, deck_y - 16, bx1 - 2, deck_y - 10, dk)
        # Mast
        c.d.line([(bx0 + 6, deck_y - 22), (bx0 + 6, deck_y - 14)], fill=hull_hi)
        # Turrets
        for i in range(turrets):
            tx = 14 + i * ((w - 28) // max(turrets, 1))
            rect(c, tx, deck_y - 4, tx + 8, deck_y, hull_hi)
            c.d.line([(tx, deck_y - 3), (tx - 6, deck_y - 5)], fill=(182, 194, 208, 255))
    return c.finalize_on_magenta(scale=3, pad_px=12)


def draw_ordnance(kind: str) -> Image.Image:
    c = PixelCanvas(24, 14)
    if kind == "bomb":
        c = PixelCanvas(16, 22)
        rect(c, 5, 4, 10, 15, (64, 74, 84, 255))
        poly(c, [(5, 15), (10, 15), (8, 19)], (44, 52, 60, 255))
        rect(c, 6, 13, 9, 15, (238, 194, 58, 255))
        poly(c, [(4, 2), (11, 2), (9, 5), (6, 5)], (132, 144, 156, 255))
    elif kind == "rocket":
        # Facing RIGHT
        rect(c, 5, 5, 17, 8, (188, 198, 210, 255))
        poly(c, [(17, 5), (21, 6), (21, 7), (17, 8)], (216, 74, 44, 255))
        rect(c, 3, 4, 6, 9, (92, 104, 118, 255))
        rect(c, 1, 6, 3, 7, (248, 174, 54, 255))
    else:  # torpedo facing RIGHT
        rect(c, 4, 5, 18, 9, (46, 76, 94, 255))
        rect(c, 6, 6, 17, 7, (94, 136, 160, 255))
        poly(c, [(18, 5), (21, 7), (18, 9)], (224, 72, 48, 255))
        rect(c, 2, 4, 4, 10, (216, 174, 62, 255))
    return c.finalize_on_magenta(scale=4, pad_px=10)


def draw_cloud(variant: int) -> Image.Image:
    c = PixelCanvas(76, 28)
    hi = (242, 248, 254, 255)
    mid = (206, 222, 238, 255)
    sh = (158, 180, 206, 255)
    blobs = [(16, 14, 14, 8), (34, 11, 18, 10), (54, 13, 16, 9)] if variant == 0 else [(18, 13, 15, 9), (40, 10, 20, 10), (58, 15, 13, 8)]
    for bx, by, rx, ry in blobs:
        c.d.ellipse([bx - rx, by - ry + 2, bx + rx, by + ry + 2], fill=sh)
        c.d.ellipse([bx - rx + 2, by - ry, bx + rx - 2, by + ry], fill=mid)
        c.d.ellipse([bx - rx + 4, by - ry - 1, bx + rx - 5, by + ry - 3], fill=hi)
    return c.finalize_on_magenta(scale=3, pad_px=10)


def draw_fx(kind: str, frame: int) -> Image.Image:
    c = PixelCanvas(28, 28)
    if kind == "flak":
        r = 8 if frame == 0 else 10
        c.d.ellipse([14 - r, 14 - r, 14 + r, 14 + r], fill=(64, 68, 76, 255))
        c.d.ellipse([14 - r + 2, 14 - r + 2, 14 + r - 3, 14 + r - 3], fill=(108, 112, 122, 255))
        core = 3 if frame == 0 else 4
        c.d.ellipse([14 - core, 14 - core, 14 + core, 14 + core], fill=(246, 154, 48, 255))
    elif kind == "explosion":
        radii = [(7, 4), (10, 6), (12, 5)][frame]
        r_out, r_in = radii
        c.d.ellipse([14 - r_out, 14 - r_out, 14 + r_out, 14 + r_out], fill=(214, 68, 36, 255))
        c.d.ellipse([14 - r_out + 2, 14 - r_out + 2, 14 + r_out - 2, 14 + r_out - 2], fill=(246, 156, 46, 255))
        c.d.ellipse([14 - r_in, 14 - r_in, 14 + r_in, 14 + r_in], fill=(252, 236, 134, 255))
    else:  # water splash
        h_plume = 12 if frame == 0 else 18
        poly(c, [(6, 25), (11, 25 - h_plume), (14, 25 - h_plume - 3), (17, 25 - h_plume), (22, 25)], (178, 224, 246, 255))
        poly(c, [(9, 25), (12, 25 - h_plume + 3), (16, 25 - h_plume + 3), (19, 25)], (242, 250, 254, 255))
    return c.finalize_on_magenta(scale=4, pad_px=10)


def main() -> None:
    for bg in ["bg_pacific_dawn", "bg_pacific_sunset", "bg_pacific_storm", "bg_pacific_night"]:
        save_raw(bg, build_backdrop(bg))

    sprites = {
        "plane_hellhawk_1": draw_hellhawk(prop_blur=False, gear_down=False),
        "plane_hellhawk_2": draw_hellhawk(prop_blur=True, gear_down=False),
        "plane_hellhawk_gear": draw_hellhawk(prop_blur=True, gear_down=True),
        "carrier_dauntless": draw_carrier_dauntless(),
        "enemy_zero_1": draw_enemy_plane("zero", prop_blur=False),
        "enemy_zero_2": draw_enemy_plane("zero", prop_blur=True),
        "enemy_val": draw_enemy_plane("val", prop_blur=True),
        "enemy_kate": draw_enemy_plane("kate", prop_blur=True),
        "island_palm_ridge": draw_island(0),
        "island_cliff_atoll": draw_island(1),
        "struct_barracks": draw_structure("barracks"),
        "struct_barracks_ruin": draw_structure("barracks_ruin"),
        "struct_bunker": draw_structure("bunker"),
        "struct_bunker_ruin": draw_structure("bunker_ruin"),
        "struct_radar_depot": draw_structure("radar_depot"),
        "turret_light_aa": draw_structure("light_aa"),
        "turret_heavy_flak": draw_structure("heavy_flak"),
        "infantry_patrol": draw_infantry(surrender=False),
        "infantry_surrender": draw_infantry(surrender=True),
        "ship_gunboat": draw_ship("gunboat"),
        "ship_destroyer": draw_ship("destroyer"),
        "ship_cruiser": draw_ship("cruiser"),
        "ship_battleship": draw_ship("battleship"),
        "ship_enemy_carrier": draw_ship("enemy_carrier"),
        "ord_bomb": draw_ordnance("bomb"),
        "ord_rocket": draw_ordnance("rocket"),
        "ord_torpedo": draw_ordnance("torpedo"),
        "cloud_bank_1": draw_cloud(0),
        "cloud_bank_2": draw_cloud(1),
        "fx_flak_1": draw_fx("flak", 0),
        "fx_flak_2": draw_fx("flak", 1),
        "fx_explosion_1": draw_fx("explosion", 0),
        "fx_explosion_2": draw_fx("explosion", 1),
        "fx_explosion_3": draw_fx("explosion", 2),
        "fx_water_splash_1": draw_fx("splash", 0),
        "fx_water_splash_2": draw_fx("splash", 1),
    }
    for name, img in sprites.items():
        save_raw(name, img)
        print(f"generated raw {name}")


if __name__ == "__main__":
    main()
