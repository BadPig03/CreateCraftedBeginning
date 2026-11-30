package net.ty.createcraftedbeginning.compat.jei.category;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.compat.jei.category.CreateRecipeCategory;
import com.simibubi.create.compat.jei.category.animations.AnimatedKinetics;
import com.simibubi.create.content.processing.recipe.ProcessingOutput;
import com.simibubi.create.foundation.gui.AllGuiTextures;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.ty.createcraftedbeginning.client.render.CCBPartialModels;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;
import net.ty.createcraftedbeginning.recipe.ChillingRecipe;
import net.ty.createcraftedbeginning.registry.CCBBlocks;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;
import java.util.function.Supplier;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class ChillingCategory extends CCBRecipeCategory<ChillingRecipe> {
    private static final int SCALE = 24;

    public ChillingCategory(Info<ChillingRecipe> info) {
        super(info);
    }

    public static Supplier<ItemStack> getCatalystStack() {
        ItemStack fanStack = new ItemStack(AllBlocks.ENCASED_FAN);
        fanStack.set(DataComponents.CUSTOM_NAME, CCBLang.translateDirect("recipe.fan_chilling.fan").withStyle(style -> style.withItalic(false)));
        return () -> fanStack;
    }

    @SuppressWarnings("ConstantExpression")
    @Override
    protected void draw(ChillingRecipe recipe, IRecipeSlotsView iRecipeSlotsView, GuiGraphics graphics, double mouseX, double mouseY) {
        AllGuiTextures shadow = AllGuiTextures.JEI_SHADOW;
        shadow.render(graphics, 46, 29);
        shadow.render(graphics, 65, 39);
        int resultCount = recipe.getRollableResultsAsItemStacks().size();
        AllGuiTextures.JEI_LONG_ARROW.render(graphics, 7 * (1 - Math.min(3, resultCount)) + 54, 51);

        PoseStack poseStack = graphics.pose();
        poseStack.pushPose();
        try {
            poseStack.translate(56, 33, 0);
            poseStack.mulPose(Axis.XP.rotationDegrees(-12.5F));
            poseStack.mulPose(Axis.YP.rotationDegrees(22.5F));

            float angle = AnimatedKinetics.getCurrentAngle();
            AnimatedKinetics.defaultBlockElement(AllPartialModels.ENCASED_FAN_INNER).rotateBlock(180, 0, angle * 16).scale(SCALE).render(graphics);
            AnimatedKinetics.defaultBlockElement(AllBlocks.ENCASED_FAN.getDefaultState()).rotateBlock(0, 180, 0).atLocal(0, 0, 0).scale(SCALE).render(graphics);
            AnimatedKinetics.defaultBlockElement(CCBBlocks.BREEZE_COOLER_BLOCK.getDefaultState()).atLocal(0, 0, 2).scale(SCALE).render(graphics);
            AnimatedKinetics.defaultBlockElement(CCBPartialModels.BREEZE_COOLER_WIND).rotateBlock(0, angle * 4, 0).atLocal(0, 0, 2).scale(SCALE).render(graphics);
            AnimatedKinetics.defaultBlockElement(CCBPartialModels.BREEZE_CHILLED).rotateBlock(0, 180, 0).atLocal(0, 0, 2).scale(SCALE).render(graphics);
        }
        finally {
            poseStack.popPose();
        }
    }

    @Override
    protected void setRecipe(IRecipeLayoutBuilder builder, ChillingRecipe recipe, IFocusGroup focuses) {
        List<ProcessingOutput> outputs = recipe.getRollableResults();
        boolean hasManyOutputs = outputs.size() > 9;
        int xOffset = 1 - Math.min(3, outputs.size());

        builder.addSlot(RecipeIngredientRole.INPUT, 5 * xOffset + 21, 48).setBackground(getRenderedSlot(), -1, -1).addIngredients(recipe.getIngredients().getFirst());

        int outputIndex = 0;
        for (ProcessingOutput output : outputs) {
            int slotX = 141 + outputIndex % 3 * 19 + 9 * xOffset;
            int slotY = 48 - outputIndex / 3 * 19 + (hasManyOutputs ? 8 : 0);
            builder.addSlot(RecipeIngredientRole.OUTPUT, slotX, slotY).setBackground(getRenderedSlot(output), -1, -1).addItemStack(output.getStack()).addRichTooltipCallback(CreateRecipeCategory.addStochasticTooltip(output));
            outputIndex++;
        }
    }
}
