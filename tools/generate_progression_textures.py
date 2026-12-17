#!/usr/bin/env python3
"""
16x16 JAPPA & Industrial-Slate Pixel-Art Asset Generator for SysCore Hardcore Progression:
- Rubber Tree blocks (logs, resin logs dry/wet, stripped logs, planks, leaves, sapling) + treetap
- 13 Tier-0 Hand Tools (iron & steel hammers, wire cutters, files, mortars, steel wrench, screwdrivers, hand saws)
- 7 Industrial Alloys (bronze, brass, steel, soldering_alloy, cupronickel, osmiridium, red_alloy — all forms & molten buckets)
- 4 Polymer Fluid Buckets + 28 Polymer / Insulated Cable / Crushed Vanilla Dust / Process Compound items
- 84 MechanicalPartRegistry items (screws, small gears, reinforced plates, ball bearing, cable harness,
  4 multi-gear gearboxes, 24 tiered sub-components, 22 boards/electronics/circuits, and 12 chassis/process cores)

Strict CI guarantees (AGENTS.md / .agents/rules/design-system.md):
- Exact 16x16 RGBA, alpha strictly 0 or 255 (zero anti-aliasing)
- Zero #000000 pixels (cool-shifted JAPPA outlines & shadows)
- Top-left light source
"""

from pathlib import Path
from PIL import Image

import generate_element_textures as base_gen


# Rich Industrial-Slate + JAPPA Material Palette (zero #000000!)
PAL = {
    ".": (0, 0, 0, 0),
    # 5-Step Steel (AGENTS.md §3.D)
    "1": (0x27, 0x30, 0x3E, 255),
    "2": (0x41, 0x4E, 0x61, 255),
    "3": (0x65, 0x76, 0x8F, 255),
    "4": (0x93, 0xA6, 0xC0, 255),
    "5": (0xCB, 0xD9, 0xEB, 255),
    # Industrial Slate UI & Housing Neutrals (§3.A)
    "d": (0x19, 0x1F, 0x28, 255),
    "s": (0x26, 0x2E, 0x3B, 255),
    "p": (0x33, 0x3D, 0x4D, 255),
    "e": (0x41, 0x4D, 0x61, 255),
    "h": (0x5B, 0x6B, 0x85, 255),
    "i": (0xA9, 0xB7, 0xCC, 255),
    "w": (0xF0, 0xF5, 0xFA, 255),
    # Signal-Blau Accents (§3.B)
    "b": (0x23, 0x4B, 0x82, 255),
    "B": (0x3B, 0x8D, 0xF8, 255),
    "q": (0x79, 0xBA, 0xFF, 255),
    # Semantic / Ceramic / Solder / Red-Alloy
    "g": (0x36, 0xB3, 0x4E, 255),
    "G": (0x6C, 0xE6, 0x81, 255),
    "a": (0xE0, 0xA8, 0x2E, 255),
    "A": (0xF7, 0xD7, 0x74, 255),
    "r": (0xB8, 0x2E, 0x2E, 255),
    "R": (0xE5, 0x53, 0x4B, 255),
    "m": (0x6B, 0x1B, 0x1E, 255),
    # Walnut / Rubberwood Bark & Sapwood
    "k": (0x2E, 0x20, 0x16, 255),
    "n": (0x4A, 0x35, 0x25, 255),
    "o": (0x6E, 0x50, 0x38, 255),
    "u": (0x9C, 0x76, 0x52, 255),
    "v": (0xC9, 0xA4, 0x77, 255),
    "x": (0xE3, 0xC8, 0x9D, 255),
    # Latex / Porcelain Cream
    "l": (0xC4, 0xBF, 0xB2, 255),
    "L": (0xED, 0xEB, 0xE4, 255),
    # Copper & Brass
    "c": (0x4A, 0x26, 0x1B, 255),
    "C": (0xC8, 0x6D, 0x4B, 255),
    "K": (0xEB, 0x9A, 0x75, 255),
    "y": (0x78, 0x59, 0x1E, 255),
    "Y": (0xD4, 0xB4, 0x4C, 255),
    "Z": (0xF5, 0xDE, 0x84, 255),
    # Tropical Foliage Greens & Ender Teal & Obsidian Violet
    "f": (0x1E, 0x3B, 0x1C, 255),
    "F": (0x34, 0x66, 0x2C, 255),
    "t": (0x4F, 0x8F, 0x3C, 255),
    "T": (0x76, 0xB8, 0x56, 255),
    "E": (0x1D, 0x6E, 0x68, 255),
    "Q": (0x45, 0xC4, 0xB0, 255),
    "O": (0x2B, 0x1E, 0x3D, 255),
    "V": (0x4C, 0x35, 0x6B, 255),
}


def grid_img(rows: list[str], extra_pal: dict | None = None) -> Image.Image:
    assert len(rows) == 16, f"Expected 16 rows, got {len(rows)}"
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    cmap = PAL if extra_pal is None else {**PAL, **extra_pal}
    for y, row in enumerate(rows):
        assert len(row) == 16, f"Row {y} len {len(row)} != 16: {row}"
        for x, ch in enumerate(row):
            rgba = cmap[ch]
            if rgba[3] > 0:
                assert rgba[:3] != (0, 0, 0), f"Forbidden #000000 at ({x},{y})"
            img.putpixel((x, y), rgba)
    return img


def ramp_pal(base_hex: int, matte: bool = False, prefix: str = "M") -> dict[str, tuple[int, int, int, int]]:
    ramp = base_gen.compute_jappa_ramp("part", base_hex, matte=matte)
    return {f"{prefix}{i + 1}": (*ramp[i], 255) for i in range(5)}


def render_ramped_grid(rows: list[str], mapping: dict[str, tuple[int, int, int, int]]) -> Image.Image:
    return grid_img(rows, mapping)


MAT_HEX = {
    "iron": 0xB8BDC4,
    "copper": 0xC86D4B,
    "tin": 0xA7B5BF,
    "silver": 0xB0BED1,
    "gold": 0xE8C148,
    "lead": 0x4E5569,
    "zinc": 0x9BB0B0,
    "bronze": 0xC78B46,
    "brass": 0xD4B44C,
    "steel": 0x65768F,
    "obsidian_steel": 0x3A2E54,
    "aluminum": 0xBCC7D4,
    "cobalt": 0x3F62A8,
    "titanium": 0x8E95A8,
    "tungsten": 0x3D4552,
    "niobium": 0x6F7A99,
    "osmiridium": 0x4E74BA,
    "soldering_alloy": 0x9CAAB5,
    "cupronickel": 0xC99D85,
    "red_alloy": 0xB82E2E,
}


