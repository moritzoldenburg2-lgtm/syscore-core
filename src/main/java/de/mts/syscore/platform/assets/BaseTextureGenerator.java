package de.mts.syscore.platform.assets;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Deterministic 16x16 pixel-art texture generator for all SysCore Core block and item assets,
 * strictly conforming to the Industrial Slate Corporate Identity & Design System (DESIGN_RULES.md):
 * - 2-Class Item Model:
 *   * Class 1 (Standard Raw Materials: Ingot, Dust, Ore, Plate): Exact Vanilla 16x16 silhouettes
 *   * Class 2 (Specialty & Tech Items: AR Goggles, Network Tester/Multimeter, Manual, Wire Coil, Silicon Wafer):
 *     Free-form, instantly recognizable 16x16 object silhouettes (never forced into helmet or compass masks)
 * - Hybrid Block Principle:
 *   * Extended Workbench preserves an unmistakable 5-step Oak/Walnut hardwood 3x3 crafting tabletop & tool cabinet
 *     integrated with Industrial Slate steel corner brackets, N/E/S/W chest ports, and 2x2px status LED
 *   * Industrial machines & conduits combine 5-step Steel housings with JAPPA 5-step Copper, Brass, and Ceramic contacts.
 */
public final class BaseTextureGenerator {

    public static final int TEXTURE_SIZE = 16;

    public static final List<String> GENERATED_FILES = List.of(
            "chassis_tier1.png",
            "voxel_surface.png",
            "led_ok.png",
            "led_lockout.png",
            "cable_230v.png",
            "data_cable.png",
            "fluid_pipe.png",
            "cable_tray.png",
            "material_ore.png",
            "material_dust.png",
            "material_ingot.png",
            "material_plate.png",
            "material_wire.png",
            "material_wafer.png",
            "gas_cylinder.png",
            "gas_cylinder_base.png",
            "gas_cylinder_window.png",
            "liquid_bucket_base.png",
            "liquid_bucket_overlay.png",
            "wrench.png",
            "power_splice_muffe.png"
    );

    /**
     * Master Industrial Slate + JAPPA 5-Step Natural/Technical Material Palettes (DESIGN_RULES.md Sections 2 & 3).
     * Zero #000000 outlines, cool-shifted shadows, top-left light source.
     */
    public static final Map<Character, Integer> INDUSTRIAL_PALETTE = Map.ofEntries(
            Map.entry('.', 0x00000000),
            // 5-Step Steel Material Ramp (Section 3.D)
            Map.entry('1', 0xFF27303E), // 1 - Outline / Darkened corners & deep seams
            Map.entry('2', 0xFF414E61), // 2 - Shadow (bottom-right flank & inner grooves)
            Map.entry('3', 0xFF65768F), // 3 - Base tone (main steel body)
            Map.entry('4', 0xFF93A6C0), // 4 - Light edge (top-left bevel & facets)
            Map.entry('5', 0xFFCBD9EB), // 5 - Specular (hard metallic glint)
            // UI & Display Port Neutrals (Section 3.A)
            Map.entry('d', 0xFF191F28), // BORDER_DEEP
            Map.entry('s', 0xFF262E3B), // SLOT_RECESSED
            Map.entry('p', 0xFF333D4D), // PANEL_BASE
            Map.entry('e', 0xFF414D61), // SURFACE_ELEVATED
            Map.entry('i', 0xFFA9B7CC), // TEXT_SECONDARY (Idle LED highlight)
            Map.entry('w', 0xFFF0F5FA), // TEXT_PRIMARY (Porcelain ceramic / Manual pages)
            // Primary System Accent — Signal-Blau (Section 3.B)
            Map.entry('b', 0xFF234B82), // ACCENT_DEEP (Tinted AR lens shadow / deep port)
            Map.entry('B', 0xFF3B8DF8), // ACCENT_CORE (Active AR visor / OLED / data link)
            Map.entry('q', 0xFF79BAFF), // ACCENT_GLOW (Leading glint / HUD streak)
            // Semantic Status Colors (Section 3.C)
            Map.entry('g', 0xFF36B34E), // Optimal / Active base
            Map.entry('G', 0xFF6CE681), // Optimal / Active highlight
            Map.entry('a', 0xFFE0A82E), // Warning / Output / Thermal base
            Map.entry('A', 0xFFF7D774), // Warning / Output / Thermal highlight
            Map.entry('r', 0xFFE54845), // Critical / Lockout base
            Map.entry('R', 0xFFFF8C85), // Critical / Lockout highlight
            // 5-Step JAPPA Oak/Walnut Hardwood Ramp (Hybrid Workbench Tabletop & Cabinet)
            Map.entry('k', 0xFF3B281B), // Wood 1 - Deep umber grid groove & outline
            Map.entry('m', 0xFF593D28), // Wood 2 - Shaded plank
            Map.entry('n', 0xFF7D583A), // Wood 3 - Base oak/walnut plank
            Map.entry('o', 0xFFA1754F), // Wood 4 - Lit hardwood plank
            Map.entry('v', 0xFFC4976C), // Wood 5 - Top-left grain highlight
            // 5-Step JAPPA Copper Ramp (230V Conductors, Coils, Wiremill Spool)
            Map.entry('c', 0xFF4A261B), // Copper 1 - Outline
            Map.entry('j', 0xFF753D29), // Copper 2 - Shadow
            Map.entry('C', 0xFFA85C3E), // Copper 3 - Base copper
            Map.entry('K', 0xFFD4825D), // Copper 4 - Lit copper
            Map.entry('P', 0xFFF2B08E), // Copper 5 - Specular copper
            // 5-Step JAPPA Brass / Safety-Yellow Ramp (Multimeter Housing, RJ45 Pins, Fittings)
            Map.entry('y', 0xFF4D3617), // Brass/Yellow 1 - Outline
            Map.entry('u', 0xFF805B22), // Brass/Yellow 2 - Shadow
            Map.entry('Y', 0xFFBA8932), // Brass/Yellow 3 - Base brass / amber grip
            Map.entry('L', 0xFFE3B64B), // Brass/Yellow 4 - Lit safety-yellow / brass
            Map.entry('Z', 0xFFFAE08C)  // Brass/Yellow 5 - Specular glint
    );

