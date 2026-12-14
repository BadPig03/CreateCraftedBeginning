package net.ty.createcraftedbeginning.datagen.recipe;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.recipe.CCBRecipeTypes;
import net.ty.createcraftedbeginning.recipe.GasExtractionRecipe;
import net.ty.createcraftedbeginning.recipe.gas.processing.GasProcessingRecipeGen;
import net.ty.createcraftedbeginning.recipe.gas.processing.GasProcessingRecipeParams;
import net.ty.createcraftedbeginning.recipe.gas.processing.StandardGasProcessingRecipe.Builder;
import net.ty.createcraftedbeginning.registry.gas.CCBGases;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.concurrent.CompletableFuture;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class CCBGasExtractionRecipes extends GasProcessingRecipeGen<GasProcessingRecipeParams, GasExtractionRecipe, Builder<GasExtractionRecipe>> {
    public CCBGasExtractionRecipes(PackOutput output, CompletableFuture<Provider> registries) {
        super(output, registries, CCBAPI.MOD_ID);
        create("sponge", builder -> builder.require(Blocks.WET_SPONGE).output(Blocks.SPONGE).output(CCBGases.MOIST_AIR.get(), 1000));
        create("dirt_from_mud", builder -> builder.require(Blocks.MUD).output(Blocks.DIRT).output(CCBGases.MOIST_AIR.get(), 1000));
        create("dirt_from_mycelium", builder -> builder.require(Blocks.MYCELIUM).output(Blocks.DIRT).output(CCBGases.SPORE_AIR.get(), 500));
        create("dead_tube_coral_block", builder -> builder.require(Blocks.TUBE_CORAL_BLOCK).output(Blocks.DEAD_TUBE_CORAL_BLOCK).output(CCBGases.MOIST_AIR.get(), 1000));
        create("dead_brain_coral_block", builder -> builder.require(Blocks.BRAIN_CORAL_BLOCK).output(Blocks.DEAD_BRAIN_CORAL_BLOCK).output(CCBGases.MOIST_AIR.get(), 1000));
        create("dead_bubble_coral_block", builder -> builder.require(Blocks.BUBBLE_CORAL_BLOCK).output(Blocks.DEAD_BUBBLE_CORAL_BLOCK).output(CCBGases.MOIST_AIR.get(), 1000));
        create("dead_fire_coral_block", builder -> builder.require(Blocks.FIRE_CORAL_BLOCK).output(Blocks.DEAD_FIRE_CORAL_BLOCK).output(CCBGases.MOIST_AIR.get(), 1000));
        create("dead_horn_coral_block", builder -> builder.require(Blocks.HORN_CORAL_BLOCK).output(Blocks.DEAD_HORN_CORAL_BLOCK).output(CCBGases.MOIST_AIR.get(), 1000));
    }

    @Override
    protected CCBRecipeTypes getRecipeType() {
        return CCBRecipeTypes.GAS_EXTRACTION;
    }

    @Override
    protected Builder<GasExtractionRecipe> getBuilder(ResourceLocation id) {
        return new Builder<>(GasExtractionRecipe::new, id);
    }
}
