package net.ty.createcraftedbeginning.compat.jei.category;

import com.simibubi.create.compat.jei.category.CreateRecipeCategory;
import com.simibubi.create.content.processing.recipe.ProcessingOutput;
import com.simibubi.create.foundation.gui.AllGuiTextures;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import net.minecraft.ChatFormatting;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.ty.createcraftedbeginning.api.gas.GasPressure;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.compat.jei.CCBJEIPlugin;
import net.ty.createcraftedbeginning.compat.jei.category.animations.AnimatedGasExchangeChamber;
import net.ty.createcraftedbeginning.gas.visual.GasUnitFormat;
import net.ty.createcraftedbeginning.recipe.GasExchangeRecipe;
import net.ty.createcraftedbeginning.recipe.GasExtractionRecipe;
import net.ty.createcraftedbeginning.recipe.GasInjectionRecipe;
import net.ty.createcraftedbeginning.recipe.gas.GasRecipeRequirement;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Arrays;
import java.util.List;

import static com.simibubi.create.compat.jei.category.CreateRecipeCategory.addFluidSlot;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class GasExchangeCategory<T extends GasExchangeRecipe> extends CCBRecipeCategory<T> {
    private final AnimatedGasExchangeChamber depotChamber = new AnimatedGasExchangeChamber(false);
    private final AnimatedGasExchangeChamber basinChamber = new AnimatedGasExchangeChamber(true);

    public GasExchangeCategory(Info<T> info) {
        super(info);
    }

    @Override
    public void draw(T recipe, IRecipeSlotsView iRecipeSlotsView, GuiGraphics graphics, double mouseX, double mouseY) {
        AllGuiTextures.JEI_SHADOW.render(graphics, 62, 57);
        if (recipe instanceof GasExtractionRecipe) {
            AllGuiTextures.JEI_DOWN_ARROW.render(graphics, 131, 12);
        }
        else {
            AllGuiTextures.JEI_DOWN_ARROW.render(graphics, 126, 29);
        }

        if (!recipe.canProcessOnBelt()) {
            basinChamber.draw(graphics, background.getWidth() / 2 - 13, 22);
            return;
        }

        depotChamber.draw(graphics, background.getWidth() / 2 - 13, 22);
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, T recipe, IFocusGroup focuses) {
        if (recipe instanceof GasExtractionRecipe extraction) {
            GasStack output = extraction.getPrimaryGasResult();
            builder.addSlot(RecipeIngredientRole.OUTPUT, 132, 32).setBackground(getRenderedSlot(), -1, -1).addIngredient(CCBJEIPlugin.GAS_STACK, output.copy()).addRichTooltipCallback((view, tooltip) -> {
                tooltip.add(GasUnitFormat.amount(output.getAmount()).style(ChatFormatting.GRAY).component());
                long maximumPressurePa = extraction.getMaximumPressurePa();
                if (maximumPressurePa != Long.MAX_VALUE) {
                    tooltip.add(Component.translatable("createcraftedbeginning.jei.gas.maximum_pressure", GasPressure.formatAtm(maximumPressurePa)).withStyle(ChatFormatting.GOLD));
                }
            });
        }
        else if (recipe instanceof GasInjectionRecipe injection) {
            GasRecipeRequirement gasRequirement = injection.getGasRequirement();
            List<GasStack> gases = Arrays.stream(gasRequirement.getGases()).map(GasStack::copy).toList();
            builder.addSlot(RecipeIngredientRole.INPUT, 27, 32).setBackground(getRenderedSlot(), -1, -1).addIngredients(CCBJEIPlugin.GAS_STACK, gases).addRichTooltipCallback((view, tooltip) -> addGasRequirementTooltip(tooltip, gasRequirement));
        }

        if (recipe.hasFluidInput()) {
            addFluidSlot(builder, 27, 51, recipe.getFluidIngredient());
        }
        else {
            builder.addSlot(RecipeIngredientRole.INPUT, 27, 51).setBackground(getRenderedSlot(), -1, -1).addIngredients(recipe.getIngredient());
        }

        if (recipe.hasFluidOutput()) {
            addFluidSlot(builder, 132, 51, recipe.getFluidResult());
            return;
        }

        ProcessingOutput output = recipe.getRollableResults().getFirst();
        builder.addSlot(RecipeIngredientRole.OUTPUT, 132, 51).setBackground(getRenderedSlot(output), -1, -1).addItemStack(output.getStack()).addRichTooltipCallback(CreateRecipeCategory.addStochasticTooltip(output));
    }
}
