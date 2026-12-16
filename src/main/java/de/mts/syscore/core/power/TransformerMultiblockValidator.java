package de.mts.syscore.core.power;

/**
 * Pure-Java structural validator for Power Transformer multiblocks T1..T6 (ported from Syscore-unfinished-).
 */
public final class TransformerMultiblockValidator {

    public enum FailureReason {
        NONE,
        WRONG_MASTER,
        MISSING_CORE,
        MIXED_CORES,
        EXPOSED_CORE,
        INCOMPLETE_TANK,
        DUPLICATE_MASTER,
        MISSING_HIGH_BUSHING,
        MISSING_LOW_BUSHING,
        WRONG_BUSHING_VOLTAGE,
        INSUFFICIENT_COOLING,
        MISSING_CONSERVATOR,
        MISSING_BUCHHOLZ
    }

    public record BlockSample(TransformerBlockRole role, TransformerTier coreTier, VoltageTier bushingTier) {
        public static BlockSample invalid() { return new BlockSample(TransformerBlockRole.INVALID, null, null); }
        public static BlockSample air() { return new BlockSample(TransformerBlockRole.AIR, null, null); }
        public static BlockSample master() { return new BlockSample(TransformerBlockRole.CONTROL_MASTER, null, null); }
        public static BlockSample of(TransformerBlockRole role) { return new BlockSample(role, null, null); }
        public static BlockSample core(TransformerTier tier) { return new BlockSample(TransformerBlockRole.CORE_WINDING, tier, null); }
        public static BlockSample bushing(VoltageTier tier) { return new BlockSample(TransformerBlockRole.BUSHING, null, tier); }
    }

    @FunctionalInterface
    public interface RelativeGridLookup {
        BlockSample sample(int rightOffset, int upOffset, int backOffset);
    }

    public record ValidationResult(
            boolean valid,
            TransformerTier detectedTier,
            int anchorX,
            int onanCount,
            int onafCount,
            int ofafCount,
            int highBushingCount,
            int lowBushingCount,
            int buchholzCount,
            FailureReason failureReason
    ) {
    }

    private TransformerMultiblockValidator() {
    }

    public static int minRequiredConservators(TransformerTier tier) {
        if (tier == null || !tier.requiresConservator()) return 0;
        return switch (tier) {
            case T1, T2 -> 0;
            case T3, T4 -> 2;
            case T5 -> 3;
            case T6 -> 5;
        };
    }

