package de.mts.syscore.qol.clipboard.compat;

import de.mts.syscore.SysCoreConstants;
import de.mts.syscore.qol.clipboard.client.ClipboardScreen;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** JEI integration: drag items from the JEI list onto the clipboard list to add them. */
@JeiPlugin
public class ClipboardJeiPlugin implements IModPlugin {

    private static final Identifier UID = Identifier.fromNamespaceAndPath(SysCoreConstants.MOD_ID, "clipboard_jei");

    @Override
    public Identifier getPluginUid() {
        return UID;
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addGhostIngredientHandler(ClipboardScreen.class, new IGhostIngredientHandler<ClipboardScreen>() {
            @Override
            public <I> List<Target<I>> getTargetsTyped(ClipboardScreen screen, ITypedIngredient<I> ingredient, boolean doStart) {
                if (ingredient.getItemStack().isEmpty()) {
                    return List.of();
                }
                Rect2i area = screen.listArea();
                return List.of(new Target<I>() {
                    @Override
                    public Rect2i getArea() {
                        return area;
                    }

                    @Override
                    public void accept(I value) {
                        if (value instanceof ItemStack stack && !stack.isEmpty()) {
                            screen.addItem(BuiltInRegistries.ITEM.getKey(stack.getItem()));
                        }
                    }
                });
            }

            @Override
            public void onComplete() {
            }
        });
    }
}
