#!/usr/bin/env python3
"""
Build-time 16x16 JAPPA Pixel-Art Asset Generator for SysCore Core:
- Writes 5-step indexed grayscale Master Templates into tools/templates/<form>.png
- Generates pre-baked JAPPA hue-shifted 16x16 PNGs (zero #000000, zero AA, top-left lighting)
  for all 51 ChemicalElements and all 12 Native Elemental Ores (on exact Vanilla stone & deepslate backgrounds
  with 1px bottom-right contact shadows and hand-calibrated 5-step ramps).
"""

import re
from pathlib import Path
from PIL import Image

REPO_ROOT = Path(__file__).resolve().parent.parent
TEMPLATES_DIR = REPO_ROOT / "tools" / "templates"
GEN_TEX_ROOT = REPO_ROOT / "src" / "main" / "resources" / "assets" / "syscore" / "textures"
GEN_ITEM_DIR = GEN_TEX_ROOT / "item"
GEN_BLOCK_DIR = GEN_TEX_ROOT / "block"

# Exact 5 indexed grayscale levels used in tools/templates/*.png (1=outline .. 5=specular)
INDEX_GRAY = {
    ".": (0, 0, 0, 0),
    "1": (48, 48, 48, 255),
    "2": (92, 92, 92, 255),
    "3": (142, 142, 142, 255),
    "4": (196, 196, 196, 255),
    "5": (245, 245, 245, 255),
}
GRAY_TO_STEP = {48: 0, 92: 1, 142: 2, 196: 3, 245: 4}

# Exact Vanilla Minecraft 16x16 stone.png & deepslate.png RGB backgrounds
STONE_BG = [
    [0x8F8F8F, 0x8F8F8F, 0x8F8F8F, 0x8F8F8F, 0x7F7F7F, 0x747474, 0x747474, 0x7F7F7F, 0x747474, 0x686868, 0x747474, 0x747474, 0x7F7F7F, 0x7F7F7F, 0x7F7F7F, 0x7F7F7F],
    [0x7F7F7F, 0x7F7F7F, 0x747474, 0x7F7F7F, 0x747474, 0x7F7F7F, 0x7F7F7F, 0x7F7F7F, 0x7F7F7F, 0x7F7F7F, 0x7F7F7F, 0x686868, 0x686868, 0x747474, 0x7F7F7F, 0x747474],
    [0x7F7F7F, 0x747474, 0x686868, 0x686868, 0x747474, 0x747474, 0x747474, 0x686868, 0x747474, 0x747474, 0x747474, 0x7F7F7F, 0x7F7F7F, 0x7F7F7F, 0x7F7F7F, 0x7F7F7F],
    [0x7F7F7F, 0x7F7F7F, 0x8F8F8F, 0x8F8F8F, 0x7F7F7F, 0x8F8F8F, 0x7F7F7F, 0x7F7F7F, 0x8F8F8F, 0x8F8F8F, 0x7F7F7F, 0x7F7F7F, 0x7F7F7F, 0x747474, 0x747474, 0x747474],
    [0x747474, 0x7F7F7F, 0x7F7F7F, 0x747474, 0x747474, 0x747474, 0x7F7F7F, 0x747474, 0x7F7F7F, 0x8F8F8F, 0x8F8F8F, 0x8F8F8F, 0x8F8F8F, 0x747474, 0x7F7F7F, 0x7F7F7F],
    [0x7F7F7F, 0x8F8F8F, 0x7F7F7F, 0x7F7F7F, 0x7F7F7F, 0x7F7F7F, 0x7F7F7F, 0x7F7F7F, 0x7F7F7F, 0x747474, 0x747474, 0x686868, 0x747474, 0x686868, 0x747474, 0x8F8F8F],
    [0x747474, 0x7F7F7F, 0x7F7F7F, 0x8F8F8F, 0x8F8F8F, 0x8F8F8F, 0x747474, 0x8F8F8F, 0x8F8F8F, 0x747474, 0x747474, 0x747474, 0x7F7F7F, 0x7F7F7F, 0x7F7F7F, 0x7F7F7F],
    [0x747474, 0x747474, 0x686868, 0x686868, 0x747474, 0x686868, 0x747474, 0x747474, 0x7F7F7F, 0x7F7F7F, 0x747474, 0x747474, 0x747474, 0x7F7F7F, 0x7F7F7F, 0x7F7F7F],
    [0x8F8F8F, 0x8F8F8F, 0x8F8F8F, 0x7F7F7F, 0x8F8F8F, 0x7F7F7F, 0x7F7F7F, 0x8F8F8F, 0x8F8F8F, 0x8F8F8F, 0x7F7F7F, 0x7F7F7F, 0x7F7F7F, 0x7F7F7F, 0x7F7F7F, 0x747474],
    [0x7F7F7F, 0x7F7F7F, 0x8F8F8F, 0x7F7F7F, 0x7F7F7F, 0x7F7F7F, 0x8F8F8F, 0x8F8F8F, 0x8F8F8F, 0x7F7F7F, 0x7F7F7F, 0x8F8F8F, 0x8F8F8F, 0x8F8F8F, 0x8F8F8F, 0x7F7F7F],
    [0x686868, 0x7F7F7F, 0x747474, 0x7F7F7F, 0x747474, 0x747474, 0x686868, 0x686868, 0x747474, 0x7F7F7F, 0x747474, 0x7F7F7F, 0x7F7F7F, 0x747474, 0x747474, 0x747474],
    [0x7F7F7F, 0x7F7F7F, 0x7F7F7F, 0x7F7F7F, 0x7F7F7F, 0x8F8F8F, 0x8F8F8F, 0x7F7F7F, 0x7F7F7F, 0x7F7F7F, 0x7F7F7F, 0x7F7F7F, 0x8F8F8F, 0x8F8F8F, 0x7F7F7F, 0x8F8F8F],
    [0x7F7F7F, 0x747474, 0x747474, 0x747474, 0x7F7F7F, 0x8F8F8F, 0x7F7F7F, 0x747474, 0x747474, 0x7F7F7F, 0x7F7F7F, 0x686868, 0x686868, 0x747474, 0x686868, 0x747474],
    [0x8F8F8F, 0x8F8F8F, 0x7F7F7F, 0x747474, 0x747474, 0x7F7F7F, 0x7F7F7F, 0x747474, 0x747474, 0x747474, 0x7F7F7F, 0x7F7F7F, 0x747474, 0x747474, 0x747474, 0x8F8F8F],
    [0x7F7F7F, 0x747474, 0x747474, 0x7F7F7F, 0x7F7F7F, 0x7F7F7F, 0x7F7F7F, 0x7F7F7F, 0x7F7F7F, 0x7F7F7F, 0x7F7F7F, 0x7F7F7F, 0x8F8F8F, 0x8F8F8F, 0x8F8F8F, 0x8F8F8F],
    [0x7F7F7F, 0x7F7F7F, 0x7F7F7F, 0x7F7F7F, 0x7F7F7F, 0x7F7F7F, 0x747474, 0x747474, 0x7F7F7F, 0x8F8F8F, 0x8F8F8F, 0x7F7F7F, 0x7F7F7F, 0x747474, 0x7F7F7F, 0x7F7F7F],
]

