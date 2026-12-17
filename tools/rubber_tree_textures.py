#!/usr/bin/env python3
"""
Vanilla-JAPPA texture generator for the SysCore rubber tree wood set.

Follows .agents/rules/design-system.md, section "Naturblöcke":
- soft, coherent organic pixel structures (no hard bevels, no 1px confetti)
- planks: exactly 4 boards of 4px height, grooves on y = 3, 7, 11, 15, staggered vertical joints
- leaves: pure grayscale cutout texture (tinted at runtime via block/item colour handlers)

Guarantees: 16x16 RGBA, alpha strictly 0/255, never #000000.
"""

import random
from pathlib import Path

from PIL import Image

SIZE = 16

# 5-step ramps (stage 1 = darkest .. stage 5 = brightest)
BARK = ["#453E36", "#574F45", "#6B6155", "#7E7466", "#8F8576"]
HEART = ["#8E7756", "#A68D68", "#BFA57D", "#D1BA93", "#DFCAA4"]
RESIN = ["#6B4A27", "#9C6E33", "#C99A49", "#E2C88A", "#EFE4C6"]
LEAF_GRAY = [112, 140, 168, 198, 232]

# Sapling greens (oak/jungle sapling style, 4 steps)
GREENS = ["#2C5A27", "#3F7A33", "#58A042", "#7BC45B"]

# Seed found by search_leaf_seed(): 20-25 % transparent, no large holes.
LEAF_SEED = 139


def rgb(hex_color: str) -> tuple[int, int, int, int]:
    h = hex_color.lstrip("#")
    return int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), 255


def new_image() -> Image.Image:
    return Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))


def validate(img: Image.Image, name: str) -> None:
    assert img.size == (SIZE, SIZE), name
    for y in range(SIZE):
        for x in range(SIZE):
            r, g, b, a = img.getpixel((x, y))
            assert a in (0, 255), f"{name}: half transparency at {x},{y}"
            assert not (a == 255 and (r, g, b) == (0, 0, 0)), f"{name}: #000000 at {x},{y}"


# ----------------------------------------------------------------- bark / stripped (side)

WOBBLE = [0, 0, 0, 1, 1, 1, 0, 0, 0, 0, -1, -1, -1, 0, 0, 0]


def bark_side() -> Image.Image:
    img = new_image()
    for y in range(SIZE):
        for x in range(SIZE):
            r = (x - 1 - WOBBLE[y]) % 4
            k = ((x - 1 - WOBBLE[y]) % 16) // 4
            if r == 0:
                stage = 0 if (y + 5 * k) % 8 in (2, 3, 4) else 1
                stage = max(stage, 0)
                color = BARK[1] if stage == 1 else BARK[0]
            elif r == 1:
                color = BARK[2]
            elif r == 2:
                color = BARK[4] if (y + 3 * k) % 8 in (6, 7) else BARK[3]
            else:
                color = BARK[2]
            img.putpixel((x, y), rgb(color))
    return img


def stripped_side() -> Image.Image:
    img = new_image()
    for y in range(SIZE):
        for x in range(SIZE):
            r = (x - 1 - WOBBLE[y]) % 4
            k = ((x - 1 - WOBBLE[y]) % 16) // 4
            if r == 0:
                color = HEART[1] if (y + 5 * k) % 8 in (2, 3, 4) else HEART[2]
            elif r == 1:
                color = HEART[2]
            elif r == 2:
                color = HEART[3]
            else:
                color = HEART[2]
            img.putpixel((x, y), rgb(color))
    return img


# ----------------------------------------------------------------- tops

RIM_PATTERN = [2, 2, 1, 2, 3, 3, 2, 2, 1, 1, 2, 3, 3, 2, 2, 1]


