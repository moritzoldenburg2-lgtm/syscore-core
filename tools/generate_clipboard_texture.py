#!/usr/bin/env python3
"""Generates the 16x16 Engineer's Clipboard item sprite (Industrial Slate, no #000000, no AA)."""
from pathlib import Path
from PIL import Image

OUT = Path(__file__).resolve().parents[1] / "src/main/resources/assets/syscore/textures/item/engineers_clipboard.png"

C = {
    "O": (0x19, 0x1F, 0x28),  # board outline
    "B": (0x33, 0x3D, 0x4D),  # board base
    "L": (0x5B, 0x6B, 0x85),  # board light edge
    "D": (0x26, 0x2E, 0x3B),  # recessed sheet
    "T": (0xA9, 0xB7, 0xCC),  # text lines
    "M": (0x65, 0x76, 0x8F),  # clip base
    "S": (0xCB, 0xD9, 0xEB),  # clip specular
    "K": (0x27, 0x30, 0x3E),  # clip outline
    "G": (0x36, 0xB3, 0x4E),  # done dot
    "A": (0x3B, 0x8D, 0xF8),  # open dot
}

PIXELS = [
    "......KKKK......",
    ".....KSSMMK.....",
    "..OOOKMMMMKOOO..",
    ".OLLLKKKKKKLLBO.",
    ".OLDDDDDDDDDDBO.",
    ".OLDGDTTTTTDDBO.",
    ".OLDDDDDDDDDDBO.",
    ".OLDADTTTTDDDBO.",
    ".OLDDDDDDDDDDBO.",
    ".OLDADTTTTTTDBO.",
    ".OLDDDDDDDDDDBO.",
    ".OLDDDDDDDDDDBO.",
    ".OLDDDDDDDDDDBO.",
    ".OLBBBBBBBBBBBO.",
    "..OOOOOOOOOOOO..",
    "................",
]


def main() -> None:
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(PIXELS):
        assert len(row) == 16, (y, row)
        for x, ch in enumerate(row):
            if ch != ".":
                img.putpixel((x, y), C[ch] + (255,))
    OUT.parent.mkdir(parents=True, exist_ok=True)
    img.save(OUT)
    print(f"wrote {OUT}")


if __name__ == "__main__":
    main()
