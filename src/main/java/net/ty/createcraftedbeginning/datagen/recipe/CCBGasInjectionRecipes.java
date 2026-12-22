package net.ty.createcraftedbeginning.datagen.recipe;

import com.simibubi.create.content.decoration.palettes.AllPaletteStoneTypes;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.data.PackOutput;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.Tags.Fluids;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.api.gas.GasPressure;
import net.ty.createcraftedbeginning.datagen.recipe.generator.GasInjectionRecipeGen;
import net.ty.createcraftedbeginning.recipe.GasInjectionRecipe;
import net.ty.createcraftedbeginning.recipe.pressure.PressureRequirement;
import net.ty.createcraftedbeginning.registry.CCBBlocks;
import net.ty.createcraftedbeginning.registry.CCBFluids;
import net.ty.createcraftedbeginning.registry.CCBItems;
import net.ty.createcraftedbeginning.registry.gas.CCBGases;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.concurrent.CompletableFuture;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@SuppressWarnings("unused")
public class CCBGasInjectionRecipes extends GasInjectionRecipeGen {
    private static final int AEROGEL_GU = 500;
    private static final int BREEZE_ROD_GU = 500;
    private static final int MUSHROOM_STEM_GU = 100;
    private static final int PLANT_GROWTH_GU = 100;
    private static final int HEAT_TREATMENT_GU = 100;
    private static final int VARIANT_CONVERSION_GU = 100;
    private static final int SPORE_CONVERSION_GU = 1000;
    private static final int MOSS_COATING_GU = 100;
    private static final int SHROOMLIGHT_GU = 250;
    private static final int AZALEA_FLOWERING_GU = 100;
    private static final int SPECIAL_FLOWER_GU = 500;
    private static final int SCULK_GU = 1000;
    private static final int MUD_GU = 1500;
    private static final int CLAY_GU = 500;
    private static final int CORAL_REVIVAL_GU = 1250;
    private static final int CORAL_BLOCK_REVIVAL_GU = 1500;
    private static final int WET_SPONGE_GU = 4000;
    private static final int WEATHER_FLARE_GU = 3000;
    private static final int MAGMA_BLOCK_BRIMSTONE_GU = 500;
    private static final PressureRequirement BREEZE_ROD_PRESSURE = PressureRequirement.atLeast(2 * GasPressure.REFERENCE_PRESSURE_PA);

    private final GeneratedRecipe AEROGEL_BLOCK = create("aerogel_block", builder -> builder.require(Items.SLIME_BALL).require(CCBGases.NATURAL_AIR.get(), AEROGEL_GU).output(CCBBlocks.AEROGEL_BLOCK.get(), 2));
    private final GeneratedRecipe WIND_CHARGE = create("wind_charge", builder -> builder.require(Items.BLAZE_POWDER).require(CCBGases.NATURAL_AIR.get(), GasInjectionRecipe.DEFAULT_WIND_CHARGE_GU).output(Items.WIND_CHARGE, 2));
    private final GeneratedRecipe BREEZE_ROD = create("breeze_rod", builder -> builder.require(Tags.Items.RODS_BLAZE).require(CCBGases.NATURAL_AIR.get(), BREEZE_ROD_GU, BREEZE_ROD_PRESSURE).output(Items.BREEZE_ROD));
    private final GeneratedRecipe MUSHROOM_STEM_FROM_BROWN = create("mushroom_stem_from_brown", builder -> builder.require(Blocks.BROWN_MUSHROOM_BLOCK).require(CCBGases.NATURAL_AIR.get(), MUSHROOM_STEM_GU).output(Blocks.MUSHROOM_STEM));
    private final GeneratedRecipe MUSHROOM_STEM_FROM_RED = create("mushroom_stem_from_red", builder -> builder.require(Blocks.RED_MUSHROOM_BLOCK).require(CCBGases.NATURAL_AIR.get(), MUSHROOM_STEM_GU).output(Blocks.MUSHROOM_STEM));

