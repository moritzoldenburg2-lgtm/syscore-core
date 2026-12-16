package de.mts.syscore.core.power;

import de.mts.syscore.core.api.NodePos;
import de.mts.syscore.core.multiblock.MultiblockPattern;
import de.mts.syscore.core.multiblock.PatternRequirement;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Single source of truth for all 10 FE Infeed / Outfeed Converter-Transformer multiblock blueprints (C1..C5 IN/OUT),
 * ported from Syscore-unfinished- and wired directly to {@link MultiblockPattern} for {@code syscore-grid} + AR Vision.
 */
public final class ConverterBlueprints {

    public record BlueprintPartSlot(int right, int up, int back, ConverterBlockRole role, String blockId) {
    }

    private static final String ID_CONV_CASING = "syscore:converter_casing";
    private static final String ID_FE_PORT = "syscore:converter_fe_port";
    private static final String ID_CONV_COOLING = "syscore:converter_active_cooling";
    private static final String ID_TRAFO_RAD = "syscore:transformer_radiator_onan";
    private static final String ID_TRAFO_CONS = "syscore:transformer_conservator";

    private static final Map<ConverterTier, List<BlueprintPartSlot>> TEMPLATES = new EnumMap<>(ConverterTier.class);

    static {
        for (ConverterTier tier : ConverterTier.values()) {
            TEMPLATES.put(tier, Collections.unmodifiableList(buildTemplate(tier, tier.primaryOptionA())));
        }
    }

    private ConverterBlueprints() {
    }

    public static String bushingBlockIdForVoltage(VoltageTier voltage) {
        return switch (voltage) {
            case DC_48V -> "syscore:transformer_bushing_dc_48v";
            case AC_230V -> "syscore:transformer_bushing_ac_230v";
            case AC_600V_3P -> "syscore:transformer_bushing_ac_600v";
            case LV_1KV -> "syscore:transformer_bushing_lv_1kv";
            case MV_20KV -> "syscore:transformer_bushing_mv_20kv";
            case HV_110KV -> "syscore:transformer_bushing_hv_110kv";
            case EHV_380KV -> "syscore:transformer_bushing_ehv_380kv";
        };
    }

    public static boolean isCompatibleBushingBlockId(ConverterTier tier, String blockId) {
        if (tier == null || blockId == null) return false;
        return blockId.equals(bushingBlockIdForVoltage(tier.primaryOptionA()))
                || blockId.equals(bushingBlockIdForVoltage(tier.primaryOptionB()));
    }

    public static List<BlueprintPartSlot> slotsFor(ConverterTier tier) {
        return TEMPLATES.getOrDefault(tier, List.of());
    }

    public static List<BlueprintPartSlot> slotsFor(ConverterTier tier, VoltageTier selectedVoltage) {
        VoltageTier effV = (selectedVoltage != null && tier.supportsVoltage(selectedVoltage))
                ? selectedVoltage
                : tier.primaryOptionA();
        return buildTemplate(tier, effV);
    }

    public static String controllerBlockId(ConverterTier tier) {
        return "syscore:converter_" + tier.name().toLowerCase();
    }

    public static MultiblockPattern toMultiblockPattern(ConverterTier tier, VoltageTier selectedVoltage) {
        List<BlueprintPartSlot> slots = slotsFor(tier, selectedVoltage);
        List<PatternRequirement> reqs = new ArrayList<>(slots.size());
        int minX = 0, maxX = 0, maxY = 0, maxZ = 0;
        for (BlueprintPartSlot s : slots) {
            minX = Math.min(minX, s.right());
            maxX = Math.max(maxX, s.right());
            maxY = Math.max(maxY, s.up());
            maxZ = Math.max(maxZ, s.back());
            boolean isCtrl = s.role() == ConverterBlockRole.MASTER;
            boolean isHatch = s.role() == ConverterBlockRole.FE_PORT || s.role() == ConverterBlockRole.GRID_PORT;
            reqs.add(new PatternRequirement(
                    new NodePos(s.right(), s.up(), s.back()),
                    Set.of(s.blockId()),
                    s.blockId(),
                    isCtrl,
                    isHatch,
                    Map.of()
            ));
        }
        return new MultiblockPattern(
                controllerBlockId(tier),
                Math.max(1, maxX - minX + 1),
                Math.max(1, maxY + 1),
                Math.max(1, maxZ + 1),
                reqs
        );
    }