DEEPSLATE_BG = [
    [0x797979, 0x646464, 0x515151, 0x515151, 0x515151, 0x515151, 0x3D3D43, 0x3D3D43, 0x646464, 0x646464, 0x646464, 0x515151, 0x515151, 0x3D3D43, 0x515151, 0x515151],
    [0x515151, 0x3D3D43, 0x2F2F37, 0x2F2F37, 0x3D3D43, 0x3D3D43, 0x3D3D43, 0x3D3D43, 0x515151, 0x646464, 0x515151, 0x515151, 0x3D3D43, 0x3D3D43, 0x515151, 0x3D3D43],
    [0x646464, 0x646464, 0x797979, 0x646464, 0x646464, 0x515151, 0x515151, 0x2F2F37, 0x2F2F37, 0x2F2F37, 0x2F2F37, 0x3D3D43, 0x3D3D43, 0x2F2F37, 0x3D3D43, 0x3D3D43],
    [0x3D3D43, 0x515151, 0x646464, 0x515151, 0x515151, 0x3D3D43, 0x3D3D43, 0x3D3D43, 0x515151, 0x646464, 0x797979, 0x797979, 0x646464, 0x646464, 0x646464, 0x515151],
    [0x2F2F37, 0x3D3D43, 0x515151, 0x515151, 0x3D3D43, 0x3D3D43, 0x3D3D43, 0x515151, 0x646464, 0x646464, 0x646464, 0x797979, 0x646464, 0x646464, 0x515151, 0x3D3D43],
    [0x797979, 0x797979, 0x515151, 0x646464, 0x515151, 0x515151, 0x2F2F37, 0x515151, 0x646464, 0x646464, 0x515151, 0x646464, 0x515151, 0x515151, 0x515151, 0x646464],
    [0x797979, 0x646464, 0x646464, 0x515151, 0x515151, 0x2F2F37, 0x3D3D43, 0x3D3D43, 0x515151, 0x515151, 0x3D3D43, 0x3D3D43, 0x2F2F37, 0x2F2F37, 0x3D3D43, 0x515151],
    [0x646464, 0x515151, 0x3D3D43, 0x3D3D43, 0x3D3D43, 0x3D3D43, 0x646464, 0x797979, 0x646464, 0x646464, 0x515151, 0x3D3D43, 0x2F2F37, 0x3D3D43, 0x515151, 0x515151],
    [0x515151, 0x3D3D43, 0x515151, 0x3D3D43, 0x3D3D43, 0x3D3D43, 0x515151, 0x797979, 0x646464, 0x515151, 0x646464, 0x515151, 0x3D3D43, 0x3D3D43, 0x3D3D43, 0x515151],
    [0x3D3D43, 0x3D3D43, 0x2F2F37, 0x2F2F37, 0x515151, 0x515151, 0x515151, 0x646464, 0x515151, 0x515151, 0x3D3D43, 0x515151, 0x3D3D43, 0x2F2F37, 0x2F2F37, 0x3D3D43],
    [0x646464, 0x515151, 0x646464, 0x515151, 0x3D3D43, 0x515151, 0x515151, 0x3D3D43, 0x3D3D43, 0x2F2F37, 0x2F2F37, 0x3D3D43, 0x515151, 0x515151, 0x797979, 0x797979],
    [0x646464, 0x646464, 0x515151, 0x3D3D43, 0x646464, 0x797979, 0x797979, 0x797979, 0x515151, 0x3D3D43, 0x515151, 0x3D3D43, 0x3D3D43, 0x515151, 0x797979, 0x646464],
    [0x646464, 0x515151, 0x3D3D43, 0x3D3D43, 0x515151, 0x797979, 0x646464, 0x646464, 0x646464, 0x515151, 0x3D3D43, 0x3D3D43, 0x3D3D43, 0x515151, 0x646464, 0x646464],
    [0x3D3D43, 0x3D3D43, 0x3D3D43, 0x2F2F37, 0x2F2F37, 0x515151, 0x646464, 0x646464, 0x515151, 0x3D3D43, 0x2F2F37, 0x3D3D43, 0x2F2F37, 0x2F2F37, 0x3D3D43, 0x3D3D43],
    [0x797979, 0x797979, 0x646464, 0x646464, 0x515151, 0x3D3D43, 0x3D3D43, 0x2F2F37, 0x3D3D43, 0x797979, 0x646464, 0x515151, 0x515151, 0x646464, 0x646464, 0x797979],
    [0x797979, 0x797979, 0x646464, 0x515151, 0x646464, 0x515151, 0x515151, 0x2F2F37, 0x515151, 0x797979, 0x646464, 0x646464, 0x515151, 0x515151, 0x646464, 0x646464],
]