def generate_rubber_tree_assets(block_dir: Path, item_dir: Path) -> tuple[int, int]:
    # 1. rubber_log.png — Dark tropical Hevea bark with vertical lenticels
    rubber_log = grid_img([
        "knoknoknnoknoknk",
        "noonooonoonooonk",
        "knoknnoknoknnokk",
        "noonknonoonknonk",
        "kooonoonkooonook",
        "nonoknnknonoknnk",
        "knonoonoknonoonk",
        "noooknoknoooknok",
        "knoknoonknoknook",
        "noonknnonoooknnk",
        "kooonookkooonook",
        "nonoknonnonoknok",
        "knonoonkknonoonk",
        "noooknnknoooknnk",
        "knoknoonknoknook",
        "knnoknokknnoknok",
    ])
    rubber_log.save(block_dir / "rubber_log.png")

    # 2. rubber_log_top.png — Bark ring + warm pale sapwood growth rings
    grid_img([
        "kknnnnnnnnnnnnkk",
        "knouuuuuuuuuuonk",
        "nouxxxxxxxxxxuon",
        "nuxvvvvvvvvvvxun",
        "nuxvxxxxxxxxvxun",
        "nuxvxuuuuuuvxvun",
        "nuxvxuvvvvuxvxun",
        "nuxvxuvonvuxvxun",
        "nuxvxuvnovuxvxun",
        "nuxvxuvvvvuxvxun",
        "nuxvxuuuuuuvxvun",
        "nuxvxxxxxxxxvxun",
        "nuxvvvvvvvvvvxun",
        "nouxxxxxxxxxxuon",
        "knouuuuuuuuuuonk",
        "kknnnnnnnnnnnnkk",
    ]).save(block_dir / "rubber_log_top.png")

    # 3. stripped_rubber_log.png & top
    grid_img([
        "uvxvxvuvuvxvxvuv",
        "vxvxvuvuvxvxvuvu",
        "uvxvuvxvvxvxuvxv",
        "vxvuvxvxvxvuvxvu",
        "uvuvxvxvuvuvxvxv",
        "vuvxvxvuuvxvxvuv",
        "uxvxvuvxvxvxuvxv",
        "vxvxuvxvvxvxvxvu",
        "uvxvxvuvuvxvxvuv",
        "vxvxvuvuvxvxvuvu",
        "uvxvuvxvvxvxuvxv",
        "vxvuvxvxvxvuvxvu",
        "uvuvxvxvuvuvxvxv",
        "vuvxvxvuuvxvxvuv",
        "uxvxvuvxvxvxuvxv",
        "vxvxuvxvvxvxvxvu",
    ]).save(block_dir / "stripped_rubber_log.png")

    grid_img([
        "uuvvvvvvvvvvvvuu",
        "uvxxxxxxxxxxxxvu",
        "vxvvvvvvvvvvvvxv",
        "vxvxxxxxxxxxxvxv",
        "vxvxuuuuuuuuxvxv",
        "vxvxuvvvvvvuxvxv",
        "vxvxuvxxxxvuxvxv",
        "vxvxuvxuuxvuxvxv",
        "vxvxuvxuuxvuxvxv",
        "vxvxuvxxxxvuxvxv",
        "vxvxuvvvvvvuxvxv",
        "vxvxuuuuuuuuxvxv",
        "vxvxxxxxxxxxxvxv",
        "vxvvvvvvvvvvvvxv",
        "uvxxxxxxxxxxxxvu",
        "uuvvvvvvvvvvvvuu",
    ]).save(block_dir / "stripped_rubber_log_top.png")

    # 4. rubber_resin_log_dry.png — Bark with carved V-chevron tapping groove
    grid_img([
        "knoknoknnoknoknk",
        "noonooonoonooonk",
        "knoknnoknoknnokk",
        "noonknoooonknonk",
        "koouvknooonkvook",
        "nonkuvknoonkvunk",
        "knonkuvknnkvunnk",
        "noookkuvkkvuknok",
        "knoknokuuvuknook",
        "noonknnkvukooknk",
        "kooonookkukonook",
        "nonoknonkknoknok",
        "knonoonkknonoonk",
        "noooknnknoooknnk",
        "knoknoonknoknook",
        "knnoknokknnoknok",
    ]).save(block_dir / "rubber_resin_log_dry.png")

    # 5. rubber_resin_log_wet.png — Carved V-chevron overflowing with milky-amber latex!
    grid_img([
        "knoknoknnoknoknk",
        "noonooonoonooonk",
        "knoknnoknoknnokk",
        "noonknoooonknonk",
        "kooLLknooonkLook",
        "nonkLLknoonkLLnk",
        "knonkLLknnkLLnnk",
        "noookkLLkkLLknok",
        "knoknokLLLLknook",
        "noonknnkLLkooknk",
        "kooonookLAkonook",
        "nonoknonLAnoknok",
        "knonoonkLLonoonk",
        "noooknnkklooknnk",
        "knoknoonknoknook",
        "knnoknokknnoknok",
    ]).save(block_dir / "rubber_resin_log_wet.png")

    # 6. rubber_planks.png — 4 horizontal pale-honey rubberwood planks
    grid_img([
        "xxxxxxxxxxxxxxxx",
        "xvxvxvvxvxvxvvxo",
        "vvvvvvuvvvvvvuvn",
        "ooooooooooooooook"[:16],
        "vxvxvxxvxvxvxvxu",
        "vvvvuvvvvvvvvuvx",
        "uuuuouuuuuuuuovo",
        "oooooooooooooook",
        "xxvxvxvvxvxvxxvo",
        "vvuvvvvuvvvvvvvn",
        "uuouuuuouuuuuuun",
        "oooooooooooooook",
        "vxvxxvxvxvxxvxvu",
        "vvvuvvvvvvuvvvvx",
        "uuuouuuuuuouuuvo",
        "oooooooooooooook",
    ]).save(block_dir / "rubber_planks.png")

    # 7. rubber_leaves.png — Crisp JAPPA tropical green foliage (opaque + clean cutouts)
    grid_img([
        ".fFtTf.fFtTFf.f.",
        "fTttTFfFTttTFfTf",
        "FtTTtFfFttTtFfTF",
        "tFttFF.fFTtFFftF",
        "TfFFf.fTfFFfFttT",
        "fFtTFfTTtFfFTttF",
        ".fTttFTtTFfTttFf",
        "fFTtTFttFfFTtTF.",
        "TtTtFfFFf.fFFfFf",
        "tTttFfFtTFf.fFTt",
        "FTtFFfTttTFfFTtt",
        "fFFf.FtTTtFfTttF",
        ".fFtFfFttFFfFTtF",
        "fFTttFfFFf.fFFff",
        "FtTttTFfFtTFfTf.",
        ".fFFtFF.fFFf.f..",
    ]).save(block_dir / "rubber_leaves.png")

    # 8. rubber_sapling.png (both block cross & item icon)
    sapling = grid_img([
        "................",
        "......fTTf......",
        "....ffTTTTff....",
        "...fTTTttTTTF...",
        "..fTTtFFFFtTTF..",
        "..fTFf.ff.fFTf..",
        "...ff..tT..ff...",
        "....fTTttTTf....",
        "...fTTtFFtTTF...",
        "....ff.no.ff....",
        ".......no.......",
        ".......no.......",
        "......kno.......",
        "......knok......",
        ".....knoook.....",
        "................",
    ])
    sapling.save(block_dir / "rubber_sapling.png")
    sapling.save(item_dir / "rubber_sapling.png")

    # 9. treetap.png — Wooden tap handle + forged iron gouge spout
    grid_img([
        "................",
        "...........11...",
        "..........1541..",
        ".........14531..",
        "........14431...",
        ".......14321....",
        ".....kk1321.....",
        "....kvuok1......",
        "...kvxvuok......",
        "..knoovvuok.....",
        "..knnkovvuok....",
        "...kk.kovuok....",
        ".......koook....",
        "........kkk.....",
        "................",
        "................",
    ]).save(item_dir / "treetap.png")

    return 9, 2


