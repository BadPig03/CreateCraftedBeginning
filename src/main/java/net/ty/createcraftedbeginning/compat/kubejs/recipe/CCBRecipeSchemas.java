package net.ty.createcraftedbeginning.compat.kubejs.recipe;

import com.mojang.datafixers.util.Either;
import com.simibubi.create.content.processing.recipe.ProcessingOutput;
import dev.latvian.mods.kubejs.recipe.KubeRecipe;
import dev.latvian.mods.kubejs.recipe.RecipeKey;
import dev.latvian.mods.kubejs.recipe.RecipeScriptContext;
import dev.latvian.mods.kubejs.recipe.component.ComponentValueMap;
import dev.latvian.mods.kubejs.recipe.component.FluidStackComponent;
import dev.latvian.mods.kubejs.recipe.component.IngredientComponent;
import dev.latvian.mods.kubejs.recipe.component.RecipeComponent;
import dev.latvian.mods.kubejs.recipe.schema.KubeRecipeFactory;
import dev.latvian.mods.kubejs.recipe.schema.RecipeConstructor;
import dev.latvian.mods.kubejs.recipe.schema.RecipeSchema;
import dev.latvian.mods.kubejs.recipe.schema.RecipeSchemaRegistry;
import dev.latvian.mods.kubejs.recipe.schema.RecipeSchemaType;
import dev.latvian.mods.kubejs.util.IntBounds;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.recipe.CCBRecipeTypes;
import net.ty.createcraftedbeginning.recipe.gas.GasRecipeRequirement;
import net.ty.createcraftedbeginning.recipe.temperature.TemperatureCondition;
import net.ty.createcraftedbeginning.recipe.temperature.TemperatureMatching;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class CCBRecipeSchemas {
    static final RecipeKey<List<ProcessingOutput>> ITEM_OUTPUTS = CCBRecipeComponents.ITEM_OUTPUT.instance().asList().outputKey("results");
    static final RecipeComponent<Either<Ingredient, SizedFluidIngredient>> ITEM_OR_FLUID_INPUT = IngredientComponent.INGREDIENT.instance().or(CCBRecipeComponents.FLUID_INPUT.instance());
    static final RecipeKey<List<Either<FluidStack, ProcessingOutput>>> OUTPUTS = FluidStackComponent.FLUID_STACK.instance().or(CCBRecipeComponents.ITEM_OUTPUT.instance()).asList().outputKey("results");
    static final RecipeKey<List<Either<Ingredient, SizedFluidIngredient>>> CHILLED_BASIN_INPUTS = ITEM_OR_FLUID_INPUT.asList().inputKey("ingredients").noFunctions();
    static final RecipeKey<List<Either<FluidStack, ProcessingOutput>>> CHILLED_BASIN_OUTPUTS = OUTPUTS.component.outputKey("results").noFunctions();
    static final RecipeKey<List<Ingredient>> EMPTY_INPUTS = IngredientComponent.INGREDIENT.instance().asList().withBounds(IntBounds.OPTIONAL).inputKey("ingredients").optional(List.of()).alwaysWrite().noFunctions();
    static final RecipeKey<List<ProcessingOutput>> EMPTY_OUTPUTS = CCBRecipeComponents.ITEM_OUTPUT.instance().asList().withBounds(IntBounds.OPTIONAL).outputKey("results").optional(List.of()).alwaysWrite().noFunctions();
    static final RecipeKey<TemperatureCondition> TEMPERATURE = CCBRecipeComponents.TEMPERATURE.otherKey("temperature").optional(TemperatureCondition.NONE);
    static final RecipeKey<TemperatureMatching> TEMPERATURE_MATCHING = CCBRecipeComponents.TEMPERATURE_MATCHING.otherKey("temperature_matching").optional(TemperatureMatching.EXACT);
    private static final KubeRecipeFactory MACHINE = new KubeRecipeFactory(CCBAPI.asResource("machine"), MachineKubeRecipe.class, MachineKubeRecipe::new);

    private CCBRecipeSchemas() {
    }

    public static void register(RecipeSchemaRegistry registry) {
        registry.register(CCBRecipeTypes.CHILLING.getId(), chillingSchema());
        registry.register(CCBRecipeTypes.GAS_EXTRACTION.getId(), GasExtractionKubeRecipe.schema());
        registry.register(CCBRecipeTypes.GAS_INJECTION.getId(), GasInjectionKubeRecipe.schema());
        registry.register(CCBRecipeTypes.FORGING_PRESS.getId(), ForgingPressKubeRecipe.schema());
        registry.register(CCBRecipeTypes.CHILLED_COMPACTING.getId(), new RecipeSchema(CHILLED_BASIN_OUTPUTS, CHILLED_BASIN_INPUTS).factory(MACHINE).constructor(chilledBasinConstructor()));
        registry.register(CCBRecipeTypes.CHILLED_MIXING.getId(), ChilledMixingKubeRecipe.schema());
        registry.register(CCBRecipeTypes.MAGMA_FUEL.getId(), MagmaFuelKubeRecipe.schema());
        registry.register(CCBRecipeTypes.COOLING.getId(), CoolingKubeRecipe.schema());
        registry.register(CCBRecipeTypes.DISSIPATION.getId(), gasConversionSchema());
        registry.register(CCBRecipeTypes.ENERGIZATION.getId(), gasConversionSchema());
        registry.register(CCBRecipeTypes.AIRFLOW_PRECIPITATION.getId(), PrecipitationKubeRecipe.schema());
        registry.register(CCBRecipeTypes.REACTOR_KETTLE.getId(), ReactorKettleKubeRecipe.schema());
        registry.register(CCBRecipeTypes.WIND_CHARGING.getId(), WindChargingKubeRecipe.schema());
        registry.register(CCBRecipeTypes.FRACTIONATION_TOWER.getId(), FractionationTowerKubeRecipe.schema());
    }

    static RecipeConstructor chilledBasinConstructor() {
        return new RecipeConstructor(CHILLED_BASIN_OUTPUTS, CHILLED_BASIN_INPUTS) {
            private static void requireArray(@Nullable Object value, String side) {
                if (!isArray(value)) {
                    throw new IllegalArgumentException("Chilled basin " + side + " must be an array of item or fluid entries; got " + value + '.');
                }
            }

            @Override
            public void setValues(RecipeScriptContext context, RecipeSchemaType schemaType, ComponentValueMap values) {
                requireArray(values.get(CHILLED_BASIN_OUTPUTS), "outputs");
                requireArray(values.get(CHILLED_BASIN_INPUTS), "inputs");
                super.setValues(context, schemaType, values);
            }
        };
    }

    private static RecipeSchema chillingSchema() {
        RecipeComponent<Ingredient> ingredient = IngredientComponent.INGREDIENT.instance();
        RecipeKey<Ingredient> input = ingredient.inputKey("input");
        RecipeKey<List<Ingredient>> ingredients = ingredient.asList().withBounds(IntBounds.of(1, 1)).inputKey("ingredients").noFunctions();
        RecipeKey<List<ProcessingOutput>> outputs = ITEM_OUTPUTS.component.outputKey("results").noFunctions();
        return new RecipeSchema(outputs, ingredients).factory(MACHINE).constructor(new RecipeConstructor(outputs, input) {
            @Override
            public void setValues(RecipeScriptContext context, RecipeSchemaType schemaType, ComponentValueMap values) {
                Object products = values.get(outputs);
                if (!isArray(products)) {
                    throw new IllegalArgumentException("Chilling outputs must be an array of item entries; got " + products + '.');
                }

                if (isArray(values.get(input))) {
                    throw new IllegalArgumentException("Chilling input must be one item ingredient; got an array or collection.");
                }

                KubeRecipe recipe = context.recipe();
                recipe.setValue(outputs, values.getValue(context, outputs));
                recipe.setValue(ingredients, List.of(values.getValue(context, input)));
            }
        });
    }

    private static RecipeSchema gasConversionSchema() {
        RecipeComponent<GasStack> gasStack = CCBRecipeComponents.GAS_OUTPUT.instance();
        RecipeComponent<GasRecipeRequirement> gasRequirement = CCBRecipeComponents.GAS_INPUT.instance();
        RecipeKey<GasStack> output = gasStack.outputKey("gas_output");
        RecipeKey<GasRecipeRequirement> input = gasRequirement.inputKey("gas_input");
        RecipeKey<List<GasStack>> results = gasStack.asList().withBounds(IntBounds.of(1, 1)).outputKey("gas_results").noFunctions();
        RecipeKey<List<GasRecipeRequirement>> ingredients = gasRequirement.asList().withBounds(IntBounds.of(1, 1)).inputKey("gas_ingredients").noFunctions();
        return new RecipeSchema(results, ingredients, EMPTY_INPUTS, EMPTY_OUTPUTS).factory(MACHINE).constructor(new RecipeConstructor(output, input) {
            @Override
            public void setValues(RecipeScriptContext context, RecipeSchemaType schemaType, ComponentValueMap values) {
                if (isArray(values.get(output))) {
                    throw new IllegalArgumentException("Gas conversion output must be one gas stack; got an array or collection.");
                }

                if (isArray(values.get(input))) {
                    throw new IllegalArgumentException("Gas conversion input must be one gas ingredient; got an array or collection.");
                }

                KubeRecipe recipe = context.recipe();
                recipe.setValue(results, List.of(values.getValue(context, output)));
                recipe.setValue(ingredients, List.of(values.getValue(context, input)));
            }
        });
    }

    private static boolean isArray(@Nullable Object value) {
        return value instanceof Iterable<?> || value != null && value.getClass().isArray();
    }
}
