package net.ty.createcraftedbeginning.compat.kubejs.recipe;

import com.mojang.datafixers.util.Either;
import com.simibubi.create.content.processing.recipe.ProcessingOutput;
import com.simibubi.create.content.processing.recipe.ProcessingRecipe;
import dev.latvian.mods.kubejs.recipe.RecipeScriptContext.Impl;
import dev.latvian.mods.kubejs.recipe.RecipeScriptContext;
import dev.latvian.mods.kubejs.recipe.component.ComponentValueMap;
import dev.latvian.mods.kubejs.recipe.component.FluidStackComponent;
import dev.latvian.mods.kubejs.recipe.schema.RecipeConstructor;
import dev.latvian.mods.kubejs.recipe.schema.RecipeSchemaType;
import dev.latvian.mods.rhino.Context;
import dev.latvian.mods.rhino.Wrapper;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.ty.createcraftedbeginning.recipe.AirflowPrecipitationRecipe;
import net.ty.createcraftedbeginning.recipe.gas.GasRecipeRequirement;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class PrecipitationKubeRecipe extends MachineKubeRecipe {
    private boolean requiresSelection;
    private boolean gasSelected;
    private boolean emptySelected;
    private boolean productSelected;
    private boolean conflictingSelection;

    static RecipeConstructor batchConstructor() {
        return new RecipeConstructor() {
            @Override
            public void setValues(RecipeScriptContext context, RecipeSchemaType schemaType, ComponentValueMap values) {
                super.setValues(context, schemaType, values);
                ((PrecipitationKubeRecipe) context.recipe()).requiresSelection = true;
            }
        };
    }

    @Override
    protected void validateComplete(ProcessingRecipe<?, ?> processing) {
        super.validateComplete(processing);
        if (!(processing instanceof AirflowPrecipitationRecipe recipe)) {
            throw new IllegalArgumentException("Airflow precipitation requires an airflow precipitation recipe; got '" + type.idString + "'.");
        }

        if (!requiresSelection || gasSelected && !conflictingSelection && emptySelected != recipe.hasPrecipitate()) {
            return;
        }

        throw new IllegalArgumentException("Airflow precipitation requires gasInput and either item/fluid outputs or an exclusive noOutput selection.");
    }

    @SuppressWarnings("unused")
    public PrecipitationKubeRecipe gasInput(String id, long amount) {
        GasRecipeRequirement gas = GasRecipeValue.of(id, amount).asIngredient();
        setValue(CCBRecipeSchemas.GAS_INPUTS, List.of(gas));
        requiresSelection = true;
        gasSelected = true;
        return this;
    }

    @SuppressWarnings("unused")
    public PrecipitationKubeRecipe itemOutput(Context context, Object product) {
        ProcessingOutput output = CCBRecipeComponents.ITEM_OUTPUT.instance().wrap(new Impl(context, this), Wrapper.unwrapped(product));
        appendOutput(Either.right(output));
        return this;
    }

    @SuppressWarnings("unused")
    public PrecipitationKubeRecipe fluidOutput(Context context, Object product) {
        product = Wrapper.unwrapped(product);
        FluidStack output;
        if (product instanceof CharSequence sequence) {
            Fluid fluid = BuiltInRegistries.FLUID.getOptional(ResourceLocation.parse(sequence.toString())).orElseThrow(() -> new IllegalArgumentException("Fluid output ID must be registered; got '" + sequence + "'."));
            output = new FluidStack(fluid, 1);
        }
        else {
            output = FluidStackComponent.FLUID_STACK.instance().wrap(new Impl(context, this), product);
        }

        appendOutput(Either.left(output.copy()));
        return this;
    }

    @SuppressWarnings("unused")
    public PrecipitationKubeRecipe noOutput() {
        List<Either<FluidStack, ProcessingOutput>> outputs = getValue(CCBRecipeSchemas.OPTIONAL_OUTPUTS);
        if (emptySelected || productSelected || (outputs != null && !outputs.isEmpty())) {
            conflictingSelection = true;
            throw new IllegalArgumentException("noOutput cannot be combined with another output selection.");
        }

        requiresSelection = true;
        emptySelected = true;
        setValue(CCBRecipeSchemas.OPTIONAL_OUTPUTS, List.of());
        return this;
    }

    private void appendOutput(Either<FluidStack, ProcessingOutput> output) {
        if (emptySelected) {
            conflictingSelection = true;
            throw new IllegalArgumentException("Cannot add products after noOutput.");
        }

        requiresSelection = true;
        productSelected = true;
        List<Either<FluidStack, ProcessingOutput>> current = getValue(CCBRecipeSchemas.OPTIONAL_OUTPUTS);
        List<Either<FluidStack, ProcessingOutput>> outputs = new ArrayList<>();
        if (current != null) {
            outputs.addAll(current);
        }
        outputs.add(output);
        setValue(CCBRecipeSchemas.OPTIONAL_OUTPUTS, outputs);
    }
}