    /**
     * 5-step neutral grayscale template palette for hard metallic/crystalline MaterialItems.
     */
    public static final Map<Character, Integer> METAL_GRAY_PALETTE = Map.of(
            '.', 0x00000000,
            '1', 0xFF303030, // 1 - Outline
            '2', 0xFF5A5A5A, // 2 - Shadow
            '3', 0xFF8E8E8E, // 3 - Base
            '4', 0xFFC4C4C4, // 4 - Light edge
            '5', 0xFFFFFFFF  // 5 - Specular
    );

    /**
     * 5-step neutral grayscale template palette for matte rock/powder MaterialItems.
     */
    public static final Map<Character, Integer> MATTE_GRAY_PALETTE = Map.of(
            '.', 0x00000000,
            '1', 0xFF343434, // 1 - Outline
            '2', 0xFF5C5C5C, // 2 - Shadow
            '3', 0xFF8A8A8A, // 3 - Base
            '4', 0xFFACACAC, // 4 - Light edge
            '5', 0xFFC8C8C8  // 5 - Matte highlight
    );

    private enum FrontState {
        IDLE, ACTIVE, LOCKED
    }

    private BaseTextureGenerator() {
    }

    public static void generateAll(Path outputDir) throws IOException {
        Objects.requireNonNull(outputDir, "outputDir");
        Files.createDirectories(outputDir);

        Map<String, BufferedImage> blocks = buildAllBlockTextures();
        Map<String, BufferedImage> items = buildAllItemTextures();

        for (String file : GENERATED_FILES) {
            BufferedImage img = blocks.containsKey(file) ? blocks.get(file) : items.get(file);
            writePng(outputDir.resolve(file), Objects.requireNonNull(img, "Missing texture: " + file));
        }
    }

    public static void generateResourceTree(Path texturesRoot) throws IOException {
        Objects.requireNonNull(texturesRoot, "texturesRoot");
        Path blockDir = texturesRoot.resolve("block");
        Path itemDir = texturesRoot.resolve("item");
        Path humanoidDir = texturesRoot.resolve("entity/equipment/humanoid");
        Path humanoidBabyDir = texturesRoot.resolve("entity/equipment/humanoid_baby");
        Files.createDirectories(blockDir);
        Files.createDirectories(itemDir);
        Files.createDirectories(humanoidDir);
        Files.createDirectories(humanoidBabyDir);

        for (Map.Entry<String, BufferedImage> entry : buildAllBlockTextures().entrySet()) {
            writePng(blockDir.resolve(entry.getKey()), entry.getValue());
        }
        for (Map.Entry<String, BufferedImage> entry : buildAllItemTextures().entrySet()) {
            writePng(itemDir.resolve(entry.getKey()), entry.getValue());
        }
        BufferedImage arGogglesHumanoid = buildHumanoidArGogglesTexture();
        writePng(humanoidDir.resolve("ar_goggles.png"), arGogglesHumanoid);
        writePng(humanoidBabyDir.resolve("ar_goggles.png"), arGogglesHumanoid);
    }

