package de.mts.syscore.core.data;

import de.mts.syscore.core.api.ControlEndpoint;
import de.mts.syscore.core.api.TelemetryNode;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * L3 inter-VLAN router node with directional telemetry-read and control-write ACL rules.
 */
public class RouterNode implements DataDeviceNode {

    public record VlanRouteRule(
            int sourceVlan,
            int targetVlan,
            boolean allowTelemetryRead,
            boolean allowControlWrite
    ) {
    }

    private final String nodeId;
    private final double hopLatencyMs;
    private final int managementVlanId;
    private final List<VlanRouteRule> rules = new ArrayList<>();

    public RouterNode(String nodeId) {
        this(nodeId, 1.5, 1);
    }

    public RouterNode(String nodeId, double hopLatencyMs, int managementVlanId) {
        this.nodeId = Objects.requireNonNull(nodeId, "nodeId");
        if (hopLatencyMs < 0.0) {
            throw new IllegalArgumentException("hopLatencyMs must be >= 0");
        }
        this.hopLatencyMs = hopLatencyMs;
        this.managementVlanId = managementVlanId;
    }

    public double getHopLatencyMs() {
        return hopLatencyMs;
    }

    public void addRule(VlanRouteRule rule) {
        Objects.requireNonNull(rule, "rule");
        rules.add(rule);
    }

    public List<VlanRouteRule> getRules() {
        return Collections.unmodifiableList(rules);
    }

    public boolean canRead(int fromVlan, int toVlan) {
        if (fromVlan == toVlan) {
            return true;
        }
        for (VlanRouteRule rule : rules) {
            if (rule.sourceVlan() == fromVlan && rule.targetVlan() == toVlan && rule.allowTelemetryRead()) {
                return true;
            }
        }
        return false;
    }

    public boolean canControl(int fromVlan, int toVlan) {
        if (fromVlan == toVlan) {
            return true;
        }
        for (VlanRouteRule rule : rules) {
            if (rule.sourceVlan() == fromVlan && rule.targetVlan() == toVlan && rule.allowControlWrite()) {
                return true;
            }
        }
        return false;
    }

    @Override
    public String getNodeId() {
        return nodeId;
    }

    @Override
    public DataRole getRole() {
        return DataRole.ROUTER;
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
