package net.ty.createcraftedbeginning.datagen.recipe;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.data.PackOutput;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.crafting.CompoundIngredient;
import net.neoforged.neoforge.common.crafting.DifferenceIngredient;
import net.neoforged.neoforge.common.crafting.IntersectionIngredient;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.config.CCBMachines.BreezeCooler;
import net.ty.createcraftedbeginning.datagen.recipe.generator.CoolingRecipeGen;
import net.ty.createcraftedbeginning.registry.CCBFluids;
import net.ty.createcraftedbeginning.registry.CCBItems;
import net.ty.createcraftedbeginning.registry.CCBTags.CCBItemTags;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.concurrent.CompletableFuture;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class CCBCoolingRecipes extends CoolingRecipeGen {
    public CCBCoolingRecipes(PackOutput output, CompletableFuture<Provider> registries) {
        super(output, registries, CCBAPI.MOD_ID);
        create("snow", builder -> builder.require(Blocks.SNOW).duration(10));
        create("snowball", builder -> builder.require(Items.SNOWBALL).duration(BreezeCooler.DEFAULT_COOLING_TICKS_PER_SNOWBALL));
        create("snow_block", builder -> builder.require(Blocks.SNOW_BLOCK).duration(80));
        create("ice", builder -> builder.require(Blocks.ICE).duration(300));
        create("packed_ice", builder -> builder.require(Blocks.PACKED_ICE).duration(600));
        create("blue_ice", builder -> builder.require(Blocks.BLUE_ICE).duration(1200));
        create("slush", builder -> builder.require(CCBFluids.SLUSH.get(), 1000).duration(300));
        create("powder_snow_bucket", builder -> builder.require(Items.POWDER_SNOW_BUCKET).duration(300));

        Ingredient iceCreams = Ingredient.of(CCBItemTags.ICE_CREAMS.tag);
        Ingredient milkAndHoney = Ingredient.of(CCBItems.MILK_ICE_CREAM.get(), CCBItems.HONEY_ICE_CREAM.get());
        Ingredient specialty = Ingredient.of(CCBItems.CHOCOLATE_ICE_CREAM.get(), CCBItems.BUILDERS_TEA_ICE_CREAM.get(), CCBItems.AMETHYST_ICE_CREAM.get());
        Ingredient golden = Ingredient.of(CCBItems.GOLDEN_ICE_CREAM.get());
        Ingredient regular = DifferenceIngredient.of(iceCreams, CompoundIngredient.of(milkAndHoney, specialty, golden));
        create("ice_creams", builder -> builder.require(regular).duration(300));
        create("milk_and_honey_ice_creams", builder -> builder.require(IntersectionIngredient.of(iceCreams, milkAndHoney)).duration(600));
        create("specialty_ice_creams", builder -> builder.require(IntersectionIngredient.of(iceCreams, specialty)).duration(1200));
        create("golden_ice_cream", builder -> builder.require(IntersectionIngredient.of(iceCreams, golden)).duration(4800));
        create("creative_ice_cream", builder -> builder.require(CCBItems.CREATIVE_ICE_CREAM).duration(32767));
    }
}