# Mandatory calibrated 5-step ramps for the 7 Native Elemental Ores (ORE_SYSTEM_SPEC.md Section 2)
CALIBRATED_RAMPS = {
    "carbon":   [0x1F242C, 0x323A46, 0x4B5668, 0x6D7B91, 0x9AA9BF],  # graphite
    "sulfur":   [0x665E18, 0x9C9424, 0xD4CC33, 0xEFEA5B, 0xFFFDA8],
    "silver":   [0x4A5568, 0x7A889E, 0xB0BED1, 0xDCE6F2, 0xF7FAFF],
    "bismuth":  [0x3D2E42, 0x684F6E, 0x9E82A3, 0xC9B5CC, 0xF0E6F2],
    "antimony": [0x2E3245, 0x4E5570, 0x7A83A3, 0xABB4D1, 0xD9E0F5],
    "platinum": [0x2B3A4A, 0x4C647D, 0x82A0BD, 0xBDD4E8, 0xF0F8FF],
    "osmium":   [0x1A2540, 0x293C66, 0x3E5C99, 0x668AD1, 0xA8C4F5],
}

BISMUTH_CYAN = 0x56D4C8
BISMUTH_GOLD = 0xF0C65E

# =========================================================================
# 16x16 Master Template Definitions (5-step indexed grayscale '1'..'5')
# =========================================================================
TEMPLATE_GRIDS = {
    # Class 1: Exact Vanilla 16x16 Silhouettes
    "ingot": [
        "................",
        "................",
        "..........11....",
        ".......111441...",
        "....1114554431..",
        ".11145444443321.",
        "1444444444333321",
        "1444444433332321",
        "1434444333222221",
        "1333443222223321",
        "123342222233211.",
        ".123422222111...",
        "..12321111......",
        "...1111.........",
        "................",
        "................",
    ],
    "nugget": [
        "................",
        "................",
        "................",
        "................",
        "................",
        "......11........",
        ".....144111.....",
        "....14554331....",
        "....15443321....",
        "....1343211.....",
        ".....1111.......",
        "................",
        "................",
        "................",
        "................",
        "................",
    ],
    "dust": [
        "................",
        "................",
        "................",
        ".......11.......",
        "......1451......",
        ".....145431.....",
        "....14543421....",
        "...1443432221...",
        "..144332432321..",
        "..133433322221..",
        "..123423232211..",
        "...1233222221...",
        "....11222211....",
        "......1111......",
        "................",
        "................",
    ],
    "raw": [
        "................",
        "..11111.........",
        ".145543111......",
        ".145444343111...",
        "14444443443321..",
        "143344333433321.",
        "133333322233221.",
        "132333222112221.",
        "132233221111221.",
        "122221111443321.",
        "1232211134343221",
        ".122221123332111",
        "..1111..12322111",
        ".........122111.",
        "..........1111..",
        "................",
    ],
    # Hero Mineral / Crystal Silhouettes (Spec 1 Section 2)
    "raw_bismuth": [
        "................",
        "....1111111.....",
        "....1554443111..",
        "..1115111134431.",
        "..1454145413331.",
        "..1431143211321.",
        "..1431331144121.",
        ".11431321454121.",
        ".14431111432121.",
        ".14333333322111.",
        ".13321111112231.",
        ".12221...123321.",
        "..1111...122221.",
        "..........11111.",
        "................",
        "................",
    ],
    "crystal_graphite": [
        "................",
        "................",
        "......11111.....",
        "....114554411...",
        "..114544433321..",
        ".14544332211121.",
        ".13433211145431.",
        "..1122145444321.",
        ".1441144433221..",
        "1454443332211...",
        "13443322113431..",
        ".1233221443321..",
        "..11222332221...",
        "....11111111....",
        "................",
        "................",
    ],
    "crystal_sulfur": [
        "................",
        ".......11.......",
        "......1541..11..",
        "...11.154311451.",
        "..1541144314541.",
        ".14543143344331.",
        ".14433443343321.",
        "..133345433321..",
        ".11334544332221.",
        "145444433323321.",
        "13443332223321..",
        ".123322222221...",
        "..1122212211....",
        "....111.11......",
        "................",
        "................",
    ],
    "crystal_iodine": [
        "................",
        "........111.....",
        ".......14541....",
        "......1454321...",
        "...1114443321...",
        "..145444332111..",
        "..1443333214541.",
        ".14433322144431.",
        ".13433221443321.",
        ".1233221343321..",
        "..12221333221...",
        "...111123221....",
        "......12211.....",
        ".......11.......",
        "................",
        "................",
    ],
    # Class 2: Free-Form 16x16 Industrial Intermediates & Specialty Silhouettes
    "plate": [
        "................",
        "................",
        ".........11.....",
        "........1441....",
        "......1145541...",
        ".....145444331..",
        "...114444433321.",
        "..14444433332221",
        ".14444333332221.",
        "..134333322221..",
        "...1333322221...",
        "....1232221.....",
        ".....12221......",
        "......11........",
        "................",
        "................",
    ],
    "foil": [
        "................",
        ".....1111111....",
        "...1145554431...",
        "..145444443321..",
        "..1444443331541.",
        ".14544433321431.",
        ".14444333221121.",
        ".1444333322221..",
        ".1344333222321..",
        "..13433222331...",
        "..1333222321....",
        "...12322221.....",
        "....112211......",
        "......11........",
        "................",
        "................",
    ],
    "rod": [
        "................",
        "............11..",
        "...........1451.",
        "..........14541.",
        ".........145421.",
        "........145421..",
        ".......144421...",
        "......144321....",
        ".....144321.....",
        "....144321......",
        "...144321.......",
        "..144321........",
        ".145321.........",
        ".14321..........",
        "..111...........",
        "................",
    ],
    "gear": [
        "......1111......",
        ".....145431.....",
        "..11.144321.11..",
        ".14511433211431.",
        "..1454433334321.",
        "1114441111332111",
        "145441....133321",
        "144331....132221",
        "133331....122221",
        "122331....122321",
        "1112331111222111",
        ".1234333322321..",
        ".13211332211221.",
        "..11.132221.11..",
        ".....122211.....",
        "......1111......",
    ],
    "bolt": [
        "................",
        ".....111111.....",
        "....14554431....",
        "...1454443321...",
        "...1344113221...",
        "....11143111....",
        ".....145321.....",
        ".....134211.....",
        ".....145321.....",
        ".....134211.....",
        ".....144321.....",
        ".....133211.....",
        ".....144321.....",
        "......1321......",
        ".......11.......",
        "................",
    ],
    "spring": [
        "................",
        "....11111111....",
        "...1455444321...",
        "...1321111231...",
        "....11...1431...",
        "...145444321....",
        "...13444321.....",
        "...111114321....",
        "....14544321....",
        "...14433211.....",
        "...111134321....",
        "....14443321....",
        "...14332111.....",
        "...1333333321...",
        "....11111111....",
        "................",
    ],
    "wire": [
        "................",
        "....1111111.....",
        "..11455443311...",
        ".1454321112341..",
        ".14321....13421.",
        "14421......1331.",
        "14321......1321.",
        "13321......1221.",
        ".13321....12321.",
        ".1233211112321..",
        "..112333332211..",
        "....11111111321.",
        "...........1431.",
        ".........11431..",
        "........14321...",
        "........1111...."
    ],
    "coil": [
        "................",
        "....11111111....",
        "...1455443321...",
        "...1114332111...",
        "..14544333221...",
        "..13432222111...",
        "..14544333221...",
        "..13432222111...",
        "..14544333221...",
        "..13432222111...",
        "..14544333221...",
        "..13432222111...",
        "...1113322111...",
        "...1443332221...",
        "....11111111....",
        "................",
    ],
    "mesh": [
        "................",
        ".11111111111111.",
        ".15434434434421.",
        ".14113113113121.",
        ".13114114113121.",
        ".14345434433321.",
        ".13113113112121.",
        ".14114114112121.",
        ".14344345433321.",
        ".13113113112121.",
        ".13114113112121.",
        ".13333333322221.",
        ".12222222222211.",
        ".11111111111111.",
        "................",
        "................",
    ],
    "boule": [
        ".......11.......",
        "......1451......",
        ".....145431.....",
        "....14554321....",
        "...1455443321...",
        "...1454443321...",
        "...1454443321...",
        "...1454443321...",
        "...1454433321...",
        "...1444433221...",
        "...1444333221...",
        "...1344332221...",
        "...1233322211...",
        "....12332211....",
        ".....111111.....",
        "................",
    ],
    "wafer": [
        "................",
        ".....111111.....",
        "...1145443311...",
        "..145542424321..",
        ".14424242424321.",
        ".14343434332321.",
        "144242424232231.",
        "143434343323221.",
        "132424232322221.",
        "133334333232221.",
        ".1323232322221..",
        ".1233332322221..",
        "..12223222211...",
        "...111111111....",
        "................",
        "................",
    ],
    "electrode": [
        ".....111111.....",
        "....13443321....",
        "....11343211....",
        "...1455443321...",
        "...1454443321...",
        "...1444433321...",
        "...1454443321...",
        "...1444433321...",
        "...1444333221...",
        "...1344333221...",
        "...1344332221...",
        "...1343332221...",
        "...1233322211...",
        "....12332221....",
        ".....123221.....",
        "......1111......",
    ],
    "catalyst": [
        "................",
        "..111111111111..",
        ".14554444443321.",
        ".15313213213221.",
        ".14141241241221.",
        ".14323423423221.",
        ".14141241241221.",
        ".14323423423221.",
        ".13141241241221.",
        ".13323323323221.",
        ".13131231231221.",
        ".13333333322221.",
        "..122222222211..",
        "...1111111111...",
        "................",
        "................",
    ],
    "pellet": [
        "................",
        "................",
        "......1111......",
        ".....145431.....",
        ".....144321.....",
        ".....133221.....",
        "..111112211111..",
        ".14543111145431.",
        ".144321..144321.",
        ".144321..144321.",
        ".133221..133221.",
        ".123211..123211.",
        "..1111....1111..",
        "................",
        "................",
        "................",
    ],
    "fiber": [
        "................",
        "..........111...",
        "........114541..",
        ".......1454321..",
        "......144321451.",
        ".....1453214431.",
        "....1443214431..",
        "...1453214431...",
        "..1443214431....",
        ".1453214431.....",
        ".143214431......",
        ".11114431.......",
        "...14531........",
        "...1331.........",
        "....11..........",
        "................",
    ],
    "ampoule": [
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
        "......4543......",
        ".....454432.....",
        ".....444332.....",
        ".....443322.....",
        ".....343321.....",
        ".....333221.....",
        "......2321......",
        "................",
        "................",
        "................",
    ],
    # Storage & Raw Block 16x16 Templates
    "storage_block": [
        "1244444444444421",
        "2554444444444321",
        "4543333333333221",
        "4434444444442321",
        "4434544444332321",
        "4434444443332321",
        "4434444433332321",
        "4434444333322321",
        "4434443333222321",
        "4434433332222321",
        "4434333322222321",
        "4433333222222321",
        "4432222222221321",
        "4323333333332221",
        "2322222222222211",
        "1111111111111111",
    ],
    "graphite_block": [
        "1244444444444321",
        "2544433333332221",
        "4322211111112211",
        "4455444433333221",
        "3444333322222211",
        "2211111111122211",
        "4454444333333221",
        "3443333322222211",
        "2111111111222111",
        "4554444333332221",
        "3443333222222211",
        "2211111111112211",
        "4454443333332221",
        "3333322222222211",
        "2222221111112111",
        "1111111111111111",
    ],
    "sulfur_block": [
        "1244345433443221",
        "2554314431454321",
        "4543213321343221",
        "3432111211132211",
        "4543145432145421",
        "4432144332144321",
        "3321133321133211",
        "1211454211454321",
        "4541443214543321",
        "4431332114433221",
        "3321121133322111",
        "2214543145421341",
        "3414432144321431",
        "4313322133211321",
        "2211221112112211",
        "1111111111111111",
    ],
    "raw_block": [
        "1244312443123321",
        "2554314543145421",
        "4543214432144321",
        "3432113321133211",
        "2221145432112111",
        "1112455432145421",
        "3441444332144321",
        "4541333221133221",
        "4431122211222111",
        "3321454314554321",
        "2211454214443321",
        "1144133213332211",
        "2454111122221131",
        "3443214543112431",
        "2332213432123321",
        "1121111221112211",
    ],
}

