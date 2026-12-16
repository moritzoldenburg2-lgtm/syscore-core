package de.mts.syscore.core.power;

import de.mts.syscore.core.api.NodePos;
import de.mts.syscore.core.multiblock.MultiblockPattern;
import de.mts.syscore.core.multiblock.PatternRequirement;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Single source of truth for all 6 Power Transformer multiblock blueprints (T1..T6),
 * ported from Syscore-unfinished- and wired directly to {@link MultiblockPattern} for {@code syscore-grid} + AR Vision.
 */
public final class TransformerBlueprints {

    public record TrafoSlot(
            int right,
            int up,
            int back,
            TransformerBlockRole role,
            TransformerTier coreTier,
            VoltageTier bushingVoltage,
            String blockId
    ) {
    }

    private static final String ID_MASTER = "syscore:transformer_control_cabinet";
    private static final String ID_TANK = "syscore:transformer_tank_casing";
    private static final String ID_ONAN = "syscore:transformer_radiator_onan";
    private static final String ID_ONAF = "syscore:transformer_fan_onaf";
    private static final String ID_OFAF = "syscore:transformer_pump_ofaf";
    private static final String ID_CONSERVATOR = "syscore:transformer_conservator";
    private static final String ID_BUCHHOLZ = "syscore:transformer_buchholz_valve";

    private static final Map<TransformerTier, List<TrafoSlot>> TEMPLATES = new EnumMap<>(TransformerTier.class);

    static {
        for (TransformerTier t : TransformerTier.values()) {
            TEMPLATES.put(t, Collections.unmodifiableList(buildTemplate(t)));
        }
    }

    private TransformerBlueprints() {
    }

    public static String coreBlockId(TransformerTier tier) {
        return "syscore:transformer_core_" + tier.name().toLowerCase();
    }

    public static String bushingBlockId(VoltageTier v) {
        return ConverterBlueprints.bushingBlockIdForVoltage(v);
    }

    public static List<TrafoSlot> slotsFor(TransformerTier tier) {
        return TEMPLATES.getOrDefault(tier, List.of());
    }

    public static MultiblockPattern toMultiblockPattern(TransformerTier tier) {
        List<TrafoSlot> slots = slotsFor(tier);
        List<PatternRequirement> reqs = new ArrayList<>(slots.size());
        int minX = 0, maxX = 0, maxY = 0, maxZ = 0;
        for (TrafoSlot s : slots) {
            minX = Math.min(minX, s.right());
            maxX = Math.max(maxX, s.right());
            maxY = Math.max(maxY, s.up());
            maxZ = Math.max(maxZ, s.back());
            reqs.add(new PatternRequirement(
                    new NodePos(s.right(), s.up(), s.back()),
                    Set.of(s.blockId()),
                    s.blockId(),
                    s.role() == TransformerBlockRole.CONTROL_MASTER,
                    s.role() == TransformerBlockRole.BUSHING,
                    Map.of()
            ));
        }
        return new MultiblockPattern(
                ID_MASTER + "_" + tier.name().toLowerCase(),
                Math.max(1, maxX - minX + 1),
                Math.max(1, maxY + 1),
                Math.max(1, maxZ + 1),
                reqs
        );
    }

    private static TrafoSlot tank(int r, int u, int b) {
        return new TrafoSlot(r, u, b, TransformerBlockRole.TANK_CASING, null, null, ID_TANK);
    }

    private static TrafoSlot core(int r, int u, int b, TransformerTier t) {
        return new TrafoSlot(r, u, b, TransformerBlockRole.CORE_WINDING, t, null, coreBlockId(t));
    }

    private static TrafoSlot bushing(int r, int u, int b, VoltageTier v) {
        return new TrafoSlot(r, u, b, TransformerBlockRole.BUSHING, null, v, bushingBlockId(v));
    }

    private static TrafoSlot part(int r, int u, int b, TransformerBlockRole role, String id) {
        return new TrafoSlot(r, u, b, role, null, null, id);
    }

