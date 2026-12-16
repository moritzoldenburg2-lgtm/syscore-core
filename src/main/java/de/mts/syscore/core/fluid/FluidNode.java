package de.mts.syscore.core.fluid;

import java.util.Set;

/**
 * Pure-Java participant in a SysCore fluid topology graph.
 */
public interface FluidNode {

    enum FluidRole {
        SOURCE,
        SINK,
        PIPE,
        PASSIVE_STORAGE,
        ACTIVE_IO
    }

    String getNodeId();

    FluidRole getRole();

    String getFluidId();

    int getAvailableOrDemandMbPerTick();

    double getPressureBar();

    double getTemperatureK();

    Set<String> getChemicalFlags();

    FluidPipeSpec getPipeSpec();
}