# Fixed overlays for Sealed Glass Ampoule (#93A6C0 / #CBD9EB glass vial with 1px dark cap)
AMPOULE_SHELL_GRID = [
    "................",
    ".......dd.......",
    "......dYYd......",
    "......1431......",
    "......1541......",
    ".....145431.....",
    ".....15..31.....",
    "....14....21....",
    "....15....21....",
    "....14....21....",
    "....14....21....",
    "....13....21....",
    ".....14..21.....",
    "......1431......",
    ".......11.......",
    "................",
]

SHELL_PALETTE = {
    ".": (0, 0, 0, 0),
    "d": (0x19, 0x1F, 0x28, 255),
    "1": (0x27, 0x30, 0x3E, 255),
    "2": (0x41, 0x4E, 0x61, 255),
    "3": (0x65, 0x76, 0x8F, 255),
    "4": (0x93, 0xA6, 0xC0, 255),
    "5": (0xCB, 0xD9, 0xEB, 255),
    "w": (0xF0, 0xF5, 0xFA, 255),
    "Y": (0xBA, 0x89, 0x32, 255),
    "B": (0x3B, 0x8D, 0xF8, 255),
    "q": (0x79, 0xBA, 0xFF, 255),
}

BUCKET_BASE_GRID = [
    "................",
    ".....111111.....",
    "...1133444411...",
    "..13........31..",
    "..1..........1..",
    "..142......231..",
    "..154222222341..",
    "..155544332341..",
    "..155w54332341..",
    "..145w54332341..",
    "..135w54332341..",
    "...1554433241...",
    "...1454433241...",
    "....14543241....",
    ".....111111.....",
    "................",
]

