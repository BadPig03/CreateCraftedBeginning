package net.ty.createcraftedbeginning.datagen.recipe;

import com.simibubi.create.api.data.recipe.StandardProcessingRecipeGen;
import com.simibubi.create.content.processing.recipe.HeatCondition;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.data.PackOutput;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidType;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.recipe.CCBRecipeTypes;
import net.ty.createcraftedbeginning.recipe.MagmaFuelRecipe;
import net.ty.createcraftedbeginning.registry.CCBFluids;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.concurrent.CompletableFuture;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class CCBMagmaFuelRecipes extends StandardProcessingRecipeGen<MagmaFuelRecipe> {
    public CCBMagmaFuelRecipes(PackOutput output, CompletableFuture<Provider> registries) {
        super(output, registries, CCBAPI.MOD_ID);
        create("lava", builder -> builder.require(Fluids.LAVA, FluidType.BUCKET_VOLUME).requiresHeat(HeatCondition.HEATED).duration(20000));
        create("brimstone", builder -> builder.require(CCBFluids.BRIMSTONE.get(), FluidType.BUCKET_VOLUME).requiresHeat(HeatCondition.SUPERHEATED).duration(32000));
    }

    @Override
    protected CCBRecipeTypes getRecipeType() {
        return CCBRecipeTypes.MAGMA_FUEL;
    }
}