    private final GeneratedRecipe GRASS_BLOCK = create("grass_block", builder -> builder.require(Blocks.DIRT).require(CCBGases.ENERGIZED_NATURAL_AIR.get(), PLANT_GROWTH_GU).output(Blocks.GRASS_BLOCK));
    private final GeneratedRecipe PODZOL = create("podzol", builder -> builder.require(Blocks.GRASS_BLOCK).require(CCBGases.ENERGIZED_NATURAL_AIR.get(), PLANT_GROWTH_GU).output(Blocks.PODZOL));
    private final GeneratedRecipe CALCITE = create("calcite", builder -> builder.require(Blocks.DRIPSTONE_BLOCK).require(CCBGases.ENERGIZED_NATURAL_AIR.get(), 250).output(Blocks.CALCITE));
    private final GeneratedRecipe OAK_LEAVES = create("oak_leaves", builder -> builder.require(Blocks.OAK_SAPLING).require(CCBGases.ENERGIZED_NATURAL_AIR.get(), PLANT_GROWTH_GU).output(Blocks.OAK_LEAVES));
    private final GeneratedRecipe SPRUCE_LEAVES = create("spruce_leaves", builder -> builder.require(Blocks.SPRUCE_SAPLING).require(CCBGases.ENERGIZED_NATURAL_AIR.get(), PLANT_GROWTH_GU).output(Blocks.SPRUCE_LEAVES));
    private final GeneratedRecipe BIRCH_LEAVES = create("birch_leaves", builder -> builder.require(Blocks.BIRCH_SAPLING).require(CCBGases.ENERGIZED_NATURAL_AIR.get(), PLANT_GROWTH_GU).output(Blocks.BIRCH_LEAVES));
    private final GeneratedRecipe JUNGLE_LEAVES = create("jungle_leaves", builder -> builder.require(Blocks.JUNGLE_SAPLING).require(CCBGases.ENERGIZED_NATURAL_AIR.get(), PLANT_GROWTH_GU).output(Blocks.JUNGLE_LEAVES));
    private final GeneratedRecipe ACACIA_LEAVES = create("acacia_leaves", builder -> builder.require(Blocks.ACACIA_SAPLING).require(CCBGases.ENERGIZED_NATURAL_AIR.get(), PLANT_GROWTH_GU).output(Blocks.ACACIA_LEAVES));
    private final GeneratedRecipe DARK_OAK_LEAVES = create("dark_oak_leaves", builder -> builder.require(Blocks.DARK_OAK_SAPLING).require(CCBGases.ENERGIZED_NATURAL_AIR.get(), PLANT_GROWTH_GU).output(Blocks.DARK_OAK_LEAVES));
    private final GeneratedRecipe CHERRY_LEAVES = create("cherry_leaves", builder -> builder.require(Blocks.CHERRY_SAPLING).require(CCBGases.ENERGIZED_NATURAL_AIR.get(), PLANT_GROWTH_GU).output(Blocks.CHERRY_LEAVES));
    private final GeneratedRecipe MANGROVE_LEAVES = create("mangrove_leaves", builder -> builder.require(Blocks.MANGROVE_PROPAGULE).require(CCBGases.ENERGIZED_NATURAL_AIR.get(), PLANT_GROWTH_GU).output(Blocks.MANGROVE_LEAVES));
    private final GeneratedRecipe AZALEA_LEAVES = create("azalea_leaves", builder -> builder.require(Blocks.AZALEA).require(CCBGases.ENERGIZED_NATURAL_AIR.get(), PLANT_GROWTH_GU).output(Blocks.AZALEA_LEAVES));
    private final GeneratedRecipe FLOWERING_AZALEA_LEAVES = create("flowering_azalea_leaves", builder -> builder.require(Blocks.FLOWERING_AZALEA).require(CCBGases.ENERGIZED_NATURAL_AIR.get(), PLANT_GROWTH_GU).output(Blocks.FLOWERING_AZALEA_LEAVES));
    private final GeneratedRecipe BROWN_MUSHROOM_BLOCK = create("brown_mushroom_block", builder -> builder.require(Blocks.BROWN_MUSHROOM).require(CCBGases.ENERGIZED_NATURAL_AIR.get(), PLANT_GROWTH_GU).output(Blocks.BROWN_MUSHROOM_BLOCK));
    private final GeneratedRecipe RED_MUSHROOM_BLOCK = create("red_mushroom_block", builder -> builder.require(Blocks.RED_MUSHROOM).require(CCBGases.ENERGIZED_NATURAL_AIR.get(), PLANT_GROWTH_GU).output(Blocks.RED_MUSHROOM_BLOCK));
    private final GeneratedRecipe NETHER_WART_BLOCK = create("nether_wart_block", builder -> builder.require(Blocks.CRIMSON_FUNGUS).require(CCBGases.ENERGIZED_NATURAL_AIR.get(), PLANT_GROWTH_GU).output(Blocks.NETHER_WART_BLOCK));
    private final GeneratedRecipe WARPED_WART_BLOCK = create("warped_wart_block", builder -> builder.require(Blocks.WARPED_FUNGUS).require(CCBGases.ENERGIZED_NATURAL_AIR.get(), PLANT_GROWTH_GU).output(Blocks.WARPED_WART_BLOCK));
    private final GeneratedRecipe AZALEA = create("azalea", builder -> builder.require(Blocks.MOSS_BLOCK).require(CCBGases.ENERGIZED_NATURAL_AIR.get(), PLANT_GROWTH_GU).output(Blocks.AZALEA));
    private final GeneratedRecipe HANGING_ROOTS = create("hanging_roots", builder -> builder.require(Blocks.ROOTED_DIRT).require(CCBGases.ENERGIZED_NATURAL_AIR.get(), PLANT_GROWTH_GU).output(Blocks.HANGING_ROOTS));
    private final GeneratedRecipe TALL_GRASS = create("tall_grass", builder -> builder.require(Blocks.SHORT_GRASS).require(CCBGases.ENERGIZED_NATURAL_AIR.get(), PLANT_GROWTH_GU).output(Blocks.TALL_GRASS));
    private final GeneratedRecipe LARGE_FERN = create("large_fern", builder -> builder.require(Blocks.FERN).require(CCBGases.ENERGIZED_NATURAL_AIR.get(), PLANT_GROWTH_GU).output(Blocks.LARGE_FERN));
    private final GeneratedRecipe CRIMSON_ROOTS = create("crimson_roots", builder -> builder.require(Blocks.NETHER_WART).require(CCBGases.ENERGIZED_NATURAL_AIR.get(), PLANT_GROWTH_GU).output(Blocks.CRIMSON_ROOTS));
    private final GeneratedRecipe WEEPING_VINES = create("weeping_vines", builder -> builder.require(Blocks.CRIMSON_ROOTS).require(CCBGases.ENERGIZED_NATURAL_AIR.get(), PLANT_GROWTH_GU).output(Blocks.WEEPING_VINES));
    private final GeneratedRecipe WARPED_ROOTS = create("warped_roots", builder -> builder.require(Blocks.NETHER_SPROUTS).require(CCBGases.ENERGIZED_NATURAL_AIR.get(), PLANT_GROWTH_GU).output(Blocks.WARPED_ROOTS));
    private final GeneratedRecipe TWISTING_VINES = create("twisting_vines", builder -> builder.require(Blocks.WARPED_ROOTS).require(CCBGases.ENERGIZED_NATURAL_AIR.get(), PLANT_GROWTH_GU).output(Blocks.TWISTING_VINES));
    private final GeneratedRecipe BIG_DRIPLEAF = create("big_dripleaf", builder -> builder.require(Blocks.SMALL_DRIPLEAF).require(CCBGases.ENERGIZED_NATURAL_AIR.get(), PLANT_GROWTH_GU).output(Blocks.BIG_DRIPLEAF));
    private final GeneratedRecipe TUBE_CORAL = create("tube_coral", builder -> builder.require(Blocks.TUBE_CORAL_FAN).require(CCBGases.ENERGIZED_NATURAL_AIR.get(), PLANT_GROWTH_GU).output(Blocks.TUBE_CORAL));
    private final GeneratedRecipe TUBE_CORAL_BLOCK = create("tube_coral_block", builder -> builder.require(Blocks.TUBE_CORAL).require(CCBGases.ENERGIZED_NATURAL_AIR.get(), 250).output(Blocks.TUBE_CORAL_BLOCK));
    private final GeneratedRecipe BRAIN_CORAL = create("brain_coral", builder -> builder.require(Blocks.BRAIN_CORAL_FAN).require(CCBGases.ENERGIZED_NATURAL_AIR.get(), PLANT_GROWTH_GU).output(Blocks.BRAIN_CORAL));
    private final GeneratedRecipe BRAIN_CORAL_BLOCK = create("brain_coral_block", builder -> builder.require(Blocks.BRAIN_CORAL).require(CCBGases.ENERGIZED_NATURAL_AIR.get(), 250).output(Blocks.BRAIN_CORAL_BLOCK));
    private final GeneratedRecipe BUBBLE_CORAL = create("bubble_coral", builder -> builder.require(Blocks.BUBBLE_CORAL_FAN).require(CCBGases.ENERGIZED_NATURAL_AIR.get(), PLANT_GROWTH_GU).output(Blocks.BUBBLE_CORAL));
    private final GeneratedRecipe BUBBLE_CORAL_BLOCK = create("bubble_coral_block", builder -> builder.require(Blocks.BUBBLE_CORAL).require(CCBGases.ENERGIZED_NATURAL_AIR.get(), 250).output(Blocks.BUBBLE_CORAL_BLOCK));
    private final GeneratedRecipe FIRE_CORAL = create("fire_coral", builder -> builder.require(Blocks.FIRE_CORAL_FAN).require(CCBGases.ENERGIZED_NATURAL_AIR.get(), PLANT_GROWTH_GU).output(Blocks.FIRE_CORAL));
    private final GeneratedRecipe FIRE_CORAL_BLOCK = create("fire_coral_block", builder -> builder.require(Blocks.FIRE_CORAL).require(CCBGases.ENERGIZED_NATURAL_AIR.get(), 250).output(Blocks.FIRE_CORAL_BLOCK));
    private final GeneratedRecipe HORN_CORAL = create("horn_coral", builder -> builder.require(Blocks.HORN_CORAL_FAN).require(CCBGases.ENERGIZED_NATURAL_AIR.get(), PLANT_GROWTH_GU).output(Blocks.HORN_CORAL));
    private final GeneratedRecipe HORN_CORAL_BLOCK = create("horn_coral_block", builder -> builder.require(Blocks.HORN_CORAL).require(CCBGases.ENERGIZED_NATURAL_AIR.get(), 250).output(Blocks.HORN_CORAL_BLOCK));

