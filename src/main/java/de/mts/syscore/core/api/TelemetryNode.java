package de.mts.syscore.core.api;

import java.util.Map;

/**
 * Read-only telemetry contract exposed by SysCore machines and infrastructure nodes.
 */
public interface TelemetryNode {
    String getNodeId();

    Map<String, Double> getMetrics();

    LockoutReason getLockoutReason();

    MachineState getMachineState();
}
