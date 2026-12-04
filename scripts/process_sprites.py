#!/usr/bin/env python3
"""
Automated alpha-cut, enclosed magenta interior cutout, 2px edge despill,
tight-crop/resize, and dark checkerboard contact-sheet QA for Astro Blaster.
"""

from __future__ import annotations

import glob
import math
import os
from collections import deque
import numpy as np
from PIL import Image, ImageDraw, ImageEnhance

ART_DIR = "/Users/guy/.gemini/antigravity-cli/brain/0e898c4a-9844-483f-94a2-e4d68ae419a4"
REPO_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT_DIR = os.path.join(REPO_ROOT, "app", "src", "main", "assets", "sprites")
CONTACT_PATH = os.path.join(ART_DIR, "scratch", "sprite_contact_sheet.png")

BACKDROPS = [
    "bg_kepler_belt",
    "bg_glacier_rift",
    "bg_forge_nebula",
    "bg_singularity_rim",
]

SPRITES = {
    "ship_idle": 64,
    "ship_thrust_1": 64,
    "ship_thrust_2": 64,
    "shield_hex": 84,
    "warp_crystal_pod": 44,
    "drop_weapon": 34,
    "drop_shield": 34,
    "drop_nova": 34,
    "drop_overdrive": 34,
    "drop_gem": 34,
    "rock_basalt_l": 76,
    "rock_basalt_m": 48,
    "rock_basalt_s": 30,
    "rock_cryo_l": 76,
    "rock_cryo_m": 48,
    "rock_cryo_s": 30,
    "rock_ferrite_l": 76,
    "rock_ferrite_m": 48,
    "rock_ferrite_s": 30,
    "saucer_large": 52,
    "saucer_small": 34,
    "hunter_cluster": 48,
    "hunter_drone": 28,
    "mine_layer": 48,
    "space_mine": 26,
    "boss_harvester": 168,
    "boss_cryo_prism": 168,
    "boss_dreadnought": 168,
    "boss_singularity": 168,
    "shot_pulse": 22,
    "shot_plasma": 28,
    "shot_enemy": 20,
    "fx_explosion_1": 64,
    "fx_explosion_2": 64,
    "fx_explosion_3": 64,
}


def find_latest(name: str) -> str:
    patterns = [
        os.path.join(ART_DIR, f"{name}_*.jpg"),
        os.path.join(ART_DIR, f"{name}_*.png"),
        os.path.join(ART_DIR, f"{name}.jpg"),
        os.path.join(ART_DIR, f"{name}.png"),
    ]
    matches: list[str] = []
    for p in patterns:
        matches.extend(glob.glob(p))
    matches = sorted(set(matches))
    if not matches:
        raise FileNotFoundError(f"Missing generated image for {name} in {ART_DIR}")
    return matches[-1]


def process_backdrop(name: str) -> Image.Image:
    img = Image.open(find_latest(name)).convert("RGB")
    img = img.resize((1024, 576), Image.Resampling.LANCZOS)
    img = ImageEnhance.Brightness(img).enhance(0.68)
    arr = np.array(img, dtype=np.float32)
    h, w, _ = arr.shape
    yy, xx = np.mgrid[0:h, 0:w]
    nx = (xx / w - 0.5) * 2.0
    ny = (yy / h - 0.5) * 2.0
    vig = np.clip(1.0 - 0.32 * (nx * nx * 0.55 + ny * ny * 0.45), 0.50, 1.0)[..., None]
    out = Image.fromarray(np.clip(arr * vig, 0, 255).astype(np.uint8), mode="RGB")
    out.save(os.path.join(OUT_DIR, f"{name}.png"), optimize=True)
    return out


def is_magenta_bg(r: int, g: int, b: int, ref_r: float, ref_g: float, ref_b: float) -> bool:
    dist = math.sqrt((r - ref_r) ** 2 + (g - ref_g) ** 2 + (b - ref_b) ** 2)
    if dist <= 78.0:
        return True
    return r > 150 and b > 150 and g < min(r, b) * 0.65 and abs(r - b) < 90


