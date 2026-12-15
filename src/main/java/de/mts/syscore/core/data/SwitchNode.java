package de.mts.syscore.core.data;

import de.mts.syscore.SysCoreConstants;
import de.mts.syscore.core.api.ControlEndpoint;
import de.mts.syscore.core.api.LockoutReason;
import de.mts.syscore.core.api.TelemetryNode;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Managed L2 switch node capable of fanning out 3+ point-to-point data links up to its backplane capacity.
 */
public class SwitchNode implements DataDeviceNode {

    public record PortTableEntry(
            String portId,
            String deviceId,
            int vlanId,
            double requiredMbps,
            double pathLatencyMs,
            LockoutReason status
    ) {
    }

    private final String nodeId;
    private final double backplaneCapacityMbps;
    private final double hopLatencyMs;
    private final int managementVlanId;
    private final Map<String, Integer> portVlans = new LinkedHashMap<>();
    private List<PortTableEntry> portTable = Collections.emptyList();

    public SwitchNode(String nodeId) {
        this(nodeId, SysCoreConstants.CORE_SWITCH_BACKPLANE_MBPS, 0.5, 1);
    }

    public SwitchNode(String nodeId, double backplaneCapacityMbps, double hopLatencyMs, int managementVlanId) {
        this.nodeId = Objects.requireNonNull(nodeId, "nodeId");
        if (backplaneCapacityMbps <= 0.0) {
            throw new IllegalArgumentException("backplaneCapacityMbps must be > 0");
        }
        if (hopLatencyMs < 0.0) {
            throw new IllegalArgumentException("hopLatencyMs must be >= 0");
        }
        this.backplaneCapacityMbps = backplaneCapacityMbps;
        this.hopLatencyMs = hopLatencyMs;
        this.managementVlanId = managementVlanId;
    }

    public double getBackplaneCapacityMbps() {
        return backplaneCapacityMbps;
    }

    public double getHopLatencyMs() {
        return hopLatencyMs;
    }

    public void setPortVlan(String portId, int vlanId) {
        Objects.requireNonNull(portId, "portId");
        portVlans.put(portId, vlanId);
    }

    public Map<String, Integer> getPortVlans() {
        return Collections.unmodifiableMap(portVlans);
    }

    public List<PortTableEntry> getPortTable() {
        return portTable;
    }

    public void updatePortTable(List<PortTableEntry> entries) {
        Objects.requireNonNull(entries, "entries");
        this.portTable = Collections.unmodifiableList(new ArrayList<>(entries));
    }

    @Override
    public String getNodeId() {
        return nodeId;
    }

    @Override
    public DataRole getRole() {
        return DataRole.SWITCH;
    }

    @Override
    public int getVlanId() {
        return managementVlanId;
    }

    @Override
    public double getRequiredBandwidthMbps() {
        return 0.0;
    }

    @Override
    public TrafficClass getTrafficClass() {
        return TrafficClass.CONTROL;
    }

    @Override
    public double getMaxAllowedLatencyMs() {
        return Double.POSITIVE_INFINITY;
    }

    @Override
    public Optional<TelemetryNode> asTelemetry() {
        return Optional.empty();
    }

    @Override
    public Optional<ControlEndpoint> asControl() {
        return Optional.empty();
    }
}
