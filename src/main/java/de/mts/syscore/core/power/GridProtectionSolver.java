package de.mts.syscore.core.power;

import de.mts.syscore.core.power.ScheduledGridEventQueue.EventKind;

/**
 * Selective protection & thermal lockout solver across Transformers, Converters, and Switchgear Cabinet Bays
 * (ported from Syscore-unfinished-).
 */
public final class GridProtectionSolver {

    public enum ProtectionState {
        NORMAL,
        WARN_OVERLOAD,
        SCHEDULED_TRIP_OR_LOCKOUT,
        INSTANT_LOCKOUT,
        UNDERVOLTAGE_TRIP,
        COOLING_LOSS_LOCKOUT
    }

    private GridProtectionSolver() {
    }

    public static ProtectionState evaluateTransformer(
            long masterPos,
            TransformerTier tier,
            long actualLoadWatts,
            long effectiveMaxWatts,
            long nowTick,
            ScheduledGridEventQueue queue
    ) {
        double ratio = (double) actualLoadWatts / Math.max(1L, effectiveMaxWatts);
        if (ratio >= tier.instantLockoutRatio()) {
            queue.cancel(masterPos, 0, EventKind.TRANSFORMER_LOCKOUT);
            return ProtectionState.INSTANT_LOCKOUT;
        }
        if (ratio > tier.delayedLockoutRatio()) {
            queue.scheduleIfAbsent(nowTick + tier.lockoutDelayTicks(), masterPos, 0, EventKind.TRANSFORMER_LOCKOUT);
            return ProtectionState.SCHEDULED_TRIP_OR_LOCKOUT;
        }
        queue.cancel(masterPos, 0, EventKind.TRANSFORMER_LOCKOUT);
        return ratio >= tier.warnLoadRatio() ? ProtectionState.WARN_OVERLOAD : ProtectionState.NORMAL;
    }

    public static ProtectionState evaluateConverter(
            long masterPos,
            ConverterTier tier,
            long grossRate,
            double voltageRatio,
            boolean activeCoolingAndScadaOk,
            long nowTick,
            ScheduledGridEventQueue queue
    ) {
        if (tier.requiresActiveCoolingAndScada() && !activeCoolingAndScadaOk && grossRate > 0L) {
            queue.cancelAllAtNode(masterPos);
            return ProtectionState.COOLING_LOSS_LOCKOUT;
        }
        if (tier.minVoltageRatio() > 0.0 && grossRate > 0L && voltageRatio < tier.minVoltageRatio()) {
            queue.cancelAllAtNode(masterPos);
            return ProtectionState.UNDERVOLTAGE_TRIP;
        }
        double ratio = (double) grossRate / Math.max(1L, tier.maxGrossRate());
        if (ratio >= tier.instantLockoutRatio()) {
            queue.cancel(masterPos, 0, EventKind.CONVERTER_LOCKOUT);
            return ProtectionState.INSTANT_LOCKOUT;
        }
        if (ratio > tier.delayedLockoutRatio()) {
            if (tier.lockoutDelayTicks() <= 0) {
                return ProtectionState.INSTANT_LOCKOUT;
            }
            queue.scheduleIfAbsent(nowTick + tier.lockoutDelayTicks(), masterPos, 0, EventKind.CONVERTER_LOCKOUT);
            return ProtectionState.SCHEDULED_TRIP_OR_LOCKOUT;
        }
        queue.cancel(masterPos, 0, EventKind.CONVERTER_LOCKOUT);
        return ProtectionState.NORMAL;
    }

    public static ProtectionState evaluateCabinetBay(
            long colPos,
            VoltageTier tier,
            CompiledCabinetBay bay,
            long bayLoadWatts,
            long nowTick,
            ScheduledGridEventQueue queue
    ) {
        if (!bay.conducting() || bay.fastestProtectionSlot() < 0 || bay.maxCurrentAmps() <= 0) {
            queue.cancelAllAtNode(colPos);
            return ProtectionState.NORMAL;
        }
        double maxProtectedWatts = (double) bay.maxCurrentAmps() * tier.nominalVolts() * (bay.effectiveTripThresholdPct() / 100.0);
        if (bayLoadWatts > maxProtectedWatts) {
            queue.scheduleIfAbsent(nowTick + bay.shortestTripDelayTicks(), colPos, bay.fastestProtectionSlot(), EventKind.BREAKER_TRIP);
            return ProtectionState.SCHEDULED_TRIP_OR_LOCKOUT;
        }
        queue.cancel(colPos, bay.fastestProtectionSlot(), EventKind.BREAKER_TRIP);
        return ProtectionState.NORMAL;
    }

    public static int applyBreakerTrip(int packedAnchorWord) {
        return PackedCabinetSlot.withTripped(PackedCabinetSlot.withClosed(packedAnchorWord, false), true);
    }

    public static int toggleManualSwitch(int packedAnchorWord, boolean targetClosed, long currentLoadWatts) {
        CabinetModuleSpec spec = PackedCabinetSlot.spec(packedAnchorWord);
        if (!targetClosed && currentLoadWatts > 0L && spec != null && spec.hasFlag(CabinetModuleSpec.F.ARC_DAMAGE_UNDER_LOAD)) {
            return PackedCabinetSlot.withArcDamaged(PackedCabinetSlot.withClosed(packedAnchorWord, false), true);
        }
        if (targetClosed && (PackedCabinetSlot.isTripped(packedAnchorWord) || PackedCabinetSlot.isArcDamaged(packedAnchorWord))) {
            if (spec != null && spec.hasFlag(CabinetModuleSpec.F.MANUAL_RESET) && !PackedCabinetSlot.isArcDamaged(packedAnchorWord)) {
                int cleared = PackedCabinetSlot.withTripped(packedAnchorWord, false);
                return PackedCabinetSlot.withClosed(cleared, true);
            }
            return PackedCabinetSlot.withClosed(packedAnchorWord, false);
        }
        return PackedCabinetSlot.withClosed(packedAnchorWord, targetClosed);
    }
}