    private final GeneratedRecipe DEEPSLATE = create("deepslate", builder -> builder.require(Blocks.STONE).require(CCBGases.ENERGIZED_ULTRAWARM_AIR.get(), HEAT_TREATMENT_GU).output(Blocks.DEEPSLATE));
    private final GeneratedRecipe TUFF = create("tuff", builder -> builder.require(Blocks.GRAVEL).require(CCBGases.ENERGIZED_ULTRAWARM_AIR.get(), 250).output(Blocks.TUFF));
    private final GeneratedRecipe SCORCHIA_FROM_SCORIA = create("scorchia_from_scoria", builder -> builder.require(AllPaletteStoneTypes.SCORIA.getBaseBlock().get()).require(CCBGases.ENERGIZED_ULTRAWARM_AIR.get(), HEAT_TREATMENT_GU).output(AllPaletteStoneTypes.SCORCHIA.getBaseBlock().get()));
    private final GeneratedRecipe CRACKED_INDUSTRIAL_IRON_BRICKS = create("cracked_industrial_iron_bricks", builder -> builder.require(CCBBlocks.INDUSTRIAL_IRON_BRICKS.get()).require(CCBGases.ENERGIZED_ULTRAWARM_AIR.get(), HEAT_TREATMENT_GU).output(CCBBlocks.CRACKED_INDUSTRIAL_IRON_BRICKS.get()));
    private final GeneratedRecipe DEAD_BUSH = create("dead_bush", builder -> builder.require(Blocks.SHORT_GRASS).require(CCBGases.ENERGIZED_ULTRAWARM_AIR.get(), HEAT_TREATMENT_GU).output(Blocks.DEAD_BUSH));

