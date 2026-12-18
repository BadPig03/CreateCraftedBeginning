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
import net.minecraft.world.item.crafting.RecipeHolder;
import net.ty.createcraftedbeginning.compat.jei.CCBJEITextures;
import net.ty.createcraftedbeginning.compat.jei.category.animations.AnimatedBreezeCooler;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;
import net.ty.createcraftedbeginning.recipe.CoolingRecipe;
import net.ty.createcraftedbeginning.recipe.CoolingRecipeLookup;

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

    private static MutableComponent getProcessingTime(RecipeHolder<CoolingRecipe> holder) {
        if (holder.value().isCreativeIceCream()) {
            return Component.translatable("createcraftedbeginning.generic.infinity_mark");
        }

        int ticks = CoolingRecipeLookup.getCoolingTime(holder);
        if (ticks == 0) {
            return CCBLang.translateDirect("gui.option_disabled");
        }
        if (ticks % 20 != 0) {
            return CCBLang.translateDirect("gui.ticks", ticks);
        }

        return CCBLang.secondsWithGameTicks(ticks, 20).component();
    }

    @Override
    public void draw(RecipeHolder<CoolingRecipe> holder, IRecipeSlotsView slots, GuiGraphics graphics, double mouseX, double mouseY) {
        super.draw(holder, slots, graphics, mouseX, mouseY);
        Font font = Minecraft.getInstance().font;
        MutableComponent time = getProcessingTime(holder);
        int textX = background.getWidth() / 2 - font.width(time) / 2 - 12;
        graphics.drawString(font, time, textX, 22, COLOR, false);
    }

    @Override
    public void draw(CoolingRecipe recipe, IRecipeSlotsView iRecipeSlotsView, GuiGraphics graphics, double mouseX, double mouseY) {
        AllGuiTextures.JEI_SHADOW.render(graphics, 122, 37);
        AllGuiTextures.JEI_LONG_ARROW.render(graphics, 42, 30);
        CCBJEITextures.JEI_COOLING_BACKGROUND.render(graphics, 16, 8);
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