    private static List<TrafoSlot> buildTemplate(TransformerTier tier) {
        Map<String, TrafoSlot> grid = new LinkedHashMap<>();
        Consumer<TrafoSlot> put = s -> grid.put(s.right() + "," + s.up() + "," + s.back(), s);

        switch (tier) {
            case T1 -> {
                put.accept(new TrafoSlot(0, 0, 0, TransformerBlockRole.CONTROL_MASTER, null, null, ID_MASTER));
                put.accept(core(0, 0, 1, tier));
                put.accept(bushing(0, 1, 0, tier.highSide()));
                put.accept(bushing(0, 1, 1, tier.lowSide()));
                put.accept(part(-1, 0, 1, TransformerBlockRole.RADIATOR_ONAN, ID_ONAN));
                put.accept(part(1, 0, 1, TransformerBlockRole.RADIATOR_ONAN, ID_ONAN));
            }
            case T2 -> {
                put.accept(new TrafoSlot(0, 0, 0, TransformerBlockRole.CONTROL_MASTER, null, null, ID_MASTER));
                put.accept(part(-1, 0, 0, TransformerBlockRole.RADIATOR_ONAN, ID_ONAN));
                put.accept(core(-1, 0, 1, tier));
                put.accept(core(0, 0, 1, tier));
                put.accept(part(-1, 1, 1, TransformerBlockRole.RADIATOR_ONAN, ID_ONAN));
                put.accept(bushing(-1, 1, 0, tier.highSide()));
                put.accept(bushing(0, 1, 0, tier.lowSide()));
                put.accept(bushing(0, 1, 1, tier.lowSide()));
            }
            case T3 -> {
                put.accept(part(-1, 0, 0, TransformerBlockRole.RADIATOR_ONAN, ID_ONAN));
                put.accept(new TrafoSlot(0, 0, 0, TransformerBlockRole.CONTROL_MASTER, null, null, ID_MASTER));
                put.accept(part(1, 0, 0, TransformerBlockRole.RADIATOR_ONAN, ID_ONAN));
                put.accept(core(-1, 0, 1, tier));
                put.accept(part(0, 0, 1, TransformerBlockRole.BUCHHOLZ_VALVE, ID_BUCHHOLZ));
                put.accept(core(1, 0, 1, tier));
                put.accept(part(-1, 1, 0, TransformerBlockRole.CONSERVATOR, ID_CONSERVATOR));
                put.accept(part(0, 1, 0, TransformerBlockRole.CONSERVATOR, ID_CONSERVATOR));
                put.accept(bushing(1, 1, 0, tier.highSide()));
                put.accept(bushing(-1, 1, 1, tier.lowSide()));
                put.accept(bushing(0, 1, 1, tier.lowSide()));
                put.accept(bushing(1, 1, 1, tier.lowSide()));
            }
            case T4 -> {
                for (int r = -1; r <= 1; r++) {
                    for (int u = 0; u <= 1; u++) {
                        for (int b = 0; b <= 2; b++) put.accept(tank(r, u, b));
                    }
                }
                put.accept(new TrafoSlot(0, 0, 0, TransformerBlockRole.CONTROL_MASTER, null, null, ID_MASTER));
                put.accept(core(0, 0, 1, tier));
                put.accept(core(0, 1, 1, tier));
                put.accept(part(-1, 0, 1, TransformerBlockRole.RADIATOR_ONAN, ID_ONAN));
                put.accept(part(1, 0, 1, TransformerBlockRole.RADIATOR_ONAN, ID_ONAN));
                put.accept(part(-1, 1, 1, TransformerBlockRole.FAN_ONAF, ID_ONAF));
                put.accept(part(1, 1, 1, TransformerBlockRole.FAN_ONAF, ID_ONAF));
                put.accept(part(0, 1, 2, TransformerBlockRole.BUCHHOLZ_VALVE, ID_BUCHHOLZ));
                put.accept(part(-1, 2, 0, TransformerBlockRole.CONSERVATOR, ID_CONSERVATOR));
                put.accept(part(0, 2, 0, TransformerBlockRole.CONSERVATOR, ID_CONSERVATOR));
                put.accept(bushing(-1, 2, 1, tier.highSide()));
                put.accept(bushing(1, 2, 1, tier.highSide()));
                put.accept(bushing(-1, 2, 2, tier.lowSide()));
                put.accept(bushing(0, 2, 2, tier.lowSide()));
                put.accept(bushing(1, 2, 2, tier.lowSide()));
            }
            case T5 -> {
                for (int r = -2; r <= 2; r++) {
                    for (int u = 0; u <= 2; u++) {
                        for (int b = 0; b <= 3; b++) put.accept(tank(r, u, b));
                    }
                }
                put.accept(new TrafoSlot(0, 0, 0, TransformerBlockRole.CONTROL_MASTER, null, null, ID_MASTER));
                for (int r = -1; r <= 1; r++) {
                    for (int u = 0; u <= 1; u++) {
                        for (int b = 1; b <= 2; b++) put.accept(core(r, u, b, tier));
                    }
                }
                for (int side : new int[]{-2, 2}) {
                    for (int b = 1; b <= 2; b++) {
                        put.accept(part(side, 0, b, TransformerBlockRole.RADIATOR_ONAN, ID_ONAN));
                        put.accept(part(side, 1, b, TransformerBlockRole.RADIATOR_ONAN, ID_ONAN));
                        put.accept(part(side, 2, b, TransformerBlockRole.FAN_ONAF, ID_ONAF));
                    }
                }
                put.accept(part(0, 2, 3, TransformerBlockRole.BUCHHOLZ_VALVE, ID_BUCHHOLZ));
                for (int r = -1; r <= 1; r++) {
                    put.accept(part(r, 3, 0, TransformerBlockRole.CONSERVATOR, ID_CONSERVATOR));
                    put.accept(bushing(r, 3, 1, tier.highSide()));
                }
                for (int r = -2; r <= 2; r++) {
                    put.accept(bushing(r, 3, 3, tier.lowSide()));
                }
            }
            case T6 -> {
                for (int r = -3; r <= 3; r++) {
                    for (int u = 0; u <= 3; u++) {
                        for (int b = 0; b <= 4; b++) put.accept(tank(r, u, b));
                    }
                }
                put.accept(new TrafoSlot(0, 0, 0, TransformerBlockRole.CONTROL_MASTER, null, null, ID_MASTER));
                for (int r = -2; r <= 2; r++) {
                    for (int u = 0; u <= 2; u++) {
                        for (int b = 1; b <= 3; b++) put.accept(core(r, u, b, tier));
                    }
                }
                for (int side : new int[]{-3, 3}) {
                    for (int b = 1; b <= 3; b++) {
                        put.accept(part(side, 0, b, TransformerBlockRole.PUMP_OFAF, ID_OFAF));
                        put.accept(part(side, 1, b, TransformerBlockRole.RADIATOR_ONAN, ID_ONAN));
                        put.accept(part(side, 2, b, TransformerBlockRole.FAN_ONAF, ID_ONAF));
                    }
                }
                put.accept(part(-2, 0, 4, TransformerBlockRole.PUMP_OFAF, ID_OFAF));
                put.accept(part(2, 0, 4, TransformerBlockRole.PUMP_OFAF, ID_OFAF));
                put.accept(part(-1, 3, 4, TransformerBlockRole.BUCHHOLZ_VALVE, ID_BUCHHOLZ));
                put.accept(part(1, 3, 4, TransformerBlockRole.BUCHHOLZ_VALVE, ID_BUCHHOLZ));
                for (int r = -2; r <= 2; r++) {
                    put.accept(part(r, 4, 0, TransformerBlockRole.CONSERVATOR, ID_CONSERVATOR));
                    put.accept(bushing(r, 4, 2, tier.highSide()));
                }
                for (int r = -3; r <= 3; r++) {
                    put.accept(bushing(r, 4, 4, tier.lowSide()));
                }
            }
        }
        return new ArrayList<>(grid.values());
    }
}
