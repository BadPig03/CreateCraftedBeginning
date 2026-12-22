package net.ty.createcraftedbeginning.datagen.recipe;

import com.simibubi.create.AllFluids;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.recipe.CCBRecipeTypes;
import net.ty.createcraftedbeginning.recipe.GasExtractionRecipe;
import net.ty.createcraftedbeginning.recipe.gas.processing.GasProcessingRecipeGen;
import net.ty.createcraftedbeginning.recipe.gas.processing.GasProcessingRecipeParams;
import net.ty.createcraftedbeginning.recipe.gas.processing.StandardGasProcessingRecipe.Builder;
import net.ty.createcraftedbeginning.registry.CCBFluids;
import net.ty.createcraftedbeginning.registry.CCBItems;
import net.ty.createcraftedbeginning.registry.gas.CCBGases;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.concurrent.CompletableFuture;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class CCBGasExtractionRecipes extends GasProcessingRecipeGen<GasProcessingRecipeParams, GasExtractionRecipe, Builder<GasExtractionRecipe>> {
    public CCBGasExtractionRecipes(PackOutput output, CompletableFuture<Provider> registries) {
        super(output, registries, CCBAPI.MOD_ID);
        create("sponge", builder -> builder.require(Blocks.WET_SPONGE).output(Blocks.SPONGE).output(CCBGases.MOIST_AIR.get(), 1000));
        create("dirt_from_mud", builder -> builder.require(Blocks.MUD).output(Blocks.DIRT).output(CCBGases.MOIST_AIR.get(), GasExtractionRecipe.DEFAULT_MUD_OUTPUT_GU));
        create("dirt_from_mycelium", builder -> builder.require(Blocks.MYCELIUM).output(Blocks.DIRT).output(CCBGases.SPORE_AIR.get(), 500));
        create("dead_tube_coral_block", builder -> builder.require(Blocks.TUBE_CORAL_BLOCK).output(Blocks.DEAD_TUBE_CORAL_BLOCK).output(CCBGases.MOIST_AIR.get(), 1000));
        create("dead_brain_coral_block", builder -> builder.require(Blocks.BRAIN_CORAL_BLOCK).output(Blocks.DEAD_BRAIN_CORAL_BLOCK).output(CCBGases.MOIST_AIR.get(), 1000));
        create("dead_bubble_coral_block", builder -> builder.require(Blocks.BUBBLE_CORAL_BLOCK).output(Blocks.DEAD_BUBBLE_CORAL_BLOCK).output(CCBGases.MOIST_AIR.get(), 1000));
        create("dead_fire_coral_block", builder -> builder.require(Blocks.FIRE_CORAL_BLOCK).output(Blocks.DEAD_FIRE_CORAL_BLOCK).output(CCBGases.MOIST_AIR.get(), 1000));
        create("dead_horn_coral_block", builder -> builder.require(Blocks.HORN_CORAL_BLOCK).output(Blocks.DEAD_HORN_CORAL_BLOCK).output(CCBGases.MOIST_AIR.get(), 1000));

        create("dried_kelp", builder -> builder.require(Items.KELP).output(Items.DRIED_KELP).output(CCBGases.MOIST_AIR.get(), 250));

        create("stone_from_moss_block", builder -> builder.require(Blocks.MOSS_BLOCK).output(Blocks.STONE).output(CCBGases.SPORE_AIR.get(), 500));
        create("dirt_from_rooted_dirt", builder -> builder.require(Blocks.ROOTED_DIRT).output(Blocks.DIRT).output(CCBGases.SPORE_AIR.get(), 500));
        create("netherrack_from_crimson_nylium", builder -> builder.require(Blocks.CRIMSON_NYLIUM).output(Blocks.NETHERRACK).output(CCBGases.SPORE_AIR.get(), 500));
        create("netherrack_from_warped_nylium", builder -> builder.require(Blocks.WARPED_NYLIUM).output(Blocks.NETHERRACK).output(CCBGases.SPORE_AIR.get(), 500));
        create("sculk_vein", builder -> builder.require(Blocks.SCULK).output(Blocks.SCULK_VEIN).output(CCBGases.SCULK_AIR.get(), 500));
        create("popped_chorus_fruit", builder -> builder.require(Items.CHORUS_FRUIT).output(Items.POPPED_CHORUS_FRUIT).output(CCBGases.ETHEREAL_AIR.get(), 250));

        create("unfilled_weather_flare_from_sunny_flare", builder -> builder.require(CCBItems.SUNNY_FLARE).output(CCBItems.UNFILLED_WEATHER_FLARE).output(CCBGases.ULTRAWARM_AIR.get(), 2500));
        create("unfilled_weather_flare_from_rain_flare", builder -> builder.require(CCBItems.RAIN_FLARE).output(CCBItems.UNFILLED_WEATHER_FLARE).output(CCBGases.MOIST_AIR.get(), 2500));
        create("unfilled_weather_flare_from_thunderstorm_flare", builder -> builder.require(CCBItems.THUNDERSTORM_FLARE).output(CCBItems.UNFILLED_WEATHER_FLARE).output(CCBGases.ETHEREAL_AIR.get(), 2500));

        create("sugar_from_honey", builder -> builder.require(AllFluids.HONEY.get(), 500).output(Items.SUGAR, 5).output(CCBGases.MOIST_AIR.get(), 250));
        create("snowball_from_slush", builder -> builder.require(CCBFluids.SLUSH.get(), 500).output(Items.SNOWBALL).output(CCBGases.MOIST_AIR.get(), 500));
        create("lava_from_brimstone", builder -> builder.require(CCBFluids.BRIMSTONE.get(), 100).output(Fluids.LAVA, 250).output(CCBGases.ULTRAWARM_AIR.get(), 250));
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
