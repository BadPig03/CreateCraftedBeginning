package net.ty.createcraftedbeginning.datagen.recipe;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllItems;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.data.PackOutput;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.datagen.recipe.generator.ForgingPressRecipeGen;
import net.ty.createcraftedbeginning.recipe.pressure.CCBPressureRequirements;
import net.ty.createcraftedbeginning.registry.CCBFluids;
import net.ty.createcraftedbeginning.registry.CCBItems;
import net.ty.createcraftedbeginning.registry.CCBTags;
import net.ty.createcraftedbeginning.registry.gas.CCBGases;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.concurrent.CompletableFuture;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@SuppressWarnings("unused")
public class CCBForgingPressRecipes extends ForgingPressRecipeGen {
    private static final int CHARCOAL_DIAMOND_GU = 500;
    private static final int COAL_BLOCK_DIAMOND_GU = 2500;

    private final GeneratedRecipe DIAMOND_FROM_CHARCOAL = create("diamond_from_charcoal", builder -> builder.require(Items.CHARCOAL).require(Items.HEAVY_CORE).require(CCBGases.ENERGIZED_ULTRAWARM_AIR.get(), CHARCOAL_DIAMOND_GU, CCBPressureRequirements.PRESSURIZED).output(0.2f, Items.DIAMOND));
    private final GeneratedRecipe DIAMOND_FROM_COAL_BLOCK = create("diamond_from_coal_block", builder -> builder.require(Items.COAL_BLOCK).require(Items.HEAVY_CORE).require(CCBGases.ENERGIZED_ULTRAWARM_AIR.get(), COAL_BLOCK_DIAMOND_GU, CCBPressureRequirements.PRESSURIZED).output(Items.DIAMOND));
    private final GeneratedRecipe NETHERITE_SCRAP = create("netherite_scrap", builder -> builder.require(CCBItems.ANCIENT_CONCENTRATE).require(Items.HEAVY_CORE).require(CCBFluids.BRIMSTONE.get(), 250).output(Items.NETHERITE_SCRAP));
    private final GeneratedRecipe IRON_BARS_FROM_IRON_SHEET = create("iron_bars_from_iron_sheet", builder -> builder.require(CCBTags.commonItemTag("plates/iron")).require(Items.IRON_BARS).output(Items.IRON_BARS, 4));
    private final GeneratedRecipe COPPER_BARS_FROM_COPPER_SHEET = create("copper_bars_from_copper_sheet", builder -> builder.require(CCBTags.commonItemTag("plates/copper")).require(Items.IRON_BARS).output(AllBlocks.COPPER_BARS.get(), 4));
    private final GeneratedRecipe BRASS_BARS_FROM_BRASS_SHEET = create("brass_bars_from_brass_sheet", builder -> builder.require(CCBTags.commonItemTag("plates/brass")).require(Items.IRON_BARS).output(AllBlocks.BRASS_BARS.get(), 4));
    private final GeneratedRecipe HEAVY_WEIGHTED_PRESSURE_PLATE = create("heavy_weighted_pressure_plate", builder -> builder.require(CCBTags.commonItemTag("plates/iron")).require(Items.IRON_TRAPDOOR).output(Items.HEAVY_WEIGHTED_PRESSURE_PLATE));
    private final GeneratedRecipe LIGHT_WEIGHTED_PRESSURE_PLATE = create("light_weighted_pressure_plate", builder -> builder.require(CCBTags.commonItemTag("plates/gold")).require(Items.IRON_TRAPDOOR).output(Items.LIGHT_WEIGHTED_PRESSURE_PLATE));
    private final GeneratedRecipe IRON_NUGGETS_FROM_IRON_SHEET = create("iron_nuggets_from_iron_sheet", builder -> builder.require(CCBTags.commonItemTag("plates/iron")).require(Items.IRON_TRAPDOOR).output(Items.IRON_NUGGET, 9));
    private final GeneratedRecipe GOLD_NUGGETS_FROM_GOLD_SHEET = create("gold_nuggets_from_gold_sheet", builder -> builder.require(CCBTags.commonItemTag("plates/gold")).require(Items.IRON_TRAPDOOR).output(Items.GOLD_NUGGET, 9));
    private final GeneratedRecipe COPPER_NUGGETS_FROM_COPPER_SHEET = create("copper_nuggets_from_copper_sheet", builder -> builder.require(CCBTags.commonItemTag("plates/copper")).require(Items.IRON_TRAPDOOR).output(AllItems.COPPER_NUGGET, 9));
    private final GeneratedRecipe BRASS_NUGGETS_FROM_BRASS_SHEET = create("brass_nuggets_from_brass_sheet", builder -> builder.require(CCBTags.commonItemTag("plates/brass")).require(Items.IRON_TRAPDOOR).output(AllItems.BRASS_NUGGET, 9));
    private final GeneratedRecipe FILTER_MESH = create("filter_mesh", builder -> builder.require(AllItems.ANDESITE_ALLOY).require(Items.IRON_BARS).require(CCBTags.commonItemTag("strings")).output(CCBItems.FILTER_MESH, 2));
    private final GeneratedRecipe MIRROR = create("mirror", builder -> builder.require(Items.GLASS).require(Items.IRON_TRAPDOOR).require(CCBTags.commonItemTag("plates/iron")).output(CCBItems.MIRROR, 4));
    private final GeneratedRecipe STURDY_SHEET = create("sturdy_sheet", builder -> builder.require(CCBTags.commonItemTag("dusts/obsidian")).require(Items.HEAVY_CORE).require(Fluids.LAVA, 500).output(AllItems.STURDY_SHEET));
    private final GeneratedRecipe AMETHYST_CRYSTAL_SHEET = create("amethyst_crystal_sheet", builder -> builder.require(Items.QUARTZ).require(Items.IRON_TRAPDOOR).require(CCBFluids.AMETHYST_SUSPENSION.get(), 750).output(CCBItems.AMETHYST_CRYSTAL_SHEET));

    public CCBForgingPressRecipes(PackOutput output, CompletableFuture<Provider> registries) {
        super(output, registries, CCBAPI.MOD_ID);
    }
}
