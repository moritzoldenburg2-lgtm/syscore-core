package de.mts.syscore.core.data;

import de.mts.syscore.api.ControlEndpoint;
import de.mts.syscore.api.TelemetryNode;

import java.util.Optional;

/**
 * Pure-Java participant in a SysCore data topology graph.
 */
public interface DataDeviceNode {

    enum DataRole {
        CABLE,
        ENDPOINT,
        SWITCH,
        ROUTER
    }

    String getNodeId();

    DataRole getRole();

    int getVlanId();

    double getRequiredBandwidthMbps();

    TrafficClass getTrafficClass();

    double getMaxAllowedLatencyMs();

    Optional<TelemetryNode> asTelemetry();

    Optional<ControlEndpoint> asControl();
}
