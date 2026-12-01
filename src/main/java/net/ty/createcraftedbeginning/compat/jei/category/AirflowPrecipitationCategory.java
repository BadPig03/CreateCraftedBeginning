package net.ty.createcraftedbeginning.compat.jei.category;

import com.simibubi.create.content.processing.recipe.ProcessingOutput;
import com.simibubi.create.foundation.gui.AllGuiTextures;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import net.minecraft.ChatFormatting;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.gui.GuiGraphics;
import net.neoforged.neoforge.fluids.FluidStack;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.compat.jei.CCBJEIPlugin;
import net.ty.createcraftedbeginning.compat.jei.category.animations.AnimatedBreezeChamberAssembly;
import net.ty.createcraftedbeginning.gas.visual.GasUnitFormat;
import net.ty.createcraftedbeginning.recipe.AirflowPrecipitationRecipe;
import net.ty.createcraftedbeginning.recipe.gas.GasRecipeRequirement;
import net.ty.createcraftedbeginning.registry.CCBBlocks;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Arrays;
import java.util.List;

import static com.simibubi.create.compat.jei.category.CreateRecipeCategory.addFluidSlot;
import static com.simibubi.create.compat.jei.category.CreateRecipeCategory.addStochasticTooltip;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class AirflowPrecipitationCategory extends CCBRecipeCategory<AirflowPrecipitationRecipe> {
    private final AnimatedBreezeChamberAssembly chamber = new AnimatedBreezeChamberAssembly(CCBBlocks.AIRTIGHT_BASIN_BLOCK.getDefaultState(), false);

    public AirflowPrecipitationCategory(Info<AirflowPrecipitationRecipe> info) {
        super(info);
    }

    @Override
    protected void draw(AirflowPrecipitationRecipe recipe, IRecipeSlotsView recipeSlotsView, GuiGraphics graphics, double mouseX, double mouseY) {
        AllGuiTextures.JEI_SHADOW.render(graphics, 61, 54);
        if (recipe.getRollableResults().size() + recipe.getFluidResults().size() > 1) {
            AllGuiTextures.JEI_ARROW.render(graphics, 59, 77);
        }
        else {
            AllGuiTextures.JEI_LONG_ARROW.render(graphics, 52, 77);
        }
        chamber.draw(graphics, background.getWidth() / 2 - 17, 35);
    }

    @Override
    protected void setRecipe(IRecipeLayoutBuilder builder, AirflowPrecipitationRecipe recipe, IFocusGroup focuses) {
        GasRecipeRequirement gasRequirement = recipe.getGasRequirement();
        long consumed = recipe.hasPrecipitate() ? gasRequirement.amount() : 0;
        List<GasStack> gasStacks = Arrays.stream(gasRequirement.getGases()).map(stack -> stack.copyWithAmount(Math.max(1, consumed))).toList();
        builder.addSlot(RecipeIngredientRole.INPUT, 27, 74).setBackground(getRenderedSlot(), -1, -1).addIngredients(CCBJEIPlugin.GAS_STACK, gasStacks).addRichTooltipCallback((view, tooltip) -> tooltip.add(GasUnitFormat.amount(consumed).style(ChatFormatting.GRAY).component()));
        List<ProcessingOutput> items = recipe.getRollableResults();
        List<FluidStack> fluids = recipe.getFluidResults();
        int total = items.size() + fluids.size();
        if (total == 0) {
            builder.addSlot(RecipeIngredientRole.OUTPUT, 132, 74).setBackground(getRenderedSlot(), -1, -1);
            return;
        }

        int columns = Math.min(total, 3);
        for (int i = 0; i < total; i++) {
            int x = 132 + (i % columns) * 19 - (columns - 1) * 19 / 2;
            int y = 74 - ((total - 1) / columns - i / columns) * 19;
            if (i < items.size()) {
                ProcessingOutput item = items.get(i);
                builder.addSlot(RecipeIngredientRole.OUTPUT, x, y).setBackground(getRenderedSlot(item), -1, -1).addItemStack(item.getStack()).addRichTooltipCallback(addStochasticTooltip(item));
            }
            else {
                addFluidSlot(builder, x, y, fluids.get(i - items.size()));
            }
        }
    }
}
