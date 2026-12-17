package de.mts.syscore.api.platform;

import de.mts.syscore.api.ApiStatus;
import de.mts.syscore.api.power.ILotoLockable;
import de.mts.syscore.api.tool.IToolInteractable;
import de.mts.syscore.api.tool.ToolAction;
import de.mts.syscore.api.tool.ToolContext;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Generic dispatch of a {@link ToolAction} to the block at the clicked position. */
@ApiStatus.Stable
public final class ToolInteractions {

    private ToolInteractions() {
    }

    /**
     * Resolves the highest-priority {@link IToolInteractable} (capability first, then the block itself) and
     * runs it. {@link ToolAction#LOTO_TOGGLE} falls back to a present {@link ILotoLockable}.
     *
     * @return {@link InteractionResult#PASS} if nobody handled the action
     */
    public static InteractionResult dispatch(ToolContext ctx) {
        List<IToolInteractable> handlers = new ArrayList<>(2);
        IToolInteractable cap = ctx.level().getCapability(SysCoreCapabilities.TOOL_INTERACTABLE, ctx.pos(), ctx.side());
        if (cap == null) {
            cap = ctx.level().getCapability(SysCoreCapabilities.TOOL_INTERACTABLE, ctx.pos(), null);
        }
        if (cap != null) {
            handlers.add(cap);
        }
        BlockState state = ctx.level().getBlockState(ctx.pos());
        if (state.getBlock() instanceof IToolInteractable blockHandler && !handlers.contains(blockHandler)) {
            handlers.add(blockHandler);
        }
        handlers.removeIf(h -> !h.supports(ctx.action()));
        handlers.sort(Comparator.comparingInt((IToolInteractable h) -> h.priority(ctx.action())).reversed());
        for (IToolInteractable handler : handlers) {
            InteractionResult result = handler.onToolAction(ctx);
            if (result != InteractionResult.PASS) {
                return result;
            }
        }
        if (ctx.action() == ToolAction.LOTO_TOGGLE) {
            ILotoLockable loto = ctx.level().getCapability(SysCoreCapabilities.LOTO_LOCKABLE, ctx.pos(), ctx.side());
            if (loto == null) {
                loto = ctx.level().getCapability(SysCoreCapabilities.LOTO_LOCKABLE, ctx.pos(), null);
            }
            if (loto != null) {
                if (!ctx.level().isClientSide()) {
                    loto.setLotoLocked(!loto.isLotoLocked(), ctx.player().getUUID());
                }
                return InteractionResult.SUCCESS;
            }
        }
        return InteractionResult.PASS;
    }
}
