package de.mts.syscore.core.power;

import de.mts.syscore.api.power.PhaseConfig;
import de.mts.syscore.api.power.PowerSpec;

import de.mts.syscore.api.ControlEndpoint;
import de.mts.syscore.api.LockoutReason;
import de.mts.syscore.api.MachineState;
import de.mts.syscore.api.ModularBay;
import de.mts.syscore.api.TelemetryNode;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Variant A cabinet busbar node with shared input bus, per-output-port middleware chains,
 * per-port phase assignments, DIN_RAIL modular slots, and telemetry reporting.
 */
public class BusbarNode implements PowerNode, ModularBay, TelemetryNode, ControlEndpoint {

    private final String nodeId;
    private final PowerSpec powerSpec;
    private final FrequencyProfile frequencyProfile;
    private final int dinRailSlots;

    private final List<String> inputPorts = new ArrayList<>();
    private final Map<String, List<NodeMiddleware>> outputMiddlewares = new LinkedHashMap<>();
    private final Map<String, PhaseConfig> outputPhaseAssignments = new LinkedHashMap<>();
    private final Map<Integer, String> installedModules = new LinkedHashMap<>();

    private boolean enabled = true;
    private LockoutReason lockoutReason = LockoutReason.NONE;
    private MachineState machineState = MachineState.IDLE;

    private double lastVoltageV = 0.0;
    private double lastFrequencyHz = 0.0;
    private double lastPhaseL1A = 0.0;
    private double lastPhaseL2A = 0.0;
    private double lastPhaseL3A = 0.0;

    public BusbarNode(String nodeId, PowerSpec powerSpec, FrequencyProfile frequencyProfile, int dinRailSlots) {
        this.nodeId = Objects.requireNonNull(nodeId, "nodeId");
        this.powerSpec = Objects.requireNonNull(powerSpec, "powerSpec");
        this.frequencyProfile = Objects.requireNonNull(frequencyProfile, "frequencyProfile");
        if (dinRailSlots < 0) {
            throw new IllegalArgumentException("dinRailSlots must be >= 0");
        }
        this.dinRailSlots = dinRailSlots;
    }

    public void addInputPort(String portId) {
        Objects.requireNonNull(portId, "portId");
        if (!inputPorts.contains(portId)) {
            inputPorts.add(portId);
        }
    }

    public List<String> getInputPorts() {
        return Collections.unmodifiableList(inputPorts);
    }

    public void configureOutputPort(String portId, PhaseConfig phase) {
        Objects.requireNonNull(portId, "portId");
        Objects.requireNonNull(phase, "phase");
        outputPhaseAssignments.put(portId, phase);
        outputMiddlewares.computeIfAbsent(portId, k -> new ArrayList<>());
    }

    public void addOutputMiddleware(String portId, NodeMiddleware middleware) {
        Objects.requireNonNull(portId, "portId");
        Objects.requireNonNull(middleware, "middleware");
        outputPhaseAssignments.putIfAbsent(portId, powerSpec.phaseConfig());
        outputMiddlewares.computeIfAbsent(portId, k -> new ArrayList<>()).add(middleware);
    }

    public Map<String, List<NodeMiddleware>> getOutputMiddlewares() {
        Map<String, List<NodeMiddleware>> copy = new LinkedHashMap<>();
        for (Map.Entry<String, List<NodeMiddleware>> e : outputMiddlewares.entrySet()) {
            copy.put(e.getKey(), Collections.unmodifiableList(e.getValue()));
        }
        return Collections.unmodifiableMap(copy);
    }

    public PhaseConfig getOutputPhase(String portId) {
        return outputPhaseAssignments.getOrDefault(portId, powerSpec.phaseConfig());
    }

    public Map<String, PhaseConfig> getOutputPhaseAssignments() {
        return Collections.unmodifiableMap(outputPhaseAssignments);
    }

