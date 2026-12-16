package net.ty.createcraftedbeginning.compat.jei.category;

import com.simibubi.create.content.kinetics.crusher.AbstractCrushingRecipe;
import com.simibubi.create.content.kinetics.millstone.MillingRecipe;
import com.simibubi.create.content.processing.recipe.ProcessingOutput;
import com.simibubi.create.foundation.gui.AllGuiTextures;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.ty.createcraftedbeginning.compat.jei.CCBJEITextures;
import net.ty.createcraftedbeginning.compat.jei.category.animations.AnimatedAirtightForgingPress;
import net.ty.createcraftedbeginning.content.airtights.airtightforgingpress.AirtightForgingPressRecipeLookup;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Arrays;
import java.util.List;

import static com.simibubi.create.compat.jei.category.CreateRecipeCategory.addStochasticTooltip;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class ForgingPressCrushingCategory extends CCBRecipeCategory<AbstractCrushingRecipe> {
    private final AnimatedAirtightForgingPress forgingPress = new AnimatedAirtightForgingPress();

    public ForgingPressCrushingCategory(Info<AbstractCrushingRecipe> info) {
        super(info);
    }

    public static List<ItemStack> getDisplayInputs(AbstractCrushingRecipe recipe) {
        NonNullList<Ingredient> ingredients = recipe.getIngredients();
        if (ingredients.isEmpty()) {
            return List.of();
        }

        ItemStack[] stacks = ingredients.getFirst().getItems();
        if (!(recipe instanceof MillingRecipe)) {
            return List.of(stacks);
        }

        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return List.of();
        }

        return Arrays.stream(stacks).filter(stack -> !AirtightForgingPressRecipeLookup.hasCrushingRecipe(level, stack)).toList();
    }

    @Override
    protected void draw(AbstractCrushingRecipe recipe, IRecipeSlotsView recipeSlotsView, GuiGraphics graphics, double mouseX, double mouseY) {
        CCBJEITextures.JEI_PRESS_HEAD_TOOL.render(graphics, 24, 43);
        AllGuiTextures.JEI_SHADOW.render(graphics, 66, 66);
        AllGuiTextures.JEI_LONG_ARROW.render(graphics, background.getWidth() / 2 - 35, 86);
        forgingPress.draw(graphics, background.getWidth() / 2 - 8, 58);
    }

    @Override
    protected void setRecipe(IRecipeLayoutBuilder builder, AbstractCrushingRecipe recipe, IFocusGroup focuses) {
        List<ItemStack> inputs = getDisplayInputs(recipe);
        if (inputs.isEmpty()) {
            return;
        }

        builder.addSlot(RecipeIngredientRole.INPUT, 18, 82).setBackground(getRenderedSlot(), -1, -1).addItemStacks(inputs);
        builder.addSlot(RecipeIngredientRole.CATALYST, 42, 45).setBackground(getRenderedSlot(), -1, -1).addItemStack(new ItemStack(Items.HEAVY_CORE)).addRichTooltipCallback((view, tooltip) -> tooltip.add(Component.translatable("createcraftedbeginning.recipe.forging_press_auto_crushing.press_head")));
        boolean milling = recipe instanceof MillingRecipe;
        List<ProcessingOutput> results = recipe.getRollableResults();
        for (int resultIndex = 0; resultIndex < results.size(); resultIndex++) {
            ProcessingOutput result = results.get(resultIndex);
            int slotX = 132 + resultIndex % 2 * 19;
            int slotY = 82 - resultIndex / 2 * 19;
            IRecipeSlotBuilder slot = builder.addSlot(RecipeIngredientRole.OUTPUT, slotX, slotY).setBackground(getRenderedSlot(result), -1, -1).addItemStack(result.getStack()).addRichTooltipCallback(addStochasticTooltip(result));
            if (!milling || resultIndex != 0) {
                continue;
            }

            slot.addRichTooltipCallback((view, tooltip) -> tooltip.add(Component.translatable("createcraftedbeginning.recipe.forging_press_auto_crushing.milling")));
        }
    }
}