    private final GeneratedRecipe CRIMSON_NYLIUM = create("crimson_nylium", builder -> builder.require(Blocks.WARPED_NYLIUM).require(CCBGases.ENERGIZED_ETHEREAL_AIR.get(), VARIANT_CONVERSION_GU).output(Blocks.CRIMSON_NYLIUM));
    private final GeneratedRecipe WARPED_NYLIUM = create("warped_nylium", builder -> builder.require(Blocks.CRIMSON_NYLIUM).require(CCBGases.ENERGIZED_ETHEREAL_AIR.get(), VARIANT_CONVERSION_GU).output(Blocks.WARPED_NYLIUM));
    private final GeneratedRecipe CRIMSON_FUNGUS = create("crimson_fungus", builder -> builder.require(Blocks.WARPED_FUNGUS).require(CCBGases.ENERGIZED_ETHEREAL_AIR.get(), VARIANT_CONVERSION_GU).output(Blocks.CRIMSON_FUNGUS));
    private final GeneratedRecipe WARPED_FUNGUS = create("warped_fungus", builder -> builder.require(Blocks.CRIMSON_FUNGUS).require(CCBGases.ENERGIZED_ETHEREAL_AIR.get(), VARIANT_CONVERSION_GU).output(Blocks.WARPED_FUNGUS));
    private final GeneratedRecipe CRIMSON_ROOTS_FROM_WARPED_ROOTS = create("crimson_roots_from_warped_roots", builder -> builder.require(Blocks.WARPED_ROOTS).require(CCBGases.ENERGIZED_ETHEREAL_AIR.get(), VARIANT_CONVERSION_GU).output(Blocks.CRIMSON_ROOTS));
    private final GeneratedRecipe WARPED_ROOTS_FROM_CRIMSON_ROOTS = create("warped_roots_from_crimson_roots", builder -> builder.require(Blocks.CRIMSON_ROOTS).require(CCBGases.ENERGIZED_ETHEREAL_AIR.get(), VARIANT_CONVERSION_GU).output(Blocks.WARPED_ROOTS));
    private final GeneratedRecipe RED_MUSHROOM_BLOCK_FROM_BROWN = create("red_mushroom_block_from_brown", builder -> builder.require(Blocks.BROWN_MUSHROOM_BLOCK).require(CCBGases.ENERGIZED_ETHEREAL_AIR.get(), VARIANT_CONVERSION_GU).output(Blocks.RED_MUSHROOM_BLOCK));
    private final GeneratedRecipe BROWN_MUSHROOM_BLOCK_FROM_RED = create("brown_mushroom_block_from_red", builder -> builder.require(Blocks.RED_MUSHROOM_BLOCK).require(CCBGases.ENERGIZED_ETHEREAL_AIR.get(), VARIANT_CONVERSION_GU).output(Blocks.BROWN_MUSHROOM_BLOCK));
    private final GeneratedRecipe PEARLESCENT_FROGLIGHT = create("pearlescent_froglight", builder -> builder.require(Blocks.OCHRE_FROGLIGHT).require(CCBGases.ENERGIZED_ETHEREAL_AIR.get(), VARIANT_CONVERSION_GU).output(Blocks.PEARLESCENT_FROGLIGHT));
    private final GeneratedRecipe VERDANT_FROGLIGHT = create("verdant_froglight", builder -> builder.require(Blocks.PEARLESCENT_FROGLIGHT).require(CCBGases.ENERGIZED_ETHEREAL_AIR.get(), VARIANT_CONVERSION_GU).output(Blocks.VERDANT_FROGLIGHT));
    private final GeneratedRecipe OCHRE_FROGLIGHT = create("ochre_froglight", builder -> builder.require(Blocks.VERDANT_FROGLIGHT).require(CCBGases.ENERGIZED_ETHEREAL_AIR.get(), VARIANT_CONVERSION_GU).output(Blocks.OCHRE_FROGLIGHT));

