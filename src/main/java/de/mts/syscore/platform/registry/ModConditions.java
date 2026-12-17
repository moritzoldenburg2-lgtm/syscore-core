package de.mts.syscore.platform.registry;

import com.mojang.serialization.MapCodec;
import de.mts.syscore.SysCoreConstants;
import de.mts.syscore.config.FeInverterEnabledCondition;
import de.mts.syscore.config.WorldgenEnabledCondition;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Registers custom NeoForge {@link ICondition} codecs for Worldgen toggles and FE Inverter recipe visibility.
 */
public final class ModConditions {

    public static final DeferredRegister<MapCodec<? extends ICondition>> CONDITION_CODECS =
            DeferredRegister.create(NeoForgeRegistries.Keys.CONDITION_CODECS, SysCoreConstants.MOD_ID);

    public static final DeferredHolder<MapCodec<? extends ICondition>, MapCodec<WorldgenEnabledCondition>> WORLDGEN_ENABLED =
            CONDITION_CODECS.register("worldgen_enabled", () -> WorldgenEnabledCondition.CODEC);

    public static final DeferredHolder<MapCodec<? extends ICondition>, MapCodec<FeInverterEnabledCondition>> FE_INVERTER_ENABLED =
            CONDITION_CODECS.register("fe_inverter_enabled", () -> FeInverterEnabledCondition.CODEC);

    private ModConditions() {
    }
}
