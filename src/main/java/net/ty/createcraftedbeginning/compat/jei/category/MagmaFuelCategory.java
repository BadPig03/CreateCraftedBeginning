package net.ty.createcraftedbeginning.compat.jei.category;

import com.simibubi.create.AllItems;
import com.simibubi.create.compat.jei.ItemIcon;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel;
import com.simibubi.create.foundation.gui.AllGuiTextures;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.neoforge.NeoForgeTypes;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.createmod.catnip.animation.AnimationTickHolder;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.compat.jei.category.MagmaFuelCategory.Display;
import net.ty.createcraftedbeginning.compat.jei.category.animations.AnimatedMagmaCubeBurner;
import net.ty.createcraftedbeginning.content.magmacubeburner.MagmaCubeBurnerFuel;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;
import net.ty.createcraftedbeginning.recipe.CCBRecipeTypes;
import net.ty.createcraftedbeginning.recipe.MagmaFuelRecipe;
import net.ty.createcraftedbeginning.registry.CCBBlocks;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class MagmaFuelCategory implements IRecipeCategory<Display> {
    public static final RecipeType<Display> TYPE = RecipeType.create(CCBAPI.MOD_ID, "magma_fuel", Display.class);
    private static final ResourceLocation FLAME = ResourceLocation.withDefaultNamespace("container/furnace/lit_progress");
    private static final int TEXT_COLOR = 0x656565;
    private static final int CREATIVE_HEAT_TICKS = 40;

    private final AnimatedMagmaCubeBurner burning = new AnimatedMagmaCubeBurner(HeatLevel.KINDLED);
    private final AnimatedMagmaCubeBurner blazing = new AnimatedMagmaCubeBurner(HeatLevel.SEETHING);
    private final IDrawable icon = new ItemIcon(CCBBlocks.MAGMA_CUBE_BURNER::asStack);

    public static List<Display> recipes(Level level) {
        List<Display> entries = new ArrayList<>();
        for (RecipeHolder<MagmaFuelRecipe> holder : level.getRecipeManager().<SingleRecipeInput, MagmaFuelRecipe>getAllRecipesFor(CCBRecipeTypes.MAGMA_FUEL.getType())) {
            MagmaFuelRecipe recipe = holder.value();
            if (!recipe.isValidFuel()) {
                continue;
            }

            List<FluidStack> inputs = Arrays.stream(recipe.getFuel().getFluids()).filter(stack -> {
                Fluid fluid = stack.getFluid();
                return fluid.isSource(fluid.defaultFluidState()) && MagmaCubeBurnerFuel.find(level, stack) == recipe;
            }).toList();
            if (inputs.isEmpty()) {
                continue;
            }

            entries.add(new Display(recipe.isSuperheated(), recipe.getProcessingDuration(), inputs, List.of(), ItemStack.EMPTY));
        }

        Map<FuelKey, List<ItemStack>> groups = new LinkedHashMap<>();
        for (Item item : BuiltInRegistries.ITEM) {
            ItemStack stack = item.getDefaultInstance();
            MagmaCubeBurnerFuel fuel = MagmaCubeBurnerFuel.resolve(level, stack);
            if (fuel == null || fuel.ticks() <= 0) {
                continue;
            }

            FuelKey key = new FuelKey(fuel.special(), fuel.ticks(), fuel.remainder());
            groups.computeIfAbsent(key, ignored -> new ArrayList<>()).add(stack);
        }

        groups.forEach((key, stacks) -> entries.add(new Display(key.special(), key.ticks(), List.of(), List.copyOf(stacks), key.remainder())));
        return entries;
    }

    @Override
    public RecipeType<Display> getRecipeType() {
        return TYPE;
    }

    @Override
    public Component getTitle() {
        return CCBLang.translateDirect("gui.magma_cube_burner.fuel");
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    @Override
    public int getWidth() {
        return 177;
    }

    @Override
    public int getHeight() {
        return 50;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, Display display, IFocusGroup focuses) {
        IRecipeSlotBuilder slot = builder.addSlot(RecipeIngredientRole.INPUT, 16, 27).setBackground(CCBRecipeCategory.getRenderedSlot(), -1, -1);
        List<FluidStack> fluids = display.fluids();
        if (fluids.isEmpty()) {
            slot.addItemStacks(display.items());
        }
        else {
            slot.setFluidRenderer(fluids.getFirst().getAmount(), false, 16, 16).addIngredients(NeoForgeTypes.FLUID_STACK, fluids);
        }

        ItemStack remainder = display.remainder();
        if (remainder.isEmpty()) {
            return;
        }

        builder.addInvisibleIngredients(RecipeIngredientRole.OUTPUT).addItemStack(remainder);
    }

    @Override
    public void draw(Display display, IRecipeSlotsView slots, GuiGraphics graphics, double mouseX, double mouseY) {
        AllGuiTextures.JEI_SHADOW.render(graphics, 122, 37);
        AllGuiTextures.JEI_LONG_ARROW.render(graphics, 42, 30);
        graphics.blitSprite(FLAME, 17, 9, 14, 14);

        Font font = Minecraft.getInstance().font;
        ItemStack fuel = slots.getSlotViews().getFirst().getDisplayedItemStack().orElse(ItemStack.EMPTY);
        boolean creative = AllItems.CREATIVE_BLAZE_CAKE.isIn(fuel);
        Component time = creative ? Component.translatable("createcraftedbeginning.generic.infinity_mark") : CCBLang.secondsWithGameTicks(display.ticks(), 20).component();
        int centerX = getWidth() / 2;
        int textX = Math.max(35, centerX - font.width(time) / 2 - 12);
        graphics.drawString(font, time, textX, 22, TEXT_COLOR, false);

        boolean showBlazing = creative ? AnimationTickHolder.getTicks(true) / CREATIVE_HEAT_TICKS % 2 != 0 : display.special();
        AnimatedMagmaCubeBurner burner = showBlazing ? blazing : burning;
        burner.draw(graphics, centerX + 44, 18);
    }

    public record Display(boolean special, int ticks, List<FluidStack> fluids, List<ItemStack> items, ItemStack remainder) {
    }

    private record FuelKey(boolean special, int ticks, ItemStack remainder) {
        @Override
        public boolean equals(Object other) {
            return other instanceof FuelKey(boolean special1, int ticks1, ItemStack remainder1) && special1 == special && ticks1 == ticks && ItemStack.matches(remainder, remainder1);
        }

        @Override
        public int hashCode() {
            return Objects.hash(special, ticks, ItemStack.hashItemAndComponents(remainder), remainder.getCount());
        }
    }
}