def generate_t0_hand_tools(item_dir: Path) -> int:
    # 6 tool shapes rendered in iron (bright steel + walnut grip) and steel (dark slate-steel + Signal-Blau collar)
    tool_templates = {
        "forge_hammer": [
            "......11111.....",
            ".....15544311...",
            "....1544433321..",
            "....14333gG3221.",
            ".....122gGG3321.",
            ".......kno13321.",
            "......kvunk121..",
            ".....kvunok.....",
            "....kvunok......",
            "...kvunok.......",
            "..kvunok........",
            ".kvunok.........",
            "kvunok..........",
            "kunok...........",
            ".kkk............",
            "................",
        ],
        "wire_cutter": [
            ".......11..11...",
            "......15411451..",
            ".....154311441..",
            ".....143211331..",
            "......132gG321..",
            "......12gGG21...",
            ".....bb11221bb..",
            "....bqqb1..1Bqb.",
            "...bBBb......bBb",
            "..bBBb.......bBb",
            ".bBBb........bBb",
            ".bBb.........bb.",
            ".bb.............",
            "................",
            "................",
            "................",
        ],
        "metal_file": [
            ".............11.",
            "............1541",
            "...........14341",
            "..........153421",
            ".........143431.",
            "........153431..",
            ".......143431...",
            "......153431....",
            ".....143321.....",
            "....kgG211......",
            "...kvgGok.......",
            "..kvxuok........",
            ".kvxvuok........",
            "kvxvuok.........",
            "kuuuok..........",
            ".kkkk...........",
        ],
        "mortar": [
            "................",
            "..........kk....",
            ".........kvuk...",
            "........kvxuk...",
            "...111..kvuk11..",
            "..155411kuk1451.",
            ".154332211223431",
            ".144444444443321",
            ".143333333332221",
            "..1433333332221.",
            "..133333332221..",
            "...1233332221...",
            "....14443321....",
            "...1454433221...",
            "...1111111111...",
            "................",
        ],
        "screwdriver": [
            ".............11.",
            "............1541",
            "...........15421",
            "..........14321.",
            ".........14321..",
            "........14321...",
            ".......14321....",
            "......dgG21.....",
            ".....dqqBBd.....",
            "....dqBBBBpd....",
            "...dqBBBpppsd...",
            "..dBBBBppssd....",
            "..dBBpppssd.....",
            "...dppsssd......",
            "....ddddd.......",
            "................",
        ],
        "hand_saw": [
            "............11..",
            "...........1541.",
            "..........154421",
            ".........1544351",
            "........1544321.",
            ".......1544351..",
            "......1544321...",
            ".....1544351....",
            "...kk144321.....",
            "..kvuk4351......",
            ".kvkku421.......",
            "kvk.kuo1........",
            "kvk.kuok........",
            "kvuuuo1.........",
            ".kkkkk..........",
            "................",
        ],
    }

    count = 0
    for kind, rows in tool_templates.items():
        for tier in ("iron", "steel"):
            m_ramp = ramp_pal(0xDCE4EE if tier == "iron" else 0x56667D, matte=False, prefix="H")
            extra = {
                "1": m_ramp["H1"],
                "2": m_ramp["H2"],
                "3": m_ramp["H3"],
                "4": m_ramp["H4"],
                "5": m_ramp["H5"],
                "g": (0x41, 0x4E, 0x61, 255) if tier == "iron" else (0x23, 0x4B, 0x82, 255),
                "G": (0x93, 0xA6, 0xC0, 255) if tier == "iron" else (0x3B, 0x8D, 0xF8, 255),
            }
            if tier == "steel":
                # Dark Industrial-Slate handle for steel tools
                extra.update({
                    "k": PAL["d"],
                    "n": PAL["s"],
                    "o": PAL["p"],
                    "u": PAL["e"],
                    "v": PAL["h"],
                    "x": PAL["i"],
                })
            grid_img(rows, extra).save(item_dir / f"{tier}_{kind}.png")
            count += 1

    # 13th tool: steel_wrench.png (hardened dark-steel variant of wrench.png with amber/blue industrial collar)
    grid_img([
        "..dddd..........",
        ".d4554d..dd.....",
        "d454dd..d45d....",
        "d54d...d454d....",
        "d44d..d4542d....",
        ".d44dd45432d....",
        "..d4555432d.....",
        "....d45432d.....",
        ".....d443aAd....",
        "......d4qB32d...",
        ".......dqBB32d..",
        "........dBBb42d.",
        ".........db4542d",
        "..........d4342d",
        "...........d322d",
        "............ddd.",
    ]).save(item_dir / "steel_wrench.png")
    return count + 1


def generate_alloys(block_dir: Path, item_dir: Path) -> tuple[int, int]:
    alloys = [
        ("bronze",          0xC78B46, ["DUST", "INGOT", "NUGGET", "PLATE", "ROD", "GEAR", "BOLT", "STORAGE_BLOCK", "MOLTEN"]),
        ("brass",           0xD4B44C, ["DUST", "INGOT", "NUGGET", "PLATE", "ROD", "GEAR", "BOLT", "WIRE", "STORAGE_BLOCK", "MOLTEN"]),
        ("steel",           0x65768F, ["DUST", "INGOT", "NUGGET", "PLATE", "ROD", "GEAR", "BOLT", "SPRING", "STORAGE_BLOCK", "MOLTEN"]),
        ("soldering_alloy", 0x9CAAB5, ["DUST", "INGOT", "NUGGET", "WIRE", "MOLTEN"]),
        ("cupronickel",     0xC99D85, ["DUST", "INGOT", "NUGGET", "PLATE", "WIRE", "COIL", "MOLTEN"]),
        ("osmiridium",      0x4E74BA, ["DUST", "INGOT", "NUGGET", "PLATE", "ROD", "GEAR", "BOLT", "STORAGE_BLOCK", "MOLTEN"]),
        ("red_alloy",       0xB82E2E, ["DUST", "INGOT", "NUGGET", "PLATE", "FOIL", "WIRE", "MOLTEN"]),
    ]
    bucket_base = base_gen.render_fixed_grid(base_gen.BUCKET_BASE_GRID, base_gen.SHELL_PALETTE)
    form_tpl = {
        "DUST": "dust",
        "INGOT": "ingot",
        "NUGGET": "nugget",
        "PLATE": "plate",
        "FOIL": "foil",
        "ROD": "rod",
        "GEAR": "gear",
        "BOLT": "bolt",
        "SPRING": "spring",
        "WIRE": "wire",
        "COIL": "coil",
    }
    b_cnt = 0
    i_cnt = 0
    for aid, bhex, forms in alloys:
        metal_ramp = base_gen.compute_jappa_ramp(aid, bhex, matte=False)
        matte_ramp = base_gen.compute_jappa_ramp(aid, bhex, matte=True)
        for form in forms:
            if form == "STORAGE_BLOCK":
                base_gen.apply_ramp_to_template("storage_block", metal_ramp).save(block_dir / f"{aid}_block.png")
                b_cnt += 1
            elif form == "MOLTEN":
                fill = base_gen.apply_ramp_to_template("bucket_fill", metal_ramp)
                comp = bucket_base.copy()
                comp.alpha_composite(fill)
                comp.save(item_dir / f"molten_{aid}_bucket.png")
                i_cnt += 1
            else:
                ramp = matte_ramp if form == "DUST" else metal_ramp
                base_gen.apply_ramp_to_template(form_tpl[form], ramp).save(item_dir / f"{aid}_{form.lower()}.png")
                i_cnt += 1
    return b_cnt, i_cnt


