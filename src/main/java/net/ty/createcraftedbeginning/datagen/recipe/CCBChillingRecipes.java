package net.ty.createcraftedbeginning.datagen.recipe;

import com.simibubi.create.AllFluids;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.decoration.palettes.AllPaletteStoneTypes;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.core.component.DataComponents;
import net.minecraft.data.PackOutput;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.datagen.recipe.generator.ChillingRecipeGen;
import net.ty.createcraftedbeginning.registry.CCBFluids;
import net.ty.createcraftedbeginning.registry.CCBItems;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.concurrent.CompletableFuture;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@SuppressWarnings("unused")
public class CCBChillingRecipes extends ChillingRecipeGen {
    private final GeneratedRecipe SNOWBALL_FROM_WATER_BOTTLE = create("snowball_from_water_bottle", builder -> builder.require(DataComponentIngredient.of(false, DataComponents.POTION_CONTENTS, new PotionContents(Potions.WATER), Items.POTION)).output(Items.SNOWBALL).output(Items.GLASS_BOTTLE));
    private final GeneratedRecipe ICE_FROM_POWDER_SNOW_BUCKET = create("ice_from_powder_snow_bucket", builder -> builder.require(Items.POWDER_SNOW_BUCKET).output(Blocks.ICE).output(Items.BUCKET));
    private final GeneratedRecipe ICE_FROM_WATER_BUCKET = create("ice_from_water_bucket", builder -> builder.require(Items.WATER_BUCKET).output(Blocks.ICE).output(Items.BUCKET));
    private final GeneratedRecipe ICE_FROM_SNOW_BLOCK = create("ice_from_snow_block", builder -> builder.require(Blocks.SNOW_BLOCK).output(Blocks.ICE));
    private final GeneratedRecipe PACKED_ICE = create("packed_ice", builder -> builder.require(Blocks.ICE).output(Blocks.PACKED_ICE));
    private final GeneratedRecipe BLUE_ICE = create("blue_ice", builder -> builder.require(Blocks.PACKED_ICE).output(Blocks.BLUE_ICE));
    private final GeneratedRecipe SPONGE_FROM_WET_SPONGE = create("sponge_from_wet_sponge", builder -> builder.require(Blocks.WET_SPONGE).output(Blocks.SPONGE).output(Blocks.ICE));
    private final GeneratedRecipe DIRT_FROM_MUD = create("dirt_from_mud", builder -> builder.require(Blocks.MUD).output(Blocks.DIRT).output(Items.SNOWBALL));
    private final GeneratedRecipe BAR_OF_CHOCOLATE_FROM_CHOCOLATE_BUCKET = create("bar_of_chocolate_from_chocolate_bucket", builder -> builder.require(AllFluids.CHOCOLATE.getBucket().orElseThrow()).output(AllItems.BAR_OF_CHOCOLATE, 4).output(Items.BUCKET));
    private final GeneratedRecipe HONEY_BLOCK_FROM_HONEY_BUCKET = create("honey_block_from_honey_bucket", builder -> builder.require(AllFluids.HONEY.getBucket().orElseThrow()).output(Blocks.HONEY_BLOCK).output(Items.BUCKET));
    private final GeneratedRecipe OBSIDIAN_FROM_MAGMA_BLOCK = create("obsidian_from_magma_block", builder -> builder.require(Blocks.MAGMA_BLOCK).output(Blocks.OBSIDIAN));
    private final GeneratedRecipe MAGMA_BLOCK = create("magma_block", builder -> builder.require(Items.LAVA_BUCKET).output(Blocks.MAGMA_BLOCK).output(Items.BUCKET));
    private final GeneratedRecipe NETHERRACK_FROM_BRIMSTONE_BUCKET = create("netherrack_from_brimstone_bucket", builder -> builder.require(CCBFluids.BRIMSTONE.getBucket().orElseThrow()).output(Blocks.NETHERRACK).output(Items.BUCKET));
    private final GeneratedRecipe SLIME_BALL_FROM_MAGMA_CREAM = create("slime_ball_from_magma_cream", builder -> builder.require(Items.MAGMA_CREAM).output(Items.SLIME_BALL));
    private final GeneratedRecipe SCORIA_FROM_SCORCHIA = create("scoria_from_scorchia", builder -> builder.require(AllPaletteStoneTypes.SCORCHIA.getBaseBlock().get()).output(AllPaletteStoneTypes.SCORIA.getBaseBlock().get()));
    private final GeneratedRecipe POWDERED_AMETHYST_FROM_SUSPENSION_BUCKET = create("powdered_amethyst_from_suspension_bucket", builder -> builder.require(CCBFluids.AMETHYST_SUSPENSION.getBucket().orElseThrow()).output(CCBItems.POWDERED_AMETHYST, 4).output(Items.BUCKET));
    private final GeneratedRecipe OBSIDIAN_FROM_CRYING_OBSIDIAN = create("obsidian_from_crying_obsidian", builder -> builder.require(Blocks.CRYING_OBSIDIAN).output(Blocks.OBSIDIAN).output(CCBItems.POWDERED_AMETHYST, 2));
    private final GeneratedRecipe POWDERED_OBSIDIAN_FROM_POWDERED_CRYING_OBSIDIAN = create("powdered_obsidian_from_powdered_crying_obsidian", builder -> builder.require(CCBItems.POWDERED_CRYING_OBSIDIAN).output(AllItems.POWDERED_OBSIDIAN).output(CCBItems.POWDERED_AMETHYST));

    public CCBChillingRecipes(PackOutput output, CompletableFuture<Provider> registries) {
        super(output, registries, CCBAPI.MOD_ID);
    }
}
