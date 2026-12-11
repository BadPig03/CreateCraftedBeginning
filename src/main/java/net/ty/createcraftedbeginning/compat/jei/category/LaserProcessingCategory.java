package net.ty.createcraftedbeginning.compat.jei.category;

import com.simibubi.create.AllRecipeTypes;
import com.simibubi.create.compat.jei.category.CreateRecipeCategory;
import com.simibubi.create.content.processing.recipe.ProcessingOutput;
import com.simibubi.create.foundation.gui.AllGuiTextures;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.ty.createcraftedbeginning.compat.jei.category.animations.LaserProcessingDisplay;
import net.ty.createcraftedbeginning.config.CCBConfig;
import net.ty.createcraftedbeginning.recipe.LaserProcessingRecipe;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Arrays;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class LaserProcessingCategory extends CCBRecipeCategory<LaserProcessingRecipe> {
    private static final int BEAM_CENTER_Y = 40;

    public LaserProcessingCategory(Info<LaserProcessingRecipe> info) {
        super(info);
    }

    public static void addPolishingRecipes(List<RecipeHolder<LaserProcessingRecipe>> recipes) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || !CCBConfig.server().opticalPower.amethystCaptureCage.enableAutomaticPolishingRecipes.get()) {
            return;
        }

        for (RecipeHolder<Recipe<SingleRecipeInput>> holder : level.getRecipeManager().getAllRecipesFor(AllRecipeTypes.SANDPAPER_POLISHING.<SingleRecipeInput, Recipe<SingleRecipeInput>>getType())) {
            Recipe<SingleRecipeInput> recipe = holder.value();
            List<ItemStack> inputs = Arrays.stream(recipe.getIngredients().getFirst().getItems()).filter(stack -> holder.equals(LaserProcessingRecipe.find(level, new SingleRecipeInput(stack), true))).toList();
            if (inputs.isEmpty()) {
                continue;
            }

            LaserProcessingRecipe display = LaserProcessingRecipe.polishingDisplay(Ingredient.of(inputs.stream()), recipe.getResultItem(level.registryAccess()));
            recipes.add(new RecipeHolder<>(holder.id(), display));
        }
    }

    @Override
    protected void draw(LaserProcessingRecipe recipe, IRecipeSlotsView slots, GuiGraphics graphics, double mouseX, double mouseY) {
        AllGuiTextures.JEI_SHADOW.render(graphics, 62, 57);
        AllGuiTextures.JEI_DOWN_ARROW.render(graphics, 126, 29);
        LaserProcessingDisplay.draw(graphics, getWidth() / 2, BEAM_CENTER_Y, 16);
    }

    @Override
    protected void setRecipe(IRecipeLayoutBuilder builder, LaserProcessingRecipe recipe, IFocusGroup focuses) {
        LaserFluxSlot.add(builder, recipe, getWidth() / 2, BEAM_CENTER_Y);
        builder.addSlot(RecipeIngredientRole.INPUT, 27, 51).setBackground(getRenderedSlot(), -1, -1).addIngredients(recipe.getIngredients().getFirst());
        ProcessingOutput output = recipe.getRollableResults().getFirst();
        builder.addSlot(RecipeIngredientRole.OUTPUT, 132, 51).setBackground(getRenderedSlot(output), -1, -1).addItemStack(output.getStack()).addRichTooltipCallback(CreateRecipeCategory.addStochasticTooltip(output));
    }
}
