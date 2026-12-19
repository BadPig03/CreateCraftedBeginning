package net.ty.createcraftedbeginning.recipe.interfaces;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.ty.createcraftedbeginning.api.gas.handler.GasHandler;
import net.ty.createcraftedbeginning.api.gas.handler.GasStorageHandler;
import net.ty.createcraftedbeginning.recipe.ReactorKettleRecipe;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public interface ReactorKettleRecipeContext {
    @Nullable Level getLevel();

    IItemHandler getAvailableItems();

    IFluidHandler getAvailableFluids();

    GasStorageHandler getAvailableGases();

    IItemHandler getOutputItemCapability();

    IFluidHandler getOutputFluidCapability();

    GasHandler getOutputGasCapability();

    float getRecipeTemperature();

    boolean matchesRecipeFilter(ReactorKettleRecipe recipe);
}
