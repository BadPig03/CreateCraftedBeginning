package net.ty.createcraftedbeginning.compat.jei.category;

import com.simibubi.create.compat.jei.category.sequencedAssembly.SequencedAssemblySubCategory;
import com.simibubi.create.content.processing.sequenced.SequencedRecipe;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.recipe.IFocusGroup;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.gui.GuiGraphics;
import net.ty.createcraftedbeginning.compat.jei.category.animations.LaserProcessingDisplay;
import net.ty.createcraftedbeginning.recipe.LaserProcessingRecipe;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class LaserAssemblySubCategory extends SequencedAssemblySubCategory {
    private static final int BEAM_CENTER_Y = 59;

    public LaserAssemblySubCategory() {
        super(25);
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, SequencedRecipe<?> step, IFocusGroup focuses, int slotX) {
        LaserFluxSlot.add(builder, (LaserProcessingRecipe) step.getRecipe(), slotX + getWidth() / 2, BEAM_CENTER_Y);
    }

    @Override
    public void draw(SequencedRecipe<?> step, GuiGraphics graphics, double mouseX, double mouseY, int stepIndex) {
        LaserProcessingDisplay.draw(graphics, getWidth() / 2, BEAM_CENTER_Y, 15);
    }
}
