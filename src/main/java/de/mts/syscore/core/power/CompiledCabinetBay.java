package de.mts.syscore.core.power;

/**
 * Compiled Zero-Tick summary of a switchgear cabinet bay (ported from Syscore-unfinished-).
 */
public record CompiledCabinetBay(
        int maxCurrentAmps,
        boolean hasFeederClamp,
        boolean conducting,
        boolean hasBusCoupler,
        boolean couplerClosed,
        boolean ctVtPresent,
        boolean meteringValid,
        int fastestProtectionSlot,
        int shortestTripDelayTicks,
        int effectiveTripThresholdPct,
        boolean scadaConnected,
        boolean scadaFiber,
        boolean emcNoisy,
        boolean hasDirectRackTap,
        int activeRectifierCount,
        int lvdPriority,
        boolean hasOperationalGisMonitor,
        boolean hasControlUps,
        boolean hasFrontDisplay,
        boolean hasInstalledStepdown48v,
        int activeStepdown48vCount,
        int firstActiveStepdown48vSlot,
        boolean hasDroopControl
) {
    public static final long STEPDOWN_48V_WATTS_PER_MODULE = 4_800L;

    public long maxStepdown48vWatts() {
        return activeStepdown48vCount * STEPDOWN_48V_WATTS_PER_MODULE;
    }

    public static CompiledCabinetBay compile(VoltageTier tier, CabinetFamily family, int maxUnitsHe, int[] packedSlots) {
        if (tier == null || family == null || packedSlots == null) {
            return new CompiledCabinetBay(0, false, false, false, false, false, false, -1, Integer.MAX_VALUE, 0, false, false, false, false, 0, 0, false, false, false, false, 0, -1, false);
        }

        int maxCurrentAmps = 0;
        boolean hasFeederClamp = false;
        boolean hasBusCoupler = false;
        boolean couplerClosed = false;
        boolean allSeriesClosedAndIntact = true;
        boolean ctVtPresent = false;
        boolean hasLoadBreakDevice = false;
        int firstBreakerSlot = -1;

        int bestDelay = Integer.MAX_VALUE;
        int bestThreshold = 0;
        int bestSlot = -1;

        boolean scadaConnected = false;
        boolean scadaFiber = false;
        boolean emcNoisy = false;
        boolean hasDirectRackTap = false;
        int activeRectifierCount = 0;
        int lvdPriority = 0;
        boolean hasOperationalGisMonitor = false;
        boolean hasControlUps = false;
        boolean hasFrontDisplay = false;
        boolean hasInstalledStepdown48v = false;
        int activeStepdown48vCount = 0;
        int firstActiveStepdown48vSlot = -1;
        boolean droopControllerActive = false;

        int copperScadaSlot = -1;
        boolean hasCopperScada = false;

        int limit = Math.min(maxUnitsHe, packedSlots.length);

        for (int slot = 0; slot < limit; slot++) {
            int word = packedSlots[slot];
            if (!PackedCabinetSlot.isAnchor(word)) continue;

            CabinetModuleSpec spec = PackedCabinetSlot.spec(word);
            if (spec == null || !spec.supportsTier(tier) || slot + spec.heightHe() > maxUnitsHe) continue;

            if (spec == CabinetModuleSpec.FEEDER_CLAMP_4U) {
                hasFeederClamp = true;
                maxCurrentAmps = Math.max(maxCurrentAmps, 1000);
            } else if (spec == CabinetModuleSpec.DC48_DIRECT_TAP) {
                hasFeederClamp = true;
                maxCurrentAmps = Math.max(maxCurrentAmps, 400);
                if (PackedCabinetSlot.isConducting(word)) {
                    hasDirectRackTap = true;
                }
            } else if (spec == CabinetModuleSpec.FEEDER_CLAMP_2U) {
                hasFeederClamp = true;
                maxCurrentAmps = Math.max(maxCurrentAmps, 250);
            }

            if (spec.hasFlag(CabinetModuleSpec.F.BUS_COUPLER)) {
                hasBusCoupler = true;
                couplerClosed = PackedCabinetSlot.isConducting(word);
            } else if (spec.hasFlag(CabinetModuleSpec.F.SWITCHABLE)) {
                if (!spec.hasFlag(CabinetModuleSpec.F.STEPDOWN_48V_SOURCE) && !spec.hasFlag(CabinetModuleSpec.F.DROOP_LOAD_SHARE)) {
                    if (!PackedCabinetSlot.isConducting(word)) {
                        allSeriesClosedAndIntact = false;
                    } else if (spec.hasFlag(CabinetModuleSpec.F.LOAD_BREAK_SAFE) && firstBreakerSlot == -1) {
                        hasLoadBreakDevice = true;
                        firstBreakerSlot = slot;
                    }
                    if (family == CabinetFamily.MV_RMU && (spec == CabinetModuleSpec.CIRCUIT_BREAKER_4U || spec == CabinetModuleSpec.DISCONNECTOR_ISOL)) {
                        if (PackedCabinetSlot.subMode(word) != 0) {
                            allSeriesClosedAndIntact = false;
                        }
                    }
                }
            }

            if (spec.hasFlag(CabinetModuleSpec.F.CONSUMABLE_FUSE) && PackedCabinetSlot.isTripped(word)) {
                allSeriesClosedAndIntact = false;
            }
            if (spec.hasFlag(CabinetModuleSpec.F.CT_VT_SOURCE)) {
                ctVtPresent = true;
            }

            if (spec == CabinetModuleSpec.FUSE_STRIP && !PackedCabinetSlot.isTripped(word)) {
                int delay = 1;
                int threshold = PackedCabinetSlot.paramByte(word) > 0 ? PackedCabinetSlot.paramByte(word) : 120;
                if (delay < bestDelay || (delay == bestDelay && threshold < bestThreshold)) {
                    bestDelay = delay;
                    bestThreshold = threshold;
                    bestSlot = slot;
                }
            } else if (spec == CabinetModuleSpec.DC_SOLID_BREAKER && PackedCabinetSlot.isConducting(word)) {
                int delay = 1;
                int threshold = PackedCabinetSlot.paramByte(word) > 0 ? PackedCabinetSlot.paramByte(word) : 120;
                if (delay < bestDelay || (delay == bestDelay && threshold < bestThreshold)) {
                    bestDelay = delay;
                    bestThreshold = threshold;
                    bestSlot = slot;
                }
            } else if (spec == CabinetModuleSpec.MCB_BREAKER && PackedCabinetSlot.isConducting(word)) {
                int delay = CabinetModuleSpec.defaultSelectiveDelayTicks(tier);
                int threshold = PackedCabinetSlot.paramByte(word) > 0 ? PackedCabinetSlot.paramByte(word) : 125;
                if (delay < bestDelay || (delay == bestDelay && threshold < bestThreshold)) {
                    bestDelay = delay;
                    bestThreshold = threshold;
                    bestSlot = slot;
                }
            } else if (spec == CabinetModuleSpec.SELECTIVE_RELAY && ctVtPresent && hasLoadBreakDevice) {
                int delay = PackedCabinetSlot.delayTicks(word) > 0 ? PackedCabinetSlot.delayTicks(word) : CabinetModuleSpec.defaultSelectiveDelayTicks(tier);
                int threshold = PackedCabinetSlot.paramByte(word) > 0 ? PackedCabinetSlot.paramByte(word) : 115;
                if (delay < bestDelay || (delay == bestDelay && threshold < bestThreshold)) {
                    bestDelay = delay;
                    bestThreshold = threshold;
                    bestSlot = firstBreakerSlot;
                }
            }

            if (spec == CabinetModuleSpec.SCADA_FIBER_UPLINK) {
                scadaConnected = true;
                scadaFiber = true;
                emcNoisy = false;
            } else if (spec == CabinetModuleSpec.SCADA_COPPER_UPLINK) {
                scadaConnected = true;
                hasCopperScada = true;
                copperScadaSlot = slot;
            }

            if (spec == CabinetModuleSpec.RECTIFIER_N_PLUS_1 && !PackedCabinetSlot.isTripped(word)) {
                activeRectifierCount++;
            }
            if (spec == CabinetModuleSpec.LOAD_SHED_CTRL) {
                int sub = PackedCabinetSlot.subMode(word);
                if (sub >= 1 && sub <= 4) {
                    lvdPriority = Math.max(lvdPriority, sub);
                }
            }
            if (spec == CabinetModuleSpec.GIS_GAS_MONITOR && !PackedCabinetSlot.isTripped(word) && PackedCabinetSlot.paramByte(word) > 0) {
                hasOperationalGisMonitor = true;
            }
            if (spec == CabinetModuleSpec.CONTROL_UPS_2U && !PackedCabinetSlot.isTripped(word)) {
                hasControlUps = true;
            }
            if (spec.hasFlag(CabinetModuleSpec.F.STEPDOWN_48V_SOURCE)) {
                hasInstalledStepdown48v = true;
                if (PackedCabinetSlot.isConducting(word)) {
                    activeStepdown48vCount++;
                    if (firstActiveStepdown48vSlot == -1) {
                        firstActiveStepdown48vSlot = slot;
                    }
                }
            }
            if (spec.hasFlag(CabinetModuleSpec.F.DROOP_LOAD_SHARE) && PackedCabinetSlot.isConducting(word)) {
                droopControllerActive = true;
            }
        }

        if (hasCopperScada && !scadaFiber) {
            if (tier.ordinal() >= VoltageTier.LV_1KV.ordinal()) {
                emcNoisy = true;
            } else if (tier == VoltageTier.DC_48V) {
                emcNoisy = false;
            } else {
                boolean noisy = false;
                for (int p = 0; p < limit; p++) {
                    int word = packedSlots[p];
                    if (!PackedCabinetSlot.isAnchor(word)) continue;
                    CabinetModuleSpec spec = PackedCabinetSlot.spec(word);
                    if (spec == null || !spec.supportsTier(tier) || p + spec.heightHe() > maxUnitsHe) continue;
                    if (spec.hasFlag(CabinetModuleSpec.F.HIGH_CURRENT) || spec.hasFlag(CabinetModuleSpec.F.SWITCHABLE)) {
                        boolean shielded = false;
                        int min = Math.min(p, copperScadaSlot);
                        int max = Math.max(p, copperScadaSlot);
                        for (int s = min + 1; s < max; s++) {
                            int w = packedSlots[s];
                            if (!PackedCabinetSlot.isAnchor(w)) continue;
                            CabinetModuleSpec sSpec = PackedCabinetSlot.spec(w);
                            if (sSpec != null && sSpec.hasFlag(CabinetModuleSpec.F.EMC_SHIELD)) {
                                shielded = true;
                                break;
                            }
                        }
                        if (!shielded) {
                            noisy = true;
                            break;
                        }
                    }
                }
                emcNoisy = noisy;
            }
        }

        if (maxCurrentAmps > 0) {
            for (int slot = 0; slot < limit; slot++) {
                int word = packedSlots[slot];
                if (!PackedCabinetSlot.isAnchor(word)) continue;
                CabinetModuleSpec spec = PackedCabinetSlot.spec(word);
                if (spec == CabinetModuleSpec.MCC_CONTACTOR_LIM && PackedCabinetSlot.isConducting(word)) {
                    int param = PackedCabinetSlot.paramByte(word);
                    if (param >= 10 && param <= 100) {
                        maxCurrentAmps = Math.max(1, (maxCurrentAmps * param) / 100);
                    }
                }
            }
        }

        boolean meteringValid = (tier.ordinal() < VoltageTier.AC_600V_3P.ordinal()) || ctVtPresent;
        boolean conducting = hasFeederClamp && allSeriesClosedAndIntact;
        boolean hasDroopControl = droopControllerActive || (tier == VoltageTier.DC_48V && activeRectifierCount > 0);

        for (int slot = 0; slot < limit; slot++) {
            int word = packedSlots[slot];
            if (!PackedCabinetSlot.isAnchor(word)) continue;
            if (PackedCabinetSlot.spec(word) == CabinetModuleSpec.MULTIFUNC_METER && meteringValid) {
                hasFrontDisplay = true;
                break;
            }
        }

        return new CompiledCabinetBay(
                maxCurrentAmps, hasFeederClamp, conducting, hasBusCoupler, couplerClosed,
                ctVtPresent, meteringValid, bestSlot, bestDelay, bestThreshold,
                scadaConnected, scadaFiber, emcNoisy, hasDirectRackTap, activeRectifierCount,
                lvdPriority, hasOperationalGisMonitor, hasControlUps, hasFrontDisplay,
                hasInstalledStepdown48v, activeStepdown48vCount, firstActiveStepdown48vSlot, hasDroopControl
        );
    }
}