    private static List<BlueprintPartSlot> buildTemplate(ConverterTier tier, VoltageTier gridVoltage) {
        String bushingId = bushingBlockIdForVoltage(gridVoltage);
        List<BlueprintPartSlot> s = new ArrayList<>();
        s.add(new BlueprintPartSlot(0, 0, 0, ConverterBlockRole.MASTER, controllerBlockId(tier)));

        switch (tier) {
            case C1_IN, C1_OUT -> {
                s.add(new BlueprintPartSlot(0, 1, 0, ConverterBlockRole.CASING, ID_CONV_CASING));
                s.add(new BlueprintPartSlot(0, 0, 1, ConverterBlockRole.FE_PORT, ID_FE_PORT));
                s.add(new BlueprintPartSlot(0, 1, 1, ConverterBlockRole.GRID_PORT, bushingId));
            }
            case C2_IN, C2_OUT -> {
                s.add(new BlueprintPartSlot(0, 1, 0, ConverterBlockRole.CASING, ID_CONV_CASING));
                s.add(new BlueprintPartSlot(0, 0, 1, ConverterBlockRole.CASING, ID_CONV_CASING));
                s.add(new BlueprintPartSlot(0, 1, 1, ConverterBlockRole.GRID_PORT, bushingId));
                s.add(new BlueprintPartSlot(-1, 0, 1, ConverterBlockRole.RADIATOR, ID_TRAFO_RAD));
                s.add(new BlueprintPartSlot(1, 0, 1, ConverterBlockRole.RADIATOR, ID_TRAFO_RAD));
                s.add(new BlueprintPartSlot(0, 0, 2, ConverterBlockRole.FE_PORT, ID_FE_PORT));
            }
            case C3_IN, C3_OUT -> {
                s.add(new BlueprintPartSlot(0, 1, 0, ConverterBlockRole.CASING, ID_CONV_CASING));
                s.add(new BlueprintPartSlot(0, 0, 1, ConverterBlockRole.CASING, ID_CONV_CASING));
                s.add(new BlueprintPartSlot(0, 1, 1, ConverterBlockRole.CASING, ID_CONV_CASING));
                s.add(new BlueprintPartSlot(0, 0, 2, ConverterBlockRole.CASING, ID_CONV_CASING));
                s.add(new BlueprintPartSlot(0, 1, 2, ConverterBlockRole.CASING, ID_CONV_CASING));
                s.add(new BlueprintPartSlot(0, 2, 0, ConverterBlockRole.CONSERVATOR, ID_TRAFO_CONS));
                s.add(new BlueprintPartSlot(0, 2, 1, ConverterBlockRole.GRID_PORT, bushingId));
                s.add(new BlueprintPartSlot(0, 2, 2, ConverterBlockRole.GRID_PORT, bushingId));
                s.add(new BlueprintPartSlot(-1, 0, 1, ConverterBlockRole.RADIATOR, ID_TRAFO_RAD));
                s.add(new BlueprintPartSlot(1, 0, 1, ConverterBlockRole.RADIATOR, ID_TRAFO_RAD));
                s.add(new BlueprintPartSlot(-1, 1, 1, ConverterBlockRole.ACTIVE_COOLING, ID_CONV_COOLING));
                s.add(new BlueprintPartSlot(1, 1, 1, ConverterBlockRole.ACTIVE_COOLING, ID_CONV_COOLING));
                s.add(new BlueprintPartSlot(0, 0, 3, ConverterBlockRole.FE_PORT, ID_FE_PORT));
            }
            case C4_IN, C4_OUT -> {
                s.add(new BlueprintPartSlot(0, 1, 0, ConverterBlockRole.CASING, ID_CONV_CASING));
                for (int z = 1; z <= 3; z++) {
                    s.add(new BlueprintPartSlot(0, 0, z, ConverterBlockRole.CASING, ID_CONV_CASING));
                    s.add(new BlueprintPartSlot(0, 1, z, ConverterBlockRole.CASING, ID_CONV_CASING));
                }
                s.add(new BlueprintPartSlot(-1, 2, 0, ConverterBlockRole.CONSERVATOR, ID_TRAFO_CONS));
                s.add(new BlueprintPartSlot(0, 2, 0, ConverterBlockRole.CONSERVATOR, ID_TRAFO_CONS));
                s.add(new BlueprintPartSlot(1, 2, 0, ConverterBlockRole.CONSERVATOR, ID_TRAFO_CONS));
                for (int z = 1; z <= 3; z++) {
                    s.add(new BlueprintPartSlot(0, 2, z, ConverterBlockRole.GRID_PORT, bushingId));
                }
                for (int side : new int[]{-1, 1}) {
                    s.add(new BlueprintPartSlot(side, 0, 1, ConverterBlockRole.RADIATOR, ID_TRAFO_RAD));
                    s.add(new BlueprintPartSlot(side, 0, 2, ConverterBlockRole.ACTIVE_COOLING, ID_CONV_COOLING));
                    s.add(new BlueprintPartSlot(side, 0, 3, ConverterBlockRole.RADIATOR, ID_TRAFO_RAD));
                    s.add(new BlueprintPartSlot(side, 1, 1, ConverterBlockRole.RADIATOR, ID_TRAFO_RAD));
                    s.add(new BlueprintPartSlot(side, 1, 2, ConverterBlockRole.ACTIVE_COOLING, ID_CONV_COOLING));
                    s.add(new BlueprintPartSlot(side, 1, 3, ConverterBlockRole.RADIATOR, ID_TRAFO_RAD));
                }
                s.add(new BlueprintPartSlot(0, 0, 4, ConverterBlockRole.FE_PORT, ID_FE_PORT));
                s.add(new BlueprintPartSlot(0, 1, 4, ConverterBlockRole.FE_PORT, ID_FE_PORT));
            }
            case C5_IN, C5_OUT -> {
                for (int x = -1; x <= 1; x++) {
                    for (int z = 0; z <= 3; z++) {
                        for (int y = 0; y <= 1; y++) {
                            if (x == 0 && y == 0 && z == 0) continue;
                            s.add(new BlueprintPartSlot(x, y, z, ConverterBlockRole.CASING, ID_CONV_CASING));
                        }
                    }
                }
                for (int x = -1; x <= 1; x++) {
                    s.add(new BlueprintPartSlot(x, 2, 0, ConverterBlockRole.CONSERVATOR, ID_TRAFO_CONS));
                }
                for (int z = 1; z <= 3; z++) {
                    s.add(new BlueprintPartSlot(-1, 2, z, ConverterBlockRole.GRID_PORT, bushingId));
                    s.add(new BlueprintPartSlot(0, 2, z, ConverterBlockRole.CASING, ID_CONV_CASING));
                    s.add(new BlueprintPartSlot(1, 2, z, ConverterBlockRole.GRID_PORT, bushingId));
                }
                for (int side : new int[]{-2, 2}) {
                    s.add(new BlueprintPartSlot(side, 0, 1, ConverterBlockRole.ACTIVE_COOLING, ID_CONV_COOLING));
                    s.add(new BlueprintPartSlot(side, 0, 2, ConverterBlockRole.RADIATOR, ID_TRAFO_RAD));
                    s.add(new BlueprintPartSlot(side, 0, 3, ConverterBlockRole.ACTIVE_COOLING, ID_CONV_COOLING));
                    s.add(new BlueprintPartSlot(side, 1, 1, ConverterBlockRole.ACTIVE_COOLING, ID_CONV_COOLING));
                    s.add(new BlueprintPartSlot(side, 1, 2, ConverterBlockRole.RADIATOR, ID_TRAFO_RAD));
                    s.add(new BlueprintPartSlot(side, 1, 3, ConverterBlockRole.ACTIVE_COOLING, ID_CONV_COOLING));
                }
                s.add(new BlueprintPartSlot(-1, 0, 4, ConverterBlockRole.FE_PORT, ID_FE_PORT));
                s.add(new BlueprintPartSlot(0, 0, 4, ConverterBlockRole.FE_PORT, ID_FE_PORT));
                s.add(new BlueprintPartSlot(1, 0, 4, ConverterBlockRole.FE_PORT, ID_FE_PORT));
                s.add(new BlueprintPartSlot(0, 1, 4, ConverterBlockRole.CASING, ID_CONV_CASING));
            }
        }
        return s;
    }
}
