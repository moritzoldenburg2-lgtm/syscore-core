package de.mts.syscore.core.machine;

/**
 * Five core Tier-1 single-block processing machine types.
 */
public enum Tier1MachineType {
    CRUSHER("crusher", 1200.0),
    PLATE_BENDER("plate_bender", 1600.0),
    WIREMILL("wiremill", 1400.0),
    ELECTRIC_FURNACE("electric_furnace", 2400.0),
    ASSEMBLER("assembler", 2000.0);

    private final String id;
    private final double basePowerWatts;

    Tier1MachineType(String id, double basePowerWatts) {
        this.id = id;
        this.basePowerWatts = basePowerWatts;
    }

    public String getId() {
        return id;
    }

    public double getBasePowerWatts() {
        return basePowerWatts;
    }
}
