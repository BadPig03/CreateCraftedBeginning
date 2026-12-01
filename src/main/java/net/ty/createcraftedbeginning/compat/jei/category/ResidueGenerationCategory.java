package net.ty.createcraftedbeginning.compat.jei.category;

import com.simibubi.create.foundation.gui.AllGuiTextures;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.neoforge.NeoForgeTypes;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import net.minecraft.ChatFormatting;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.fluids.FluidStack;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.compat.jei.CCBJEIPlugin;
import net.ty.createcraftedbeginning.recipe.ResidueGenerationRecipe;
import net.ty.createcraftedbeginning.recipe.gas.GasRecipeRequirement;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Arrays;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class ResidueGenerationCategory extends CCBRecipeCategory<ResidueGenerationRecipe> {
    private static final int NOTE_COLOR = 0x404040;

    public ResidueGenerationCategory(Info<ResidueGenerationRecipe> info) {
        super(info);
    }

    @Override
    protected void draw(ResidueGenerationRecipe recipe, IRecipeSlotsView recipeSlotsView, GuiGraphics graphics, double mouseX, double mouseY) {
        Font font = Minecraft.getInstance().font;
        Component note = Component.translatable("createcraftedbeginning.recipe.residue_generation.no_machine");
        graphics.drawString(font, note, (background.getWidth() - font.width(note)) / 2, 3, NOTE_COLOR, false);
        AllGuiTextures.JEI_LONG_ARROW.render(graphics, 52, 23);
        if (recipe.hasResidueOutput()) {
            return;
        }

        Component text = Component.translatable("createcraftedbeginning.recipe.residue_generation.no_residue");
        graphics.drawString(font, text, 141 - font.width(text) / 2, 40, NOTE_COLOR, false);
    }

    @Override
    protected void setRecipe(IRecipeLayoutBuilder builder, ResidueGenerationRecipe recipe, IFocusGroup focuses) {
        GasRecipeRequirement gasRequirement = recipe.getGasRequirement();
        List<GasStack> gasStacks = Arrays.stream(gasRequirement.getGases()).map(stack -> stack.copyWithAmount(1)).toList();
        builder.addSlot(RecipeIngredientRole.INPUT, 27, 20).setBackground(getRenderedSlot(), -1, -1).addIngredients(CCBJEIPlugin.GAS_STACK, gasStacks).addRichTooltipCallback((view, tooltip) -> tooltip.add(Component.translatable("createcraftedbeginning.recipe.residue_generation.gas_mapping").withStyle(ChatFormatting.GRAY)));
        IRecipeSlotBuilder outputSlot = builder.addSlot(RecipeIngredientRole.OUTPUT, 132, 20).setBackground(getRenderedSlot(), -1, -1);
        if (!recipe.hasResidueOutput()) {
            return;
        }

        if (recipe.getFluidResults().isEmpty()) {
            outputSlot.addItemStack(getResultItem(recipe).copyWithCount(1)).addRichTooltipCallback((view, tooltip) -> tooltip.add(Component.translatable("createcraftedbeginning.recipe.residue_generation.output_mapping").withStyle(ChatFormatting.GRAY)));
            return;
        }

        FluidStack fluid = recipe.getFluidResults().getFirst().copyWithAmount(1);
        outputSlot.addIngredient(NeoForgeTypes.FLUID_STACK, fluid).setFluidRenderer(1, false, 16, 16).addRichTooltipCallback((view, tooltip) -> {
            tooltip.clear();
            tooltip.add(fluid.getHoverName());
            tooltip.add(Component.translatable("createcraftedbeginning.recipe.residue_generation.output_mapping").withStyle(ChatFormatting.GRAY));
        });
    }
}
