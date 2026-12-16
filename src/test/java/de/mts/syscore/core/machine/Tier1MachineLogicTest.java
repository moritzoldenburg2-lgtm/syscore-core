package de.mts.syscore.core.machine;

import de.mts.syscore.core.api.LockoutReason;
import de.mts.syscore.core.api.MachineState;
import de.mts.syscore.core.api.ProcessModifier;
import de.mts.syscore.core.power.PowerSolveResult;
import de.mts.syscore.core.recipe.BlueprintRecipe;
import de.mts.syscore.core.recipe.RecipeRegistry;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class Tier1MachineLogicTest {

    private static PowerSolveResult powerAt(double freqHz, double speedMult, double effFactor, LockoutReason reason) {
        return new PowerSolveResult(230.0, freqHz, 5.0, 0.0, 0.0, 0.0, speedMult, effFactor, reason, Collections.emptyMap());
    }

    @Test
    void crusherWiremillElectricFurnaceAndAssemblerRespectSingleVsDualInputDesign() {
        assertEquals(1, Tier1MachineType.CRUSHER.getInputSlotCount());
        assertEquals(1, Tier1MachineType.PLATE_BENDER.getInputSlotCount());
        assertEquals(1, Tier1MachineType.WIREMILL.getInputSlotCount());
        assertEquals(1, Tier1MachineType.ELECTRIC_FURNACE.getInputSlotCount());
        assertEquals(2, Tier1MachineType.ASSEMBLER.getInputSlotCount());
        assertEquals(Tier1MachineType.ASSEMBLER, Tier1MachineType.forRecipeMachine("coiler").orElseThrow());

        RecipeRegistry recipes = RecipeRegistry.createWithCoreDefaults();
        for (BlueprintRecipe r : recipes.getRecipesForMachine("electric_furnace")) {
            assertEquals(1, r.itemInputs().size(), "Electric Furnace recipes must be strictly 1-input: " + r.recipeId());
        }

        Tier1MachineLogic wiremill = new Tier1MachineLogic("wm1", Tier1MachineType.WIREMILL);
        wiremill.applyPowerState(powerAt(50.0, 1.0, 1.0, LockoutReason.NONE));

        Map<String, Integer> in = new HashMap<>(Map.of("minecraft:copper_ingot", 1));
        Map<String, Integer> out = new HashMap<>();
        assertTrue(wiremill.advanceWork(80.0, in, out, recipes));
        assertEquals(2, out.get("syscore:copper_wire"));

        // Register higher-priority add-on blueprint producing 3 copper wires
        recipes.register(new BlueprintRecipe(
                "cnc_addon:wiremill/copper_wire_precision", "wiremill", "cnc_addon", 10,
                Map.of("minecraft:copper_ingot", 1), Map.of("syscore:copper_wire", 3), 60, 1400.0
        ));
        Map<String, Integer> in2 = new HashMap<>(Map.of("minecraft:copper_ingot", 1));
        Map<String, Integer> out2 = new HashMap<>();
        assertTrue(wiremill.advanceWork(60.0, in2, out2, recipes));
        assertEquals(3, out2.get("syscore:copper_wire"));

        // Strictly single-input Electric Furnace smelting
        Tier1MachineLogic furnace = new Tier1MachineLogic("ef1", Tier1MachineType.ELECTRIC_FURNACE);
        furnace.applyPowerState(powerAt(50.0, 1.0, 1.0, LockoutReason.NONE));
        Map<String, Integer> smeltIn = new HashMap<>(Map.of("syscore:silver_dust", 1));
        Map<String, Integer> smeltOut = new HashMap<>();
        assertTrue(furnace.advanceWork(100.0, smeltIn, smeltOut, recipes));
        assertEquals(1, smeltOut.get("syscore:silver_ingot"));
    }

    @Test
    void frequency60HzAndProcessModifierSpeedUpWorkAndLockoutHaltsUntilReset() {
        RecipeRegistry recipes = RecipeRegistry.createWithCoreDefaults();
        Tier1MachineLogic crusher = new Tier1MachineLogic("cr1", Tier1MachineType.CRUSHER);

        // 60 Hz -> 1.2x speed, ~0.40 efficiency -> higher effective power draw
        double eff60 = 1.0 / (1.0 + 0.015 * 10.0 * 10.0);
        crusher.applyPowerState(powerAt(60.0, 1.2, eff60, LockoutReason.NONE));
        crusher.setProcessModifier(new ProcessModifier(1.5, 0.85));

        Map<String, Integer> in = new HashMap<>(Map.of("minecraft:raw_iron", 1));
        Map<String, Integer> out = new HashMap<>();
        // Effective rate = 1.2 * 1.5 = 1.8x -> 100 ticks finishes in ~56 ticks
        assertTrue(crusher.advanceWork(56.0, in, out, recipes));
        assertEquals(2, out.get("syscore:iron_dust"));
        assertTrue(crusher.getActivePowerWatts() > Tier1MachineType.CRUSHER.getBasePowerWatts());

        // Trigger FREQ_OUT_OF_RANGE lockout
        crusher.applyPowerState(powerAt(75.0, 0.0, 0.0, LockoutReason.FREQ_OUT_OF_RANGE));
        assertEquals(LockoutReason.FREQ_OUT_OF_RANGE, crusher.getLockoutReason());
        assertEquals(MachineState.LOCKOUT, crusher.getMachineState());

        // Even after healthy power returns, machine remains locked out until resetLockout()
        crusher.applyPowerState(powerAt(50.0, 1.0, 1.0, LockoutReason.NONE));
        Map<String, Integer> in2 = new HashMap<>(Map.of("minecraft:raw_iron", 1));
        Map<String, Integer> out2 = new HashMap<>();
        assertFalse(crusher.advanceWork(200.0, in2, out2, recipes));

        assertTrue(crusher.resetLockout());
        crusher.applyPowerState(powerAt(50.0, 1.0, 1.0, LockoutReason.NONE));
        assertTrue(crusher.advanceWork(100.0, in2, out2, recipes));
        assertEquals(2, out2.get("syscore:iron_dust"));
    }
}
