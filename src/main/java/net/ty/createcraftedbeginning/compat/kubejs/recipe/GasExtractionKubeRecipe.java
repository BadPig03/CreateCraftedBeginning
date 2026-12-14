package net.ty.createcraftedbeginning.compat.kubejs.recipe;

import com.mojang.datafixers.util.Either;
import com.simibubi.create.content.processing.recipe.ProcessingOutput;
import dev.latvian.mods.kubejs.recipe.KubeRecipe;
import dev.latvian.mods.kubejs.recipe.RecipeKey;
import dev.latvian.mods.kubejs.recipe.RecipeScriptContext;
import dev.latvian.mods.kubejs.recipe.component.ComponentValueMap;
import dev.latvian.mods.kubejs.recipe.component.FluidStackComponent;
import dev.latvian.mods.kubejs.recipe.component.NumberComponent;
import dev.latvian.mods.kubejs.recipe.component.RecipeComponent;
import dev.latvian.mods.kubejs.recipe.schema.KubeRecipeFactory;
import dev.latvian.mods.kubejs.recipe.schema.RecipeConstructor;
import dev.latvian.mods.kubejs.recipe.schema.RecipeSchema;
import dev.latvian.mods.kubejs.recipe.schema.RecipeSchemaType;
import dev.latvian.mods.kubejs.util.IntBounds;
import dev.latvian.mods.rhino.Wrapper;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.api.gas.GasStack;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class GasExtractionKubeRecipe extends MachineKubeRecipe {
    private static final RecipeComponent<Either<FluidStack, ProcessingOutput>> OUTPUT = FluidStackComponent.FLUID_STACK.instance().or(CCBRecipeComponents.ITEM_OUTPUT.instance());
    private static final RecipeKey<List<Either<Either<FluidStack, ProcessingOutput>, GasStack>>> MIXED_OUTPUTS = OUTPUT.or(CCBRecipeComponents.GAS_OUTPUT.instance()).asList().outputKey("outputs");
    private static final RecipeKey<List<GasStack>> GAS_OUTPUTS = CCBRecipeComponents.GAS_OUTPUT.instance().asList().withBounds(IntBounds.of(1, 1)).outputKey("gas_results").noFunctions();
    private static final RecipeKey<Either<Ingredient, SizedFluidIngredient>> INPUT = CCBRecipeSchemas.ITEM_OR_FLUID_INPUT.inputKey("input");
    private static final RecipeKey<List<Either<Ingredient, SizedFluidIngredient>>> INPUTS = CCBRecipeSchemas.ITEM_OR_FLUID_INPUT.asList().withBounds(IntBounds.of(1, 1)).inputKey("ingredients").noFunctions();
    private static final RecipeKey<Integer> MAXIMUM_PRESSURE = NumberComponent.intRange(0, Integer.MAX_VALUE).otherKey("maximum_pressure").optional(Integer.MAX_VALUE);

    static RecipeSchema schema() {
        return new RecipeSchema(CCBRecipeSchemas.OUTPUTS, GAS_OUTPUTS, INPUTS, MAXIMUM_PRESSURE).factory(new KubeRecipeFactory(CCBAPI.asResource("gas_extraction"), GasExtractionKubeRecipe.class, GasExtractionKubeRecipe::new)).constructor(new RecipeConstructor(MIXED_OUTPUTS, INPUT) {
            @Override
            public void setValues(RecipeScriptContext context, RecipeSchemaType schemaType, ComponentValueMap values) {
                if (!(values.get(MIXED_OUTPUTS) instanceof Iterable<?> entries)) {
                    throw new IllegalArgumentException("Gas extraction outputs must be an array containing an item or fluid and a CCBGas value.");
                }

                List<Either<FluidStack, ProcessingOutput>> outputs = new ArrayList<>();
                List<GasStack> gases = new ArrayList<>();
                for (Object entry : entries) {
                    Object output = Wrapper.unwrapped(entry);
                    if (output instanceof GasRecipeValue || output instanceof GasStack) {
                        gases.add(CCBRecipeComponents.GAS_OUTPUT.instance().wrap(context, output));
                        continue;
                    }

                    outputs.add(OUTPUT.wrap(context, output));
                }
                if (outputs.size() != 1 || gases.size() != 1) {
                    throw new IllegalArgumentException("Gas extraction requires one item or fluid output and one gas output; got ordinaryOutputs=" + outputs.size() + ", gasOutputs=" + gases.size() + '.');
                }

                KubeRecipe recipe = context.recipe();
                recipe.setValue(CCBRecipeSchemas.OUTPUTS, outputs);
                recipe.setValue(GAS_OUTPUTS, gases);
                recipe.setValue(INPUTS, List.of(values.getValue(context, INPUT)));
            }
        });
    }
}
