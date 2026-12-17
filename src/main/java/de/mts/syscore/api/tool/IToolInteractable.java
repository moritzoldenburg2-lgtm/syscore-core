package de.mts.syscore.api.tool;

import de.mts.syscore.api.ApiStatus;
import net.minecraft.world.InteractionResult;

/**
 * Block-side contract for tool interactions (obtained through
 * {@code SysCoreCapabilities.TOOL_INTERACTABLE}). The handler with the highest {@link #priority} wins.
 */
@ApiStatus.Stable
public interface IToolInteractable {

    boolean supports(ToolAction action);

    /** Higher values win when several handlers support the same action. */
    default int priority(ToolAction action) {
        return 0;
    }

    InteractionResult onToolAction(ToolContext context);
}
