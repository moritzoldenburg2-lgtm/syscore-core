package de.mts.syscore.config;

import com.mojang.serialization.MapCodec;
import net.neoforged.neoforge.common.conditions.ICondition;

/**
 * Custom NeoForge {@link ICondition} ({@code syscore:fe_inverter_enabled}) hiding the
 * {@code fe_ac_inverter} crafting recipe when {@link SysCoreCommonConfig#enableFeInverter()} is {@code false}.
 */
public final class FeInverterEnabledCondition implements ICondition {

    public static final FeInverterEnabledCondition INSTANCE = new FeInverterEnabledCondition();
    public static final MapCodec<FeInverterEnabledCondition> CODEC = MapCodec.unit(INSTANCE);

    private FeInverterEnabledCondition() {
    }

    @Override
    public boolean test(IContext context) {
        return SysCoreCommonConfig.enableFeInverter();
    }

    @Override
    public MapCodec<? extends ICondition> codec() {
        return CODEC;
    }
}
