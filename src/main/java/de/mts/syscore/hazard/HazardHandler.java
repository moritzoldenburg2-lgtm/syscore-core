package de.mts.syscore.hazard;

import de.mts.syscore.SysCoreConstants;
import de.mts.syscore.config.SysCoreCommonConfig;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Hazard gameplay for dangerous materials. Fully server-side, throttled to one evaluation per second per player
 * and globally switchable via {@link SysCoreCommonConfig#enableHazardEffects()}.
 *
 * <ul>
 *   <li>Water-reactive items (alkali metals) ignite the holder in water/rain and pop as item entities in water.</li>
 *   <li>Radioactive items poison the holder unless two armor pieces are worn (items inside shulkers/containers are shielded).</li>
 *   <li>Corrosive fluids hurt on contact.</li>
 *   <li>Cryogenic buckets in hand cause frostbite.</li>
 * </ul>
 * Sealed ampoules ({@code #c:ampoules}) and filled gas canisters are always exempt.
 */
public final class HazardHandler {

    public static final TagKey<Item> WATER_REACTIVE = itemTag("syscore", "water_reactive");
    public static final TagKey<Item> RADIOACTIVE = itemTag("syscore", "radioactive");
    public static final TagKey<Item> CRYOGENIC = itemTag("syscore", "cryogenic");
    public static final TagKey<Item> AMPOULES = itemTag("c", "ampoules");
    public static final TagKey<Fluid> CORROSIVE_FLUIDS = TagKey.create(
            Registries.FLUID, Identifier.fromNamespaceAndPath(SysCoreConstants.MOD_ID, "corrosive"));

    private static final int INTERVAL_TICKS = 20;

    private HazardHandler() {
    }

    private static TagKey<Item> itemTag(String namespace, String path) {
        return TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(namespace, path));
    }

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (player.tickCount % INTERVAL_TICKS != 0
                || player.isCreative() || player.isSpectator()
                || !SysCoreCommonConfig.enableHazardEffects()) {
            return;
        }
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }

        boolean waterReactive = false;
        boolean radioactive = false;
        boolean plutonium = false;
        int size = player.getInventory().getContainerSize();
        for (int i = 0; i < size; i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.isEmpty() || isExempt(stack)) {
                continue;
            }
            if (stack.is(WATER_REACTIVE)) {
                waterReactive = true;
            }
            if (stack.is(RADIOACTIVE)) {
                radioactive = true;
                if (isPlutonium(stack)) {
                    plutonium = true;
                }
            }
        }

        if (waterReactive && player.isInWaterOrRain()) {
            level.sendParticles(ParticleTypes.FLAME, player.getX(), player.getY() + 1.0, player.getZ(), 8, 0.3, 0.4, 0.3, 0.02);
            player.hurtServer(level, level.damageSources().onFire(), 2.0F);
            player.igniteForSeconds(2.0F);
            player.sendOverlayMessage(Component.translatable("hazard.syscore.warn.water_reactive"));
        }

        if (radioactive && armorPieces(player) < 2) {
            player.addEffect(new MobEffectInstance(MobEffects.POISON, 60, 0, false, true));
            if (plutonium) {
                player.addEffect(new MobEffectInstance(MobEffects.WITHER, 60, 0, false, true));
            }
            player.sendOverlayMessage(Component.translatable("hazard.syscore.warn.radioactive"));
        }

        if (level.getFluidState(player.blockPosition()).is(CORROSIVE_FLUIDS)) {
            player.hurtServer(level, level.damageSources().magic(), 1.5F);
            player.sendOverlayMessage(Component.translatable("hazard.syscore.warn.corrosive"));
        }

        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack held = player.getItemInHand(hand);
            if (!held.isEmpty() && held.is(CRYOGENIC) && !isExempt(held)) {
                player.setTicksFrozen(Math.min(player.getTicksRequiredToFreeze() + 40, player.getTicksFrozen() + 60));
                player.hurtServer(level, level.damageSources().freeze(), 1.0F);
                player.sendOverlayMessage(Component.translatable("hazard.syscore.warn.cryogenic"));
                break;
            }
        }
    }

    public static void onEntityTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof ItemEntity itemEntity)
                || itemEntity.tickCount % 10 != 0
                || !itemEntity.isInWater()
                || !(itemEntity.level() instanceof ServerLevel level)
                || !SysCoreCommonConfig.enableHazardEffects()) {
            return;
        }
        ItemStack stack = itemEntity.getItem();
        if (stack.is(WATER_REACTIVE) && !isExempt(stack)) {
            level.sendParticles(ParticleTypes.POOF, itemEntity.getX(), itemEntity.getY() + 0.2, itemEntity.getZ(), 6, 0.1, 0.1, 0.1, 0.02);
            level.explode(itemEntity, itemEntity.getX(), itemEntity.getY(), itemEntity.getZ(), 0.8F, Level.ExplosionInteraction.NONE);
            itemEntity.discard();
        }
    }

    private static boolean isExempt(ItemStack stack) {
        if (stack.is(AMPOULES)) {
            return true;
        }
        Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return SysCoreConstants.MOD_ID.equals(id.getNamespace())
                && (id.getPath().equals("gas_canister") || id.getPath().endsWith("_gas_canister"));
    }

    private static boolean isPlutonium(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().contains("plutonium");
    }

    private static int armorPieces(ServerPlayer player) {
        int count = 0;
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            if (!player.getItemBySlot(slot).isEmpty()) {
                count++;
            }
        }
        return count;
    }
}
