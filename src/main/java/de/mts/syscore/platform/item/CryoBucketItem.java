package de.mts.syscore.platform.item;

import de.mts.syscore.registry.element.ChemicalElement;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Insulated Cryogenic Transfer Bucket ({@code liquid_<gas>_bucket}) for {@code CRYO_LIQUID} fluids.
 * Prevents placing persistent open-world liquid blocks; if emptied in the open world, the cryogenic liquid
 * immediately flash-vaporizes into cloud particles and returns an empty bucket.
 */
public class CryoBucketItem extends Item {

    private static final int COLOR_NUMERIC = 0x79BAFF;
    private static final int COLOR_SECONDARY = 0xA9B7CC;
    private static final int COLOR_WARN = 0xFFE0A82E;

    private final ChemicalElement element;
    private final Supplier<? extends Fluid> fluidSupplier;

    public CryoBucketItem(Properties properties, ChemicalElement element, Supplier<? extends Fluid> fluidSupplier) {
        super(properties.stacksTo(1).craftRemainder(Items.BUCKET));
        this.element = Objects.requireNonNull(element);
        this.fluidSupplier = Objects.requireNonNull(fluidSupplier);
    }

    public ChemicalElement getElement() {
        return element;
    }

    public Fluid getFluid() {
        return fluidSupplier.get();
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.NONE);
        if (hit.getType() != HitResult.Type.BLOCK) {
            return InteractionResult.PASS;
        }
        var targetPos = hit.getBlockPos().relative(hit.getDirection());
        level.playSound(player, targetPos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.5F, 1.8F);
        if (level.isClientSide()) {
            for (int i = 0; i < 8; i++) {
                level.addParticle(
                        ParticleTypes.CLOUD,
                        targetPos.getX() + 0.5 + (level.getRandom().nextDouble() - 0.5) * 0.6,
                        targetPos.getY() + 0.3,
                        targetPos.getZ() + 0.5 + (level.getRandom().nextDouble() - 0.5) * 0.6,
                        0.0, 0.06, 0.0
                );
            }
        }
        ItemStack empty = ItemUtils.createFilledResult(held, player, new ItemStack(Items.BUCKET));
        player.setItemInHand(hand, empty);
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            TooltipDisplay tooltipDisplay,
            Consumer<Component> tooltipAdder,
            TooltipFlag flag
    ) {
        tooltipAdder.accept(Component.literal(String.valueOf(element.phaseTransitionK()))
                .withStyle(Style.EMPTY.withColor(COLOR_NUMERIC))
                .append(Component.literal(" K | CRYO_LIQUID (1000 mB)")
                        .withStyle(Style.EMPTY.withColor(COLOR_SECONDARY))));
        tooltipAdder.accept(Component.translatable("hazard.syscore.cryogenic")
                .withStyle(Style.EMPTY.withColor(COLOR_WARN)));
    }
}
