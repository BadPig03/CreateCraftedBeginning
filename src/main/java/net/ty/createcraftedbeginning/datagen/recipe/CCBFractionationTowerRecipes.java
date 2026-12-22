package net.ty.createcraftedbeginning.datagen.recipe;

import com.simibubi.create.AllFluids;
import com.simibubi.create.AllItems;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.data.PackOutput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.FluidIngredient;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.datagen.recipe.generator.FractionationTowerRecipeGen;
import net.ty.createcraftedbeginning.recipe.FractionationTowerRecipe;
import net.ty.createcraftedbeginning.recipe.temperature.TemperatureCondition;
import net.ty.createcraftedbeginning.registry.CCBFluids;
import net.ty.createcraftedbeginning.registry.CCBItems;
import net.ty.createcraftedbeginning.registry.gas.CCBGases;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.concurrent.CompletableFuture;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@SuppressWarnings("unused")
public final class CCBFractionationTowerRecipes extends FractionationTowerRecipeGen {
    private static final int SPORE_SCULK_RETURN_GU = 1000;

    private final GeneratedRecipe ANCIENT_CONCENTRATE = create("ancient_concentrate", builder -> builder.require(CCBItems.ANCIENT_CONCENTRATE).require(Items.GILDED_BLACKSTONE)
            .require(AllItems.CINDER_FLOUR).require(AllItems.CINDER_FLOUR).require(Fluids.LAVA, 1000)
            .temperatureCondition(TemperatureCondition.SUPERHEATED).duration(200)
            .outputAtLayer(1, new ItemStack(CCBItems.ANCIENT_CONCENTRATE.get(), 3))
            .outputAtLayer(2, new GasStack(CCBGases.ULTRAWARM_AIR.get(), 1000)));
    private final GeneratedRecipe BRIMSTONE = create("brimstone_fractionation", builder -> builder.require(new SizedFluidIngredient(FluidIngredient.of(CCBFluids.BRIMSTONE.get().getSource()), 100)).temperatureCondition(TemperatureCondition.SUPERHEATED).duration(200).outputAtLayer(1, new FluidStack(Fluids.LAVA, 500)).outputAtLayer(2, new GasStack(CCBGases.ULTRAWARM_AIR.get(), 500)));
    private final GeneratedRecipe MOIST_AIR = create("moist_air_condensation", builder -> builder.require(CCBGases.MOIST_AIR.get(), FractionationTowerRecipe.DEFAULT_AIR_CONDENSATION_INPUT_GU)
            .temperatureCondition(TemperatureCondition.CHILLED).duration(100)
            .outputAtLayer(1, new GasStack(CCBGases.NATURAL_AIR.get(), FractionationTowerRecipe.DEFAULT_MOIST_AIR_RETURN_GU))
            .outputAtLayer(2, new FluidStack(Fluids.WATER, FractionationTowerRecipe.DEFAULT_MOIST_AIR_LIQUID_MB)));
    private final GeneratedRecipe MOIST_AIR_DEEP = create("moist_air_deep_condensation", builder -> builder.require(CCBGases.MOIST_AIR.get(), FractionationTowerRecipe.DEFAULT_AIR_CONDENSATION_INPUT_GU)
            .temperatureCondition(TemperatureCondition.SUPERCHILLED).duration(160)
            .outputAtLayer(1, new GasStack(CCBGases.NATURAL_AIR.get(), FractionationTowerRecipe.DEFAULT_MOIST_AIR_RETURN_GU))
            .outputAtLayer(2, new FluidStack(CCBFluids.SLUSH.get().getSource(), FractionationTowerRecipe.DEFAULT_MOIST_AIR_LIQUID_MB)));
    private final GeneratedRecipe SPORE_AIR = create("spore_air_condensation", builder -> builder.require(CCBGases.SPORE_AIR.get(), FractionationTowerRecipe.DEFAULT_AIR_CONDENSATION_INPUT_GU)
            .temperatureCondition(TemperatureCondition.CHILLED).duration(160)
            .outputAtLayer(1, new GasStack(CCBGases.NATURAL_AIR.get(), SPORE_SCULK_RETURN_GU))
            .outputAtLayer(2, new ItemStack(Items.BROWN_MUSHROOM))
            .outputAtLayer(3, new ItemStack(Items.RED_MUSHROOM)));
    private final GeneratedRecipe SCULK_AIR = create("sculk_air_condensation", builder -> builder.require(CCBGases.SCULK_AIR.get(), FractionationTowerRecipe.DEFAULT_AIR_CONDENSATION_INPUT_GU)
            .temperatureCondition(TemperatureCondition.CHILLED).duration(160)
            .outputAtLayer(1, new GasStack(CCBGases.NATURAL_AIR.get(), SPORE_SCULK_RETURN_GU))
            .outputAtLayer(2, new ItemStack(Items.SCULK_VEIN, 2)));
    private final GeneratedRecipe AMETHYST_SUSPENSION = create("amethyst_suspension_fractionation", builder -> builder.require(new SizedFluidIngredient(FluidIngredient.of(CCBFluids.AMETHYST_SUSPENSION.get().getSource()), 1000))
            .temperatureCondition(TemperatureCondition.HEATED).duration(200)
            .outputAtLayer(1, new ItemStack(CCBItems.POWDERED_AMETHYST.get(), 4))
            .outputAtLayer(2, new FluidStack(Fluids.WATER, 750))
            .outputAtLayer(3, new GasStack(CCBGases.MOIST_AIR.get(), 500)));
    private final GeneratedRecipe HONEY = create("honey_fractionation", builder -> builder.require(new SizedFluidIngredient(FluidIngredient.of(AllFluids.HONEY.get().getSource()), 1000))
            .temperatureCondition(TemperatureCondition.HEATED).duration(160)
            .outputAtLayer(1, new ItemStack(Items.SUGAR, 12))
            .outputAtLayer(2, new FluidStack(Fluids.WATER, 200)));
    private final GeneratedRecipe STEAM = create("steam_deep_condensation", builder -> builder.require(CCBGases.STEAM.get(), 1000)
            .temperatureCondition(TemperatureCondition.SUPERCHILLED).duration(180)
            .outputAtLayer(1, new FluidStack(Fluids.WATER, 750))
            .outputAtLayer(2, new FluidStack(CCBFluids.SLUSH.get().getSource(), 250)));
    private final GeneratedRecipe WET_SPONGE = create("wet_sponge_dehydration", builder -> builder.require(Items.WET_SPONGE)
            .temperatureCondition(TemperatureCondition.HEATED).duration(120)
            .outputAtLayer(1, new ItemStack(Items.SPONGE))
            .outputAtLayer(2, new FluidStack(Fluids.WATER, 750))
            .outputAtLayer(3, new GasStack(CCBGases.MOIST_AIR.get(), 500)));
    private final GeneratedRecipe MAGMA_CREAM = create("magma_cream_fractionation", builder -> builder.require(Items.MAGMA_CREAM).require(Items.MAGMA_CREAM)
            .temperatureCondition(TemperatureCondition.SUPERHEATED).duration(200)
            .outputAtLayer(1, new ItemStack(Items.SLIME_BALL, 2))
            .outputAtLayer(2, new ItemStack(Items.BLAZE_POWDER)));

    public CCBFractionationTowerRecipes(PackOutput output, CompletableFuture<Provider> registries) {
        super(output, registries, CCBAPI.MOD_ID);
    }
}
