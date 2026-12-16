package de.mts.syscore.core.power;

/**
 * Pure-Java runtime state machine for Power Transformer multiblocks (ported from Syscore-unfinished- for syscore-grid).
 */
public class TransformerRuntimeState {
    private long masterPos;
    private boolean formed;
    private TransformerTier tier;
    private boolean enabled = true;
    private boolean lockedOut = false;
    private int oltcStep = 0;
    private boolean oltcUpgradeInstalled = false;
    private boolean auxPowerAvailable = false;
    private int onanCount;
    private int onafCount;
    private int ofafCount;
    private long lastLoadWatts = 0L;
    private GridProtectionSolver.ProtectionState protectionState = GridProtectionSolver.ProtectionState.NORMAL;

    public TransformerRuntimeState(long masterPos) {
        this.masterPos = masterPos;
    }

    public boolean canAdjustOltc() {
        return formed && tier != null
                && (tier.ordinal() >= TransformerTier.T4.ordinal()
                || ((tier == TransformerTier.T2 || tier == TransformerTier.T3) && oltcUpgradeInstalled));
    }

    public boolean stepOltc(int delta) {
        if (canAdjustOltc()) {
            oltcStep = Math.clamp(oltcStep + delta, -TransformerTier.MAX_OLTC_STEPS, TransformerTier.MAX_OLTC_STEPS);
            return true;
        }
        return false;
    }

    public double voltageMultiplier() {
        return TransformerTier.oltcVoltageMultiplier(canAdjustOltc() ? oltcStep : 0);
    }

    public long effectiveMaxWatts() {
        return (!formed || tier == null) ? 0L : tier.computeEffectiveMaxWatts(onanCount, onafCount, ofafCount, auxPowerAvailable);
    }

    public boolean needsAuxPowerWarning() {
        return formed && tier != null && !auxPowerAvailable
                && (ofafCount > 0 || (onafCount > 0 && tier.ordinal() >= TransformerTier.T4.ordinal()));
    }

    public boolean isConducting() {
        return formed && tier != null && enabled && !lockedOut;
    }

    public GridProtectionSolver.ProtectionState evaluateTick(long currentWatts, long nowTick, ScheduledGridEventQueue queue) {
        lastLoadWatts = currentWatts;
        if (!isConducting()) {
            queue.cancelAllAtNode(masterPos);
            protectionState = GridProtectionSolver.ProtectionState.NORMAL;
            return protectionState;
        }
        protectionState = GridProtectionSolver.evaluateTransformer(masterPos, tier, currentWatts, effectiveMaxWatts(), nowTick, queue);
        if (protectionState == GridProtectionSolver.ProtectionState.INSTANT_LOCKOUT) {
            lockedOut = true;
        }
        return protectionState;
    }

    public long getMasterPos() { return masterPos; }
    public void setMasterPos(long masterPos) { this.masterPos = masterPos; }
    public boolean isFormed() { return formed; }
    public void setFormed(boolean formed) { this.formed = formed; }
    public TransformerTier getTier() { return tier; }
    public void setTier(TransformerTier tier) { this.tier = tier; }
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public boolean isLockedOut() { return lockedOut; }
    public void setLockedOut(boolean lockedOut) { this.lockedOut = lockedOut; }
    public int getOltcStep() { return oltcStep; }
    public void setOltcStep(int oltcStep) { this.oltcStep = oltcStep; }
    public boolean isOltcUpgradeInstalled() { return oltcUpgradeInstalled; }
    public void setOltcUpgradeInstalled(boolean oltcUpgradeInstalled) { this.oltcUpgradeInstalled = oltcUpgradeInstalled; }
    public boolean isAuxPowerAvailable() { return auxPowerAvailable; }
    public void setAuxPowerAvailable(boolean auxPowerAvailable) { this.auxPowerAvailable = auxPowerAvailable; }
    public int getOnanCount() { return onanCount; }
    public void setOnanCount(int onanCount) { this.onanCount = onanCount; }
    public int getOnafCount() { return onafCount; }
    public void setOnafCount(int onafCount) { this.onafCount = onafCount; }
    public int getOfafCount() { return ofafCount; }
    public void setOfafCount(int ofafCount) { this.ofafCount = ofafCount; }
    public long getLastLoadWatts() { return lastLoadWatts; }
    public GridProtectionSolver.ProtectionState getProtectionState() { return protectionState; }
}
