package de.mts.syscore.api.power;

import de.mts.syscore.api.ApiStatus;
import net.minecraft.core.Direction;

/** Unified contract for sources, consumers, transformers (bushings), cabinets, UPS and BESS. */
@ApiStatus.Stable
public interface IPowerEndpoint {

    VoltageTier voltageTier();

    boolean canConnect(Direction side);

    boolean isConducting();

    long maxRatedWatts();

    long currentLoadWatts();
}