def process_sprite(name: str, target_h: int) -> Image.Image:
    arr = np.array(Image.open(find_latest(name)).convert("RGBA"), dtype=np.uint8)
    h, w, _ = arr.shape

    corners = [arr[2, 2, :3], arr[2, w - 3, :3], arr[h - 3, 2, :3], arr[h - 3, w - 3, :3]]
    ref_r, ref_g, ref_b = [float(np.median([c[i] for c in corners])) for i in range(3)]

    bg_mask = np.zeros((h, w), dtype=bool)
    visited = np.zeros((h, w), dtype=bool)
    q: deque[tuple[int, int]] = deque()

    # 1. Seed perimeter pixels and run 4-neighbor BFS flood-fill.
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

    # 2. Interior pure-magenta pass for enclosed pockets.
    r_ch = arr[:, :, 0].astype(np.int16)
    g_ch = arr[:, :, 1].astype(np.int16)
    b_ch = arr[:, :, 2].astype(np.int16)
    min_rb = np.minimum(r_ch, b_ch)
    bg_mask |= (r_ch > 180) & (b_ch > 180) & (g_ch < min_rb * 0.55) & (np.abs(r_ch - b_ch) < 85)

    nbr_bg = (
        np.roll(bg_mask, -1, axis=0) | np.roll(bg_mask, 1, axis=0)
        | np.roll(bg_mask, -1, axis=1) | np.roll(bg_mask, 1, axis=1)
    )
    bg_mask |= nbr_bg & (r_ch > 165) & (b_ch > 165) & (g_ch < min_rb * 0.68) & (np.abs(r_ch - b_ch) < 95)
    arr[bg_mask, 3] = 0

    # 3. 2-pixel edge despill to strip JPEG pink fringes.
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

    # 4. Tight-crop with 2px pad and resize to target height.
    out = Image.fromarray(arr, mode="RGBA")
    bbox = out.getbbox()
    if bbox:
        out = out.crop((max(0, bbox[0] - 2), max(0, bbox[1] - 2), min(w, bbox[2] + 2), min(h, bbox[3] + 2)))
    if out.height > 0:
        nw = max(1, int(round(out.width * (target_h / float(out.height)))))
        out = out.resize((nw, target_h), Image.Resampling.LANCZOS)
    out.save(os.path.join(OUT_DIR, f"{name}.png"), optimize=True)
    return out


def build_contact_sheet(bgs: list[tuple[str, Image.Image]], sprites: list[tuple[str, Image.Image]]) -> None:
    cols = 6
    cell_w, cell_h = 190, 175
    bg_rows = 1
    sp_rows = math.ceil(len(sprites) / cols)
    sheet_w = cols * cell_w
    sheet_h = bg_rows * 140 + sp_rows * cell_h + 24

    sheet = Image.new("RGBA", (sheet_w, sheet_h), (24, 18, 16, 255))
    draw = ImageDraw.Draw(sheet)

    # Dark checkerboard (#1C1412 / #2C201C) across sprite area.
    tile = 16
    for y in range(0, sheet_h, tile):
        for x in range(0, sheet_w, tile):
            c = (28, 20, 18, 255) if ((x // tile + y // tile) % 2 == 0) else (44, 32, 28, 255)
            draw.rectangle([x, y, x + tile - 1, y + tile - 1], fill=c)

    # Top row: 4 backdrop thumbnails.
    thumb_w = (sheet_w - 40) // 4
    for idx, (name, img) in enumerate(bgs):
        th = int(thumb_w * 9 / 16)
        thumb = img.resize((thumb_w, th), Image.Resampling.LANCZOS).convert("RGBA")
        px = 10 + idx * (thumb_w + 6)
        sheet.paste(thumb, (px, 8))
        draw.text((px + 4, 12 + th), name, fill=(248, 250, 252, 255))

    y0 = bg_rows * 140 + 16
    for idx, (name, sp) in enumerate(sprites):
        r = idx // cols
        c = idx % cols
        cx = c * cell_w + cell_w // 2
        cy = y0 + r * cell_h + (cell_h - 24) // 2

        max_dim = 128
        disp = sp
        if sp.width > max_dim or sp.height > max_dim:
            scale = min(max_dim / sp.width, max_dim / sp.height)
            disp = sp.resize(
                (max(1, int(sp.width * scale)), max(1, int(sp.height * scale))),
                Image.Resampling.LANCZOS,
            )
        sheet.alpha_composite(disp, (cx - disp.width // 2, cy - disp.height // 2))
        draw.rectangle([c * cell_w + 2, y0 + r * cell_h + 2, (c + 1) * cell_w - 3, y0 + (r + 1) * cell_h - 3], outline=(70, 82, 110, 180))
        draw.text((c * cell_w + 8, y0 + (r + 1) * cell_h - 20), f"{name} ({sp.width}x{sp.height})", fill=(248, 250, 252, 255))

    os.makedirs(os.path.dirname(CONTACT_PATH), exist_ok=True)
    sheet.convert("RGB").save(CONTACT_PATH, optimize=True)
    print(f"Saved contact sheet: {CONTACT_PATH}")


def main() -> None:
    os.makedirs(OUT_DIR, exist_ok=True)
    processed_bgs = [(name, process_backdrop(name)) for name in BACKDROPS]
    processed_map = {name: process_sprite(name, h) for name, h in SPRITES.items()}

    # Pad ship_idle on the left to match ship_thrust_1 width so the hull does not shift when thrusting.
    idle = processed_map["ship_idle"]
    thrust1 = processed_map["ship_thrust_1"]
    if thrust1.width > idle.width:
        aligned = Image.new("RGBA", (thrust1.width, idle.height), (0, 0, 0, 0))
        aligned.paste(idle, (thrust1.width - idle.width, 0))
        aligned.save(os.path.join(OUT_DIR, "ship_idle.png"), optimize=True)
        processed_map["ship_idle"] = aligned

    processed_sprites = [(name, processed_map[name]) for name in SPRITES]
    build_contact_sheet(processed_bgs, processed_sprites)
    print(f"Processed {len(processed_bgs)} backdrops and {len(processed_sprites)} sprites into {OUT_DIR}")


if __name__ == "__main__":
    main()