    public static ValidationResult validate(RelativeGridLookup lookup) {
        if (lookup == null) {
            return new ValidationResult(false, null, 0, 0, 0, 0, 0, 0, 0, FailureReason.WRONG_MASTER);
        }
        BlockSample origin = lookup.sample(0, 0, 0);
        if (origin == null || origin.role() != TransformerBlockRole.CONTROL_MASTER) {
            return new ValidationResult(false, null, 0, 0, 0, 0, 0, 0, 0, FailureReason.WRONG_MASTER);
        }

        int bestScore = -1;
        FailureReason bestFailure = FailureReason.INCOMPLETE_TANK;
        TransformerTier bestTier = null;
        int bestAnchorX = 0;

        for (TransformerTier tier : TransformerTier.values()) {
            for (int anchorX = 0; anchorX < tier.width(); anchorX++) {
                boolean duplicateMaster = false;
                boolean incompleteTank = false;
                boolean exposedCore = false;
                boolean wrongBushing = false;
                int matchingCores = 0, foreignCores = 0;
                int highBushings = 0, lowBushings = 0;
                int onan = 0, onaf = 0, ofaf = 0;
                int conservators = 0, buchholz = 0;

                for (int u = 0; u < tier.width(); u++) {
                    int right = u - anchorX;
                    for (int up = 0; up < tier.height(); up++) {
                        for (int back = 0; back < tier.depth(); back++) {
                            BlockSample s = lookup.sample(right, up, back);
                            if (s == null || s.role() == TransformerBlockRole.INVALID) {
                                incompleteTank = true;
                                continue;
                            }
                            if (s.role() == TransformerBlockRole.AIR) {
                                if (up < tier.height() - 1 || !tier.requiresConservator()) {
                                    incompleteTank = true;
                                }
                                continue;
                            }
                            switch (s.role()) {
                                case CONTROL_MASTER -> {
                                    if (right != 0 || up != 0 || back != 0) duplicateMaster = true;
                                }
                                case CORE_WINDING -> {
                                    if (s.coreTier() == tier) {
                                        matchingCores++;
                                        if (tier.ordinal() >= TransformerTier.T4.ordinal()
                                                && (u == 0 || u == tier.width() - 1 || back == 0 || back == tier.depth() - 1 || up == tier.height() - 1)) {
                                            exposedCore = true;
                                        }
                                    } else {
                                        foreignCores++;
                                    }
                                }
                                case BUSHING -> {
                                    if (s.bushingTier() == tier.highSide()) highBushings++;
                                    else if (s.bushingTier() == tier.lowSide()) lowBushings++;
                                    else wrongBushing = true;
                                }
                                case RADIATOR_ONAN -> onan++;
                                case FAN_ONAF -> onaf++;
                                case PUMP_OFAF -> ofaf++;
                                case CONSERVATOR -> conservators++;
                                case BUCHHOLZ_VALVE -> buchholz++;
                                default -> {}
                            }
                        }
                    }
                }

                if (tier == TransformerTier.T1) {
                    for (int sideRight : new int[]{-1, 1}) {
                        for (int up = 0; up < 2; up++) {
                            for (int back = 0; back < 2; back++) {
                                BlockSample ext = lookup.sample(sideRight, up, back);
                                if (ext != null) {
                                    if (ext.role() == TransformerBlockRole.RADIATOR_ONAN) onan++;
                                    else if (ext.role() == TransformerBlockRole.FAN_ONAF) onaf++;
                                    else if (ext.role() == TransformerBlockRole.PUMP_OFAF) ofaf++;
                                }
                            }
                        }
                    }
                }

                int minCons = minRequiredConservators(tier);
                if (!duplicateMaster && !incompleteTank && foreignCores == 0 && !exposedCore
                        && matchingCores >= tier.requiredCoreBlocks() && !wrongBushing
                        && highBushings >= 1 && lowBushings >= 1
                        && (onan + onaf + ofaf) >= tier.nominalCoolingSlots()
                        && buchholz >= tier.requiredBuchholzCount()
                        && conservators >= minCons) {
                    return new ValidationResult(true, tier, anchorX, onan, onaf, ofaf, highBushings, lowBushings, buchholz, FailureReason.NONE);
                }

                FailureReason candidateReason;
                int candidateScore;
                if (matchingCores > 0 && foreignCores == 0) {
                    if (duplicateMaster) { candidateReason = FailureReason.DUPLICATE_MASTER; candidateScore = 3010; }
                    else if (incompleteTank) { candidateReason = FailureReason.INCOMPLETE_TANK; candidateScore = 3020; }
                    else if (exposedCore) { candidateReason = FailureReason.EXPOSED_CORE; candidateScore = 3030; }
                    else if (matchingCores < tier.requiredCoreBlocks()) { candidateReason = FailureReason.MISSING_CORE; candidateScore = 3040; }
                    else if (wrongBushing) { candidateReason = FailureReason.WRONG_BUSHING_VOLTAGE; candidateScore = 3050; }
                    else if (highBushings < 1) { candidateReason = FailureReason.MISSING_HIGH_BUSHING; candidateScore = 3060; }
                    else if (lowBushings < 1) { candidateReason = FailureReason.MISSING_LOW_BUSHING; candidateScore = 3070; }
                    else if ((onan + onaf + ofaf) < tier.nominalCoolingSlots()) { candidateReason = FailureReason.INSUFFICIENT_COOLING; candidateScore = 3080; }
                    else if (buchholz < tier.requiredBuchholzCount()) { candidateReason = FailureReason.MISSING_BUCHHOLZ; candidateScore = 3090; }
                    else { candidateReason = FailureReason.MISSING_CONSERVATOR; candidateScore = 3100; }
                } else if (matchingCores > 0) {
                    candidateReason = FailureReason.MIXED_CORES;
                    candidateScore = incompleteTank ? 2000 : 3025;
                } else if (foreignCores > 0) {
                    candidateReason = FailureReason.MIXED_CORES;
                    candidateScore = 1500;
                } else if (!incompleteTank) {
                    candidateReason = FailureReason.MISSING_CORE;
                    candidateScore = 1050;
                } else {
                    candidateReason = FailureReason.INCOMPLETE_TANK;
                    candidateScore = 1010;
                }

                if (candidateScore > bestScore) {
                    bestScore = candidateScore;
                    bestFailure = candidateReason;
                    bestTier = (matchingCores > 0) ? tier : null;
                    bestAnchorX = anchorX;
                }
            }
        }
        return new ValidationResult(false, bestTier, bestAnchorX, 0, 0, 0, 0, 0, 0, bestFailure);
    }
}