    private final GeneratedRecipe MYCELIUM = create("mycelium", builder -> builder.require(Blocks.GRASS_BLOCK).require(CCBGases.SPORE_AIR.get(), SPORE_CONVERSION_GU).output(Blocks.MYCELIUM));
    private final GeneratedRecipe ROOTED_DIRT = create("rooted_dirt", builder -> builder.require(Blocks.DIRT).require(CCBGases.SPORE_AIR.get(), SPORE_CONVERSION_GU).output(Blocks.ROOTED_DIRT));
    private final GeneratedRecipe MOSS_BLOCK = create("moss_block", builder -> builder.require(Blocks.STONE).require(CCBGases.SPORE_AIR.get(), SPORE_CONVERSION_GU).output(Blocks.MOSS_BLOCK));
    private final GeneratedRecipe MOSSY_COBBLESTONE = create("mossy_cobblestone", builder -> builder.require(Blocks.COBBLESTONE).require(CCBGases.SPORE_AIR.get(), MOSS_COATING_GU).output(Blocks.MOSSY_COBBLESTONE));
    private final GeneratedRecipe MOSSY_STONE_BRICKS = create("mossy_stone_bricks", builder -> builder.require(Blocks.STONE_BRICKS).require(CCBGases.SPORE_AIR.get(), MOSS_COATING_GU).output(Blocks.MOSSY_STONE_BRICKS));
    private final GeneratedRecipe MOSSY_INDUSTRIAL_IRON_BRICKS = create("mossy_industrial_iron_bricks", builder -> builder.require(CCBBlocks.INDUSTRIAL_IRON_BRICKS.get()).require(CCBGases.SPORE_AIR.get(), MOSS_COATING_GU).output(CCBBlocks.MOSSY_INDUSTRIAL_IRON_BRICKS.get()));
    private final GeneratedRecipe CRIMSON_NYLIUM_FROM_NETHERRACK = create("crimson_nylium_from_netherrack", builder -> builder.require(Blocks.NETHERRACK).require(CCBGases.SPORE_AIR.get(), SPORE_CONVERSION_GU).output(Blocks.CRIMSON_NYLIUM));
    private final GeneratedRecipe SHROOMLIGHT_FROM_CRIMSON = create("shroomlight_from_crimson", builder -> builder.require(Blocks.CRIMSON_FUNGUS).require(CCBGases.SPORE_AIR.get(), SHROOMLIGHT_GU).output(Blocks.SHROOMLIGHT));
    private final GeneratedRecipe SHROOMLIGHT_FROM_WARPED = create("shroomlight_from_warped", builder -> builder.require(Blocks.WARPED_FUNGUS).require(CCBGases.SPORE_AIR.get(), SHROOMLIGHT_GU).output(Blocks.SHROOMLIGHT));
    private final GeneratedRecipe FLOWERING_AZALEA = create("flowering_azalea", builder -> builder.require(Blocks.AZALEA).require(CCBGases.SPORE_AIR.get(), AZALEA_FLOWERING_GU).output(Blocks.FLOWERING_AZALEA));
    private final GeneratedRecipe FLOWERING_AZALEA_LEAVES_FROM_AZALEA_LEAVES = create("flowering_azalea_leaves_from_azalea_leaves", builder -> builder.require(Blocks.AZALEA_LEAVES).require(CCBGases.SPORE_AIR.get(), AZALEA_FLOWERING_GU).output(Blocks.FLOWERING_AZALEA_LEAVES));
    private final GeneratedRecipe SPORE_BLOSSOM = create("spore_blossom", builder -> builder.require(Blocks.FLOWERING_AZALEA).require(CCBGases.SPORE_AIR.get(), SPECIAL_FLOWER_GU).output(Blocks.SPORE_BLOSSOM));
    private final GeneratedRecipe CHORUS_FLOWER = create("chorus_flower", builder -> builder.require(Items.CHORUS_FRUIT).require(CCBGases.SPORE_AIR.get(), SPECIAL_FLOWER_GU).output(Blocks.CHORUS_FLOWER));