CRYO_BUCKET_BASE_GRID = [
    "................",
    ".....111111.....",
    "...1133444411...",
    "..13........31..",
    "..1..........1..",
    "..142......231..",
    "..154dddddd341..",
    "..155qBBBBq341..",
    "..155dddddd341..",
    "..145w54332341..",
    "..135w54332341..",
    "...1554433241...",
    "...1454433241...",
    "....14543241....",
    ".....111111.....",
    "................",
]

BUCKET_FILL_GRID = [
    "................",
    "................",
    "................",
    "....34555443....",
    "...2455444321...",
    ".....345432.....",
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
    "................",
]

# =========================================================================
# 7 Geological Native Ore Inclusion Patterns (Spec 1 Section 2)
# '1'..'5' = 5-step ore ramp; 'C' = Bismuth Cyan #56D4C8; 'G' = Bismuth Gold #F0C65E
# =========================================================================
ORE_INCLUSION_PATTERNS = {
    # 1. graphite: 3-4 parallel flat layered bands (slate-metallic, distinct from lumpy coal)
    "graphite": [
        "................",
        "................",
        "..3455432.......",
        "...112234432....",
        "................",
        ".....345544321..",
        "....12233211....",
        "................",
        ".3454432........",
        "..1223454321....",
        "......11221.....",
        "................",
        "....34554321....",
        ".....1223321....",
        "................",
        "................",
    ],
    # 2. sulfur: angular asymmetric crystal clusters
    "sulfur": [
        "................",
        "....45..........",
        "...3543.........",
        "...23321...45...",
        "..........3543..",
        "..........24321.",
        "..45.......121..",
        ".4543...........",
        ".34321..........",
        "..121...454.....",
        ".......45543....",
        ".......344321...",
        "........2321....",
        "................",
        "................",
        "................",
    ],
    # 3. silver: fine branching dendritic veins
    "silver": [
        "................",
        "...54...........",
        "....43..54......",
        ".....4343.......",
        "..54..332.......",
        "...43.32.43.....",
        "....332...32....",
        ".....32.........",
        ".........54.....",
        "....43..432.....",
        "...542.432......",
        "..432..32.43....",
        ".......21..32...",
        "................",
        "................",
        "................",
    ],
    # 4. bismuth: geometric stepped 90-degree hopper-crystal squares + Cyan ('C') & Gold ('G') glints
    "bismuth": [
        "................",
        "................",
        "..4554..........",
        "..41C3..........",
        "..4322..454.....",
        "........413.....",
        "........322.....",
        "................",
        ".........4554...",
        "...454...41G3...",
        "...4C3...4313...",
        "...322...3222...",
        "................",
        "................",
        "................",
        "................",
    ],
    # 5. antimony: sharp elongated diagonal stibnite crystal needles
    "antimony": [
        "................",
        "...........54...",
        "...54.....432...",
        "....43...432....",
        ".....43.431.....",
        "......3231......",
        "................",
        "..54............",
        "...43.....54....",
        "....43.....43...",
        ".....32.....43..",
        "......21.....32.",
        "....43........21",
        "...431..........",
        "................",
        "................",
    ],
    # 6. platinum: small, dense, high-contrast native grains deep in Deepslate
    "platinum": [
        "................",
        "................",
        "...54.....43....",
        "...32.....21....",
        "................",
        ".......54.......",
        "..43...31...54..",
        "..21........32..",
        "................",
        ".....54.........",
        ".....32...54....",
        "..........31....",
        "...54...........",
        "...31...43......",
        "........21......",
        "................",
    ],
    # 7. osmium: few, ultra-compact, sharp inclusions with intense deep-blue metallic glint
    "osmium": [
        "................",
        "................",
        "................",
        "...354..........",
        "...2431.........",
        "....121.........",
        "................",
        "..........354...",
        "..........2431..",
        "...........121..",
        "................",
        ".....354........",
        ".....2421.......",
        "......11........",
        "................",
        "................",
    ],
}


