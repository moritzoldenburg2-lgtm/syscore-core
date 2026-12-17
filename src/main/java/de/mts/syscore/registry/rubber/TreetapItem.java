package de.mts.syscore.registry.rubber;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Wooden/Iron Treetap ({@code syscore:treetap}, 64 durability):
 * Right-clicking a {@link RubberResinLogBlock} with {@code has_resin=true} drops {@code 1-3x rubber_droplet}
 * and sets {@code has_resin=false} until it regenerates via random ticks.
 */
public class TreetapItem extends Item {

    public TreetapItem(Properties properties) {
        super(properties.stacksTo(1).durability(64));
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof RubberResinLogBlock) || !state.getValue(RubberResinLogBlock.HAS_RESIN)) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }

        level.setBlock(pos, state.setValue(RubberResinLogBlock.HAS_RESIN, false), Block.UPDATE_ALL);
        int count = 1 + level.getRandom().nextInt(3); // 1..3 rubber droplets
        Direction dropDir = state.getValue(RubberResinLogBlock.FACING);
        Block.popResourceFromFace(level, pos, dropDir,
                new ItemStack(RubberRegistry.getPolymerItem(PolymerItem.RUBBER_DROPLET).get(), count));
        level.playSound(null, pos, SoundEvents.HONEY_BLOCK_BREAK, SoundSource.BLOCKS, 0.8f, 1.15f);

        Player player = context.getPlayer();
        if (player != null) {
            EquipmentSlot slot = context.getHand() == InteractionHand.MAIN_HAND
                    ? EquipmentSlot.MAINHAND
                    : EquipmentSlot.OFFHAND;
            context.getItemInHand().hurtAndBreak(1, player, slot);
        }
        return InteractionResult.SUCCESS;
    }
}