    public LockoutReason evaluateMiddlewares(double voltageV, double ampsL1, double ampsL2, double ampsL3) {
        if (!enabled) {
            return LockoutReason.MANUAL_TRIP;
        }
        for (Map.Entry<String, List<NodeMiddleware>> entry : outputMiddlewares.entrySet()) {
            String portId = entry.getKey();
            PhaseConfig phase = getOutputPhase(portId);
            double portCurrent = switch (phase) {
                case L1 -> ampsL1;
                case L2 -> ampsL2;
                case L3 -> ampsL3;
                case THREE_PHASE_N -> Math.max(ampsL1, Math.max(ampsL2, ampsL3));
                case DC -> ampsL1 + ampsL2 + ampsL3;
            };
            for (NodeMiddleware middleware : entry.getValue()) {
                LockoutReason reason = middleware.evaluateTrip(voltageV, portCurrent, phase);
                if (reason != LockoutReason.NONE) {
                    this.lockoutReason = reason;
                    this.machineState = MachineState.TRIPPED;
                    return reason;
                }
            }
        }
        return LockoutReason.NONE;
    }

    public void updateTelemetry(double voltageV, double frequencyHz, double ampsL1, double ampsL2, double ampsL3, LockoutReason reason) {
        this.lastVoltageV = voltageV;
        this.lastFrequencyHz = frequencyHz;
        this.lastPhaseL1A = ampsL1;
        this.lastPhaseL2A = ampsL2;
        this.lastPhaseL3A = ampsL3;
        this.lockoutReason = Objects.requireNonNull(reason, "reason");
        if (reason != LockoutReason.NONE) {
            this.machineState = (reason == LockoutReason.OVERCURRENT) ? MachineState.TRIPPED : MachineState.LOCKOUT;
        } else if (!enabled) {
            this.machineState = MachineState.IDLE;
        } else {
            this.machineState = (ampsL1 + ampsL2 + ampsL3 > 0.0 || voltageV > 0.0) ? MachineState.RUNNING : MachineState.IDLE;
        }
    }

    @Override
    public String getNodeId() {
        return nodeId;
    }

    @Override
    public PowerRole getRole() {
        return PowerRole.BUSBAR;
    }

    @Override
    public PowerSpec getPowerSpec() {
        return powerSpec;
    }

    @Override
    public FrequencyProfile getFrequencyProfile() {
        return frequencyProfile;
    }

    @Override
    public double getActivePowerWatts() {
        return 0.0;
    }

    @Override
    public double getActualFrequencyHz() {
        return lastFrequencyHz;
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }

    @Override
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        if (!enabled && lockoutReason == LockoutReason.NONE) {
            this.machineState = MachineState.IDLE;
        }
    }

    @Override
    public boolean resetLockout() {
        for (List<NodeMiddleware> chain : outputMiddlewares.values()) {
            for (NodeMiddleware mw : chain) {
                mw.reset();
            }
        }
        this.lockoutReason = LockoutReason.NONE;
        this.machineState = enabled ? MachineState.IDLE : MachineState.IDLE;
        return true;
    }

    @Override
    public String getBayType() {
        return "DIN_RAIL";
    }

    @Override
    public int getSlotCapacity() {
        return dinRailSlots;
    }

    @Override
    public Optional<String> getModuleId(int slot) {
        return Optional.ofNullable(installedModules.get(slot));
    }

    @Override
    public boolean installModule(int slot, String moduleId) {
        Objects.requireNonNull(moduleId, "moduleId");
        if (slot < 0 || slot >= dinRailSlots || installedModules.containsKey(slot)) {
            return false;
        }
        installedModules.put(slot, moduleId);
        return true;
    }

    @Override
    public boolean removeModule(int slot) {
        return installedModules.remove(slot) != null;
    }

    @Override
    public Map<Integer, String> getInstalledModules() {
        return Collections.unmodifiableMap(installedModules);
    }

    @Override
    public Map<String, Double> getMetrics() {
        Map<String, Double> metrics = new LinkedHashMap<>();
        metrics.put("voltage", lastVoltageV);
        metrics.put("totalAmps", lastPhaseL1A + lastPhaseL2A + lastPhaseL3A);
        metrics.put("phaseL1A", lastPhaseL1A);
        metrics.put("phaseL2A", lastPhaseL2A);
        metrics.put("phaseL3A", lastPhaseL3A);
        metrics.put("frequencyHz", lastFrequencyHz);
        return Collections.unmodifiableMap(metrics);
    }

    @Override
    public LockoutReason getLockoutReason() {
        return lockoutReason;
    }

    @Override
    public MachineState getMachineState() {
        return machineState;
    }
}