    private final GeneratedRecipe SCULK = create("sculk", builder -> builder.require(Blocks.SCULK_VEIN).require(CCBGases.SCULK_AIR.get(), SCULK_GU).output(Blocks.SCULK));

    private final GeneratedRecipe CHORUS_FRUIT = create("chorus_fruit", builder -> builder.require(Items.POPPED_CHORUS_FRUIT).require(CCBGases.ETHEREAL_AIR.get(), 500).output(Items.CHORUS_FRUIT));

    private final GeneratedRecipe MUD = create("mud", builder -> builder.require(Blocks.DIRT).require(CCBGases.MOIST_AIR.get(), MUD_GU).output(Blocks.MUD));
    private final GeneratedRecipe CLAY = create("clay", builder -> builder.require(Blocks.MUD).require(CCBGases.MOIST_AIR.get(), CLAY_GU).output(Blocks.CLAY));
    private final GeneratedRecipe KELP = create("kelp", builder -> builder.require(Items.DRIED_KELP).require(CCBGases.MOIST_AIR.get(), 500).output(Items.KELP));
    private final GeneratedRecipe TUBE_CORAL_FAN_REVIVED = create("tube_coral_fan_revived", builder -> builder.require(Blocks.DEAD_TUBE_CORAL_FAN).require(CCBGases.MOIST_AIR.get(), 1000).output(Blocks.TUBE_CORAL_FAN));
    private final GeneratedRecipe TUBE_CORAL_REVIVED = create("tube_coral_revived", builder -> builder.require(Blocks.DEAD_TUBE_CORAL).require(CCBGases.MOIST_AIR.get(), CORAL_REVIVAL_GU).output(Blocks.TUBE_CORAL));
    private final GeneratedRecipe TUBE_CORAL_BLOCK_REVIVED = create("tube_coral_block_revived", builder -> builder.require(Blocks.DEAD_TUBE_CORAL_BLOCK).require(CCBGases.MOIST_AIR.get(), CORAL_BLOCK_REVIVAL_GU).output(Blocks.TUBE_CORAL_BLOCK));
    private final GeneratedRecipe BRAIN_CORAL_FAN_REVIVED = create("brain_coral_fan_revived", builder -> builder.require(Blocks.DEAD_BRAIN_CORAL_FAN).require(CCBGases.MOIST_AIR.get(), 1000).output(Blocks.BRAIN_CORAL_FAN));
    private final GeneratedRecipe BRAIN_CORAL_REVIVED = create("brain_coral_revived", builder -> builder.require(Blocks.DEAD_BRAIN_CORAL).require(CCBGases.MOIST_AIR.get(), CORAL_REVIVAL_GU).output(Blocks.BRAIN_CORAL));
    private final GeneratedRecipe BRAIN_CORAL_BLOCK_REVIVED = create("brain_coral_block_revived", builder -> builder.require(Blocks.DEAD_BRAIN_CORAL_BLOCK).require(CCBGases.MOIST_AIR.get(), CORAL_BLOCK_REVIVAL_GU).output(Blocks.BRAIN_CORAL_BLOCK));
    private final GeneratedRecipe BUBBLE_CORAL_FAN_REVIVED = create("bubble_coral_fan_revived", builder -> builder.require(Blocks.DEAD_BUBBLE_CORAL_FAN).require(CCBGases.MOIST_AIR.get(), 1000).output(Blocks.BUBBLE_CORAL_FAN));
    private final GeneratedRecipe BUBBLE_CORAL_REVIVED = create("bubble_coral_revived", builder -> builder.require(Blocks.DEAD_BUBBLE_CORAL).require(CCBGases.MOIST_AIR.get(), CORAL_REVIVAL_GU).output(Blocks.BUBBLE_CORAL));
    private final GeneratedRecipe BUBBLE_CORAL_BLOCK_REVIVED = create("bubble_coral_block_revived", builder -> builder.require(Blocks.DEAD_BUBBLE_CORAL_BLOCK).require(CCBGases.MOIST_AIR.get(), CORAL_BLOCK_REVIVAL_GU).output(Blocks.BUBBLE_CORAL_BLOCK));
    private final GeneratedRecipe FIRE_CORAL_FAN_REVIVED = create("fire_coral_fan_revived", builder -> builder.require(Blocks.DEAD_FIRE_CORAL_FAN).require(CCBGases.MOIST_AIR.get(), 1000).output(Blocks.FIRE_CORAL_FAN));
    private final GeneratedRecipe FIRE_CORAL_REVIVED = create("fire_coral_revived", builder -> builder.require(Blocks.DEAD_FIRE_CORAL).require(CCBGases.MOIST_AIR.get(), CORAL_REVIVAL_GU).output(Blocks.FIRE_CORAL));
    private final GeneratedRecipe FIRE_CORAL_BLOCK_REVIVED = create("fire_coral_block_revived", builder -> builder.require(Blocks.DEAD_FIRE_CORAL_BLOCK).require(CCBGases.MOIST_AIR.get(), CORAL_BLOCK_REVIVAL_GU).output(Blocks.FIRE_CORAL_BLOCK));
    private final GeneratedRecipe HORN_CORAL_FAN_REVIVED = create("horn_coral_fan_revived", builder -> builder.require(Blocks.DEAD_HORN_CORAL_FAN).require(CCBGases.MOIST_AIR.get(), 1000).output(Blocks.HORN_CORAL_FAN));
    private final GeneratedRecipe HORN_CORAL_REVIVED = create("horn_coral_revived", builder -> builder.require(Blocks.DEAD_HORN_CORAL).require(CCBGases.MOIST_AIR.get(), CORAL_REVIVAL_GU).output(Blocks.HORN_CORAL));
    private final GeneratedRecipe HORN_CORAL_BLOCK_REVIVED = create("horn_coral_block_revived", builder -> builder.require(Blocks.DEAD_HORN_CORAL_BLOCK).require(CCBGases.MOIST_AIR.get(), CORAL_BLOCK_REVIVAL_GU).output(Blocks.HORN_CORAL_BLOCK));
    private final GeneratedRecipe WET_SPONGE = create("wet_sponge", builder -> builder.require(Blocks.SPONGE).require(CCBGases.MOIST_AIR.get(), WET_SPONGE_GU).output(Blocks.WET_SPONGE));