def top(stripped: bool) -> Image.Image:
    img = new_image()
    cx, cy = 7.3, 7.8
    for y in range(SIZE):
        for x in range(SIZE):
            edge = x in (0, SIZE - 1) or y in (0, SIZE - 1)
            if edge:
                if stripped:
                    color = HEART[1] if (x + y) % 5 else HEART[0]
                else:
                    pos = x if y in (0, SIZE - 1) else y
                    color = BARK[RIM_PATTERN[(pos + (7 if y == SIZE - 1 or x == SIZE - 1 else 0)) % 16]]
                img.putpixel((x, y), rgb(color))
                continue
            dx, dy = abs(x - cx), abs(y - cy)
            d = max(dx, dy, 0.78 * (dx + dy))
            if d >= 8.6:
                color = HEART[1] if stripped else BARK[2]
            elif d < 1.5:
                color = HEART[3]
            elif d < 2.8:
                color = HEART[2]
            elif d < 3.7:
                color = HEART[1]
            elif d < 5.0:
                color = HEART[2]
            elif d < 6.1:
                color = HEART[3] if d < 5.7 else HEART[2]
            elif d < 7.0:
                color = HEART[1]
            else:
                color = HEART[2]
            img.putpixel((x, y), rgb(color))
    return img


# ----------------------------------------------------------------- planks

PLANK_ROWS = [
    "CCDDDDBCCDDDDCCC", "DDCCCCBCCCDDDDDC", "CCBBCCBCCCCCBBCC", "BBBAABBBBABBBBAB",
    "DDDDCCCCCCDDDBCC", "CCDDDDDCCCCCCBDD", "BCCCBBCCCCDDDBCC", "BBABBBBBAABBBBAB",
    "DDCBCCDDDDDCCCDD", "CCCBDDCCCCCDDDDC", "CCCBCCBBCCCCCDDC", "BABBBBBBABBBAABB",
    "DDDDDCCCCCBCDDDD", "CCCCCDDDDCBCCCCC", "BBCCCCCCCCBDDCCB", "BBBABBBBABBBBBAB",
]


def planks() -> Image.Image:
    assert len(PLANK_ROWS) == SIZE and all(len(r) == SIZE for r in PLANK_ROWS)
    pal = {"A": HEART[0], "B": HEART[1], "C": HEART[2], "D": HEART[3], "E": HEART[4]}
    img = new_image()
    for y, row in enumerate(PLANK_ROWS):
        for x, ch in enumerate(row):
            img.putpixel((x, y), rgb(pal[ch]))
    return img


# ----------------------------------------------------------------- resin logs

WET_WOUND = [
    ".aaaa.",
    "aijkja",
    "ajlkja",
    "ajkkja",
    ".ajja.",
    "..aja.",
    "..ak..",
]
DRY_WOUND = [
    ".aaaa.",
    "aAhhha",
    "ahhhha",
    "ahhhha",
    ".ahha.",
]
WOUND_PAL = {
    "a": BARK[0], "h": RESIN[0], "A": HEART[0],
    "i": RESIN[1], "j": RESIN[2], "k": RESIN[3], "l": RESIN[4],
}


def resin_log(wet: bool) -> Image.Image:
    img = bark_side()
    sprite = WET_WOUND if wet else DRY_WOUND
    ox, oy = 5, 5
    for dy, row in enumerate(sprite):
        for dx, ch in enumerate(row):
            if ch != ".":
                img.putpixel((ox + dx, oy + dy), rgb(WOUND_PAL[ch]))
    return img


# ----------------------------------------------------------------- leaves (grayscale)

def paint_leaves(seed: int) -> Image.Image:
    rng = random.Random(seed)
    cells = [(i, j) for i in range(4) for j in range(4)]
    rng.shuffle(cells)
    level = [[None] * SIZE for _ in range(SIZE)]
    for i, j in cells:
        cx = 2 + 4 * i + rng.uniform(-1.0, 1.0)
        cy = 2 + 4 * j + rng.uniform(-1.0, 1.0)
        rx, ry = rng.uniform(2.2, 2.8), rng.uniform(2.2, 2.8)
        offset = rng.choice([-1, 0, 0, 0])
        for y in range(int(cy - 3), int(cy + 4)):
            for x in range(int(cx - 3), int(cx + 4)):
                ex, ey = (x - cx) / rx, (y - cy) / ry
                e = ex * ex + ey * ey
                if e > 1.0:
                    continue
                light = -(ex + ey) / 2.0
                stage = 4 if light > 0.45 else 3 if light > 0.12 else 2 if light > -0.28 else 1
                if e > 0.7:
                    stage -= 1
                stage = min(4, max(0, stage + offset))
                level[y % SIZE][x % SIZE] = stage
    # punch organic gaps (1-3 px blobs) preferably into the dark cluster seams
    target = rng.randint(52, 62)
    guard = 0
    while sum(1 for row in level for v in row if v is None) < target and guard < 2000:
        guard += 1
        x, y = rng.randrange(SIZE), rng.randrange(SIZE)
        if level[y][x] is None or level[y][x] > 1:
            continue
        blob = [(x, y)]
        for _ in range(rng.choice([0, 0, 1, 2])):
            dx, dy = rng.choice([(1, 0), (0, 1), (-1, 0), (0, -1)])
            blob.append((x + dx, y + dy))
        for bx, by in blob:
            if level[by % SIZE][bx % SIZE] is not None and level[by % SIZE][bx % SIZE] <= 2:
                level[by % SIZE][bx % SIZE] = None
    img = new_image()
    for y in range(SIZE):
        for x in range(SIZE):
            s = level[y][x]
            if s is not None:
                g = LEAF_GRAY[s]
                img.putpixel((x, y), (g, g, g, 255))
    return img