    public static Map<String, BufferedImage> buildAllBlockTextures() {
        Map<String, BufferedImage> out = new LinkedHashMap<>();

        // Inactive machine housing sides: strictly calm Steel levels 1..3 with 1px outer frame & darkened corners
        out.put("chassis_tier1.png", renderGrid(new String[]{
                "1222222222222221",
                "2333333333333321",
                "2323333333333221",
                "2333333333333321",
                "2333333333333321",
                "2333333333333321",
                "2333222222223321",
                "2333211111123321",
                "2333233333323321",
                "2333333333333321",
                "2333333333333321",
                "2333333333333321",
                "2333333333333321",
                "2323333333333221",
                "2322222222222221",
                "1111111111111111"
        }, INDUSTRIAL_PALETTE));

        out.put("chassis_tier1_top.png", renderGrid(new String[]{
                "1222222222222221",
                "2333333333333321",
                "2322222222222221",
                "2323333333333121",
                "2323333333333121",
                "2323332222333121",
                "2323323333233121",
                "2323323223233121",
                "2323323223233121",
                "2323323333233121",
                "2323332222333121",
                "2323333333333121",
                "2323333333333121",
                "2321111111111121",
                "2322222222222221",
                "1111111111111111"
        }, INDUSTRIAL_PALETTE));

        out.put("chassis_tier1_bottom.png", renderGrid(new String[]{
                "1222222222222221",
                "2233333333333221",
                "2312222222222121",
                "2322222222222221",
                "2322112222112221",
                "2322122222122221",
                "2322222222222221",
                "2322221111222221",
                "2322221111222221",
                "2322222222222221",
                "2322122222122221",
                "2322112222112221",
                "2322222222222221",
                "2312222222222121",
                "2222222222222211",
                "1111111111111111"
        }, INDUSTRIAL_PALETTE));

        // Pure neutral matte micro-grain surface for 3D vertex-colored BER voxel geometry (pipes, NYY-J cables, trays, fluid surfaces)
        out.put("voxel_surface.png", buildVoxelSurfaceTexture());

        // Status LED blocks
        out.put("led_ok.png", renderLedBlock('g', 'G'));
        out.put("led_lockout.png", renderLedBlock('r', 'R'));

        // Calm Syscore-unfinished- aligned conduit & cable tray textures (used for item models & block particles):
        addPowerCableSet(out);
        addDataCableSet(out);
        addFluidPipeSet(out);
        out.put("cable_tray.png", renderGrid(new String[]{
                "1454444444444541",
                "2432222222222341",
                "2423333333333241",
                "2423113333113241",
                "2423333333333241",
                "2422222222222241",
                "2423333333333241",
                "2423113333113241",
                "2423113333113241",
                "2423333333333241",
                "2422222222222241",
                "2423333333333241",
                "2423113333113241",
                "2423333333333241",
                "2321111111111231",
                "1211111111111121"
        }, INDUSTRIAL_PALETTE));

        // 5 Tier-1 Machine fronts with realistic mechanical/electrical details & copper/brass contacts
        // Crusher: interlocking hardened steel crushing jaws + brass hopper guides
        addMachineFrontSet(out, "crusher_front", new String[]{
                "dYddddYd",
                "d43ss43d",
                "ds4334sd",
                "d3s22s3d",
                "ds4334sd",
                "d32ss32d",
                "dYddddYd"
        }, new String[]{
                "dLddddLd",
                "d54ss54d",
                "dsqBBqsd",
                "d4BBBB4d",
                "dsqBBqsd",
                "d43ss43d",
                "dLddddLd"
        });

        // Plate Bender: dual heavy steel press rollers + brass hydraulic collars + copper/heated metal sheet
        addMachineFrontSet(out, "plate_bender_front", new String[]{
                "dddddddd",
                "dL4544Yd",
                "du2222ud",
                "dssCCssd",
                "dL4544Yd",
                "du2222ud",
                "dddddddd"
        }, new String[]{
                "dddddddd",
                "dZ4544Ld",
                "du2222ud",
                "dqBBBBqd",
                "dZ4544Ld",
                "du2222ud",
                "dddddddd"
        });

        // Wiremill: visible wound Copper wire spool + brass drawing die + guide pulley
        addMachineFrontSet(out, "wiremill_front", new String[]{
                "dddddddd",
                "dsCKKCsd",
                "dsPKCjsd",
                "dsLBBYsd",
                "ds4ss4sd",
                "dssCKssd",
                "dddddddd"
        }, new String[]{
                "dddddddd",
                "dsPKKCsd",
                "dsKKCjsd",
                "dsZqqLsd",
                "dsqBBqsd",
                "dssPKssd",
                "dddddddd"
        });

        // Electric Furnace: ceramic insulator bushings + copper induction coils glowing thermal amber when active
        addMachineFrontSet(out, "electric_furnace_front", new String[]{
                "ddwddwdd",
                "dssssssd",
                "dsCjjCsd",
                "dsKCCjsd",
                "dsCjjCsd",
                "dssssssd",
                "ddwddwdd"
        }, new String[]{
                "ddwddwdd",
                "dsaaaasd",
                "dsAZZAad",
                "dsaAAaad",
                "dsAZZAad",
                "dsaaaasd",
                "ddwddwdd"
        });

        // Assembler: tinted cleanroom viewport + brass PCB contacts + Signal-Blau precision laser head
        addMachineFrontSet(out, "assembler_front", new String[]{
                "dddddddd",
                "dsb43bsd",
                "dsbssbsd",
                "dsYBBYsd",
                "dsLssLsd",
                "dsbYYbsd",
                "dddddddd"
        }, new String[]{
                "dddddddd",
                "dsb54bsd",
                "dsBqqBsd",
                "dsZqqZsd",
                "dsLBBLsd",
                "dsbLLbsd",
                "dddddddd"
        });

        // Autocrafter: Signal-Blau 3x3 pattern matrix display + brass mechanical gear & output chute
        addMachineFrontSet(out, "autocrafter_front", new String[]{
                "dddddddd",
                "dsbsbsbd",
                "dssssssd",
                "dsbsbsbd",
                "ddYYYYdd",
                "dsLuuLsd",
                "dddddddd"
        }, new String[]{
                "dddddddd",
                "dsqsqsqd",
                "dsBBBBBd",
                "dsqsqsqd",
                "ddZZZZdd",
                "dsLAALsd",
                "dddddddd"
        });

        out.put("autocrafter_top.png", renderGrid(new String[]{
                "1244444444444321",
                "254333YLLY333321",
                "44dddddddddddd21",
                "43dssdssdssdsd21",
                "43dssdssdssdsd21",
                "43dddddddddddd21",
                "Y3dssdssdssdsd3Y",
                "L3dssdssdssdsd3L",
                "43dddddddddddd21",
                "43dssdssdssdsd21",
                "43dssdssdssdsd21",
                "43ddddBqqBdddd21",
                "433333YLLY333321",
                "3333333333333221",
                "2222222222222211",
                "1111111111111111"
        }, INDUSTRIAL_PALETTE));

        // =========================================================================
        // HYBRID BLOCK: Extended Workbench (DESIGN_RULES.md Section 2.C & 5.2)
        // Exact symmetric 3x3 grid of nine identical 4x4px square Oak/Walnut pads ([1..4], [6..9], [11..14]),
        // separated by 1px umber grooves (x/y = 5, 10) inside a 1px Industrial Slate steel rim (x/y = 0, 15).
        // Matches ExtendedWorkbenchBer.CELL_SPACING = 5.0f / 16.0f (pad centers 3.0, 8.0, 13.0 px).
        // =========================================================================
        out.put("extended_workbench_top.png", renderGrid(new String[]{
                "124444YBBY444321",
                "2voookvoookvoon1",
                "4oonnkoonnkoonm1",
                "4onnmkonnmkonmm1",
                "4nmmmknmmmknmmm1",
                "4kkkkkkkkkkkkkk2",
                "YvoookvoookvoonY",
                "BoonnkoonnkoonmB",
                "BonnmkonnmkonmmB",
                "YnmmmknmmmknmmmY",
                "3kkkkkkkkkkkkkk2",
                "3voookvoookvoon2",
                "3oonnkoonnkoonm2",
                "2onnmkonnmkonmm2",
                "2nmmmknmmmknmmm1",
                "112222YBBY222211"
        }, INDUSTRIAL_PALETTE));

        out.put("extended_workbench_front.png", renderHybridWorkbenchFront(FrontState.IDLE));
        out.put("extended_workbench_front_active.png", renderHybridWorkbenchFront(FrontState.ACTIVE));
        out.put("extended_workbench_front_locked.png", renderHybridWorkbenchFront(FrontState.LOCKED));

        // Side texture for South/East/West faces: 3px hardwood tabletop slab, hanging steel wrench/saw & N/E/S/W brass chest-coupling port
        out.put("extended_workbench_side.png", renderGrid(new String[]{
                "1244444444444321",
                "2vvooooonnnnnm21",
                "2oonnnnnmmmmmk21",
                "1kkkkkkkkkkkkk11",
                "431ovonnnonom121",
                "421on45nndddm121",
                "321on41ndLYLdm21",
                "321on3nndYBYdm21",
                "321on3nnduYudm21",
                "321on44nndddm121",
                "321onnnnnmnmm121",
                "321mmmmmmmkmm121",
                "3211111111111121",
                "3323332222333221",
                "2221111111111211",
                "1111111111111111"
        }, INDUSTRIAL_PALETTE));

        // =========================================================================
        // STANDALONE POWER & FLUID INFRASTRUCTURE (Tier 1 — 230V AC / 16,000 mB)
        // =========================================================================

        // Creative Power Source: Porcelain bushings + brass busbars + 230V/50Hz reference calibration matrix
        addMachineFrontSet(out, "creative_power_source_front", new String[]{
                "dwLddLwd",
                "dsbBBbsd",
                "dsqssqsd",
                "dLBBBBYd",
                "dsqssqsd",
                "dsbBBbsd",
                "dwYddYwd"
        }, new String[]{
                "dwZddZwd",
                "dsBqqBsd",
                "dqwBBwqd",
                "dZqqqqZd",
                "dqwBBwqd",
                "dsBqqBsd",
                "dwLddLwd"
        });

        // Basic Fluid Tank (16,000 mB): Panoramic 10x10 cutout transparent sight-glass window ('.') + brass manifolds
        out.put("basic_fluid_tank_front.png", renderFluidTankFront(FrontState.IDLE));
        out.put("basic_fluid_tank_front_active.png", renderFluidTankFront(FrontState.ACTIVE));
        out.put("basic_fluid_tank_front_locked.png", renderFluidTankFront(FrontState.LOCKED));

        out.put("basic_fluid_tank_side.png", renderGrid(new String[]{
                "1244444444444321",
                "254333YLLY333321",
                "43dddddddddddd21",
                "43dww........d21",
                "43dw.........d21",
                "43d.........4d21",
                "43d..........d21",
                "43d.........4d21",
                "43d..........d21",
                "43d.........4d21",
                "43d..........d21",
                "43d..........d21",
                "43d........5wd21",
                "33dddddddddddd21",
                "232333YuuY333211",
                "1111111111111111"
        }, INDUSTRIAL_PALETTE));

        out.put("basic_fluid_tank_top.png", renderGrid(new String[]{
                "1244444444444321",
                "2543333333333321",
                "44322dddddd22321",
                "432dZLLLLLLYud21",
                "432dLddddddYud21",
                "43ddLdw....Ydd21",
                "43ddLd.....Ydd21",
                "43ddLd.....Ydd21",
                "43ddLd.....Ydd21",
                "43ddLd.....Ydd21",
                "43ddLd....5Ydd21",
                "432dLddddddYud21",
                "432duYYYYYYuud21",
                "33222dddddd22321",
                "2322222222222211",
                "1111111111111111"
        }, INDUSTRIAL_PALETTE));

        // =========================================================================
        // TIER-1 COMPACT PROCESS MACHINES (51-Element Processing Chains)
        // =========================================================================

        // 1. Arc Smelter: Twin graphite electrodes over refractory crucible; electric arc plasma when active
        addMachineFrontSet(out, "arc_smelter_front", new String[]{
                "dK1dd1Kd",
                "ds4ss4sd",
                "ds2ss2sd",
                "dssssssd",
                "d3sccs3d",
                "d2jCCj2d",
                "d111111d"
        }, new String[]{
                "dP1dd1Pd",
                "ds5ss5sd",
                "dsqwwqsd",
                "dqwqqwqd",
                "d3AZZA3d",
                "d2aAAa2d",
                "d111111d"
        });

        // 2. Fluid Caster: Copper tundish pouring spout over precision ingot/ampoule mold basin
        addMachineFrontSet(out, "fluid_caster_front", new String[]{
                "ddKCCjdd",
                "ddssCjsd",
                "dssssssd",
                "dssssssd",
                "d4dddd3d",
                "d3ssss2d",
                "d222221d"
        }, new String[]{
                "ddPKKCdd",
                "ddssZAad",
                "dsssZAsd",
                "dssAZAsd",
                "d4AZZA3d",
                "d3aAAa2d",
                "d222221d"
        });

        // 3. Electrolyzer: Copper anode & steel cathode plates immersed in electrolyte sight-cell
        addMachineFrontSet(out, "electrolyzer_front", new String[]{
                "dKCdd43d",
                "dsCss4sd",
                "dbCbb3bd",
                "dbCbb3bd",
                "dbjbb2bd",
                "dsbbbbbd",
                "dddddddd"
        }, new String[]{
                "dPKdd54d",
                "dsKqq4sd",
                "dBKwq4Bd",
                "dqKGB3qd",
                "dBCqG2Bd",
                "dsBBBBsd",
                "dddddddd"
        });

        // 4. Chemical Reactor: Glass-lined reaction chamber with central impeller shaft & brass valve manifold
        addMachineFrontSet(out, "chemical_reactor_front", new String[]{
                "dLY32YLd",
                "dsb42bsd",
                "ds4422sd",
                "dsb32bsd",
                "ds4422sd",
                "dsbbbbbd",
                "ddYuuYdd"
        }, new String[]{
                "dZL54LZd",
                "dsG53qsd",
                "dg5432Bd",
                "dqG42Bqd",
                "dB5422Gd",
                "dsgBBgsd",
                "ddLYYLdd"
        });

        // 5. Cryo Separator: Frosted heat-exchanger fins & deep cryogenic distillation sight-column
        addMachineFrontSet(out, "cryo_separator_front", new String[]{
                "d54db43d",
                "d22db22d",
                "d54dB43d",
                "d22db22d",
                "d54dB43d",
                "d22db22d",
                "dddddddd"
        }, new String[]{
                "dw5dq54d",
                "d33dw33d",
                "dw5dq54d",
                "d33dw33d",
                "dw5dB54d",
                "d33dq33d",
                "dddddddd"
        });

        // 6. Nuclear Cell: Lead-slate radiation containment window with dual vertical fuel-rod channels
        addMachineFrontSet(out, "nuclear_cell_front", new String[]{
                "dYddddYd",
                "d2s3ss3d",
                "d2s2ss2d",
                "dYddddYd",
                "d2s3ss3d",
                "d2s2ss2d",
                "dYddddYd"
        }, new String[]{
                "dZddddZd",
                "dBqGqqGd",
                "dBbgBBgd",
                "dZqqqqZd",
                "dBqGqqGd",
                "dBbgBBgd",
                "dLddddLd"
        });

        // 7. Wood & Resin Extractor: Hardwood log hopper over twin steel press rollers & brass latex tap spout
        addMachineFrontSet(out, "wood_extractor_front", new String[]{
                "dkonmkdd",
                "d452243d",
                "d341132d",
                "dssssssd",
                "dssYussd",
                "dssssssd",
                "dd1YY1dd"
        }, new String[]{
                "dvvonmkd",
                "d5w2254d",
                "d45ww43d",
                "dsswissd",
                "dssZLssd",
                "dsswwssd",
                "dd1ZZ1dd"
        });

        // 8. 230V AC Coal Alternator: Copper alternator stator windings above cast-iron furnace firebox grate
        addMachineFrontSet(out, "coal_alternator_230v_front", new String[]{
                "dwC44Cwd",
                "dsK32jsd",
                "ddYYYYdd",
                "ds1ds1sd",
                "ds2ds2sd",
                "ds1ds1sd",
                "dddddddd"
        }, new String[]{
                "dwP55Kwd",
                "dsKqqCsd",
                "ddZZZZdd",
                "daZdaZad",
                "dAZdAZAd",
                "daaAaaad",
                "dddddddd"
        });

        // 9. FE <-> 230V AC Bidirectional Inverter: Dual copper transformer coils + Signal-Blau IGBT bridge bus
        addMachineFrontSet(out, "fe_ac_inverter_front", new String[]{
                "dwCddCwd",
                "dsKbbjsd",
                "dsCbBjsd",
                "ddYBBYdd",
                "dsCbBjsd",
                "dsjbbjsd",
                "dwYddYwd"
        }, new String[]{
                "dwPddKwd",
                "dsKBqCsd",
                "dsPqqKsd",
                "ddZwwZdd",
                "dsPqqKsd",
                "dsKBqCsd",
                "dwZddLwd"
        });

        // 10. Water Pump: Bronze impeller volute & intake suction sight-window + brass pressure manifold
        addMachineFrontSet(out, "water_pump_front", new String[]{
                "ddLYYudd",
                "dsY43usd",
                "dL3bb2ud",
                "dY2bb1ud",
                "dsY21usd",
                "ddbuubdd",
                "dd1bb1dd"
        }, new String[]{
                "ddZLLudd",
                "dsLqqYsd",
                "dZ5Bq4Yd",
                "dL4qB3Yd",
                "dsL43Ysd",
                "ddBqqBdd",
                "dd1BB1dd"
        });

        // 11. Basic 4-Port Network Switch: 4 shielded RJ45 ports with brass contact pins & Signal-Blau link LEDs
        addMachineFrontSet(out, "basic_network_switch_front", new String[]{
                "dddddddd",
                "dLYddLYd",
                "dsbddbsd",
                "dddddddd",
                "dLYddLYd",
                "dsbddbsd",
                "dddddddd"
        }, new String[]{
                "dddddddd",
                "dZLddZLd",
                "dBqddBqd",
                "ddBBBBdd",
                "dZLddZLd",
                "dBqddBqd",
                "dddddddd"
        });

        // Grayscale 16x16 high-viscosity molten metal & polymer fluid base textures (tinted via FluidTintSources)
        out.put("molten_still.png", renderGrid(new String[]{
                "3443322334543323",
                "4544332234443222",
                "4433221223332212",
                "3332222333222123",
                "2222334432222234",
                "2123445443223344",
                "2233444333334454",
                "3344333223344443",
                "3443322122333322",
                "4432222222222212",
                "3322233433222223",
                "2223344544322334",
                "2123444433333444",
                "2233333222334433",
                "3322221222233322",
                "3332222332222223"
        }, METAL_GRAY_PALETTE));

        out.put("molten_flow.png", renderGrid(new String[]{
                "3454322123443212",
                "3444321223454212",
                "2344322233443223",
                "2334332334433223",
                "1233433344332234",
                "2223443454322134",
                "2223454443321234",
                "3223444433222233",
                "3322344332212333",
                "4332334322223443",
                "4432233322334542",
                "5433223333344432",
                "4433212334443321",
                "4332212345433221",
                "3322223344332212",
                "3443223443322122"
        }, METAL_GRAY_PALETTE));

        return out;
    }

