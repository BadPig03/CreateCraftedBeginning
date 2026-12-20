package net.ty.createcraftedbeginning.datagen.recipe;

import com.simibubi.create.AllItems;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.data.PackOutput;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.datagen.recipe.generator.AirflowPrecipitationGen;
import net.ty.createcraftedbeginning.registry.CCBItems;
import net.ty.createcraftedbeginning.registry.gas.CCBGases;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.concurrent.CompletableFuture;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@SuppressWarnings("unused")
public class CCBAirflowPrecipitationRecipes extends AirflowPrecipitationGen {
    private static final int BATCH_GAS_GU = 500;
    private static final int BATCH_DURATION_TICKS = 40;
    private static final int ENERGIZED_GAS_GU = 2000;
    private static final int ENERGIZED_DURATION_TICKS = 80;
    private static final int FILTERED_GAS_GU = 1000;
    private static final int FILTERED_DURATION_TICKS = 60;

    private final GeneratedRecipe NATURAL = create("natural", builder -> builder.require(CCBGases.NATURAL_AIR.get(), BATCH_GAS_GU).duration(BATCH_DURATION_TICKS).output(Items.CLAY_BALL));
    private final GeneratedRecipe ULTRAWARM = create("ultrawarm", builder -> builder.require(CCBGases.ULTRAWARM_AIR.get(), BATCH_GAS_GU).duration(BATCH_DURATION_TICKS).output(AllItems.CINDER_FLOUR));
    private final GeneratedRecipe ETHEREAL = create("ethereal", builder -> builder.require(CCBGases.ETHEREAL_AIR.get(), BATCH_GAS_GU).duration(BATCH_DURATION_TICKS).output(CCBItems.CHORUS_FLOWER_POWDER));

    private final GeneratedRecipe MOIST = create("moist", builder -> builder.require(CCBGases.MOIST_AIR.get(), BATCH_GAS_GU).duration(BATCH_DURATION_TICKS).output(new FluidStack(Fluids.WATER, 125)));
    private final GeneratedRecipe SPORE = create("spore", builder -> builder.require(CCBGases.SPORE_AIR.get(), BATCH_GAS_GU).duration(BATCH_DURATION_TICKS).output(Items.MUSHROOM_STEM));
    private final GeneratedRecipe SCULK = create("sculk", builder -> builder.require(CCBGases.SCULK_AIR.get(), BATCH_GAS_GU).duration(BATCH_DURATION_TICKS).output(Items.SCULK_VEIN));

    private final GeneratedRecipe ENERGIZED_NATURAL = create("energized_natural", builder -> builder.require(CCBGases.ENERGIZED_NATURAL_AIR.get(), ENERGIZED_GAS_GU).duration(ENERGIZED_DURATION_TICKS).output(Items.ANDESITE));
    private final GeneratedRecipe ENERGIZED_ULTRAWARM = create("energized_ultrawarm", builder -> builder.require(CCBGases.ENERGIZED_ULTRAWARM_AIR.get(), ENERGIZED_GAS_GU).duration(ENERGIZED_DURATION_TICKS).output(Items.NETHERRACK));
    private final GeneratedRecipe ENERGIZED_ETHEREAL = create("energized_ethereal", builder -> builder.require(CCBGases.ENERGIZED_ETHEREAL_AIR.get(), ENERGIZED_GAS_GU).duration(ENERGIZED_DURATION_TICKS).output(Items.END_STONE));

    private final GeneratedRecipe NATURAL_GRAVEL = create("natural_gravel", builder -> builder.require(CCBGases.NATURAL_AIR.get(), FILTERED_GAS_GU).duration(FILTERED_DURATION_TICKS).output(Items.GRAVEL));
    private final GeneratedRecipe ULTRAWARM_BLACKSTONE = create("ultrawarm_blackstone", builder -> builder.require(CCBGases.ULTRAWARM_AIR.get(), FILTERED_GAS_GU).duration(FILTERED_DURATION_TICKS).output(Items.BLACKSTONE));
    private final GeneratedRecipe SPORE_MOSS_CARPET = create("spore_moss_carpet", builder -> builder.require(CCBGases.SPORE_AIR.get(), FILTERED_GAS_GU).duration(FILTERED_DURATION_TICKS).output(Items.MOSS_CARPET));

    private final GeneratedRecipe STEAM = create("steam", builder -> builder.require(CCBGases.STEAM.get(), 500).duration(100).output(new FluidStack(Fluids.WATER, 250)));
    private final GeneratedRecipe MOIST_SNOWBALL = create("moist_snowball", builder -> builder.require(CCBGases.MOIST_AIR.get(), 1500).duration(100).output(Items.SNOWBALL));
    private final GeneratedRecipe SCULK_BLOCK = create("sculk_block", builder -> builder.require(CCBGases.SCULK_AIR.get(), 3000).duration(120).output(Items.SCULK));

    public CCBAirflowPrecipitationRecipes(PackOutput output, CompletableFuture<Provider> registries) {
        super(output, registries, CCBAPI.MOD_ID);
    }
}
