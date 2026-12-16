package de.mts.syscore.core.power;

import java.util.List;

/**
 * Pure-Java structural validator for Converter multiblocks C1..C5 (ported from Syscore-unfinished-).
 */
public final class ConverterMultiblockValidator {

    public enum FailureReason {
        NONE,
        WRONG_MASTER,
        INCOMPLETE_CASING,
        DUPLICATE_MASTER,
        MISSING_FE_PORT,
        MISSING_GRID_PORT,
        INSUFFICIENT_COOLING
    }

    public record BlockSample(ConverterBlockRole role, ConverterTier masterTier, VoltageTier bushingVoltage) {
        public static final BlockSample INVALID_SAMPLE = new BlockSample(ConverterBlockRole.INVALID, null, null);

        public static BlockSample of(ConverterBlockRole role) {
            return new BlockSample(role, null, null);
        }

        public static BlockSample bushing(VoltageTier voltage) {
            return new BlockSample(ConverterBlockRole.GRID_PORT, null, voltage);
        }

        public static BlockSample master(ConverterTier tier) {
            return new BlockSample(ConverterBlockRole.MASTER, tier, null);
        }
    }

    @FunctionalInterface
    public interface RelativeGridLookup {
        BlockSample sample(int rightOffset, int upOffset, int backOffset);
    }

    public record ValidationResult(
            boolean valid,
            int anchorX,
            int fePortCount,
            int gridPortCount,
            int coolingCount,
            FailureReason failureReason
    ) {
    }

    private ConverterMultiblockValidator() {
    }

    public static ValidationResult validate(ConverterTier expectedTier, RelativeGridLookup lookup) {
        if (expectedTier == null || lookup == null) {
            return new ValidationResult(false, 0, 0, 0, 0, FailureReason.WRONG_MASTER);
        }
        BlockSample masterSample = lookup.sample(0, 0, 0);
        if (masterSample == null || masterSample.role() != ConverterBlockRole.MASTER || masterSample.masterTier() != expectedTier) {
            return new ValidationResult(false, 0, 0, 0, 0, FailureReason.WRONG_MASTER);
        }

        List<ConverterBlueprints.BlueprintPartSlot> template = ConverterBlueprints.slotsFor(expectedTier);
        int fePorts = 0;
        int gridPorts = 0;
        int cooling = 0;
        VoltageTier uniformBushingVoltage = null;
        FailureReason firstRoleMismatch = null;

        for (ConverterBlueprints.BlueprintPartSlot slot : template) {
            if (slot.right() == 0 && slot.up() == 0 && slot.back() == 0) continue;
            BlockSample actual = lookup.sample(slot.right(), slot.up(), slot.back());
            if (actual == null || actual.role() == ConverterBlockRole.INVALID) {
                return new ValidationResult(false, 0, 0, 0, 0, FailureReason.INCOMPLETE_CASING);
            }
            if (actual.role() == ConverterBlockRole.MASTER) {
                return new ValidationResult(false, 0, 0, 0, 0, FailureReason.DUPLICATE_MASTER);
            }
            if (actual.role() != slot.role()) {
                if (firstRoleMismatch == null) {
                    firstRoleMismatch = switch (slot.role()) {
                        case FE_PORT -> FailureReason.MISSING_FE_PORT;
                        case GRID_PORT -> FailureReason.MISSING_GRID_PORT;
                        case ACTIVE_COOLING, RADIATOR -> FailureReason.INSUFFICIENT_COOLING;
                        default -> FailureReason.INCOMPLETE_CASING;
                    };
                }
            } else if (slot.role() == ConverterBlockRole.GRID_PORT && actual.bushingVoltage() != null) {
                if (!expectedTier.supportsVoltage(actual.bushingVoltage())) {
                    if (firstRoleMismatch == null) firstRoleMismatch = FailureReason.MISSING_GRID_PORT;
                } else if (uniformBushingVoltage == null) {
                    uniformBushingVoltage = actual.bushingVoltage();
                } else if (uniformBushingVoltage != actual.bushingVoltage()) {
                    if (firstRoleMismatch == null) firstRoleMismatch = FailureReason.MISSING_GRID_PORT;
                }
            }
            switch (actual.role()) {
                case FE_PORT -> fePorts++;
                case GRID_PORT -> gridPorts++;
                case ACTIVE_COOLING -> cooling++;
                default -> {}
            }
        }

        if (firstRoleMismatch != null) {
            return new ValidationResult(false, 0, fePorts, gridPorts, cooling, firstRoleMismatch);
        }
        return new ValidationResult(true, 0, fePorts, gridPorts, cooling, FailureReason.NONE);
    }
}
