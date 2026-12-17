package de.mts.syscore.api;

/**
 * Operational state of a SysCore machine or distribution node.
 */
public enum MachineState {
    IDLE,
    RUNNING,
    LOCKOUT,
    TRIPPED
}