def hex_to_rgb(h: int) -> tuple[int, int, int]:
    return ((h >> 16) & 0xFF, (h >> 8) & 0xFF, h & 0xFF)


def clamp_channel(val: float, lo: int = 12, hi: int = 255) -> int:
    return max(lo, min(hi, int(round(val))))


def blend_rgb(a: tuple[int, int, int], b: tuple[int, int, int], t: float) -> tuple[int, int, int]:
    return (
        clamp_channel(a[0] * (1.0 - t) + b[0] * t),
        clamp_channel(a[1] * (1.0 - t) + b[1] * t),
        clamp_channel(a[2] * (1.0 - t) + b[2] * t),
    )


def compute_jappa_ramp(element_id: str, base_hex: int, matte: bool = False) -> list[tuple[int, int, int]]:
    """
    Computes the 5-step JAPPA hue-shifted ramp (Outline -> Shadow -> Base -> Light -> Specular):
    - Uses exact calibrated 5-step ramps for the 7 Native Ores
    - Step 1 (Outline): -45% brightness shifted toward #191F28 (Industrial Slate cool shadow, never #000000)
    - Step 2 (Shadow):  -22% brightness with slight cool shift
    - Step 3 (Base):    Exact base_hex
    - Step 4 (Light):   +22% brightness shifted toward ice-white #F0F8FF
    - Step 5 (Specular):+42% brightness (+26% when matte)
    """
    if element_id in CALIBRATED_RAMPS:
        ramp = [hex_to_rgb(c) for c in CALIBRATED_RAMPS[element_id]]
        if matte:
            ramp[4] = blend_rgb(ramp[3], ramp[4], 0.55)
        return ramp

    r, g, b = hex_to_rgb(base_hex)
    cool_slate = (0x19, 0x1F, 0x28)
    ice_white = (0xF2, 0xF8, 0xFF)
    pure_spec = (0xFA, 0xFD, 0xFF)

    dark45 = (r * 0.55, g * 0.55, b * 0.55)
    step1 = blend_rgb(dark45, cool_slate, 0.32)

    dark22 = (r * 0.78, g * 0.78, b * 0.78)
    step2 = blend_rgb(dark22, cool_slate, 0.14)

    step3 = (max(12, r), max(12, g), max(12, b))
    step4 = blend_rgb(step3, ice_white, 0.28 if not matte else 0.20)
    step5 = blend_rgb(step3, pure_spec, 0.52 if not matte else 0.30)
    return [step1, step2, step3, step4, step5]


def write_templates() -> None:
    TEMPLATES_DIR.mkdir(parents=True, exist_ok=True)
    for name, rows in TEMPLATE_GRIDS.items():
        assert len(rows) == 16, f"Template {name} does not have 16 rows"
        img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
        for y, row in enumerate(rows):
            assert len(row) == 16, f"Template {name} row {y} length != 16"
            for x, ch in enumerate(row):
                img.putpixel((x, y), INDEX_GRAY[ch])
        img.save(TEMPLATES_DIR / f"{name}.png")


def apply_ramp_to_template(template_name: str, ramp: list[tuple[int, int, int]]) -> Image.Image:
    tpl = Image.open(TEMPLATES_DIR / f"{template_name}.png").convert("RGBA")
    out = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y in range(16):
        for x in range(16):
            r, g, b, a = tpl.getpixel((x, y))
            if a > 0:
                step = GRAY_TO_STEP[r]
                cr, cg, cb = ramp[step]
                out.putpixel((x, y), (cr, cg, cb, 255))
    return out


def render_fixed_grid(rows: list[str], palette: dict[str, tuple[int, int, int, int]]) -> Image.Image:
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            img.putpixel((x, y), palette[ch])
    return img


def render_ore_block(bg_matrix: list[list[int]], ore_key: str, ramp5_hex: list[int]) -> Image.Image:
    """
    Renders a 16x16 Native Ore block onto exact Vanilla stone or deepslate background,
    applying a 1px darkened contact shadow below and to the right of every ore inclusion.
    """
    pattern = ORE_INCLUSION_PATTERNS[ore_key]
    ramp = [hex_to_rgb(c) for c in ramp5_hex]
    img = Image.new("RGBA", (16, 16))

    # 1. Base stone / deepslate pixels
    for y in range(16):
        for x in range(16):
            r, g, b = hex_to_rgb(bg_matrix[y][x])
            img.putpixel((x, y), (r, g, b, 255))

    # 2. 1px darkened contact shadow below & right of every ore pixel (never #000000)
    for y in range(16):
        for x in range(16):
            if pattern[y][x] != ".":
                for dx, dy in ((1, 0), (0, 1), (1, 1)):
                    nx, ny = x + dx, y + dy
                    if nx < 16 and ny < 16 and pattern[ny][nx] == ".":
                        br, bg_c, bb = hex_to_rgb(bg_matrix[ny][nx])
                        sr = clamp_channel(br * 0.72, lo=22)
                        sg = clamp_channel(bg_c * 0.72, lo=24)
                        sb = clamp_channel(bb * 0.75, lo=28)
                        img.putpixel((nx, ny), (sr, sg, sb, 255))

    # 3. Ore inclusion pixels
    for y in range(16):
        for x in range(16):
            ch = pattern[y][x]
            if ch == ".":
                continue
            if ch == "C":
                cr, cg, cb = hex_to_rgb(BISMUTH_CYAN)
            elif ch == "G":
                cr, cg, cb = hex_to_rgb(BISMUTH_GOLD)
            else:
                cr, cg, cb = ramp[int(ch) - 1]
            img.putpixel((x, y), (cr, cg, cb, 255))
    return img


