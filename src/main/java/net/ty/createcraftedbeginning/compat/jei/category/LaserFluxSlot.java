package net.ty.createcraftedbeginning.compat.jei.category;

import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.ingredients.IIngredientRenderer;
import mezz.jei.api.recipe.RecipeIngredientRole;
import net.minecraft.ChatFormatting;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.ty.createcraftedbeginning.recipe.LaserProcessingRecipe;
import net.ty.createcraftedbeginning.registry.CCBBlocks;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class LaserFluxSlot implements IIngredientRenderer<ItemStack> {
    private static final LaserFluxSlot INSTANCE = new LaserFluxSlot();

    private LaserFluxSlot() {
    }

    static void add(IRecipeLayoutBuilder builder, LaserProcessingRecipe recipe, int centerX, int beamCenterY) {
        if (recipe.minimumFlux() <= 0) {
            return;
        }

        builder.addSlot(RecipeIngredientRole.RENDER_ONLY, centerX - INSTANCE.getWidth() / 2, beamCenterY - INSTANCE.getHeight() / 2)
                .addItemStack(CCBBlocks.LASER_EMITTER_BLOCK.asStack())
                .setCustomRenderer(VanillaTypes.ITEM_STACK, INSTANCE)
                .addRichTooltipCallback((slot, tooltip) -> {
                    tooltip.clear();
                    tooltip.add(recipe.fluxRequirement().copy().withStyle(ChatFormatting.GOLD));
                });
    }

    @Override
    public int getWidth() {
        return 8;
    }

    @Override
    public int getHeight() {
        return 12;
    }

    @Override
    public void render(GuiGraphics graphics, ItemStack ingredient) {
    }

    @Override
    public List<Component> getTooltip(ItemStack ingredient, TooltipFlag flag) {
        return List.of();
    }
}