    private static BufferedImage renderHybridWorkbenchFront(FrontState state) {
        String ledTop = switch (state) {
            case IDLE -> "i3";
            case ACTIVE -> "Gg";
            case LOCKED -> "Rr";
        };
        String ledBot = switch (state) {
            case IDLE -> "32";
            case ACTIVE -> "gg";
            case LOCKED -> "rr";
        };
        String busBar = switch (state) {
            case IDLE -> "dYBBYd";
            case ACTIVE -> "dZqqZd";
            case LOCKED -> "dRrrRd";
        };
        return renderGrid(new String[]{
                "1244444444444321",
                "25vooooonnnnnm21", // Thick warm Oak/Walnut hardwood tabletop slab visible at top
                "4oonnnnnmmmd" + ledTop + "21", // 2x2px Status-LED embedded in upper right steel collar
                "3kkkkkkkkkkd" + ledBot + "11",
                "431oooooooooo121", // Upper wooden tool drawer with brass pull handle ('Z','L','Y')
                "421onnnZLZnmm121",
                "321onnnYuuYmm121",
                "321kkkkkkkkkk121", // Drawer seam
                "321on" + busBar + "nm121", // N/E/S/W chest-link bus indicator + lower wooden cabinet
                "321onnnZLLnnm121",
                "321onnnYuuYmm121",
                "321mmmmmmmmmm121",
                "3211111111111121", // Heavy Industrial Slate steel base frame & feet
                "3323332222333221",
                "2221111111111211",
                "1111111111111111"
        }, INDUSTRIAL_PALETTE);
    }

