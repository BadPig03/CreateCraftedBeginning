package net.ty.createcraftedbeginning.datagen.recipe;

import com.simibubi.create.AllItems;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.data.PackOutput;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.Tags.Fluids;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.datagen.recipe.generator.ReactorKettleRecipeGen;
import net.ty.createcraftedbeginning.recipe.temperature.TemperatureCondition;
import net.ty.createcraftedbeginning.recipe.temperature.TemperatureMatching;
import net.ty.createcraftedbeginning.registry.CCBItems;
import net.ty.createcraftedbeginning.registry.CCBTags;
import net.ty.createcraftedbeginning.registry.gas.CCBGases;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.concurrent.CompletableFuture;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@SuppressWarnings("unused")
public class CCBReactorKettleRecipes extends ReactorKettleRecipeGen {
    private static final int NETHER_WART_GU = 500;
    private static final int CINDER_FLOUR_GU = 250;
    private static final int BLAZE_POWDER_GU = 1000;
    private static final int PACKED_MUD_GU = 1000;
    private static final int FUNGUS_GROWTH_GU = 250;
    private static final int PURPUR_BLOCK_GU = 100;
    private static final int SAND_GU = 250;

    private final GeneratedRecipe ANDESITE_ALLOY = create("andesite_alloy", builder -> builder.require(Tags.Items.COBBLESTONES).require(Tags.Items.GEMS_QUARTZ).require(Tags.Items.NUGGETS_IRON).temperatureCondition(TemperatureCondition.NONE).temperatureMatching(TemperatureMatching.COMPATIBLE).duration(0).output(AllItems.ANDESITE_ALLOY));
    private final GeneratedRecipe ANDESITE_ALLOY_FROM_ZINC = create("andesite_alloy_from_zinc", builder -> builder.require(Tags.Items.COBBLESTONES).require(Tags.Items.GEMS_QUARTZ).require(CCBTags.commonItemTag("nuggets/zinc")).temperatureCondition(TemperatureCondition.NONE).temperatureMatching(TemperatureMatching.COMPATIBLE).duration(0).output(AllItems.ANDESITE_ALLOY));
    private final GeneratedRecipe GUNPOWDER_FROM_COAL = create("gunpowder_from_coal", builder -> builder.require(Items.COAL).require(Items.FLINT).temperatureCondition(TemperatureCondition.HEATED).temperatureMatching(TemperatureMatching.COMPATIBLE).duration(0).output(Items.GUNPOWDER, 2));
    private final GeneratedRecipe GUNPOWDER_FROM_CHARCOAL = create("gunpowder_from_charcoal", builder -> builder.require(Items.CHARCOAL).require(Items.FLINT).temperatureCondition(TemperatureCondition.HEATED).temperatureMatching(TemperatureMatching.COMPATIBLE).duration(0).output(Items.GUNPOWDER, 2));
    private final GeneratedRecipe ICE_SUPERCHILLED = create("ice_superchilled", builder -> builder.require(Fluids.WATER, 1000).temperatureCondition(TemperatureCondition.SUPERCHILLED).duration(0).output(Blocks.PACKED_ICE).output(0.125f, Blocks.BLUE_ICE));
    private final GeneratedRecipe OBSIDIAN = create("obsidian", builder -> builder.require(Fluids.LAVA, 1000).temperatureCondition(TemperatureCondition.SUPERCHILLED).duration(0).output(Blocks.OBSIDIAN));

    private final GeneratedRecipe NATURAL_AIR = create("natural_air", builder -> builder.require(CCBItems.BREEZE_CORE).require(Tags.Items.STONES).duration(50).output(CCBGases.NATURAL_AIR.get(), 1000).output(CCBItems.BREEZE_CORE).output(0.25f, Items.GRAVEL));
    private final GeneratedRecipe ULTRAWARM_AIR = create("ultrawarm_air", builder -> builder.require(CCBItems.BREEZE_CORE).require(Tags.Items.NETHERRACKS).temperatureCondition(TemperatureCondition.SUPERHEATED).duration(50).output(CCBGases.ULTRAWARM_AIR.get(), 1000).output(CCBItems.BREEZE_CORE).output(0.25f, Items.GRAVEL));
    private final GeneratedRecipe ETHEREAL_AIR = create("ethereal_air", builder -> builder.require(CCBItems.BREEZE_CORE).require(Tags.Items.END_STONES).temperatureCondition(TemperatureCondition.SUPERCHILLED).duration(50).output(CCBGases.ETHEREAL_AIR.get(), 1000).output(CCBItems.BREEZE_CORE).output(0.25f, Items.GRAVEL));

