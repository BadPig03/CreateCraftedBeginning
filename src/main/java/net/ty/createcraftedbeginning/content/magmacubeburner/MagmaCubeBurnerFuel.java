package net.ty.createcraftedbeginning.content.magmacubeburner;

import com.simibubi.create.Create;
import com.simibubi.create.api.data.datamaps.BlazeBurnerFuel;
import com.simibubi.create.api.registry.CreateDataMaps;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities.FluidHandler;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;
import net.ty.createcraftedbeginning.recipe.CCBRecipeTypes;
import net.ty.createcraftedbeginning.recipe.MagmaFuelRecipe;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public record MagmaCubeBurnerFuel(boolean special, int ticks, ItemStack remainder) {
    private static final int LEGACY_SPECIAL_TICKS = 3200;
    private static final int LEGACY_REGULAR_TICKS = 1600;
    private static final TagKey<Item> LEGACY_SPECIAL = TagKey.create(Registries.ITEM, Create.asResource("blaze_burner_fuel/special"));
    private static final TagKey<Item> LEGACY_REGULAR = TagKey.create(Registries.ITEM, Create.asResource("blaze_burner_fuel/regular"));

    public static @Nullable MagmaCubeBurnerFuel resolve(Level level, ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }

        ItemStack unit = stack.copyWithCount(1);
        IFluidHandlerItem handler = unit.getCapability(FluidHandler.ITEM);
        if (handler != null) {
            FluidStack available = handler.drain(Integer.MAX_VALUE, FluidAction.SIMULATE);
            if (!available.isEmpty()) {
                return drainContainer(level, handler, available);
            }
        }

        Holder<Item> item = unit.getItemHolder();
        BlazeBurnerFuel special = item.getData(CreateDataMaps.SUPERHEATED_BLAZE_BURNER_FUELS);
        if (special != null) {
            return new MagmaCubeBurnerFuel(true, special.burnTime(), unit.getCraftingRemainingItem());
        }

        BlazeBurnerFuel regular = item.getData(CreateDataMaps.REGULAR_BLAZE_BURNER_FUELS);
        if (regular != null) {
            return new MagmaCubeBurnerFuel(false, regular.burnTime(), unit.getCraftingRemainingItem());
        }

        if (unit.is(LEGACY_SPECIAL)) {
            return new MagmaCubeBurnerFuel(true, LEGACY_SPECIAL_TICKS, unit.getCraftingRemainingItem());
        }

        int ticks = unit.getBurnTime(null);
        if (ticks <= 0 && unit.is(LEGACY_REGULAR)) {
            ticks = LEGACY_REGULAR_TICKS;
        }
        if (ticks <= 0) {
            return null;
        }

        return new MagmaCubeBurnerFuel(false, ticks, unit.getCraftingRemainingItem());
    }

    public static @Nullable MagmaFuelRecipe find(Level level, FluidStack fluid) {
        if (fluid.isEmpty() || isCold(fluid)) {
            return null;
        }

        for (RecipeHolder<MagmaFuelRecipe> holder : level.getRecipeManager().<SingleRecipeInput, MagmaFuelRecipe>getAllRecipesFor(CCBRecipeTypes.MAGMA_FUEL.getType())) {
            MagmaFuelRecipe recipe = holder.value();
            if (recipe.isValidFuel() && recipe.getFuel().ingredient().test(fluid)) {
                return recipe;
            }
        }
        return null;
    }

    static boolean isCold(FluidStack fluid) {
        return fluid.getFluidType().getTemperature() < Fluids.LAVA.getFluidType().getTemperature();
    }

    private static @Nullable MagmaCubeBurnerFuel drainContainer(Level level, IFluidHandlerItem handler, FluidStack fluid) {
        MagmaFuelRecipe recipe = find(level, fluid);
        if (recipe == null) {
            return null;
        }

        int batch = recipe.getFuel().amount();
        int batches = fluid.getAmount() / batch;
        long ticks = (long) batches * recipe.getProcessingDuration();
        if (batches == 0 || ticks > Integer.MAX_VALUE) {
            return null;
        }

        FluidStack requested = fluid.copyWithAmount(batch * batches);
        FluidStack drained = handler.drain(requested.copy(), FluidAction.EXECUTE);
        if (!FluidStack.matches(requested, drained)) {
            return null;
        }

        return new MagmaCubeBurnerFuel(recipe.isSuperheated(), (int) ticks, handler.getContainer());
    }
}