def transparent_stats(img: Image.Image) -> tuple[float, int]:
    holes = {(x, y) for y in range(SIZE) for x in range(SIZE) if img.getpixel((x, y))[3] == 0}
    seen, biggest = set(), 0
    for start in holes:
        if start in seen:
            continue
        stack, size = [start], 0
        seen.add(start)
        while stack:
            x, y = stack.pop()
            size += 1
            for nx, ny in (((x + 1) % SIZE, y), ((x - 1) % SIZE, y), (x, (y + 1) % SIZE), (x, (y - 1) % SIZE)):
                if (nx, ny) in holes and (nx, ny) not in seen:
                    seen.add((nx, ny))
                    stack.append((nx, ny))
        biggest = max(biggest, size)
    return len(holes) / (SIZE * SIZE), biggest


def search_leaf_seed(limit: int = 5000) -> int:
    for seed in range(limit):
        ratio, biggest = transparent_stats(paint_leaves(seed))
        if 0.20 <= ratio <= 0.25 and biggest <= 7:
            return seed
    raise RuntimeError("no leaf seed found")


def leaves() -> Image.Image:
    img = paint_leaves(LEAF_SEED)
    ratio, biggest = transparent_stats(img)
    assert 0.20 <= ratio <= 0.25 and biggest <= 7, (ratio, biggest)
    for y in range(SIZE):
        for x in range(SIZE):
            r, g, b, a = img.getpixel((x, y))
            assert a == 0 or (r == g == b and 110 <= r <= 235)
    return img


# ----------------------------------------------------------------- sapling

SAPLING = [
    "................",
    "......ggGG......",
    "....gggGGGGg....",
    "...gGGGHHGGGg...",
    "..gGGHHhhHHGGg..",
    "..gGhh.HH.hhGg..",
    "...gg..GH..gg...",
    "....gGGHHGGg....",
    "...gGGHhhHGGg...",
    "....gg.sb.gg....",
    ".......sb.......",
    ".......sb.......",
    "......asb.......",
    "......asbj......",
    ".....asssb......",
    "................",
]


def sapling() -> Image.Image:
    pal = {
        "g": GREENS[0], "G": GREENS[1], "H": GREENS[2], "h": GREENS[3],
        "s": BARK[2], "b": BARK[1], "a": BARK[0], "j": RESIN[2],
    }
    assert len(SAPLING) == SIZE and all(len(r) == SIZE for r in SAPLING)
    img = new_image()
    for y, row in enumerate(SAPLING):
        for x, ch in enumerate(row):
            if ch != ".":
                img.putpixel((x, y), rgb(pal[ch]))
    return img


# ----------------------------------------------------------------- entry point

def generate(block_dir: Path, item_dir: Path) -> None:
    outputs = {
        block_dir / "rubber_log.png": bark_side(),
        block_dir / "rubber_log_top.png": top(False),
        block_dir / "stripped_rubber_log.png": stripped_side(),
        block_dir / "stripped_rubber_log_top.png": top(True),
        block_dir / "rubber_resin_log_dry.png": resin_log(False),
        block_dir / "rubber_resin_log_wet.png": resin_log(True),
        block_dir / "rubber_planks.png": planks(),
        block_dir / "rubber_leaves.png": leaves(),
        block_dir / "rubber_sapling.png": sapling(),
        item_dir / "rubber_sapling.png": sapling(),
    }
    for path, img in outputs.items():
        validate(img, path.name)
        img.save(path)


if __name__ == "__main__":
    print("leaf seed:", search_leaf_seed())