    private final GeneratedRecipe NETHER_WART = create("nether_wart", builder -> builder.require(Tags.Items.SEEDS).require(AllItems.CINDER_FLOUR).require(CCBGases.ULTRAWARM_AIR.get(), NETHER_WART_GU).temperatureCondition(TemperatureCondition.HEATED).temperatureMatching(TemperatureMatching.COMPATIBLE).duration(0).output(Items.NETHER_WART));
    private final GeneratedRecipe CINDER_FLOUR = create("cinder_flour", builder -> builder.require(AllItems.CINDER_FLOUR).require(CCBTags.commonItemTag("flours/wheat")).require(CCBGases.ULTRAWARM_AIR.get(), CINDER_FLOUR_GU).temperatureCondition(TemperatureCondition.HEATED).temperatureMatching(TemperatureMatching.COMPATIBLE).duration(0).output(AllItems.CINDER_FLOUR, 2));
    private final GeneratedRecipe BLAZE_POWDER = create("blaze_powder", builder -> builder.require(Tags.Items.GUNPOWDERS).require(CCBGases.ULTRAWARM_AIR.get(), BLAZE_POWDER_GU).temperatureCondition(TemperatureCondition.SUPERHEATED).duration(0).output(Items.BLAZE_POWDER));

    private final GeneratedRecipe PACKED_MUD = create("packed_mud", builder -> builder.require(Blocks.DIRT).require(Items.WHEAT).require(CCBGases.MOIST_AIR.get(), PACKED_MUD_GU).duration(0).output(Blocks.PACKED_MUD));
    private final GeneratedRecipe BROWN_MUSHROOM = create("brown_mushroom", builder -> builder.require(Blocks.BROWN_MUSHROOM).require(Blocks.MUSHROOM_STEM).require(CCBGases.SPORE_AIR.get(), FUNGUS_GROWTH_GU).duration(0).output(Blocks.BROWN_MUSHROOM, 2));
    private final GeneratedRecipe RED_MUSHROOM = create("red_mushroom", builder -> builder.require(Blocks.RED_MUSHROOM).require(Blocks.MUSHROOM_STEM).require(CCBGases.SPORE_AIR.get(), FUNGUS_GROWTH_GU).duration(0).output(Blocks.RED_MUSHROOM, 2));
    private final GeneratedRecipe CRIMSON_FUNGUS = create("crimson_fungus", builder -> builder.require(Blocks.CRIMSON_FUNGUS).require(Blocks.NETHERRACK).require(CCBGases.SPORE_AIR.get(), FUNGUS_GROWTH_GU).duration(0).output(Blocks.CRIMSON_FUNGUS, 2));
    private final GeneratedRecipe WARPED_FUNGUS = create("warped_fungus", builder -> builder.require(Blocks.WARPED_FUNGUS).require(Blocks.NETHERRACK).require(CCBGases.SPORE_AIR.get(), FUNGUS_GROWTH_GU).duration(0).output(Blocks.WARPED_FUNGUS, 2));
    private final GeneratedRecipe PURPUR_BLOCK = create("purpur_block", builder -> builder.require(Blocks.END_STONE).require(CCBItems.CHORUS_FRUIT_POWDER).require(CCBGases.ETHEREAL_AIR.get(), PURPUR_BLOCK_GU).duration(0).output(Blocks.PURPUR_BLOCK));
    private final GeneratedRecipe SAND = create("sand", builder -> builder.require(Blocks.GRAVEL).require(Fluids.WATER, 250).require(CCBGases.NATURAL_AIR.get(), SAND_GU).duration(0).output(Blocks.SAND).output(0.25f, Items.FLINT));

    public CCBReactorKettleRecipes(PackOutput output, CompletableFuture<Provider> registries) {
        super(output, registries, CCBAPI.MOD_ID);
    }
}
