package de.mts.syscore.core.power;

import de.mts.syscore.api.power.PowerSpec;

/**
 * Pure-Java contract for any participant in a SysCore electrical topology graph.
 */
public interface PowerNode {

    enum PowerRole {
        SOURCE,
        CONSUMER,
        CONDUIT,
        BUSBAR
    }

    String getNodeId();

    PowerRole getRole();

    PowerSpec getPowerSpec();

    FrequencyProfile getFrequencyProfile();

    double getActivePowerWatts();

    double getActualFrequencyHz();

    boolean isEnabled();
}
