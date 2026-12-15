package de.mts.syscore.core.api;

/**
 * Remote or local control contract for enabling/disabling and resetting lockouts.
 */
public interface ControlEndpoint {
    boolean isEnabled();

    void setEnabled(boolean enabled);

    boolean resetLockout();
}
