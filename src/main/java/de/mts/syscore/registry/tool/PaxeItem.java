package de.mts.syscore.registry.tool;

import de.mts.syscore.platform.registry.ModBlockTags;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;

/**
 * Paxe: combined pickaxe + axe digger (Spec {@code docs/TOOL_TIERS_SPEC.md}, Paxe §1).
 *
 * <p>MC 26.1 has no {@code DiggerItem}; the digger behaviour is applied via
 * {@link Item.Properties#tool} with the combined {@link ModBlockTags#MINEABLE_WITH_PAXE} tag.
 * Durability is overridden to the Paxe value ({@code ≈ uses * 1.6}).</p>
 */
public class PaxeItem extends Item {

    /** Axe shield-disable duration, identical to vanilla axes. */
    private static final float DISABLE_BLOCKING_SECONDS = 5.0f;

    private final SysCoreToolTier tier;

    public PaxeItem(SysCoreToolTier tier, float baseAttackDamage, float attackSpeed, Item.Properties props) {
        super(tier.toolMaterial()
                .applyToolProperties(props, ModBlockTags.MINEABLE_WITH_PAXE, baseAttackDamage, attackSpeed, DISABLE_BLOCKING_SECONDS)
                .durability(tier.paxeDurability()));
        this.tier = tier;
    }

    public SysCoreToolTier tier() {
        return tier;
    }

    /**
     * MC 26.1 / NeoForge no longer defines pickaxe-specific abilities ({@code DEFAULT_PICKAXE_ACTIONS} was removed);
     * mining is fully driven by the tool component. The Paxe therefore exposes all axe abilities.
     */
    @Override
    public boolean canPerformAction(ItemInstance stack, ItemAbility itemAbility) {
        return ItemAbilities.DEFAULT_AXE_ACTIONS.contains(itemAbility);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Player player = context.getPlayer();
        BlockState state = level.getBlockState(pos);

        BlockState modified;
        SoundEvent sound;
        int levelEvent = -1;
        if ((modified = state.getToolModifiedState(context, ItemAbilities.AXE_STRIP, false)) != null) {
            sound = SoundEvents.AXE_STRIP;
        } else if ((modified = state.getToolModifiedState(context, ItemAbilities.AXE_SCRAPE, false)) != null) {
            sound = SoundEvents.AXE_SCRAPE;
            levelEvent = 3005;
        } else if ((modified = state.getToolModifiedState(context, ItemAbilities.AXE_WAX_OFF, false)) != null) {
            sound = SoundEvents.AXE_WAX_OFF;
            levelEvent = 3004;
        } else {
            return InteractionResult.PASS;
        }

        ItemStack stack = context.getItemInHand();
        level.playSound(player, pos, sound, SoundSource.BLOCKS, 1.0f, 1.0f);
        if (levelEvent >= 0) {
            level.levelEvent(player, levelEvent, pos, 0);
        }
        if (player instanceof ServerPlayer serverPlayer) {
            CriteriaTriggers.ITEM_USED_ON_BLOCK.trigger(serverPlayer, pos, stack);
        }
        level.setBlock(pos, modified, 11);
        level.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(player, modified));
        if (player != null) {
            stack.hurtAndBreak(1, player, context.getHand().asEquipmentSlot());
        }
        return InteractionResult.SUCCESS;
    }
}