def parse_chemical_elements() -> list[dict]:
    src = (REPO_ROOT / "src/main/java/de/mts/syscore/registry/element/ChemicalElement.java").read_text(encoding="utf-8")
    pattern = re.compile(
        r'([A-Z_]+)\("([a-z_]+)",\s*(\d+),\s*"([A-Za-z]+)",\s*(?:ElementCategory\.)?([A-Z_]+),\s*'
        r'(\d+),\s*(?:SmeltingTier\.)?([A-Z_]+),\s*(0x[0-9A-Fa-f]+),\s*(?:HazardFlag\.)?([A-Z_]+),\s*'
        r'EnumSet\.of\(([^)]+)\)(?:,\s*(vanilla[A-Za-z]+Overrides\(\)))?\)',
        re.MULTILINE,
    )
    vanilla_map = {
        "vanillaIronOverrides()": {"RAW", "INGOT", "NUGGET", "STORAGE_BLOCK", "RAW_BLOCK"},
        "vanillaCopperOverrides()": {"RAW", "INGOT", "STORAGE_BLOCK", "RAW_BLOCK"},
        "vanillaGoldOverrides()": {"RAW", "INGOT", "NUGGET", "STORAGE_BLOCK", "RAW_BLOCK"},
        None: set(),
    }
    elements = []
    for m in pattern.finditer(src):
        _, eid, z, sym, cat, temp, tier, hex_str, hazard, forms_raw, vo_fn = m.groups()
        forms = [f.strip().replace("ElementForm.", "") for f in forms_raw.split(",")]
        vo = vanilla_map[vo_fn]
        reg_forms = [f for f in forms if f not in vo]
        elements.append({
            "id": eid,
            "z": int(z),
            "symbol": sym,
            "category": cat,
            "base_hex": int(hex_str, 16),
            "registered_forms": reg_forms,
        })
    assert len(elements) == 51, f"Expected 51 ChemicalElements, parsed {len(elements)}"
    return elements


def format_registry_id(eid: str, form: str) -> str:
    if eid == "carbon":
        if form == "CRYSTAL":
            return "graphite"
        if form == "STORAGE_BLOCK":
            return "graphite_block"
        if form == "DUST":
            return "graphite_dust"
    patterns = {
        "RAW": f"raw_{eid}",
        "INGOT": f"{eid}_ingot",
        "NUGGET": f"{eid}_nugget",
        "DUST": f"{eid}_dust",
        "CRYSTAL": f"{eid}",
        "STORAGE_BLOCK": f"{eid}_block",
        "RAW_BLOCK": f"raw_{eid}_block",
        "PLATE": f"{eid}_plate",
        "FOIL": f"{eid}_foil",
        "ROD": f"{eid}_rod",
        "GEAR": f"{eid}_gear",
        "BOLT": f"{eid}_bolt",
        "SPRING": f"{eid}_spring",
        "WIRE": f"{eid}_wire",
        "SPECIAL_WIRE": f"{eid}_wire",
        "COIL": f"{eid}_coil",
        "MESH": f"{eid}_mesh",
        "BOULE": f"{eid}_boule",
        "WAFER": f"{eid}_wafer",
        "ELECTRODE": f"{eid}_electrode",
        "CATALYST": f"{eid}_catalyst_mesh",
        "PELLET": f"{eid}_pellet",
        "FIBER": f"{eid}_fiber",
        "AMPOULE": f"{eid}_ampoule",
        "MOLTEN": f"molten_{eid}",
        "LIQUID_RT": f"liquid_{eid}",
        "CRYO_LIQUID": f"liquid_{eid}",
        "GAS": f"{eid}_gas",
    }
    return patterns[form]


