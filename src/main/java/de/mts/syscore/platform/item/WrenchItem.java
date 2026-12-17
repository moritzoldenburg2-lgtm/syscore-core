package de.mts.syscore.platform.item;

import de.mts.syscore.api.LockoutReason;
import de.mts.syscore.platform.block.AbstractSysCoreBlock;
import de.mts.syscore.platform.block.CableConduitBlock;
import de.mts.syscore.platform.blockentity.AbstractSysCoreBlockEntity;
import de.mts.syscore.platform.blockentity.CableConduitBlockEntity;
import de.mts.syscore.platform.network.WorldNetworkBridge;
import de.mts.syscore.platform.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.Locale;

/**
 * Forged Steel Industrial Engineer's Wrench ({@code syscore:wrench}):
 * <ul>
 *     <li><b>Sneak + Right-Click</b> on any SysCore block: lossless dismantle ({@code destroyBlock} with drops).</li>
 *     <li><b>Right-Click</b> on a {@link CableConduitBlock}: toggles individual 6-way connection arms.</li>
 *     <li><b>Right-Click</b> on a locked-out machine: clears latched {@link LockoutReason} and resets breaker.</li>
 *     <li><b>Right-Click</b> on a directional SysCore machine: rotates {@code FACING} 90 degrees clockwise.</li>
 * </ul>
 */
public class WrenchItem extends CraftingToolItem {

    public WrenchItem(Properties properties) {
        this(properties, 128);
    }

    public WrenchItem(Properties properties, int durability) {
        super(properties, durability);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Player player = context.getPlayer();
        BlockState state = level.getBlockState(pos);

        if (player != null) {
            de.mts.syscore.api.tool.ToolAction action = player.isShiftKeyDown()
                    ? de.mts.syscore.api.tool.ToolAction.WRENCH_DISMANTLE
                    : de.mts.syscore.api.tool.ToolAction.CONFIGURE;
            InteractionResult dispatched = de.mts.syscore.api.platform.ToolInteractions.dispatch(
                    new de.mts.syscore.api.tool.ToolContext(level, pos, context.getClickedFace(), player,
                            context.getItemInHand(), action));
            if (dispatched != InteractionResult.PASS) {
                return dispatched;
            }
        }
        if (!(state.getBlock() instanceof AbstractSysCoreBlock)) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide() || player == null) {
            return InteractionResult.SUCCESS;
        }

        // 1. Sneak + Right-Click: lossless dismantle
        if (player.isShiftKeyDown()) {
            level.playSound(null, pos, ModSounds.RELAY_CLICK.get(), SoundSource.BLOCKS, 0.7f, 0.9f);
            level.destroyBlock(pos, !player.getAbilities().instabuild, player);
            return InteractionResult.SUCCESS;
        }

        BlockEntity be = level.getBlockEntity(pos);

        // 2. Right-Click on a locked-out block: reset latched breaker/lockout first
        if (be instanceof AbstractSysCoreBlockEntity sysBe && sysBe.getLockoutReason() != LockoutReason.NONE) {
            if (sysBe.resetBlockLockout()) {
                level.playSound(null, pos, ModSounds.RELAY_CLICK.get(), SoundSource.BLOCKS, 0.8f, 1.3f);
                player.sendOverlayMessage(Component.translatable("diagnostic.syscore.wrench_lockout_reset"));
                return InteractionResult.SUCCESS;
            }
        }

        // 3. Right-Click on a 6-way conduit or cable tray: toggle clicked arm/side
        if (be instanceof CableConduitBlockEntity conduitBe) {
            Vec3 localHit = context.getClickLocation().subtract(pos.getX(), pos.getY(), pos.getZ());
            Direction targetSide = CableConduitBlock.resolveHitArmOrFace(localHit, context.getClickedFace());
            boolean connected = conduitBe.toggleSideConnection(targetSide);
            level.playSound(null, pos, ModSounds.RELAY_CLICK.get(), SoundSource.BLOCKS, 0.7f, connected ? 1.25f : 0.85f);
            player.sendOverlayMessage(Component.translatable(
                    connected ? "diagnostic.syscore.wrench_side_connected" : "diagnostic.syscore.wrench_side_disconnected",
                    targetSide.getName().toUpperCase(Locale.ROOT)
            ));
            return InteractionResult.SUCCESS;
        }
        if (be instanceof de.mts.syscore.platform.blockentity.CableTrayBlockEntity trayBe) {
            Vec3 localHit = context.getClickLocation().subtract(pos.getX(), pos.getY(), pos.getZ());
            Direction targetSide = CableConduitBlock.resolveHitArmOrFace(localHit, context.getClickedFace());
            boolean connected = trayBe.toggleSideConnection(targetSide);
            level.playSound(null, pos, ModSounds.RELAY_CLICK.get(), SoundSource.BLOCKS, 0.7f, connected ? 1.25f : 0.85f);
            player.sendOverlayMessage(Component.translatable(
                    connected ? "diagnostic.syscore.wrench_side_connected" : "diagnostic.syscore.wrench_side_disconnected",
                    targetSide.getName().toUpperCase(Locale.ROOT)
            ));
            return InteractionResult.SUCCESS;
        }

        if (be instanceof de.mts.syscore.platform.blockentity.FeAcInverterBlockEntity inverterBe) {
            var newMode = inverterBe.toggleMode();
            level.playSound(null, pos, ModSounds.RELAY_CLICK.get(), SoundSource.BLOCKS, 0.75f, 1.15f);
            player.sendOverlayMessage(Component.translatable(
                    newMode == de.mts.syscore.platform.blockentity.FeAcInverterBlockEntity.Mode.FE_TO_AC
                            ? "ui.syscore.inverter.mode_fe_to_ac"
                            : "ui.syscore.inverter.mode_ac_to_fe"
            ));
            return InteractionResult.SUCCESS;
        }

        // 4. Right-Click on a directional machine: rotate 90 degrees clockwise
        if (state.hasProperty(AbstractSysCoreBlock.FACING)) {
            BlockState rotated = state.rotate(level, pos, Rotation.CLOCKWISE_90);
            level.setBlock(pos, rotated, Block.UPDATE_ALL);
            level.playSound(null, pos, ModSounds.RELAY_CLICK.get(), SoundSource.BLOCKS, 0.7f, 1.1f);
            if (level instanceof ServerLevel serverLevel) {
                WorldNetworkBridge.recomputeAround(serverLevel, pos);
            }
            player.sendOverlayMessage(Component.translatable(
                    "diagnostic.syscore.wrench_rotated",
                    rotated.getValue(AbstractSysCoreBlock.FACING).getName().toUpperCase(Locale.ROOT)
            ));
            return InteractionResult.SUCCESS;
        }

        return InteractionResult.PASS;
    }
}