def generate_polymers_and_compounds(item_dir: Path) -> int:
    bucket_base = base_gen.render_fixed_grid(base_gen.BUCKET_BASE_GRID, base_gen.SHELL_PALETTE)
    polymer_fluids = [
        ("raw_latex",                0xEDEBE4),
        ("molten_vulcanized_rubber", 0x2F3540),
        ("molten_silicone_rubber",   0xCFD6DE),
        ("molten_ptfe",              0xE6EDF2),
    ]
    cnt = 0
    for fid, bhex in polymer_fluids:
        fill = base_gen.apply_ramp_to_template("bucket_fill", base_gen.compute_jappa_ramp(fid, bhex, matte=False))
        comp = bucket_base.copy()
        comp.alpha_composite(fill)
        comp.save(item_dir / f"{fid}_bucket.png")
        cnt += 1

    # Polymer solid items
    # rubber_droplet — sticky amber-cream resin teardrop
    grid_img([
        "................",
        ".......kk.......",
        "......kLAk......",
        ".....kLAAyk.....",
        "....kLLAAAyk....",
        "....kLAAAAyk....",
        "...kLLAAAAyyk...",
        "...kLAAAAAyyk...",
        "...kAAAAAAyyk...",
        "...kyAAAAyyyk...",
        "....kyyyyyyk....",
        ".....kkkkkk.....",
        "................",
        "................",
        "................",
        "................",
    ]).save(item_dir / "rubber_droplet.png")
    cnt += 1

    ramped_templates = [
        ("wood_pulp",               0xC9A477, "dust",  True),
        ("raw_rubber_dust",         0xDEC487, "dust",  True),
        ("unvulcanized_rubber_mix", 0xC9A842, "dust",  True),
        ("rubber_bar",              0x2E3540, "ingot", True),
        ("rubber_sheet",            0x303846, "plate", True),
        ("silicone_sheet",          0xCFD8E3, "plate", False),
        ("ptfe_sheet",              0xEAF0F6, "plate", False),
        ("lapis_dust",              0x2A52BE, "dust",  True),
        ("quartz_dust",             0xEAE5DC, "dust",  False),
        ("ender_dust",              0x1F6E66, "dust",  False),
        ("obsidian_dust",           0x34254A, "dust",  True),
        ("raw_refractory_mix",      0xB89882, "dust",  True),
        ("refractory_brick",        0xC77B58, "ingot", True),
    ]
    for iid, bhex, tpl, matte in ramped_templates:
        base_gen.apply_ramp_to_template(tpl, base_gen.compute_jappa_ramp(iid, bhex, matte=matte)).save(item_dir / f"{iid}.png")
        cnt += 1

    # Polymer O-rings (rubber_ring, silicone_ring, ptfe_ring)
    ring_grid = [
        "................",
        "................",
        ".....111111.....",
        "...1145544311...",
        "..145411113321..",
        ".14511....11321.",
        ".1431......1321.",
        ".1421......1221.",
        ".1321......1221.",
        ".13211....11221.",
        "..123211112221..",
        "...1123322211...",
        ".....111111.....",
        "................",
        "................",
        "................",
    ]
    for rid, bhex in [("rubber_ring", 0x2F3744), ("silicone_ring", 0xCFD8E3), ("ptfe_ring", 0xEDF2F7)]:
        rp = ramp_pal(bhex, matte=(rid == "rubber_ring"), prefix="R")
        grid_img(ring_grid, {str(i): rp[f"R{i}"] for i in range(1, 6)}).save(item_dir / f"{rid}.png")
        cnt += 1

    # rubber_hose — Ribbed dark rubber pressure hose with brass couplings
    grid_img([
        "................",
        ".........yyyy...",
        "........yZLLZy..",
        ".....dddyYYYYy..",
        "...ddhppddyyy...",
        "..dhpssspd......",
        ".dhpsddsspd.....",
        ".dhpd..dspd.....",
        ".dspd..dhpd.....",
        ".dssddpphpd.....",
        "..dpppsspd......",
        "...yyyddddd.....",
        "..yZLLZy........",
        "..yYYYYy........",
        "...yyyy.........",
        "................",
    ]).save(item_dir / "rubber_hose.png")
    cnt += 1

    # 6 Insulated Cables — Dark polymer jacket with bright exposed metal wire tips!
    cable_specs = [
        ("insulated_copper_cable",   0x262E3B, 0xC86D4B),
        ("insulated_tin_cable",      0x262E3B, 0xA7B5BF),
        ("insulated_silver_cable",   0x233044, 0xDCE6F2),
        ("insulated_gold_cable",     0x2E2A22, 0xE8C148),
        ("insulated_aluminum_cable", 0x8E9AA8, 0xDCE4EE),
        ("insulated_niobium_cable",  0xC5D2DF, 0x5C78B8),
    ]
    cable_rows = [
        "................",
        "............11..",
        "...........1M51.",
        ".........ddM4M31",
        "........dJ4J311.",
        ".......dJ4J3J2d.",
        "......dJ4J3J2d..",
        ".....dJ4J3J2d...",
        "....dJ4J3J2d....",
        "...dJ4J3J2d.....",
        "..dJ4J3J2d......",
        "..11J3J2d.......",
        ".1M5M3dd........",
        ".1M431..........",
        "..111...........",
        "................",
    ]
    # Note: replace 2-char tokens via single-char keys
    cable_single = [
        "................",
        "............11..",
        "...........1541.",
        ".........dd4321.",
        "........dIHG11..",
        ".......dIHGFd...",
        "......dIHGFd....",
        ".....dIHGFd.....",
        "....dIHGFd......",
        "...dIHGFd.......",
        "..dIHGFd........",
        "..11HGFd........",
        ".1543dd.........",
        ".14321..........",
        "..111...........",
        "................",
    ]
    for cid, jacket_hex, core_hex in cable_specs:
        cr = ramp_pal(core_hex, matte=False, prefix="C")
        jr = ramp_pal(jacket_hex, matte=True, prefix="J")
        grid_img(cable_single, {
            "1": cr["C1"], "2": cr["C2"], "3": cr["C3"], "4": cr["C4"], "5": cr["C5"],
            "d": jr["J1"], "F": jr["J2"], "G": jr["J3"], "H": jr["J4"], "I": jr["J5"],
        }).save(item_dir / f"{cid}.png")
        cnt += 1

    # Process compounds: industrial_grease, dielectric_compound, glowstone_solder_paste, ender_sync_core
    grid_img([
        "................",
        "....11111111....",
        "...1544444321...",
        "...1dddddddd1...",
        "..14pZZZZZZp21..",
        "..14pZAAAAYp21..",
        "..13pZAAaaYp21..",
        "..13pYaaaaYp21..",
        "..13pppppppp21..",
        "..13p443322p21..",
        "..12ssssssss21..",
        "...1222222221...",
        "....11111111....",
        "................",
        "................",
        "................",
    ]).save(item_dir / "industrial_grease.png")

    grid_img([
        "................",
        ".....111111.....",
        "....14544321....",
        "...14bBBBBb21...",
        "..14bBqqqqBb21..",
        "..14BqqwwqqB21..",
        "..13BqwLLwqB21..",
        "..13BqLLLLqB21..",
        "..13bBqqqqBb21..",
        "..12bbBBBBbb21..",
        "...12bbbbbb21...",
        "....11222211....",
        "......1111......",
        "................",
        "................",
        "................",
    ]).save(item_dir / "dielectric_compound.png")

    grid_img([
        "...........11...",
        "..........1541..",
        ".........14321..",
        ".......114321...",
        "......154AA21...",
        ".....144ZAAa1...",
        "....143ZAAAa1...",
        "...143ZAAAa1....",
        "..1433AAAa1.....",
        "..1322aa11......",
        ".1421111........",
        "14Z1............",
        "1ZA1............",
        ".11.............",
        "................",
        "................",
    ]).save(item_dir / "glowstone_solder_paste.png")

    grid_img([
        "................",
        "....dd1111dd....",
        "...d45pZZp43d...",
        "..d4pEEEEEEp3d..",
        ".d4pEQQwwQQEp2d.",
        ".d1ZEQwwwwQEZ1d.",
        ".d1ZEQwQQwQEZ1d.",
        ".d1pEQQEEQQEp1d.",
        ".d2pEEEEEEEEp2d.",
        "..d3pZEEEEZp2d..",
        "...d23pZZp32d...",
        "....dd1111dd....",
        "................",
        "................",
        "................",
        "................",
    ]).save(item_dir / "ender_sync_core.png")
    cnt += 4
    return cnt


