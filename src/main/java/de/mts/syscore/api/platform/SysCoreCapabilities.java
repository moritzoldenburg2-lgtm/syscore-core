package de.mts.syscore.api.platform;

import de.mts.syscore.SysCoreConstants;
import de.mts.syscore.api.ApiStatus;
import de.mts.syscore.api.power.IPowerEndpoint;
import de.mts.syscore.api.power.IPowerSource;
import de.mts.syscore.api.power.ILotoLockable;
import de.mts.syscore.api.power.ITelemetryProvider;
import de.mts.syscore.api.tool.IToolInteractable;
import de.mts.syscore.core.data.DataDeviceNode;
import de.mts.syscore.core.data.DataSolveResult;
import de.mts.syscore.core.fluid.FluidNode;
import de.mts.syscore.core.power.PowerNode;
import de.mts.syscore.core.power.PowerSolveResult;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.capabilities.BlockCapability;
import org.jetbrains.annotations.Nullable;

/**
 * Official public NeoForge 26.1.2 {@link BlockCapability} contracts for SysCore Core and all Star-Topology Add-ons
 * ({@code syscore-industry}, {@code syscore-grid}, {@code syscore-it}, {@code syscore-logistics}).
 *
 * <p>Any Core or Add-on block registering {@link #POWER_NODE}, {@link #DATA_NODE}, or {@link #FLUID_NODE}
 * automatically connects to SysCore 400V cables, 1 Gbps data cables, network switches, and fluid/gas pipes
 * without requiring {@code instanceof} checks inside {@code WorldNetworkBridge}.
 */
@ApiStatus.Stable
public final class SysCoreCapabilities {

    public static final BlockCapability<PowerNode, @Nullable Direction> POWER_NODE =
            BlockCapability.createSided(
                    Identifier.fromNamespaceAndPath(SysCoreConstants.MOD_ID, "power_node"),
                    PowerNode.class
            );

    public static final BlockCapability<DataDeviceNode, @Nullable Direction> DATA_NODE =
            BlockCapability.createSided(
                    Identifier.fromNamespaceAndPath(SysCoreConstants.MOD_ID, "data_node"),
                    DataDeviceNode.class
            );

    public static final BlockCapability<FluidNode, @Nullable Direction> FLUID_NODE =
            BlockCapability.createSided(
                    Identifier.fromNamespaceAndPath(SysCoreConstants.MOD_ID, "fluid_node"),
                    FluidNode.class
            );

    /** Unified power participant (sources, consumers, transformers, cabinets, UPS, BESS). */
    public static final BlockCapability<IPowerEndpoint, @Nullable Direction> POWER_ENDPOINT =
            BlockCapability.createSided(
                    Identifier.fromNamespaceAndPath(SysCoreConstants.MOD_ID, "power_endpoint"),
                    IPowerEndpoint.class
            );

    /** Feeding block with solver priority. */
    public static final BlockCapability<IPowerSource, @Nullable Direction> POWER_SOURCE =
            BlockCapability.createSided(
                    Identifier.fromNamespaceAndPath(SysCoreConstants.MOD_ID, "power_source"),
                    IPowerSource.class
            );

    /** Lock-out/tag-out maintenance lock. */
    public static final BlockCapability<ILotoLockable, @Nullable Direction> LOTO_LOCKABLE =
            BlockCapability.createSided(
                    Identifier.fromNamespaceAndPath(SysCoreConstants.MOD_ID, "loto_lockable"),
                    ILotoLockable.class
            );

    /** Typed telemetry snapshot for multimeter, Jade and SCADA. */
    public static final BlockCapability<ITelemetryProvider, @Nullable Direction> TELEMETRY_PROVIDER =
            BlockCapability.createSided(
                    Identifier.fromNamespaceAndPath(SysCoreConstants.MOD_ID, "telemetry_provider"),
                    ITelemetryProvider.class
            );

    /** Tool interaction contract (wrench, multimeter, ...). */
    public static final BlockCapability<IToolInteractable, @Nullable Direction> TOOL_INTERACTABLE =
            BlockCapability.createSided(
                    Identifier.fromNamespaceAndPath(SysCoreConstants.MOD_ID, "tool_interactable"),
                    IToolInteractable.class
            );

    /**
     * Optional platform callback implemented by {@link PowerNode} implementations (or their owning BlockEntities)
     * to receive Zero-Tick {@link PowerSolveResult} updates and supply real energy when acting as a {@code SOURCE}.
     */
    public interface PowerNetworkListener {
        default void applyPowerSolveResult(PowerSolveResult result) {
        }

        /**
         * Called on active {@link PowerNode.PowerRole#SOURCE} nodes when downstream consumers draw active power.
         *
         * @param feEquivalentRequested FE-equivalent energy requested for the current work tick
         * @return FE-equivalent energy actually supplied (if {@code < feEquivalentRequested}, the source starved)
         */
        default int drainSourceEnergyFe(int feEquivalentRequested) {
            return feEquivalentRequested;
        }

        default boolean hasAvailableSourceEnergy() {
            return true;
        }
    }

    /**
     * Optional platform callback implemented by {@link DataDeviceNode} endpoints/cables/switches to receive
     * Zero-Tick {@link DataSolveResult} diagnostics (link load, latency, VLAN visibility, {@code CABLE_SPLIT_ERROR},
     * {@code BANDWIDTH_OVERLOAD}, {@code SWITCH_OVERLOAD}).
     */
    public interface DataNetworkListener {
        void applyDataSolveResult(DataSolveResult result, double localLoadMbps, double localCapacityMbps, double localLatencyMs);
    }

    private SysCoreCapabilities() {
    }
}
