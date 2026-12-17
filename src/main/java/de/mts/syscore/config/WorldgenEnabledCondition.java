package de.mts.syscore.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.neoforged.neoforge.common.conditions.ICondition;

import java.util.Objects;

/**
 * Custom NeoForge {@link ICondition} ({@code syscore:worldgen_enabled}) gating per-ore, deposit,
 * and rubber-tree {@code BiomeModifier}s via {@link SysCoreCommonConfig#isWorldgenEnabled(String)}.
 */
public record WorldgenEnabledCondition(String feature) implements ICondition {

    public static final MapCodec<WorldgenEnabledCondition> CODEC = RecordCodecBuilder.mapCodec(inst -> inst.group(
            Codec.STRING.fieldOf("feature").forGetter(WorldgenEnabledCondition::feature)
    ).apply(inst, WorldgenEnabledCondition::new));

    public WorldgenEnabledCondition {
        Objects.requireNonNull(feature, "feature");
    }

    @Override
    public boolean test(IContext context) {
        return SysCoreCommonConfig.isWorldgenEnabled(feature);
    }

    @Override
    public MapCodec<? extends ICondition> codec() {
        return CODEC;
    }
}
