package de.mts.syscore.platform.power;

import de.mts.syscore.api.LockoutReason;
import de.mts.syscore.api.platform.SysCoreCapabilities;
import de.mts.syscore.api.power.IPowerEndpoint;
import de.mts.syscore.api.power.IPowerSource;
import de.mts.syscore.api.power.ITelemetryProvider;
import de.mts.syscore.api.power.SourcePriority;
import de.mts.syscore.api.power.TelemetrySnapshot;
import de.mts.syscore.api.power.VoltageTier;
import de.mts.syscore.core.power.PowerNode;
import de.mts.syscore.platform.blockentity.AbstractSysCoreBlockEntity;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Adapts core block entities (which implement {@link PowerNode}) to the stable add-on capabilities
 * {@link SysCoreCapabilities#POWER_ENDPOINT}, {@link SysCoreCapabilities#POWER_SOURCE} and
 * {@link SysCoreCapabilities#TELEMETRY_PROVIDER}.
 */
public final class PowerCapabilityAdapters {

    private PowerCapabilityAdapters() {
    }

    /** Registers endpoint + telemetry for a consumer/conduit-like block entity. */
    public static <T extends BlockEntity & PowerNode> void registerEndpoint(RegisterCapabilitiesEvent event, BlockEntityType<T> type) {
        event.registerBlockEntity(SysCoreCapabilities.POWER_ENDPOINT, type, (be, side) -> new Endpoint(be));
        event.registerBlockEntity(SysCoreCapabilities.TELEMETRY_PROVIDER, type, (be, side) -> new Telemetry(be));
    }

    /** Registers source + endpoint + telemetry for a feeding block entity. */
    public static <T extends BlockEntity & PowerNode> void registerSource(
            RegisterCapabilitiesEvent event, BlockEntityType<T> type, SourcePriority priority) {
        registerEndpoint(event, type);
        event.registerBlockEntity(SysCoreCapabilities.POWER_SOURCE, type, (be, side) -> new Source(be, priority));
    }

    private static VoltageTier tierOf(PowerNode node) {
        double v = node.getPowerSpec().nominalVoltageV();
        VoltageTier best = VoltageTier.AC_230V;
        double bestDiff = Double.MAX_VALUE;
        for (VoltageTier t : VoltageTier.values()) {
            double diff = Math.abs(t.nominalVolts() - v);
            if (diff < bestDiff) {
                bestDiff = diff;
                best = t;
            }
        }
        return best;
    }

    private static long ratedWatts(PowerNode node) {
        var spec = node.getPowerSpec();
        return (long) (spec.nominalVoltageV() * spec.maxCurrentA() * (spec.phaseConfig().isThreePhase() ? 3.0 : 1.0));
    }

    private static class Endpoint implements IPowerEndpoint {
        final PowerNode node;

        Endpoint(PowerNode node) {
            this.node = node;
        }

        @Override
        public VoltageTier voltageTier() {
            return tierOf(node);
        }

        @Override
        public boolean canConnect(Direction side) {
            return true;
        }

        @Override
        public boolean isConducting() {
            return node.isEnabled();
        }

        @Override
        public long maxRatedWatts() {
            return ratedWatts(node);
        }

        @Override
        public long currentLoadWatts() {
            return Math.max(0L, Math.round(node.getActivePowerWatts()));
        }
    }

    private static final class Source extends Endpoint implements IPowerSource {
        private final SourcePriority priority;

        Source(PowerNode node, SourcePriority priority) {
            super(node);
            this.priority = priority;
        }

        @Override
        public SourcePriority priority() {
            return priority;
        }

        @Override
        public long availableWatts() {
            return node.isEnabled() ? Math.max(0L, maxRatedWatts() - currentLoadWatts()) : 0L;
        }

        @Override
        public boolean supportsDroopSharing() {
            return priority == SourcePriority.SYNCHRONOUS_DROOP;
        }
    }

    private static final class Telemetry implements ITelemetryProvider {
        private final BlockEntity be;
        private final PowerNode node;

        <T extends BlockEntity & PowerNode> Telemetry(T be) {
            this.be = be;
            this.node = be;
        }

        @Override
        public TelemetrySnapshot telemetry() {
            double volts = node.getPowerSpec().nominalVoltageV();
            double watts = Math.max(0.0, node.getActivePowerWatts());
            double max = ratedWatts(node);
            LockoutReason lockout = be instanceof AbstractSysCoreBlockEntity sys ? sys.getLockoutReason() : LockoutReason.NONE;
            double amps = volts > 0 ? watts / volts : 0.0;
            return new TelemetrySnapshot(volts, amps, watts, max, node.getActualFrequencyHz(),
                    max > 0 ? Math.min(100.0, watts / max * 100.0) : 0.0, false, lockout);
        }
    }
}
