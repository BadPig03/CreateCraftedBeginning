package net.ty.createcraftedbeginning.compat.kubejs.recipe;

import dev.latvian.mods.kubejs.recipe.KubeRecipe;
import dev.latvian.mods.kubejs.recipe.RecipeKey;
import dev.latvian.mods.kubejs.recipe.component.NumberComponent;
import dev.latvian.mods.kubejs.recipe.schema.KubeRecipeFactory;
import dev.latvian.mods.kubejs.recipe.schema.RecipeSchema;
import dev.latvian.mods.rhino.Context;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.compat.kubejs.KubeJSIntegers;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class ChilledMixingKubeRecipe extends MachineKubeRecipe {
    private static final RecipeKey<Integer> DURATION = NumberComponent.intRange(0, Integer.MAX_VALUE).otherKey("processing_time").optional(0).noFunctions();

    static RecipeSchema schema() {
        return new RecipeSchema(CCBRecipeSchemas.CHILLED_BASIN_OUTPUTS, CCBRecipeSchemas.CHILLED_BASIN_INPUTS, DURATION).factory(new KubeRecipeFactory(CCBAPI.asResource("chilled_mixing"), ChilledMixingKubeRecipe.class, ChilledMixingKubeRecipe::new)).constructor(CCBRecipeSchemas.chilledBasinConstructor());
    }

    @Override
    public KubeRecipe set(Context cx, String key, @Nullable Object value) {
        if (DURATION.name.equals(key)) {
            return processingTime(value);
        }

        return super.set(cx, key, value);
    }

    public ChilledMixingKubeRecipe processingTime() {
        return processingTime(null);
    }

    public ChilledMixingKubeRecipe processingTime(@Nullable Object from) {
        int ticks;
        try {
            ticks = (int) KubeJSIntegers.requireInRange(from, "Chilled mixing processing time in ticks", 1, Integer.MAX_VALUE);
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