    public static Map<String, BufferedImage> buildAllItemTextures() {
        Map<String, BufferedImage> out = new LinkedHashMap<>();

        // =========================================================================
        // CLASS 1 — Standard Raw Materials (Strict Vanilla 16x16 Silhouettes)
        // =========================================================================

        // 1. material_ingot.png — Exact Vanilla iron_ingot 16x16 mask
        out.put("material_ingot.png", renderGrid(new String[]{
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
                "................"
        }, METAL_GRAY_PALETTE));

        // 2. material_dust.png — Exact Vanilla glowstone_dust/redstone 16x16 mask
        out.put("material_dust.png", renderGrid(new String[]{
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
                "................"
        }, MATTE_GRAY_PALETTE));

        // 3. material_ore.png — Exact Vanilla raw_iron 16x16 mask
        out.put("material_ore.png", renderGrid(new String[]{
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
                "................"
        }, MATTE_GRAY_PALETTE));

        // 4. material_plate.png — Exact Vanilla sheet/plate 16x16 mask
        out.put("material_plate.png", renderGrid(new String[]{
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
                "................"
        }, METAL_GRAY_PALETTE));

        // =========================================================================
        // CLASS 2 — Specialty & Technical Items (Free Form — Instant Object Recognition!)
        // Never forced into helmet or compass silhouettes (DESIGN_RULES.md Section 2.B.2 & 5.1).
        // =========================================================================

        // 5. material_wire.png — Distinct multi-turn wound wire coil with free wire tail
        out.put("material_wire.png", renderGrid(new String[]{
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
        }, METAL_GRAY_PALETTE));

        // 6. material_wafer.png — Polished semiconductor wafer with flat SEMI alignment edge & die grid
        out.put("material_wafer.png", renderGrid(new String[]{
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
                "................"
        }, METAL_GRAY_PALETTE));

        // 7. ar_goggles.png — Sleek AR Safety Glasses / Goggles with symmetric angled temple arms, slim titanium brow bar, open nose-bridge arch & tinted Signal-Blau HUD lenses
        out.put("ar_goggles.png", renderGrid(new String[]{
                "................",
                "...1111..1111...",
                "..14541..14321..",
                ".1431......1321.",
                "1431........1321",
                "1451111111111321",
                "1554444444444321",
                "14ddddd43dddddG1",
                "13dwqBb32dwqBbd1",
                "13dqBBB11dqBBBd1",
                ".1dbBBb..dbBBb1.",
                "..12321..12221..",
                "...111....111...",
                "................",
                "................",
                "................"
        }, INDUSTRIAL_PALETTE));

        // 8. network_tester.png — Rugged Safety-Yellow Handheld Multimeter / Network Tester with top probe needle, RJ45 jack, OLED & rotary dial
        out.put("network_tester.png", renderGrid(new String[]{
                "....151.........",
                "....141..1111...",
                "....131..1dsd1..",
                "...yyyyyyyyyyy..",
                "..yZLLLLLLLLYuy.",
                "..yLdddddddGduy.",
                "..yLdsqBBqssduy.",
                "..yLdsBBBBssduy.",
                "..yLddddddddduy.",
                "..yLYrYBYBYYYuy.",
                "..yLYYdddddYYuy.",
                "..yLYYd354dYYuy.",
                "..yLYYd342dYYuy.",
                "..yLYYdddddYuuy.",
                "...yuuuuuuuuuy..",
                "....yyyyyyyyy..."
        }, INDUSTRIAL_PALETTE));

        // 9. syscore_manual.png — Technical Industrial Ring-Binder Engineering Manual with brass corners, Signal-Blau schematic & page block
        out.put("syscore_manual.png", renderGrid(new String[]{
                "................",
                "..11111111111...",
                ".154eLeeeeeLY1..",
                ".42epppppppppw1.",
                ".11epddBBddppw1.",
                ".42epdBqqBdppw1.",
                ".11epdBBBBdppw1.",
                ".42epddbbddppw1.",
                ".11epppppppppw1.",
                ".42epBBBBBBppw1.",
                ".11epppppppppw1.",
                ".42epBBppBBppw1.",
                ".12eLppppppLYw1.",
                "..12wwwwwwwwww1.",
                "...11111111111..",
                "................"
        }, INDUSTRIAL_PALETTE));

        // 10. gas_cylinder.png — Empty Silver Pressurized Gas Cylinder with dark slate-gray horizontal sight-window (6x2px)
        out.put("gas_cylinder.png", renderGrid(new String[]{
                ".....145541.....",
                "......1ZL1......",
                ".....14YY31.....",
                "....14w54431....",
                "...145w544321...",
                "...1455444321...",
                "...14dddddd21...",
                "...14epppss21...",
                "...14pppsss21...",
                "...14dddddd21...",
                "...1455444321...",
                "...1454443321...",
                "...1444433221...",
                "...1244332211...",
                "....11332211....",
                ".....111111....."
        }, INDUSTRIAL_PALETTE));

        // 11. gas_cylinder_base.png — Layer 0 of filled Gas Cylinders (untinted silver tank with cutout for horizontal window)
        out.put("gas_cylinder_base.png", renderGrid(new String[]{
                ".....145541.....",
                "......1ZL1......",
                ".....14YY31.....",
                "....14w54431....",
                "...145w544321...",
                "...1455444321...",
                "...14dddddd21...",
                "...14......21...",
                "...14......21...",
                "...14dddddd21...",
                "...1455444321...",
                "...1454443321...",
                "...1444433221...",
                "...1244332211...",
                "....11332211....",
                ".....111111....."
        }, INDUSTRIAL_PALETTE));

        // 12. gas_cylinder_window.png — Layer 1 of filled Gas Cylinders (5-step neutral grayscale horizontal window tinted by gas color)
        out.put("gas_cylinder_window.png", renderGrid(new String[]{
                "................",
                "................",
                "................",
                "................",
                "................",
                "................",
                "................",
                ".....544432.....",
                ".....443321.....",
                "................",
                "................",
                "................",
                "................",
                "................",
                "................",
                "................"
        }, METAL_GRAY_PALETTE));

        // 13. liquid_bucket_base.png — Layer 0 of Liquid/Molten Metal Buckets (exact Vanilla water_bucket 16x16 mask in bright 5-step Steel)
        out.put("liquid_bucket_base.png", renderGrid(new String[]{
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
                "................"
        }, INDUSTRIAL_PALETTE));

        // 14. liquid_bucket_overlay.png — Layer 1 of Liquid/Molten Metal Buckets (5-step neutral grayscale liquid fill)
        out.put("liquid_bucket_overlay.png", renderGrid(new String[]{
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
                "................"
        }, METAL_GRAY_PALETTE));

        // 15. wrench.png — Forged Steel Industrial Engineer's Wrench with open-end top-left spanner jaws & Signal-Blau insulated grip
        out.put("wrench.png", renderGrid(new String[]{
                "..1111..........",
                ".145541..11.....",
                "145411..1451....",
                "1541...14541....",
                "1441..145421....",
                ".14411454321....",
                "..145554321.....",
                "....1454321.....",
                ".....1443421....",
                "......14qB321...",
                ".......1qBB321..",
                "........1BBb421.",
                ".........1b45421",
                "..........143421",
                "...........13221",
                "............111."
        }, INDUSTRIAL_PALETTE));

        // 16. power_splice_muffe.png — Class-2 230V Abzweig-Muffe (Industrial-Slate T-splice junction box with 3 cable grommets, steel clamp bolts & amber 230V badge)
        out.put("power_splice_muffe.png", renderGrid(new String[]{
                "................",
                "......1431......",
                ".....14KC21.....",
                "...1454334421...",
                "..14eeepppe321..",
                ".143d5pppp4d321.",
                "14KCdppAAppsCK21",
                "13CCdpAaappsCC21",
                "12jjdpsssspsd21.",
                ".122d4pppp2d321.",
                "..12esssssse21..",
                "...1232332211...",
                ".....13CK21.....",
                ".....12CC21.....",
                "......1111......",
                "................"
        }, INDUSTRIAL_PALETTE));

        return out;
    }