def generate_mechanical_parts(item_dir: Path) -> int:
    cnt = 0

    # 1. Screws (7) — Slotted hex/pan head + crisp helical screw threads
    screw_rows = [
        "................",
        ".........1111...",
        "........155441..",
        ".......15111431.",
        ".......14454321.",
        "........114321..",
        ".......154321...",
        "......143421....",
        ".....154321.....",
        "....143421......",
        "...154321.......",
        "...14321........",
        "..14311.........",
        "..111...........",
        "................",
        "................",
    ]
    for mat in ["iron", "bronze", "brass", "steel", "aluminum", "titanium", "tungsten"]:
        rp = ramp_pal(MAT_HEX[mat], prefix="S")
        grid_img(screw_rows, {str(i): rp[f"S{i}"] for i in range(1, 6)}).save(item_dir / f"{mat}_screw.png")
        cnt += 1

    # 2. Small Gears (6) — Compact 4-tooth precision pinion gear
    small_gear_rows = [
        "................",
        "................",
        "................",
        "......1111......",
        "......1541......",
        "....11454311....",
        "...1554113321...",
        "...1541..1321...",
        "...1431..1221...",
        "...1332112221...",
        "....11332211....",
        "......1321......",
        "......1111......",
        "................",
        "................",
        "................",
    ]
    for mat in ["iron", "bronze", "brass", "steel", "cobalt", "titanium"]:
        rp = ramp_pal(MAT_HEX[mat], prefix="G")
        grid_img(small_gear_rows, {str(i): rp[f"G{i}"] for i in range(1, 6)}).save(item_dir / f"{mat}_small_gear.png")
        cnt += 1

    # 3. Reinforced Plates (7) — Double-layered bolted industrial armor plate with 4 corner screws
    reinf_rows = [
        "................",
        "..111111111111..",
        ".15544444444321.",
        ".15d5444444d521.",
        ".14441111114421.",
        ".14415544431321.",
        ".14415444321321.",
        ".14414455321321.",
        ".14314433221321.",
        ".13313332221221.",
        ".13311111111221.",
        ".13d5333322d521.",
        ".12332222222221.",
        "..111111111111..",
        "................",
        "................",
    ]
    for mat in ["iron", "bronze", "steel", "obsidian_steel", "aluminum", "titanium", "osmiridium"]:
        rp = ramp_pal(MAT_HEX[mat], prefix="P")
        extra = {str(i): rp[f"P{i}"] for i in range(1, 6)}
        if mat == "obsidian_steel":
            extra["4"] = (0x65, 0x76, 0x8F, 255)
            extra["5"] = (0x9B, 0x7A, 0xE6, 255)
        grid_img(reinf_rows, extra).save(item_dir / f"reinforced_{mat}_plate.png")
        cnt += 1

    # 4. ball_bearing, cable_harness_lv & 4 Multi-Gear Gearboxes
    grid_img([
        "................",
        "....11111111....",
        "..114554433211..",
        ".1454115w113321.",
        ".1541d5ww2d1321.",
        "14415wd11d5w1321",
        "1541ww1431ww1321",
        "1431114..3111221",
        "1431113..2111221",
        "13315w13215w1221",
        "1321wwd11dww1221",
        ".1321d5ww2d1221.",
        ".1232113211221..",
        "..11233222211...",
        "....11111111....",
        "................",
    ]).save(item_dir / "ball_bearing.png")

    grid_img([
        "................",
        "..yy........yy..",
        ".yZLy......yZLy.",
        ".yKCddddddddCKy.",
        "..ddRRRRRRRRdd..",
        "...dCCCCCCCCd...",
        "..ddppppppppdd..",
        ".d54dRRRRRRd43d.",
        ".d32dCCCCCCd21d.",
        "..ddppppppppdd..",
        "...dRRRRRRRRd...",
        "..yyCCCCCCCCyy..",
        ".yZLyddddddyZLy.",
        ".yYYy......yYYy.",
        "..yy........yy..",
        "................",
    ]).save(item_dir / "cable_harness_lv.png")

    # 4 Multi-Gear Gearboxes — visibly meshing multiple distinct-colored gears inside!
    gearbox_configs = [
        ("basic_gearbox",        "4", "3", "Z", "Y", "3"),  # Iron gear + Brass pinion
        ("precision_gearbox",    "5", "3", "K", "C", "Z"),  # Steel + Bronze + Brass gears
        ("heavy_gearbox_mv",     "w", "4", "q", "B", "Z"),  # Aluminum housing + Cobalt + Steel gears
        ("planetary_gearbox_hv", "5", "4", "q", "b", "A"),  # Titanium housing + Cobalt planet gears + Tungsten shaft
    ]
    for g_id, h_hi, h_mid, g1_hi, g1_mid, g2_hi in gearbox_configs:
        M = h_mid
        H = h_hi
        A1 = g1_hi
        A2 = g1_mid
        B1 = g2_hi
        grid_img([
            ".dddddddddddddd.",
            f"d{H}{H}{M}{M}{M}{M}{M}{M}{M}{M}{M}{M}{M}2d",
            f"d{H}dssssssssssd2d",
            f"d{M}ds{A1}{A1}ssss{B1}{B1}sd2d",
            f"d{M}d{A1}{A2}{A2}{A1}ss{B1}dd{B1}d2d",
            f"d{M}d{A1}dd{A2}{A1}s{B1}dd{B1}d2d",
            f"d{M}d{A2}dd{A2}ss{s_ch(B1)}{B1}{B1}sd2d",
            f"d{M}ds{A2}{A2}ss{H}{H}sssd2d",
            f"d{M}dssss{H}{M}{M}{H}ssd2d",
            f"d{M}dss{B1}{B1}s{H}{H}sssd2d",
            f"d{M}ds{B1}dd{B1}sssssd2d",
            f"d{M}dss{B1}{B1}ssssssd2d",
            f"d{M}dssssssssssd2d",
            f"d22222222222221d",
            ".dddddddddddddd.",
            "................",
        ]).save(item_dir / f"{g_id}.png")
    cnt += 6

    # 5. 24 Tiered Sub-Components (LV, MV, HV, EV)
    tier_styles = {
        "lv": (0x65768F, "K", "C"),  # Steel + Copper coils
        "mv": (0xBCC7D4, "w", "B"),  # Aluminum + Silver/Blue accent
        "hv": (0x8E95A8, "Z", "a"),  # Titanium + Gold/Amber accent
        "ev": (0x4E74BA, "q", "B"),  # Osmiridium + Cryo-Niobium glow
    }
    sub_templates = {
        "machine_frame": [
            ".11111111111111.",
            "1554444444444321",
            "15d4433333344d21",
            "1441111111111321",
            "1431s......s1321",
            "1431.X....x.1321",
            "1431..X..x..1321",
            "1431...Xx...1321",
            "1331...xX...1221",
            "1331..x..X..1221",
            "1331.x....X.1221",
            "1321s......s1221",
            "1321111111111221",
            "13d3322222222d21",
            "1232222222222211",
            ".11111111111111.",
        ],
        "motor": [
            "................",
            "................",
            "....111111111...",
            "...15544444321..",
            "...14dXxxXxd321.",
            "11114dXxxXxd3221",
            "1554434444333221",
            "14324dXxxXxd3221",
            "11113dXxxXxd2221",
            "...13322222221..",
            "....111111111...",
            "................",
            "................",
            "................",
            "................",
            "................",
        ],
        "pump": [
            ".....111111.....",
            "....15544321....",
            "....14dddd21....",
            "...114XxxX211...",
            "..1544BBBB3321..",
            ".1543BqwwqB33211",
            ".1432BqwqqB22351",
            ".1432BBBBBB22341",
            "..1332bbbb22211.",
            "...1233222211...",
            "...1443333221...",
            "..111111111111..",
            "................",
            "................",
            "................",
            "................",
        ],
        "piston": [
            "....11111111....",
            "...1554444321...",
            "...1443333221...",
            "....11154111....",
            "......1541......",
            "......1541......",
            "...1111541111...",
            "..155444444321..",
            "..14dXxxxxXd21..",
            "..143444443321..",
            "..143333332221..",
            "..13dXxxxxXd21..",
            "..133222222221..",
            "...1111111111...",
            "................",
            "................",
        ],
        "conveyor": [
            "................",
            "................",
            "................",
            "..dddddddddddd..",
            ".dhhhhhhhhhhhhd.",
            "dhp111pppp111phd",
            "dp15541XX15541pd",
            "dp14d31xx14d31pd",
            "dp13321XX13321pd",
            "dsp111ssss111psd",
            ".dssssssssssssd.",
            "..dddddddddddd..",
            "................",
            "................",
            "................",
            "................",
        ],
        "heating_unit": [
            "................",
            "..111111111111..",
            ".15444444444321.",
            ".14dddddddddd21.",
            ".14dXXdXXdXXd21.",
            ".14dXxdXxdXxd21.",
            ".14dXxdXxdXxd21.",
            ".13dXxdXxdXxd21.",
            ".13dXxdXxdXxd21.",
            ".13dXxdXxdXxd21.",
            ".13dxxdxxdxxd21.",
            ".13dddddddddd21.",
            ".12332222222221.",
            "..111111111111..",
            "................",
            "................",
        ],
    }
    for tier, (bhex, acc_hi, acc_lo) in tier_styles.items():
        rp = ramp_pal(bhex, prefix="T")
        extra = {str(i): rp[f"T{i}"] for i in range(1, 6)}
        extra["X"] = PAL[acc_hi]
        extra["x"] = PAL[acc_lo]
        for sub_name, rows in sub_templates.items():
            grid_img(rows, extra).save(item_dir / f"{sub_name}_{tier}.png")
            cnt += 1

    # 6. Boards (7), Discrete Electronics (9) & Processors/Circuits (6) = 22
    board_configs = [
        ("phenolic_board",          "k", "u", "v", "o", "n"),
        ("primitive_circuit_board", "k", "u", "v", "R", "r"),
        ("copper_clad_board",       "c", "C", "K", "Y", "u"),
        ("etched_bronze_board",     "k", "o", "K", "Z", "C"),
        ("etched_pcb",              "f", "F", "t", "Z", "K"),
        ("multilayer_pcb",          "d", "b", "B", "Z", "Y"),
        ("ptfe_quantum_board",      "2", "i", "w", "q", "B"),
    ]
    for bid, out_c, base_c, hi_c, tr_hi, tr_lo in board_configs:
        grid_img([
            "................",
            f"..{out_c}{out_c}{out_c}{out_c}{out_c}{out_c}{out_c}{out_c}{out_c}{out_c}{out_c}{out_c}..",
            f".{out_c}{hi_c}{hi_c}{base_c}{base_c}{base_c}{base_c}{base_c}{base_c}{base_c}{base_c}{base_c}{base_c}{out_c}.",
            f".{out_c}{hi_c}{tr_hi}{tr_hi}{tr_lo}{base_c}{base_c}{tr_hi}{base_c}{base_c}{tr_hi}{tr_lo}{base_c}{out_c}.",
            f".{out_c}{base_c}{base_c}{base_c}{tr_lo}{base_c}{base_c}{tr_lo}{base_c}{base_c}{tr_lo}{base_c}{base_c}{out_c}.",
            f".{out_c}{base_c}{tr_hi}{tr_lo}{tr_lo}{tr_hi}{tr_hi}{tr_lo}{tr_hi}{tr_hi}{tr_lo}{base_c}{base_c}{out_c}.",
            f".{out_c}{base_c}{tr_lo}{base_c}{base_c}{base_c}{base_c}{base_c}{base_c}{base_c}{tr_lo}{tr_hi}{base_c}{out_c}.",
            f".{out_c}{base_c}{tr_lo}{base_c}{tr_hi}{tr_hi}{tr_lo}{base_c}{tr_hi}{base_c}{base_c}{tr_lo}{base_c}{out_c}.",
            f".{out_c}{base_c}{tr_lo}{base_c}{tr_hi}{base_c}{tr_lo}{base_c}{tr_lo}{tr_hi}{tr_hi}{tr_lo}{base_c}{out_c}.",
            f".{out_c}{base_c}{tr_hi}{tr_lo}{tr_lo}{tr_lo}{tr_lo}{base_c}{base_c}{base_c}{base_c}{base_c}{base_c}{out_c}.",
            f".{out_c}{base_c}{base_c}{base_c}{base_c}{tr_lo}{base_c}{tr_hi}{tr_lo}{tr_lo}{tr_hi}{base_c}{base_c}{out_c}.",
            f".{out_c}{base_c}{tr_hi}{tr_lo}{tr_lo}{tr_lo}{base_c}{tr_lo}{base_c}{base_c}{tr_lo}{base_c}{base_c}{out_c}.",
            f".{out_c}{base_c}{base_c}{base_c}{base_c}{base_c}{base_c}{base_c}{base_c}{base_c}{base_c}{base_c}{base_c}{out_c}.",
            f"..{out_c}{out_c}{out_c}{out_c}{out_c}{out_c}{out_c}{out_c}{out_c}{out_c}{out_c}{out_c}..",
            "................",
            "................",
        ]).save(item_dir / f"{bid}.png")
        cnt += 1

    # 9 Discrete Electronics
    electronics = {
        "red_alloy_bus": [
            "................",
            "................",
            "..dddddddddddd..",
            ".dRRRRRRRRRRRRd.",
            ".dpqBBBBBBBBqpd.",
            ".dRRRRRRRRRRRRd.",
            ".dppppppppppppd.",
            ".dRRRRRRRRRRRRd.",
            ".dpqBBBBBBBBqpd.",
            ".dRRRRRRRRRRRRd.",
            "..ddZddZZddZdd..",
            "....Z..ZZ..Z....",
            "................",
            "................",
            "................",
            "................",
        ],
        "lapis_capacitor": [
            "................",
            ".....dddddd.....",
            "....dBqqqqBd....",
            "...dBqBBBBqBd...",
            "...dBBBBBBBBd...",
            "...dBqwLLwqBd...",
            "...dBBBBBBBBd...",
            "...dBbbbbbbBd...",
            "....dddddddd....",
            ".....141141.....",
            ".....141141.....",
            ".....131131.....",
            ".....131131.....",
            "......1..1......",
            "................",
            "................",
        ],
        "quartz_oscillator": [
            "................",
            "....11111111....",
            "...1554444321...",
            "...15w5443321...",
            "...14w4qq3321...",
            "...144qwwq321...",
            "...144qwwq321...",
            "...1433qq3221...",
            "...1333332221...",
            "..154444443321..",
            "..1111Z11Z1111..",
            "......Z..Z......",
            "......Y..Y......",
            "......y..y......",
            "................",
            "................",
        ],
        "resistor": [
            "................",
            "............11..",
            "...........1541.",
            ".........kk131..",
            ".......kkvxk1...",
            "......kvxRxvk...",
            ".....kvRxBxvk...",
            "....kvxBxYxuk...",
            "....kuxYxvxuk...",
            "...1kuxvxuuk....",
            "..1531kkkk......",
            ".1541...........",
            "..11............",
            "................",
            "................",
            "................",
        ],
        "vacuum_tube": [
            "......1111......",
            "....114ww411....",
            "...14wiiiiw31...",
            "...14i1ZZ1i31...",
            "...14i1AA1i31...",
            "...14i1aa1i31...",
            "...14i4AA3i31...",
            "...14iiYYii31...",
            "...13dddddd21...",
            "...1454444321...",
            "...1233332221...",
            "....1Z1ZZ1Y1....",
            "....1Z1ZZ1Y1....",
            ".....1.11.1.....",
            "................",
            "................",
        ],
        "capacitor": [
            "................",
            "....11111111....",
            "...155w544321...",
            "...1dddddddd1...",
            "...1pBqqBBBpd...",
            "...1pBqBBBBpd...",
            "...1pBBBBBBpd...",
            "...1pBBBBBBpd...",
            "...1pbbbbbbpd...",
            "...1dddddddd1...",
            "....11411411....",
            ".....141141.....",
            ".....131131.....",
            ".....121121.....",
            "................",
            "................",
        ],
        "smd_diode": [
            "................",
            "................",
            "................",
            "....dddddddd....",
            "..11d5eppppd11..",
            ".154d5eppppd431.",
            ".143d5epRppd321.",
            ".143d5eppppd321.",
            "..11dssppppd11..",
            "....dddddddd....",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
        ],
        "smd_transistor": [
            "................",
            ".....11..11.....",
            ".....151151.....",
            "...dddddddddd...",
            "...dheppppppd...",
            "...dhpZZZZppd...",
            "...dhpZYYZppd...",
            "...dhpppppppd...",
            "...dssssssssd...",
            "...dddddddddd...",
            ".......11.......",
            ".......151......",
            ".......131......",
            "................",
            "................",
            "................",
        ],
        "tantalum_capacitor": [
            "................",
            "................",
            "................",
            "...yyyyyyyyyy...",
            ".11yZLLLLLLYy11.",
            "154yuaYYYYYYy431",
            "143yuaYYYYYYy321",
            "132yuaYYYYYYy321",
            ".11yuuuuuuuuy11.",
            "...yyyyyyyyyy...",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
        ],
    }
    for eid, rows in electronics.items():
        grid_img(rows).save(item_dir / f"{eid}.png")
        cnt += 1

    # 6 Processors & Tiered Circuits
    circuits = {
        "circuit_lv_primitive": [
            "................",
            "..kkkkkkkkkkkk..",
            ".kvvvv1ww1vvvuk.",
            ".kvRRv1AA1vBBuk.",
            ".kvoovddddvbbuk.",
            ".kvRRRRRRRRRRuk.",
            ".kvoo11oo11oouk.",
            ".kvRR15oo51RRuk.",
            ".kvoo11oo11oouk.",
            ".kvCCCCCCCCCCuk.",
            ".kvoouuuuuuoouk.",
            ".knCnnCnnCnnCnk.",
            "..kkkkkkkkkkkk..",
            "................",
            "................",
            "................",
        ],
        "simple_processor": [
            "................",
            "...1Z1Z1Z1Z1....",
            "..dddddddddddd..",
            ".dheeeeeeeeeepd.",
            ".dhpZZZZZZZZppd.",
            ".dhpZddddddZppd.",
            ".dhpZdqwwqdZppd.",
            ".dhpZdqBBqdZppd.",
            ".dhpZdBBBBdZppd.",
            ".dhpZddddddZppd.",
            ".dhpYYYYYYYYppd.",
            ".dssssssssssssd.",
            "..dddddddddddd..",
            "...1Y1Y1Y1Y1....",
            "................",
            "................",
        ],
        "circuit_lv": [
            "................",
            "..kkkkkkkkkkkk..",
            ".koKKoddddoZZok.",
            ".koKoodqBdoZYok.",
            ".koooodBBdoooKk.",
            ".kRRRRddddRRRRk.",
            ".koddddooodddok.",
            ".kodZZdKKKdBBok.",
            ".kodYYdooodbbok.",
            ".koddddoKoRRRRk.",
            ".koooKKoKooooKk.",
            ".knZnnZnnZnnZnk.",
            "..kkkkkkkkkkkk..",
            "................",
            "................",
            "................",
        ],
        "circuit_mv": [
            "................",
            "..ffffffffffff..",
            ".fFttFddddFZZFf.",
            ".fFtZddqqddZYFf.",
            ".fFFZdqwwqdFFFf.",
            ".fZZZdqBBqdZZZf.",
            ".fFFFddddddFFFf.",
            ".fFdddFZZFdddFf.",
            ".fFdBddZZddBdfF.",
            ".fFdddFZZFdddFf.",
            ".fFtZZZZZZZZtFf.",
            ".fFZFFZFFZFFZFf.",
            "..ffffffffffff..",
            "................",
            "................",
            "................",
        ],
        "circuit_hv": [
            "................",
            "..dddddddddddd..",
            ".dbBBbZZZZbBBbd.",
            ".dbBZddddddZBBd.",
            ".dbbZdqwwqdZbbd.",
            ".dZZZdwGGwdZZZd.",
            ".dbbZdqGGqdZbbd.",
            ".dbBZddddddZBBd.",
            ".dbbZZZZZZZZbbd.",
            ".dbZAAZbbZAAZbd.",
            ".dbZaaZBBZaaZbd.",
            ".dbZbbZbbZbbZbd.",
            "..dddddddddddd..",
            "................",
            "................",
            "................",
        ],
        "circuit_ev": [
            "................",
            "..111111111111..",
            ".1wiiwqqqqwiiw1.",
            ".1wiqddddddqiw1.",
            ".1iiqdQwwQdqii1.",
            ".1qqqdwqqwdqqq1.",
            ".1iiqdQqqQdqii1.",
            ".1wiqddddddqiw1.",
            ".1iiqqqqqqqqii1.",
            ".1iqBBqiiqBBqi1.",
            ".1iqGGqwwqGGqi1.",
            ".1iZiiZiiZiiZi1.",
            "..111111111111..",
            "................",
            "................",
            "................",
        ],
    }
    for cid, rows in circuits.items():
        grid_img(rows).save(item_dir / f"{cid}.png")
        cnt += 1

    # 7. 12 Four-Group Power, Control, Structural Chassis & Dedicated Process Cores
    modules = {
        "psu_lv": [
            "................",
            ".11111111111111.",
            "1544444444444321",
            "14dddddddddddd21",
            "14dKKddBBddAAd21",
            "14dCCddqqddaad21",
            "14dKKddBBddZZd21",
            "13dCCddbbddYYd21",
            "13dddddddddddd21",
            "13pRRRRppCCCCp21",
            "13pppppppppppp21",
            "1233222222222211",
            ".11111111111111.",
            "................",
            "................",
            "................",
        ],
        "control_panel_lv": [
            "................",
            ".11111111111111.",
            "1554444444444321",
            "14dddddddddddd21",
            "14dsqqBBqqssGd21",
            "14dsqBBBBqssgd21",
            "14dsBBBBBBssAd21",
            "13dddddddddddd21",
            "13pGGppAAppRRp21",
            "13pggppaapprrp21",
            "13pZZppppppZZp21",
            "1233222222222211",
            ".11111111111111.",
            "................",
            "................",
            "................",
        ],
        "heavy_chassis_t1a": [
            ".11111111111111.",
            "1554444444444321",
            "15K4411111144K21",
            "1441154444311321",
            "1415433333321321",
            "141432dddd221321",
            "14143ds44sd21321",
            "14143ds43sd21321",
            "13133ds32sd21221",
            "131332dddd221221",
            "1313222222221221",
            "1331122222211221",
            "13K3311111122K21",
            "1232222222222211",
            ".11111111111111.",
            "................",
        ],
        "heavy_chassis_t1b": [
            ".dddddddddddddd.",
            "d55444444444432d",
            "d5Z44dddddd44Z2d",
            "d44ddKCCCCKdd32d",
            "d4dKC333333CK32d",
            "d4dC3dddddd3C32d",
            "d4dC3dpBBpd3C32d",
            "d4dC3dpqqpd3C32d",
            "d3dC3dpBBpd3C22d",
            "d3dC3dddddd3C22d",
            "d3dKC222222CK22d",
            "d33ddCCCCCCdd22d",
            "d3Z33dddddd22Z2d",
            "d23222222222221d",
            ".dddddddddddddd.",
            "................",
        ],
        "heavy_chassis_obsidian": [
            ".dddddddddddddd.",
            "d5544VVVVVV4432d",
            "d5q4dddddddd4q2d",
            "d44dOOOOOOOOd32d",
            "d4dOVVppppVVO32d",
            "d4dOVpddddpVO32d",
            "d4dOVpdAAdpVO32d",
            "d4dOVpdZZdpVO32d",
            "d3dOVpdaadpVO22d",
            "d3dOVpddddpVO22d",
            "d3dOVVssssVVO22d",
            "d33dOOOOOOOOd22d",
            "d3q3dddddddd2q2d",
            "d2322OOOOOO2221d",
            ".dddddddddddddd.",
            "................",
        ],
        "crushing_drum": [
            "................",
            "...11..11..11...",
            "..154115411541..",
            ".15444444444321.",
            "1144114411441121",
            "1543114311431121",
            "1433443344334321",
            "1133113311331121",
            "1532113211321121",
            ".13322222222221.",
            "..132113211321..",
            "...11..11..11...",
            "................",
            "................",
            "................",
            "................",
        ],
        "hydraulic_press_head": [
            "..111111111111..",
            ".15544444444321.",
            ".14dZZZZZZZZd21.",
            "..111451154111..",
            "....14511541....",
            "....14411441....",
            "..111441144111..",
            ".15544444444321.",
            ".15444444443321.",
            ".14333333332221.",
            "..144444444321..",
            "...1dddddddd1...",
            "................",
            "................",
            "................",
            "................",
        ],
        "wire_drawing_die": [
            "................",
            "..111111111111..",
            ".15544444444321.",
            ".15KCCCCCCCCK21.",
            ".14C11111111C21.",
            ".14C15432221C21.",
            ".14C14411221C21.",
            ".14C141ZZ121C21.",
            ".13C131YY121C21.",
            ".13C13211221C21.",
            ".13C12222221C21.",
            ".13C11111111C21.",
            ".12CCCCCCCCCC21.",
            "..111111111111..",
            "................",
            "................",
        ],
        "thermal_chamber_lv": [
            "..111111111111..",
            ".15444444444321.",
            ".14KKKKKKKKKK21.",
            ".14KddddddddK21.",
            ".14KdAAZZAAdK21.",
            ".14KdAZwwZAdK21.",
            ".14KdAZwwZAdK21.",
            ".13KdAAZZAAdK21.",
            ".13KdaaaaaadK21.",
            ".13KddddddddK21.",
            ".13CCCCCCCCCC21.",
            ".12332222222221.",
            "..111111111111..",
            "................",
            "................",
            "................",
        ],
        "electrode_rack_lv": [
            "..111111111111..",
            ".1544KKKKKK4321.",
            ".14CCCCCCCCCC21.",
            "..11d41dd41d11..",
            "....d41..d41....",
            "....d41..d41....",
            "....d31..d31....",
            "....d31..d31....",
            "....d31..d31....",
            "....d21..d21....",
            "....d21..d21....",
            "....dqB..dqB....",
            ".....dd...dd....",
            "................",
            "................",
            "................",
        ],
        "pressure_vessel_lv": [
            ".....111111.....",
            "....14ZLLZ31....",
            "...145YYYY431...",
            "..155444444321..",
            "..154dddddd321..",
            "..144dBqqBd321..",
            "..144dBBBBd321..",
            "..143dBBBBd221..",
            "..143dbbbbd221..",
            "..133dddddd221..",
            "..133333332221..",
            "...1233332221...",
            "....14222241....",
            "....11....11....",
            "................",
            "................",
        ],
        "arc_furnace_core": [
            "..dddddddddddd..",
            ".d54d41dd41d43d.",
            ".d4OV41dd41VO2d.",
            ".d4OVq1ddq1VO2d.",
            ".d4OVqwwwwqVO2d.",
            ".d4OVqwZZwqVO2d.",
            ".d3OVAZwwZAVO2d.",
            ".d3OVAAAAAAVO2d.",
            ".d3OVaaaaaaVO2d.",
            ".d3OOOOOOOOOO2d.",
            ".d233222222221d.",
            "..dddddddddddd..",
            "................",
            "................",
            "................",
            "................",
        ],
    }
    for mid, rows in modules.items():
        grid_img(rows).save(item_dir / f"{mid}.png")
        cnt += 1

    return cnt


def s_ch(ch: str) -> str:
    return ch


def generate_all_progression_assets(block_dir: Path, item_dir: Path) -> tuple[int, int]:
    b1, i1 = generate_rubber_tree_assets(block_dir, item_dir)
    i2 = generate_t0_hand_tools(item_dir)
    b3, i3 = generate_alloys(block_dir, item_dir)
    i4 = generate_polymers_and_compounds(item_dir)
    i5 = generate_mechanical_parts(item_dir)
    return b1 + b3, i1 + i2 + i3 + i4 + i5


if __name__ == "__main__":
    b_total, i_total = generate_all_progression_assets(base_gen.GEN_BLOCK_DIR, base_gen.GEN_ITEM_DIR)
    print(f"Generated {b_total} progression block PNGs and {i_total} progression item PNGs.")
