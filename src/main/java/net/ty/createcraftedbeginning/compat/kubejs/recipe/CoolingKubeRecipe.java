package net.ty.createcraftedbeginning.compat.kubejs.recipe;

import com.mojang.datafixers.util.Either;
import dev.latvian.mods.kubejs.recipe.KubeRecipe;
import dev.latvian.mods.kubejs.recipe.RecipeKey;
import dev.latvian.mods.kubejs.recipe.RecipeScriptContext;
import dev.latvian.mods.kubejs.recipe.RecipeScriptContext.Impl;
import dev.latvian.mods.kubejs.recipe.component.ComponentValueMap;
import dev.latvian.mods.kubejs.recipe.component.NumberComponent;
import dev.latvian.mods.kubejs.recipe.schema.KubeRecipeFactory;
import dev.latvian.mods.kubejs.recipe.schema.RecipeConstructor;
import dev.latvian.mods.kubejs.recipe.schema.RecipeSchema;
import dev.latvian.mods.kubejs.recipe.schema.RecipeSchemaType;
import dev.latvian.mods.kubejs.util.IntBounds;
import dev.latvian.mods.rhino.Context;
import dev.latvian.mods.rhino.Wrapper;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.compat.kubejs.KubeJSIntegers;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class CoolingKubeRecipe extends MachineKubeRecipe {
    private static final RecipeKey<List<Either<Ingredient, SizedFluidIngredient>>> INPUTS = CCBRecipeSchemas.ITEM_OR_FLUID_INPUT.asList().withBounds(IntBounds.of(1, 1)).inputKey("ingredients").noFunctions();
    private static final RecipeKey<Integer> DURATION = NumberComponent.intRange(1, Integer.MAX_VALUE).otherKey("processing_time").noFunctions();

    static RecipeSchema schema() {
        return new RecipeSchema(INPUTS, DURATION, CCBRecipeSchemas.EMPTY_OUTPUTS).factory(new KubeRecipeFactory(CCBAPI.asResource("cooling"), CoolingKubeRecipe.class, CoolingKubeRecipe::new)).constructor(new RecipeConstructor(INPUTS, DURATION) {
            @Override
            public void setValues(RecipeScriptContext context, RecipeSchemaType schemaType, ComponentValueMap values) {
                Object input = values.get(INPUTS);
                if (input instanceof Iterable<?> || (input != null && input.getClass().isArray())) {
                    throw new IllegalArgumentException("Cooling recipe input must be one item or fluid ingredient; got an array or collection.");
                }

                KubeRecipe recipe = context.recipe();
                recipe.setValue(INPUTS, values.getValue(context, INPUTS));
                recipe.setValue(DURATION, requireCoolingTicks(values.get(DURATION)));
            }
        });
    }

    private static int requireCoolingTicks(@Nullable Object value) {
        return (int) KubeJSIntegers.requireInRange(value, "Cooling time in ticks", 1, Integer.MAX_VALUE);
    }

    @Override
    public KubeRecipe set(Context cx, String key, @Nullable Object from) {
        if (!INPUTS.name.equals(key) && !DURATION.name.equals(key)) {
            return super.set(cx, key, from);
        }

        try {
            if (DURATION.name.equals(key)) {
                return setValue(DURATION, requireCoolingTicks(from));
            }

            Object value = Wrapper.unwrapped(from);
            if (value == null) {
                throw new IllegalArgumentException("Cooling recipe requires one item or fluid ingredient; got null.");
            }

            RecipeScriptContext context = new Impl(cx, this);
            List<Either<Ingredient, SizedFluidIngredient>> inputs = INPUTS.component.wrap(context, value);
            INPUTS.component.validate(context, inputs);
            return setValue(INPUTS, inputs);
        }
        catch (RuntimeException exception) {
            if (newRecipe) {
                remove();
            }

            throw exception;
        }
    }
}