    private static void addMachineFrontSet(
            Map<String, BufferedImage> out,
            String baseName,
            String[] idleViewport,
            String[] activeViewport
    ) {
        out.put(baseName + ".png", renderMachineFront(idleViewport, FrontState.IDLE));
        out.put(baseName + "_active.png", renderMachineFront(activeViewport, FrontState.ACTIVE));
        out.put(baseName + "_locked.png", renderMachineFront(idleViewport, FrontState.LOCKED));
    }

    private static BufferedImage renderMachineFront(String[] viewport8x7, FrontState state) {
        String ledTop = switch (state) {
            case IDLE -> "i3";
            case ACTIVE -> "Gg";
            case LOCKED -> "Rr";
        };
        String ledBot = switch (state) {
            case IDLE -> "32";
            case ACTIVE -> "gg";
            case LOCKED -> "rr";
        };
        String[] rows = new String[]{
                "1244444444444321",
                "2554444444444321",
                "45333333333d" + ledTop + "21",
                "44333333333d" + ledBot + "21",
                "4333333333333321",
                "4333" + viewport8x7[0] + "3321",
                "4333" + viewport8x7[1] + "3321",
                "4333" + viewport8x7[2] + "3321",
                "4333" + viewport8x7[3] + "3321",
                "4333" + viewport8x7[4] + "3321",
                "4333" + viewport8x7[5] + "3321",
                "4333" + viewport8x7[6] + "3321",
                "4333333333333321",
                "3323333333332321",
                "2322222222222211",
                "1111111111111111"
        };
        return renderGrid(rows, INDUSTRIAL_PALETTE);
    }

