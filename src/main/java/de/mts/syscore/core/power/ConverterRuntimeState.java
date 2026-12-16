package de.mts.syscore.core.power;

/**
 * Pure-Java runtime state machine for FE <-> SysCore Converter multiblocks (ported from Syscore-unfinished- for syscore-grid).
 */
public class ConverterRuntimeState {

    public enum TickTransition {
        NONE,
        ENERGIZED,
        DEPLETED,
        LOCKED_OUT
    }

    private final long masterPos;
    private final ConverterTier tier;
    private VoltageTier selectedVoltage;
    private boolean formed;
    private boolean lockedOut;
    private boolean energized;
    private long smoothingBuffer;
    private long allocatedGrossWatts;
    private double voltageRatio = 1.0;
    private boolean activeCoolingAndScadaOk;

    public ConverterRuntimeState(long masterPos, ConverterTier tier) {
        this.masterPos = masterPos;
        this.tier = tier;
        this.selectedVoltage = tier.primaryOptionA();
        this.activeCoolingAndScadaOk = !tier.requiresActiveCoolingAndScada();
    }

    public long masterPos() { return masterPos; }
    public ConverterTier tier() { return tier; }
    public VoltageTier selectedVoltage() { return selectedVoltage; }
    public boolean formed() { return formed; }
    public boolean lockedOut() { return lockedOut; }
    public boolean energized() { return energized; }
    public long smoothingBuffer() { return smoothingBuffer; }
    public long allocatedGrossWatts() { return allocatedGrossWatts; }
    public double voltageRatio() { return voltageRatio; }
    public boolean activeCoolingAndScadaOk() { return activeCoolingAndScadaOk; }

    public void setFormed(boolean formed) { this.formed = formed; }
    public void setLockedOut(boolean lockedOut) { this.lockedOut = lockedOut; }
    public void setEnergized(boolean energized) { this.energized = energized; }
    public void setSmoothingBuffer(long smoothingBuffer) { this.smoothingBuffer = smoothingBuffer; }
    public void setAllocatedGrossWatts(long allocatedGrossWatts) { this.allocatedGrossWatts = allocatedGrossWatts; }
    public void setVoltageRatio(double voltageRatio) { this.voltageRatio = voltageRatio; }
    public void setActiveCoolingAndScadaOk(boolean activeCoolingAndScadaOk) { this.activeCoolingAndScadaOk = activeCoolingAndScadaOk; }

    public boolean setSelectedVoltage(VoltageTier v) {
        if (tier.supportsVoltage(v)) {
            this.selectedVoltage = v;
            return true;
        }
        return false;
    }

    public long receiveExternalFe(long maxReceive, boolean simulate) {
        if (tier.mode() != ConverterTier.DirectionMode.FE_TO_SYSCORE || !formed || lockedOut || maxReceive <= 0) {
            return 0L;
        }
        long capacity = tier.smoothingBufferCapacity() - smoothingBuffer;
        long limit = Math.min(maxReceive, Math.min(tier.maxGrossRate() * 2L, capacity));
        if (!simulate) smoothingBuffer += limit;
        return limit;
    }

    public long extractExternalFe(long maxExtract, boolean simulate) {
        if (tier.mode() != ConverterTier.DirectionMode.SYSCORE_TO_FE || !formed || lockedOut || maxExtract <= 0) {
            return 0L;
        }
        long limit = Math.min(maxExtract, Math.min(tier.maxNetOutput(), smoothingBuffer));
        if (!simulate) smoothingBuffer -= limit;
        return limit;
    }

    public TickTransition stepServerTick(long nowTick, ScheduledGridEventQueue queue) {
        if (!formed || lockedOut) return TickTransition.NONE;

        GridProtectionSolver.ProtectionState prot = GridProtectionSolver.evaluateConverter(
                masterPos, tier, allocatedGrossWatts, voltageRatio, activeCoolingAndScadaOk, nowTick, queue
        );
        if (prot == GridProtectionSolver.ProtectionState.INSTANT_LOCKOUT
                || prot == GridProtectionSolver.ProtectionState.UNDERVOLTAGE_TRIP
                || prot == GridProtectionSolver.ProtectionState.COOLING_LOSS_LOCKOUT) {
            applyLockout();
            return TickTransition.LOCKED_OUT;
        }

        if (tier.mode() == ConverterTier.DirectionMode.FE_TO_SYSCORE) {
            if (!energized && smoothingBuffer >= tier.maxGrossRate()) {
                energized = true;
                smoothingBuffer -= Math.min(smoothingBuffer, Math.min(allocatedGrossWatts, tier.maxGrossRate()));
                return TickTransition.ENERGIZED;
            }
            if (energized) {
                smoothingBuffer -= Math.min(smoothingBuffer, Math.min(allocatedGrossWatts, tier.maxGrossRate()));
                if (allocatedGrossWatts > 0L && smoothingBuffer == 0L) {
                    energized = false;
                    return TickTransition.DEPLETED;
                }
            }
            return TickTransition.NONE;
        } else {
            long cappedGross = Math.max(0L, Math.min(allocatedGrossWatts, tier.maxGrossRate()));
            long netFe = tier.convertGrossToNet(cappedGross);
            smoothingBuffer += Math.min(netFe, tier.smoothingBufferCapacity() - smoothingBuffer);
            if (energized && allocatedGrossWatts > 0L && smoothingBuffer >= tier.smoothingBufferCapacity()) {
                energized = false;
                return TickTransition.DEPLETED;
            }
            if (!energized && smoothingBuffer <= tier.smoothingBufferCapacity() / 2L) {
                energized = true;
                return TickTransition.ENERGIZED;
            }
            return TickTransition.NONE;
        }
    }

    public void applyLockout() {
        lockedOut = true;
        energized = false;
        allocatedGrossWatts = 0L;
    }

    public boolean resetLockout() {
        lockedOut = false;
        return true;
    }

    public long currentNetGridSupplyWatts() {
        if (tier.mode() == ConverterTier.DirectionMode.FE_TO_SYSCORE && formed && !lockedOut && energized) {
            return tier.maxNetOutput();
        }
        return 0L;
    }
}