def generate_all() -> None:
    write_templates()
    GEN_ITEM_DIR.mkdir(parents=True, exist_ok=True)
    GEN_BLOCK_DIR.mkdir(parents=True, exist_ok=True)

    # 1. Empty Ampoule container sprite
    empty_ampoule = render_fixed_grid(AMPOULE_SHELL_GRID, SHELL_PALETTE)
    empty_ampoule.save(GEN_ITEM_DIR / "empty_ampoule.png")

    # 2. All 12 Native Elemental Ore Block Textures (5 Stone + 7 Deepslate)
    native_ores = [
        ("silver",   True,  True,  CALIBRATED_RAMPS["silver"]),
        ("bismuth",  True,  True,  CALIBRATED_RAMPS["bismuth"]),
        ("antimony", True,  True,  CALIBRATED_RAMPS["antimony"]),
        ("platinum", False, True,  CALIBRATED_RAMPS["platinum"]),
        ("osmium",   False, True,  CALIBRATED_RAMPS["osmium"]),
        ("graphite", True,  True,  CALIBRATED_RAMPS["carbon"]),
        ("sulfur",   True,  True,  CALIBRATED_RAMPS["sulfur"]),
    ]
    ore_count = 0
    for ore_id, has_stone, has_deep, ramp_hex in native_ores:
        if has_stone:
            render_ore_block(STONE_BG, ore_id, ramp_hex).save(GEN_BLOCK_DIR / f"{ore_id}_ore.png")
            ore_count += 1
        if has_deep:
            render_ore_block(DEEPSLATE_BG, ore_id, ramp_hex).save(GEN_BLOCK_DIR / f"deepslate_{ore_id}_ore.png")
            ore_count += 1

    # 3. All 51 ChemicalElements: Items, Storage/Raw Blocks, Ampoules, and Fluid/Cryo Buckets
    elements = parse_chemical_elements()
    ampoule_shell = render_fixed_grid(AMPOULE_SHELL_GRID, SHELL_PALETTE)
    bucket_base = render_fixed_grid(BUCKET_BASE_GRID, SHELL_PALETTE)
    cryo_bucket_base = render_fixed_grid(CRYO_BUCKET_BASE_GRID, SHELL_PALETTE)

    # Save bucket_fill as template too for clean reuse
    bucket_fill_img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(BUCKET_FILL_GRID):
        for x, ch in enumerate(row):
            bucket_fill_img.putpixel((x, y), INDEX_GRAY[ch])
    bucket_fill_img.save(TEMPLATES_DIR / "bucket_fill.png")

    item_count = 1  # empty_ampoule
    block_count = ore_count

    form_to_template = {
        "INGOT": "ingot",
        "NUGGET": "nugget",
        "DUST": "dust",
        "RAW": "raw",
        "PLATE": "plate",
        "FOIL": "foil",
        "ROD": "rod",
        "GEAR": "gear",
        "BOLT": "bolt",
        "SPRING": "spring",
        "WIRE": "wire",
        "SPECIAL_WIRE": "wire",
        "COIL": "coil",
        "MESH": "mesh",
        "BOULE": "boule",
        "WAFER": "wafer",
        "ELECTRODE": "electrode",
        "CATALYST": "catalyst",
        "PELLET": "pellet",
        "FIBER": "fiber",
    }

    for el in elements:
        eid = el["id"]
        bhex = el["base_hex"]
        is_nonmetal = el["category"] == "NONMETAL"
        metal_ramp = compute_jappa_ramp(eid, bhex, matte=is_nonmetal)
        matte_ramp = compute_jappa_ramp(eid, bhex, matte=True)

        for form in el["registered_forms"]:
            reg_id = format_registry_id(eid, form)

            if form == "STORAGE_BLOCK":
                tpl = "graphite_block" if eid == "carbon" else ("sulfur_block" if eid == "sulfur" else "storage_block")
                img = apply_ramp_to_template(tpl, metal_ramp)
                img.save(GEN_BLOCK_DIR / f"{reg_id}.png")
                block_count += 1

            elif form == "RAW_BLOCK":
                img = apply_ramp_to_template("raw_block", matte_ramp)
                if eid == "bismuth":
                    img.putpixel((4, 5), (*hex_to_rgb(BISMUTH_CYAN), 255))
                    img.putpixel((11, 9), (*hex_to_rgb(BISMUTH_GOLD), 255))
                img.save(GEN_BLOCK_DIR / f"{reg_id}.png")
                block_count += 1

            elif form == "CRYSTAL":
                tpl = "crystal_graphite" if eid == "carbon" else ("crystal_sulfur" if eid == "sulfur" else "crystal_iodine")
                img = apply_ramp_to_template(tpl, metal_ramp)
                img.save(GEN_ITEM_DIR / f"{reg_id}.png")
                item_count += 1

            elif form == "RAW" and eid == "bismuth":
                img = apply_ramp_to_template("raw_bismuth", metal_ramp)
                # Characteristic Bismuth hopper-crystal iridescent Cyan & Gold glint pixels
                img.putpixel((6, 4), (*hex_to_rgb(BISMUTH_CYAN), 255))
                img.putpixel((10, 7), (*hex_to_rgb(BISMUTH_GOLD), 255))
                img.putpixel((4, 8), (*hex_to_rgb(BISMUTH_CYAN), 255))
                img.save(GEN_ITEM_DIR / f"{reg_id}.png")
                item_count += 1

            elif form == "AMPOULE":
                fill = apply_ramp_to_template("ampoule", metal_ramp)
                comp = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
                comp.alpha_composite(fill)
                comp.alpha_composite(ampoule_shell)
                comp.save(GEN_ITEM_DIR / f"{reg_id}.png")
                item_count += 1

            elif form in ("MOLTEN", "LIQUID_RT"):
                fill = apply_ramp_to_template("bucket_fill", compute_jappa_ramp(eid, bhex, matte=False))
                comp = bucket_base.copy()
                comp.alpha_composite(fill)
                comp.save(GEN_ITEM_DIR / f"{reg_id}_bucket.png")
                item_count += 1

            elif form == "CRYO_LIQUID":
                fill = apply_ramp_to_template("bucket_fill", compute_jappa_ramp(eid, bhex, matte=False))
                comp = cryo_bucket_base.copy()
                comp.alpha_composite(fill)
                comp.save(GEN_ITEM_DIR / f"{reg_id}_bucket.png")
                item_count += 1

            elif form == "GAS":
                # Gas fluids use reusable DataComponent GasCanisterItem (no separate bucket texture)
                continue

            else:
                tpl = form_to_template[form]
                ramp = matte_ramp if form in ("DUST", "RAW", "PELLET") else metal_ramp
                img = apply_ramp_to_template(tpl, ramp)
                img.save(GEN_ITEM_DIR / f"{reg_id}.png")
                item_count += 1

    print(f"Generated {len(TEMPLATE_GRIDS) + 1} master templates, {block_count} block PNGs, and {item_count} item PNGs.")


if __name__ == "__main__":
    generate_all()