    private static BufferedImage renderFluidTankFront(FrontState state) {
        String ledTop = switch (state) {
            case IDLE -> "i3";
            case ACTIVE -> "Gg";
            case LOCKED -> "Rr";
        };
        String ledBot = switch (state) {
            case IDLE -> "32";
            case ACTIVE -> "gg";
            case LOCKED -> "rr";
        };
        return renderGrid(new String[]{
                "124444YLLY444321",
                "254333ZLLZ33d" + ledTop + "1",
                "43ddddddddddd" + ledBot + "1",
                "43dww........d21",
                "43dw.........d21",
                "43d5........4d21",
                "43d..........d21",
                "43d.........4d21",
                "43d..........d21",
                "43d.........4d21",
                "43d..........d21",
                "43d.........5d21",
                "43d........5wd21",
                "33dddddddddddd21",
                "232333YuuY333211",
                "111111uYYu111111"
        }, INDUSTRIAL_PALETTE);
    }

    private static BufferedImage buildVoxelSurfaceTexture() {
        BufferedImage img = new BufferedImage(TEXTURE_SIZE, TEXTURE_SIZE, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < TEXTURE_SIZE; y++) {
            for (int x = 0; x < TEXTURE_SIZE; x++) {
                // Ultra-calm 2% matte micro-grain around neutral white so vertex-colored 3D BER geometry stays crisp & clean
                int v = ((x * 3 + y * 5) & 3) == 0 ? 0xFFF4F7FB : 0xFFFBFCFF;
                img.setRGB(x, y, v);
            }
        }
        return img;
    }

