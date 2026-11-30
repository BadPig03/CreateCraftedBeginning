package net.ty.createcraftedbeginning.compat.jei.category;

import com.simibubi.create.foundation.gui.AllGuiTextures;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.neoforge.NeoForgeTypes;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.ty.createcraftedbeginning.compat.jei.CCBJEITextures;
import net.ty.createcraftedbeginning.compat.jei.category.animations.AnimatedBreezeCooler;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;
import net.ty.createcraftedbeginning.recipe.CoolingRecipe;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Arrays;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class CoolingCategory extends CCBRecipeCategory<CoolingRecipe> {
    private static final int COLOR = 0x888888;
    private final AnimatedBreezeCooler cooler = new AnimatedBreezeCooler();

    public CoolingCategory(Info<CoolingRecipe> info) {
        super(info);
    }

    private static MutableComponent getProcessingTime(CoolingRecipe recipe) {
        if (!recipe.isFluidIngredients() && recipe.isCreativeIceCream()) {
            return Component.translatable("createcraftedbeginning.generic.infinity_mark");
        }

        return CCBLang.secondsWithGameTicks(recipe.getProcessingDuration(), 20).component();
    }

    @Override
    public void draw(CoolingRecipe recipe, IRecipeSlotsView iRecipeSlotsView, GuiGraphics graphics, double mouseX, double mouseY) {
        Font font = Minecraft.getInstance().font;
        AllGuiTextures.JEI_SHADOW.render(graphics, 122, 37);
        AllGuiTextures.JEI_LONG_ARROW.render(graphics, 42, 30);
        CCBJEITextures.JEI_COOLING_BACKGROUND.render(graphics, 16, 8);

        MutableComponent time = getProcessingTime(recipe);
        int textX = background.getWidth() / 2 - font.width(time) / 2 - 12;
        graphics.drawString(font, time, textX, 22, COLOR, false);
        cooler.draw(graphics, background.getWidth() / 2 + 44, 18);
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, CoolingRecipe recipe, IFocusGroup focuses) {
        if (recipe.isFluidIngredients()) {
            builder.addSlot(RecipeIngredientRole.INPUT, 16, 27).setFluidRenderer(1000, false, 16, 16).setBackground(getRenderedSlot(), -1, -1).addIngredients(NeoForgeTypes.FLUID_STACK, Arrays.asList(recipe.getFluidIngredient().getFluids()));
            return;
        }

        builder.addSlot(RecipeIngredientRole.INPUT, 16, 27).setBackground(getRenderedSlot(), -1, -1).addIngredients(recipe.getIngredient());
    }
}
