package de.mts.syscore.core.power;

import java.util.ArrayList;
import java.util.List;

/**
 * Partitioned busbar section across switchgear cabinet rows (ported from Syscore-unfinished-).
 */
public record BusbarSection(
        long masterColumnPos,
        VoltageTier tier,
        CabinetFamily family,
        long[] columnPositions,
        int[] bayIndices,
        boolean gisOperational,
        boolean hasControlUps,
        boolean hasCleanScada,
        long totalMaxWatts,
        boolean loadSharingEnabled
) {
    public static List<BusbarSection> partitionRow(
            VoltageTier tier,
            CabinetFamily family,
            long[] orderedColumnPositions,
            CompiledCabinetBay[] bays
    ) {
        List<BusbarSection> sections = new ArrayList<>();
        if (bays == null || bays.length == 0 || orderedColumnPositions == null) {
            return sections;
        }

        int start = 0;
        for (int i = 0; i < bays.length; i++) {
            CompiledCabinetBay bay = bays[i];
            if (bay != null && bay.hasBusCoupler() && !bay.couplerClosed()) {
                if (i > start) {
                    addSection(sections, tier, family, orderedColumnPositions, bays, start, i - 1);
                }
                if (bay.hasFeederClamp()) {
                    addSection(sections, tier, family, orderedColumnPositions, bays, i, i);
                }
                start = i + 1;
            }
        }
        if (start < bays.length) {
            addSection(sections, tier, family, orderedColumnPositions, bays, start, bays.length - 1);
        }
        return sections;
    }

    private static void addSection(
            List<BusbarSection> sections,
            VoltageTier tier,
            CabinetFamily family,
            long[] orderedColumnPositions,
            CompiledCabinetBay[] bays,
            int start,
            int end
    ) {
        int count = end - start + 1;
        long[] cols = new long[count];
        int[] indices = new int[count];
        boolean gisOperational = (family != CabinetFamily.HV_EHV_GIS);
        boolean hasControlUps = false;
        boolean hasCleanScada = false;
        long totalMaxWatts = 0L;
        boolean anyDroop = false;

        for (int i = start; i <= end; i++) {
            cols[i - start] = orderedColumnPositions[i];
            indices[i - start] = i;

            CompiledCabinetBay bay = bays[i];
            if (bay == null) continue;
            if (bay.hasOperationalGisMonitor()) gisOperational = true;
            if (bay.hasControlUps()) hasControlUps = true;
            if (bay.scadaConnected() && !bay.emcNoisy()) hasCleanScada = true;
            if (bay.conducting()) totalMaxWatts += (long) bay.maxCurrentAmps() * tier.nominalVolts();
            if (bay.hasDroopControl() || bay.activeRectifierCount() > 0) anyDroop = true;
        }

        if (!gisOperational) {
            totalMaxWatts = 0L;
        }

        sections.add(new BusbarSection(
                cols[0], tier, family, cols, indices,
                gisOperational, hasControlUps, hasCleanScada, totalMaxWatts,
                gisOperational && anyDroop
        ));
    }
}
