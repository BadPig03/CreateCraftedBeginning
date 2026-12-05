package net.ty.createcraftedbeginning.compat.kubejs.recipe;

import com.mojang.datafixers.util.Either;
import com.simibubi.create.content.processing.recipe.ProcessingOutput;
import dev.latvian.mods.kubejs.recipe.KubeRecipe;
import dev.latvian.mods.kubejs.recipe.RecipeKey;
import dev.latvian.mods.kubejs.recipe.RecipeScriptContext;
import dev.latvian.mods.kubejs.recipe.component.ComponentValueMap;
import dev.latvian.mods.kubejs.recipe.component.FluidStackComponent;
import dev.latvian.mods.kubejs.recipe.component.NumberComponent;
import dev.latvian.mods.kubejs.recipe.schema.KubeRecipeFactory;
import dev.latvian.mods.kubejs.recipe.schema.RecipeConstructor;
import dev.latvian.mods.kubejs.recipe.schema.RecipeSchema;
import dev.latvian.mods.kubejs.recipe.schema.RecipeSchemaType;
import dev.latvian.mods.kubejs.util.IntBounds;
import dev.latvian.mods.rhino.Context;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.neoforged.neoforge.fluids.FluidStack;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.compat.kubejs.KubeJSIntegers;
import net.ty.createcraftedbeginning.recipe.gas.GasRecipeRequirement;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class PrecipitationKubeRecipe extends MachineKubeRecipe {
    private static final RecipeKey<List<Either<FluidStack, ProcessingOutput>>> OUTPUTS = FluidStackComponent.FLUID_STACK.instance().or(CCBRecipeComponents.ITEM_OUTPUT.instance()).asList().withBounds(IntBounds.OPTIONAL).outputKey("results").optional(List.of()).alwaysWrite().noFunctions();
    private static final RecipeKey<GasRecipeRequirement> GAS_INPUT = CCBRecipeComponents.GAS_INPUT.instance().inputKey("gas_input");
    private static final RecipeKey<List<GasRecipeRequirement>> GAS_INPUTS = CCBRecipeComponents.GAS_INPUT.instance().asList().withBounds(IntBounds.OPTIONAL).inputKey("gas_ingredients").optional(List.of()).noFunctions();
    private static final RecipeKey<Integer> DURATION = NumberComponent.intRange(1, Integer.MAX_VALUE).otherKey("processing_time").optional(40).alwaysWrite().noFunctions();

    static RecipeSchema schema() {
        return new RecipeSchema(OUTPUTS, GAS_INPUTS, CCBRecipeSchemas.EMPTY_INPUTS, DURATION).factory(new KubeRecipeFactory(CCBAPI.asResource("airflow_precipitation"), PrecipitationKubeRecipe.class, PrecipitationKubeRecipe::new)).constructor(new RecipeConstructor(OUTPUTS, GAS_INPUT) {
            @Override
            public void setValues(RecipeScriptContext context, RecipeSchemaType schemaType, ComponentValueMap values) {
                Object outputs = values.get(OUTPUTS);
                if (!(outputs instanceof Iterable<?>) && (outputs == null || !outputs.getClass().isArray())) {
                    throw new IllegalArgumentException("Airflow precipitation outputs must be an array of item or fluid entries; got " + outputs + '.');
                }

                KubeRecipe recipe = context.recipe();
                recipe.setValue(OUTPUTS, values.getValue(context, OUTPUTS));
                recipe.setValue(GAS_INPUTS, List.of(values.getValue(context, GAS_INPUT)));
            }
        });
    }

    @Override
    public KubeRecipe set(Context cx, String key, @Nullable Object value) {
        if (DURATION.name.equals(key)) {
            return processingTime(value);
        }

        return super.set(cx, key, value);
    }

    public PrecipitationKubeRecipe processingTime() {
        return processingTime(null);
    }

    public PrecipitationKubeRecipe processingTime(@Nullable Object from) {
        int ticks;
        try {
            ticks = (int) KubeJSIntegers.requireInRange(from, "Airflow precipitation processing time in ticks", 1, Integer.MAX_VALUE);
        }
        catch (IllegalArgumentException exception) {
            if (newRecipe) {
                remove();
            }

            throw exception;
        }

        setValue(DURATION, ticks);
        return this;
    }
}
