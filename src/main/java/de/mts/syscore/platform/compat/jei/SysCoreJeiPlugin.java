package de.mts.syscore.platform.compat.jei;

import de.mts.syscore.SysCoreConstants;
import de.mts.syscore.core.recipe.RecipeCatalogService;
import de.mts.syscore.core.recipe.RecipeCatalogService.CatalogEntry;
import de.mts.syscore.platform.client.screen.ExtendedWorkbenchScreen;
import de.mts.syscore.platform.registry.ModBlocks;
import de.mts.syscore.platform.registry.ModDataComponents;
import de.mts.syscore.platform.registry.ModItems;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.types.IRecipeType;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.ISubtypeRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ItemLike;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Native {@link JeiPlugin} for SysCore Core on NeoForge 26.1.2:
 * <ul>
 *     <li>Registers distinct DataComponent subtypes for filled {@code GasCanisterItem}s</li>
 *     <li>Registers all 11 SysCore Tier-1 mechanical and chemical/cryo/nuclear process machine categories</li>
 *     <li>Registers all machine blocks (plus Extended Workbench, Autocrafter & Electric Furnace) as JEI catalysts</li>
 *     <li>Registers {@link ExtendedWorkbenchScreen#getExtraGuiAreas()} so JEI never overlaps the adjacent inventory or preset panels</li>
 * </ul>
 */
@JeiPlugin
public class SysCoreJeiPlugin implements IModPlugin {

    private static final Identifier PLUGIN_UID =
            Identifier.fromNamespaceAndPath(SysCoreConstants.MOD_ID, "jei_plugin");

    private record WorkstationBinding(
            String workstationId,
            IRecipeType<CatalogEntry> recipeType,
            java.util.function.Supplier<ItemLike> blockSupplier,
            String langKey,
            boolean hasFluids
    ) {
    }

    private static final List<WorkstationBinding> WORKSTATIONS = List.of(
            binding("crusher", ModBlocks.CRUSHER::get, false),
            binding("plate_bender", ModBlocks.PLATE_BENDER::get, false),
            binding("wiremill", ModBlocks.WIREMILL::get, false),
            binding("electric_furnace", ModBlocks.ELECTRIC_FURNACE::get, false),
            binding("assembler", ModBlocks.ASSEMBLER::get, false),
            binding("wood_extractor", ModBlocks.WOOD_EXTRACTOR::get, true),
            binding("arc_smelter", ModBlocks.ARC_SMELTER::get, true),
            binding("fluid_caster", ModBlocks.FLUID_CASTER::get, true),
            binding("electrolyzer", ModBlocks.ELECTROLYZER::get, true),
            binding("chemical_reactor", ModBlocks.CHEMICAL_REACTOR::get, true),
            binding("cryo_separator", ModBlocks.CRYO_SEPARATOR::get, true),
            binding("nuclear_cell", ModBlocks.NUCLEAR_CELL::get, true)
    );

    private static WorkstationBinding binding(
            String path,
            java.util.function.Supplier<ItemLike> blockSupplier,
            boolean hasFluids
    ) {
        return new WorkstationBinding(
                SysCoreConstants.MOD_ID + ":" + path,
                IRecipeType.create(SysCoreConstants.MOD_ID, path, CatalogEntry.class),
                blockSupplier,
                "block.syscore." + path,
                hasFluids
        );
    }

    public static Map<String, IRecipeType<CatalogEntry>> getRegisteredRecipeTypes() {
        Map<String, IRecipeType<CatalogEntry>> map = new LinkedHashMap<>();
        for (WorkstationBinding b : WORKSTATIONS) {
            map.put(b.workstationId(), b.recipeType());
        }
        return map;
    }

    @Override
    public Identifier getPluginUid() {
        return PLUGIN_UID;
    }

    @Override
    public void registerItemSubtypes(ISubtypeRegistration registration) {
        registration.registerFromDataComponentTypes(
                ModItems.GAS_CANISTER.get(),
                ModDataComponents.FLUID_CONTENT.get()
        );
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        IGuiHelper guiHelper = registration.getJeiHelpers().getGuiHelper();
        for (WorkstationBinding b : WORKSTATIONS) {
            registration.addRecipeCategories(new SysCoreMachineJeiCategory(
                    guiHelper,
                    b.recipeType(),
                    b.blockSupplier().get(),
                    b.langKey(),
                    b.hasFluids()
            ));
        }
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        ensureClientCatalogLoaded();
        RecipeCatalogService catalog = RecipeCatalogService.getDefault();
        for (WorkstationBinding b : WORKSTATIONS) {
            List<CatalogEntry> entries = catalog.findForWorkstation(b.workstationId());
            if (!entries.isEmpty()) {
                registration.addRecipes(b.recipeType(), entries);
            }
        }
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        for (WorkstationBinding b : WORKSTATIONS) {
            registration.addCraftingStation(b.recipeType(), b.blockSupplier().get());
        }
        // Extended Workbench & Autocrafter catalyze Vanilla 3x3 Crafting; Electric Furnace catalyzes Smelting & Blasting; Coal Alternator catalyzes Fuels
        registration.addCraftingStation(RecipeTypes.CRAFTING, ModBlocks.EXTENDED_WORKBENCH.get(), ModBlocks.AUTOCRAFTER.get());
        registration.addCraftingStation(RecipeTypes.SMELTING, ModBlocks.ELECTRIC_FURNACE.get());
        registration.addCraftingStation(RecipeTypes.BLASTING, ModBlocks.ELECTRIC_FURNACE.get());
        registration.addCraftingStation(RecipeTypes.SMELTING_FUEL, ModBlocks.COAL_ALTERNATOR_230V.get());
    }

    @Override
    public void registerRecipeTransferHandlers(mezz.jei.api.registration.IRecipeTransferRegistration registration) {
        registration.addRecipeTransferHandler(
                new ExtendedWorkbenchTransferHandler(registration.getTransferHelper()),
                RecipeTypes.CRAFTING
        );
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addGuiContainerHandler(ExtendedWorkbenchScreen.class, new IGuiContainerHandler<>() {
            @Override
            public List<Rect2i> getGuiExtraAreas(ExtendedWorkbenchScreen screen) {
                return screen.getExtraGuiAreas();
            }
        });
    }

    private static void ensureClientCatalogLoaded() {
        try {
            Minecraft mc = Minecraft.getInstance();
            if (mc != null && mc.getResourceManager() != null) {
                Identifier resLoc = Identifier.fromNamespaceAndPath(SysCoreConstants.MOD_ID, "recipe_catalog.json");
                var opt = mc.getResourceManager().getResource(resLoc);
                if (opt.isPresent()) {
                    try (var stream = opt.get().open();
                         var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                        RecipeCatalogService loaded = RecipeCatalogService.fromJsonReader(reader);
                        if (!loaded.getAllEntries().isEmpty()) {
                            RecipeCatalogService.setDefault(loaded);
                        }
                    }
                }
            }
        } catch (Exception ignored) {
            RecipeCatalogService.getDefault();
        }
    }
}
