package de.mts.syscore.platform.item;

import de.mts.syscore.core.api.MediumType;
import de.mts.syscore.platform.blockentity.CableConduitBlockEntity;
import de.mts.syscore.platform.blockentity.CableTrayBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.function.Consumer;

/**
 * 230V AC Power Splice Muffe / Cable Junction ({@code syscore:power_splice_muffe}):
 * <ul>
 *     <li>Enables multi-way branches (`degree > 2`, T-junctions &amp; cross-junctions) on a {@code power_cable_230v}
 *         block or an individual {@code POWER_230V} strand inside a {@code cable_tray}.</li>
 *     <li>Strictly rejected on {@code copper_data_cable} and data-only trays because Ethernet/Cat links
 *         must remain strict point-to-point connections.</li>
 * </ul>
 */
public class PowerSpliceItem extends Item {

    private static final int COLOR_SECONDARY = 0xA9B7CC;
    private static final int COLOR_ACCENT = 0x79BAFF;
    private static final int COLOR_WARN = 0xE0A82E;

    public PowerSpliceItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Player player = context.getPlayer();
        BlockEntity be = level.getBlockEntity(pos);

        if (be instanceof CableConduitBlockEntity conduit) {
            if (level.isClientSide() || player == null) {
                return InteractionResult.SUCCESS;
            }
            if (conduit.getMediumType() == MediumType.DATA) {
                player.sendOverlayMessage(Component.translatable("diagnostic.syscore.muffe.no_data"));
                return InteractionResult.SUCCESS;
            }
            if (conduit.getMediumType() != MediumType.POWER) {
                return InteractionResult.PASS;
            }
            if (conduit.hasMuffe()) {
                player.sendOverlayMessage(Component.translatable("diagnostic.syscore.muffe.already_installed"));
                return InteractionResult.SUCCESS;
            }
            if (conduit.installPowerMuffe()) {
                if (!player.getAbilities().instabuild) {
                    context.getItemInHand().shrink(1);
                }
                level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.75f, 1.25f);
                player.sendOverlayMessage(Component.translatable("diagnostic.syscore.muffe.installed_cable"));
            }
            return InteractionResult.SUCCESS;
        }

        if (be instanceof CableTrayBlockEntity tray) {
            if (level.isClientSide() || player == null) {
                return InteractionResult.SUCCESS;
            }
            int installedSlot = tray.installPowerMuffeOnFirstEligibleStrand();
            if (installedSlot >= 0) {
                if (!player.getAbilities().instabuild) {
                    context.getItemInHand().shrink(1);
                }
                level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.75f, 1.25f);
                player.sendOverlayMessage(Component.translatable("diagnostic.syscore.muffe.installed_tray", String.valueOf(installedSlot + 1)));
            } else if (tray.countDataStrands() > 0 && tray.countPowerStrands() == 0) {
                player.sendOverlayMessage(Component.translatable("diagnostic.syscore.muffe.no_data"));
            } else {
                player.sendOverlayMessage(Component.translatable("diagnostic.syscore.muffe.no_eligible_power_strand"));
            }
            return InteractionResult.SUCCESS;
        }

        return InteractionResult.PASS;
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            TooltipDisplay tooltipDisplay,
            Consumer<Component> tooltipAdder,
            TooltipFlag flag
    ) {
        tooltipAdder.accept(Component.translatable("tooltip.syscore.power_splice_muffe.desc")
                .withStyle(Style.EMPTY.withColor(COLOR_ACCENT)));
        tooltipAdder.accept(Component.translatable("tooltip.syscore.power_splice_muffe.rule")
                .withStyle(Style.EMPTY.withColor(COLOR_WARN)));
        tooltipAdder.accept(Component.translatable("tooltip.syscore.power_splice_muffe.usage")
                .withStyle(Style.EMPTY.withColor(COLOR_SECONDARY)));
    }
}
