package de.mts.syscore.platform.registry;

import de.mts.syscore.SysCoreConstants;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * DeferredRegisters for all SysCore NeoForge {@link FluidType}s and {@link Fluid}s
 * (MOLTEN, LIQUID_RT, CRYO_LIQUID, and negative-density GAS fluids).
 */
public final class ModFluids {

    public static final DeferredRegister<FluidType> FLUID_TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, SysCoreConstants.MOD_ID);

    public static final DeferredRegister<Fluid> FLUIDS =
            DeferredRegister.create(Registries.FLUID, SysCoreConstants.MOD_ID);

    private ModFluids() {
    }
}
