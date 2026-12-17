package net.ty.createcraftedbeginning.compat.jei.category;

import com.simibubi.create.foundation.gui.AllGuiTextures;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.neoforge.NeoForgeTypes;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import net.createmod.catnip.data.TriState;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.crafting.Ingredient;
import net.ty.createcraftedbeginning.compat.jei.CCBJEITextures;
import net.ty.createcraftedbeginning.compat.jei.category.animations.AnimatedBreezeChamber;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;
import net.ty.createcraftedbeginning.recipe.WindChargingRecipe;
import net.ty.createcraftedbeginning.recipe.WindChargingRecipe.WindChargingAction;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Arrays;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class WindChargingCategory extends CCBRecipeCategory<WindChargingRecipe> {
    private static final int COLOR_NORMAL = 0x888888;
    private static final int COLOR_BAD = 0xAB2222;
    private final AnimatedBreezeChamber galeChamber = new AnimatedBreezeChamber(TriState.FALSE);
    private final AnimatedBreezeChamber illChamber = new AnimatedBreezeChamber(TriState.TRUE);
    private final AnimatedBreezeChamber calmChamber = new AnimatedBreezeChamber(TriState.DEFAULT);

    public WindChargingCategory(Info<WindChargingRecipe> info) {
        super(info);
    }

    @Override
    public void draw(WindChargingRecipe recipe, IRecipeSlotsView iRecipeSlotsView, GuiGraphics graphics, double mouseX, double mouseY) {
        Font font = Minecraft.getInstance().font;
        int chamberX = background.getWidth() / 2 + 44;
        AllGuiTextures.JEI_SHADOW.render(graphics, 122, 37);
        AllGuiTextures.JEI_LONG_ARROW.render(graphics, 42, 30);
        CCBJEITextures.JEI_WIND_CHARGING_BACKGROUND.render(graphics, 16, 8);
        if (recipe.getAction() == WindChargingAction.CYCLE_CREATIVE) {
            MutableComponent text = Component.translatable("createcraftedbeginning.generic.infinity_mark");
            graphics.drawString(font, text, background.getWidth() / 2 - font.width(text) / 2 - 12, 22, COLOR_NORMAL, false);
            galeChamber.draw(graphics, chamberX, 18);
            return;
        }

        if (recipe.getAction() == WindChargingAction.CLEAR_ILL) {
            MutableComponent text = CCBLang.translateDirect("gui.clear_ill_state");
            graphics.drawString(font, text, background.getWidth() / 2 - font.width(text) / 2 - 15, 22, COLOR_NORMAL, false);
            calmChamber.draw(graphics, chamberX, 18);
            return;
        }

        boolean isBadFood = recipe.isBadFood();
        MutableComponent time = isBadFood ? CCBLang.text("-").component() : Component.empty();
        time.append(CCBLang.secondsWithGameTicks(Math.abs((long) recipe.getProcessingDuration()), 20).component());
        int textX = background.getWidth() / 2 - font.width(time) / 2 - 12;
        int color = isBadFood ? COLOR_BAD : COLOR_NORMAL;
        graphics.drawString(font, time, textX, 22, color, false);
        if (isBadFood) {
            illChamber.draw(graphics, chamberX, 18);
            return;
        }

        galeChamber.draw(graphics, chamberX, 18);
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, WindChargingRecipe recipe, IFocusGroup focuses) {
        if (recipe.isFluidRecipe()) {
            builder.addSlot(RecipeIngredientRole.INPUT, 16, 27).setFluidRenderer(1000, false, 16, 16).setBackground(getRenderedSlot(), -1, -1).addIngredients(NeoForgeTypes.FLUID_STACK, Arrays.asList(recipe.getFluidIngredients().getFirst().getFluids()));
            return;
        }

        Ingredient ingredient = recipe.getIngredient();
        builder.addSlot(RecipeIngredientRole.INPUT, 16, 27).setBackground(getRenderedSlot(), -1, -1).addIngredients(ingredient);
    }
}