    /**
     * Generates the 64x32 3D humanoid equipment texture for {@code assets/syscore/equipment/ar_goggles.json}.
     * Sits directly over the player's eyes (rows y=10..13 on front face x=8..15) with open forehead/hair,
     * open central nose-bridge arch (x=11..12, y=12..13), Signal-Blau HUD visors, side temple arms, and rear head strap.
     */
    public static BufferedImage buildHumanoidArGogglesTexture() {
        BufferedImage img = new BufferedImage(64, 32, BufferedImage.TYPE_INT_ARGB);
        // Right temple & strap (x=0..7, y=10..12; x=7 borders front face x=8)
        String[] rightSide = {
                ".....144", // y=10: side AR temple hinge
                "1222235G", // y=11: elastic slate strap + titanium temple + green link LED
                "d1111231"  // y=12: lower strap + temple shadow
        };
        // Front face over eyes (x=8..15, y=10..13)
        String[] frontFace = {
                "25444432", // y=10: sleek 1px titanium brow bar
                "3qB32qB2", // y=11: Signal-Blau upper lenses (x=9..10, 13..14) + titanium nose bridge (x=11..12)
                "2Bb..Bb1", // y=12: Signal-Blau lower lenses + OPEN nose arch (x=11..12 transparent)
                ".12..21."  // y=13: lower rim under lenses, open nose & cheeks
        };
        // Left temple & strap (x=16..23, y=10..12; x=16 borders front face x=15)
        String[] leftSide = {
                "431.....", // y=10: side AR temple hinge
                "43222221", // y=11: titanium temple + elastic slate strap
                "1211111d"  // y=12: lower temple + strap shadow
        };
        // Back of head strap clasp (x=24..31, y=11..12)
        String[] backFace = {
                "12234221", // y=11: rear strap + center steel clasp
                "d112211d"  // y=12: rear strap lower edge
        };

        blitSubGrid(img, 0, 10, rightSide);
        blitSubGrid(img, 8, 10, frontFace);
        blitSubGrid(img, 16, 10, leftSide);
        blitSubGrid(img, 24, 11, backFace);
        return img;
    }

    private static void blitSubGrid(BufferedImage target, int ox, int oy, String[] rows) {
        for (int dy = 0; dy < rows.length; dy++) {
            String row = rows[dy];
            for (int dx = 0; dx < row.length(); dx++) {
                char key = row.charAt(dx);
                int argb = Objects.requireNonNull(INDUSTRIAL_PALETTE.get(key), "Unknown key: " + key);
                if ((argb >>> 24) != 0) {
                    target.setRGB(ox + dx, oy + dy, argb);
                }
            }
        }
    }

    private static void addPowerCableSet(Map<String, BufferedImage> out) {
        // Calm NYY-J 230V AC heavy slate-sheathed cable with copper end collar (zero noisy stripes)
        out.put("cable_230v.png", renderConduit('d', 's', 'p', 'C', 'i'));
        out.put("cable_230v_active.png", renderConduit('d', 's', 'e', 'K', 'G'));
        out.put("cable_230v_locked.png", renderConduit('d', '1', 'r', 'c', 'r'));
    }

    private static void addDataCableSet(Map<String, BufferedImage> out) {
        // Calm Cat shielded Signal-Blau data cable with clean slate collar
        out.put("data_cable.png", renderConduit('b', 'b', 'B', '3', 'i'));
        out.put("data_cable_active.png", renderConduit('b', 'B', 'q', '4', 'G'));
        out.put("data_cable_locked.png", renderConduit('d', '1', 'r', '2', 'r'));
    }

    private static void addFluidPipeSet(Map<String, BufferedImage> out) {
        // Calm brushed-steel fluid pipe with Muffe collar
        out.put("fluid_pipe.png", renderConduit('2', '3', '4', '3', 'i'));
        out.put("fluid_pipe_active.png", renderConduit('2', '3', '5', '4', 'G'));
        out.put("fluid_pipe_locked.png", renderConduit('1', '2', 'r', '2', 'r'));
    }

    private static BufferedImage renderConduit(char cDark, char cMid, char cHi, char collar, char led) {
        // Smooth longitudinal cylindrical shading along the conduit axis (no noisy alternating row stripes)
        String bodyBand = "" + cDark + cMid + cHi + cHi + cMid + cDark;
        String ringBand = "" + collar + collar + collar + collar;
        String[] rows = new String[]{
                "1233211111123321",
                "244321dddd123431",
                "34321d" + ringBand + "d12331",
                "33211ds" + led + led + "sd11231",
                "23211" + bodyBand + "11221",
                "12321" + bodyBand + "12321",
                "12431" + bodyBand + "13321",
                "12431" + bodyBand + "13321",
                "12321" + bodyBand + "12321",
                "12321" + bodyBand + "12321",
                "23211" + bodyBand + "11221",
                "33211d" + ringBand + "d11231",
                "34321dddddd12331",
                "2433212222123321",
                "2322111111112211",
                "1111111111111111"
        };
        return renderGrid(rows, INDUSTRIAL_PALETTE);
    }

    private static BufferedImage renderLedBlock(char base, char hi) {
        String b = String.valueOf(base);
        String h = String.valueOf(hi);
        return renderGrid(new String[]{
                "1244444444444321",
                "2554444444444321",
                "4533333333333321",
                "4332dddddddd2321",
                "433ds" + b.repeat(6) + "sd321",
                "433d" + b + h + h + b + b + b + b + "sd321",
                "433d" + b + h + b.repeat(5) + "sd321",
                "433d" + b.repeat(7) + "sd321",
                "433d" + b.repeat(7) + "sd321",
                "433d" + b.repeat(7) + "sd321",
                "433ds" + b.repeat(6) + "sd321",
                "4332dddddddd2321",
                "4333333333333321",
                "3323333333332321",
                "2322222222222211",
                "1111111111111111"
        }, INDUSTRIAL_PALETTE);
    }

    private static BufferedImage renderGrid(String[] rows, Map<Character, Integer> palette) {
        if (rows.length != TEXTURE_SIZE) {
            throw new IllegalArgumentException("Expected 16 rows, got " + rows.length);
        }
        BufferedImage img = new BufferedImage(TEXTURE_SIZE, TEXTURE_SIZE, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < TEXTURE_SIZE; y++) {
            String row = rows[y];
            if (row.length() != TEXTURE_SIZE) {
                throw new IllegalArgumentException("Row " + y + " length != 16: " + row.length() + " (" + row + ")");
            }
            for (int x = 0; x < TEXTURE_SIZE; x++) {
                Integer argb = palette.get(row.charAt(x));
                if (argb == null) {
                    throw new IllegalArgumentException("Unknown palette key '" + row.charAt(x) + "' at (" + x + "," + y + ")");
                }
                img.setRGB(x, y, argb);
            }
        }
        return img;
    }

    private static void writePng(Path target, BufferedImage img) throws IOException {
        ImageIO.write(img, "png", target.toFile());
    }

    public static void main(String[] args) throws IOException {
        Path root = args.length > 0
                ? Path.of(args[0])
                : Path.of("src/main/resources/assets/syscore/textures");
        generateResourceTree(root);
    }
}
