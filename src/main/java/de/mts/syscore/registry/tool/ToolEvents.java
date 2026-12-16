package de.mts.syscore.registry.tool;

import net.minecraft.core.dispenser.ShearsDispenseItemBehavior;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.DispenserBlock;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * Lean, deterministic tool hooks (no tick overhead): silver undead bonus, shears dispenser behaviour and
 * Industrial-Slate tooltip lines.
 */
public final class ToolEvents {

    public static final float SILVER_UNDEAD_BONUS = 3.0f;

    /** Design system colours (Section 3). */
    private static final int ACCENT_GLOW = 0x79BAFF;
    private static final int TEXT_SECONDARY = 0xA9B7CC;
    private static final int WARNING = 0xE0A82E;

    private ToolEvents() {
    }

    /** Registers vanilla shear dispenser behaviour for both industrial shears. */
    public static void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            for (SysCoreShears shears : SysCoreShears.values()) {
                DispenserBlock.registerBehavior(ToolRegistry.getShears(shears).get(), new ShearsDispenseItemBehavior());
            }
        });
    }

    /** Silver sword/axe/paxe: exactly {@code +3.0} melee damage against {@code #minecraft:undead}. */
    public static void onLivingIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getSource().getEntity() instanceof LivingEntity attacker)
                || event.getSource().getDirectEntity() != attacker) {
            return;
        }
        ItemStack weapon = attacker.getMainHandItem();
        if (weapon.isEmpty() || !ToolRegistry.isSilverUndeadWeapon(weapon.getItem())) {
            return;
        }
        boolean undead = event.getEntity().getType().getTags().anyMatch(EntityTypeTags.UNDEAD::equals);
        if (undead) {
            event.setAmount(event.getAmount() + SILVER_UNDEAD_BONUS);
        }
    }

    /** Appends the compact special-property tooltip lines (client calls this from {@code ItemTooltipEvent}). */
    public static void appendTooltip(ItemStack stack, List<Component> tooltip) {
        if (stack.isEmpty()) {
            return;
        }
        Item item = stack.getItem();
        int insertAt = Math.min(1, tooltip.size());
        List<Component> lines = new ArrayList<>();

        for (var tierEntry : ToolRegistry.getAllTools().entrySet()) {
            SysCoreToolTier tier = tierEntry.getKey();
            for (var kindEntry : tierEntry.getValue().entrySet()) {
                if (kindEntry.getValue().get() != item) {
                    continue;
                }
                SysCoreToolKind kind = kindEntry.getKey();
                if (kind == SysCoreToolKind.PAXE) {
                    lines.add(line("tooltip.syscore.tool.paxe", TEXT_SECONDARY));
                }
                if (ToolRegistry.isSilverUndeadWeapon(item)) {
                    lines.add(line("tooltip.syscore.tool.undead_bonus", ACCENT_GLOW));
                }
                if (tier == SysCoreToolTier.TITANIUM) {
                    lines.add(line("tooltip.syscore.tool.lightweight", TEXT_SECONDARY));
                }
                if (tier.fireResistant()) {
                    lines.add(line("tooltip.syscore.tool.heat_resistant", WARNING));
                }
            }
        }
        for (var shearsEntry : ToolRegistry.getAllShears().entrySet()) {
            if (shearsEntry.getValue().get() != item) {
                continue;
            }
            lines.add(line("tooltip.syscore.tool.industrial_shears", ACCENT_GLOW));
            if (shearsEntry.getKey().fireResistant()) {
                lines.add(line("tooltip.syscore.tool.heat_resistant", WARNING));
            }
        }
        tooltip.addAll(insertAt, lines);
    }

    private static Component line(String key, int rgb) {
        return Component.translatable(key).withColor(rgb);
    }
}