    private final GeneratedRecipe SUNNY_FLARE = create("sunny_flare", builder -> builder.require(CCBItems.UNFILLED_WEATHER_FLARE).require(CCBGases.ULTRAWARM_AIR.get(), WEATHER_FLARE_GU).output(CCBItems.SUNNY_FLARE));
    private final GeneratedRecipe RAIN_FLARE = create("rain_flare", builder -> builder.require(CCBItems.UNFILLED_WEATHER_FLARE).require(CCBGases.MOIST_AIR.get(), WEATHER_FLARE_GU).output(CCBItems.RAIN_FLARE));
    private final GeneratedRecipe THUNDERSTORM_FLARE = create("thunderstorm_flare", builder -> builder.require(CCBItems.UNFILLED_WEATHER_FLARE).require(CCBGases.ETHEREAL_AIR.get(), WEATHER_FLARE_GU).output(CCBItems.THUNDERSTORM_FLARE));

    private final GeneratedRecipe LAVA_TO_BRIMSTONE = create("lava_to_brimstone", builder -> builder.require(Fluids.LAVA, 1000).require(CCBGases.ENERGIZED_ULTRAWARM_AIR.get(), 1000).output(CCBFluids.BRIMSTONE.get(), 100));
    private final GeneratedRecipe MAGMA_BLOCK_TO_BRIMSTONE = create("magma_block_to_brimstone", builder -> builder.require(Blocks.MAGMA_BLOCK).require(CCBGases.ENERGIZED_ULTRAWARM_AIR.get(), MAGMA_BLOCK_BRIMSTONE_GU).output(CCBFluids.BRIMSTONE.get(), 50));
    private final GeneratedRecipe SNOWBALL_TO_SLUSH = create("snowball_to_slush", builder -> builder.require(Items.SNOWBALL).require(CCBGases.MOIST_AIR.get(), 500).output(CCBFluids.SLUSH.get(), 250));

    public CCBGasInjectionRecipes(PackOutput output, CompletableFuture<Provider> registries) {
        super(output, registries, CCBAPI.MOD_ID);
    }
}
