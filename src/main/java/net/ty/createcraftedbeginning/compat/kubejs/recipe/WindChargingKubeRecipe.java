package net.ty.createcraftedbeginning.compat.kubejs.recipe;

import com.google.gson.JsonObject;
import com.mojang.datafixers.util.Either;
import com.simibubi.create.content.processing.recipe.ProcessingOutput;
import dev.latvian.mods.kubejs.recipe.KubeRecipe;
import dev.latvian.mods.kubejs.recipe.RecipeKey;
import dev.latvian.mods.kubejs.recipe.RecipeScriptContext;
import dev.latvian.mods.kubejs.recipe.RecipeScriptContext.Impl;
import dev.latvian.mods.kubejs.recipe.RecipeTypeFunction;
import dev.latvian.mods.kubejs.recipe.component.ComponentValueMap;
import dev.latvian.mods.kubejs.recipe.component.NumberComponent;
import dev.latvian.mods.kubejs.recipe.component.StringComponent;
import dev.latvian.mods.kubejs.recipe.schema.KubeRecipeFactory;
import dev.latvian.mods.kubejs.recipe.schema.RecipeConstructor;
import dev.latvian.mods.kubejs.recipe.schema.RecipeSchema;
import dev.latvian.mods.kubejs.recipe.schema.RecipeSchemaType;
import dev.latvian.mods.kubejs.script.SourceLine;
import dev.latvian.mods.kubejs.util.IntBounds;
import dev.latvian.mods.kubejs.util.JsonUtils;
import dev.latvian.mods.rhino.Context;
import dev.latvian.mods.rhino.Wrapper;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.compat.kubejs.KubeJSIntegers;
import net.ty.createcraftedbeginning.recipe.WindChargingRecipe.WindChargingAction;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;
import java.util.Map;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class WindChargingKubeRecipe extends MachineKubeRecipe {
    private static final long MAX_SUBTRACTED_WIND = 2147483648L;
    private static final RecipeKey<Either<Ingredient, SizedFluidIngredient>> INPUT = CCBRecipeSchemas.ITEM_OR_FLUID_INPUT.inputKey("input");
    private static final RecipeKey<List<Either<Ingredient, SizedFluidIngredient>>> INGREDIENTS = CCBRecipeSchemas.ITEM_OR_FLUID_INPUT.asList().withBounds(IntBounds.of(1, 1)).inputKey("ingredients");
    private static final RecipeKey<List<ProcessingOutput>> RETURN_ITEMS = CCBRecipeComponents.ITEM_OUTPUT.instance().asList().withBounds(IntBounds.OPTIONAL).outputKey("results").optional(List.of()).alwaysWrite();
    private static final RecipeKey<Integer> DURATION = NumberComponent.intRange(Integer.MIN_VALUE, Integer.MAX_VALUE).otherKey("processing_time").optional(0).noFunctions();
    private static final RecipeKey<String> ACTION = StringComponent.STRING.instance().otherKey("action").optional(WindChargingAction.CHARGE.getSerializedName()).alwaysWrite().noFunctions();
    private static final RecipeKey<Integer> PRIORITY = NumberComponent.intRange(Integer.MIN_VALUE, Integer.MAX_VALUE).otherKey("priority").optional(0).noFunctions();

    private boolean shorthand;
    private boolean effectSelected;

    static RecipeSchema schema() {
        return new RecipeSchema(RETURN_ITEMS, INGREDIENTS, DURATION, ACTION, PRIORITY).factory(new KubeRecipeFactory(CCBAPI.asResource("wind_charging"), WindChargingKubeRecipe.class, WindChargingKubeRecipe::new)).constructor(new RecipeConstructor(INPUT) {
            @SuppressWarnings("DataFlowIssue")
            @Override
            public KubeRecipe create(Context cx, SourceLine sourceLine, RecipeTypeFunction type, RecipeSchemaType schemaType, ComponentValueMap values) {
                Object input = values.get(INPUT);
                if (input instanceof Map<?, ?> || input instanceof JsonObject) {
                    JsonObject json = JsonUtils.objectOf(cx, input);
                    if (json.has(INGREDIENTS.name)) {
                        return schemaType.schema.deserialize(sourceLine, type, null, json);
                    }
                }

                return super.create(cx, sourceLine, type, schemaType, values);
            }

            @Override
            public void setValues(RecipeScriptContext context, RecipeSchemaType schemaType, ComponentValueMap values) {
                Either<Ingredient, SizedFluidIngredient> input = values.getValue(context, INPUT);
                WindChargingKubeRecipe recipe = (WindChargingKubeRecipe) context.recipe();
                recipe.setValue(INGREDIENTS, List.of(input));
                recipe.shorthand = true;
            }
        });
    }

    @Override
    public KubeRecipe set(Context cx, String key, @Nullable Object value) {
        if (PRIORITY.name.equals(key)) {
            return priority(value);
        }

        if (DURATION.name.equals(key)) {
            setValue(DURATION, (int) requireInteger(value, "Wind charging processing time in ticks", Integer.MIN_VALUE, Integer.MAX_VALUE));
            return this;
        }

        return super.set(cx, key, value);
    }

    @Override
    protected void validateScriptSettings() {
        if (shorthand && !effectSelected && !WindChargingAction.RETURN_ONLY.getSerializedName().equals(getValue(ACTION))) {
            throw new IllegalArgumentException("Wind charging recipe requires addWind, subtractWind, clearIll, cycleCreative or returnItem.");
        }
    }

    public WindChargingKubeRecipe addWind(@Nullable Object ticks) {
        int duration = (int) requireInteger(ticks, "Wind charging added wind in ticks", 1, Integer.MAX_VALUE);
        return selectEffect(WindChargingAction.CHARGE, duration);
    }

    public WindChargingKubeRecipe subtractWind(@Nullable Object ticks) {
        int duration = (int) -requireInteger(ticks, "Wind charging subtracted wind in ticks", 1, MAX_SUBTRACTED_WIND);
        return selectEffect(WindChargingAction.CHARGE, duration);
    }

    public WindChargingKubeRecipe clearIll() {
        return selectEffect(WindChargingAction.CLEAR_ILL, 0);
    }

    public WindChargingKubeRecipe cycleCreative() {
        return selectEffect(WindChargingAction.CYCLE_CREATIVE, 0);
    }

    public WindChargingKubeRecipe returnItem(Context cx, @Nullable Object from) {
        Object value = Wrapper.unwrapped(from);
        try {
            ProcessingOutput output = CCBRecipeComponents.ITEM_OUTPUT.instance().wrap(new Impl(cx, this), value);
            ItemStack stack = output.getStack();
            float chance = output.getChance();
            if (stack.isEmpty() || chance != 1) {
                throw new IllegalArgumentException("Wind charging return item must be non-empty with chance 1; got stack=" + stack + ", chance=" + chance + '.');
            }

            setValue(RETURN_ITEMS, List.of(new ProcessingOutput(stack.copy(), 1)));
            if (shorthand && !effectSelected) {
                setValue(ACTION, WindChargingAction.RETURN_ONLY.getSerializedName());
            }

            return this;
        }
        catch (RuntimeException exception) {
            if (newRecipe) {
                remove();
            }

            throw exception;
        }
    }

    public WindChargingKubeRecipe priority(@Nullable Object from) {
        setValue(PRIORITY, (int) requireInteger(from, "Wind charging priority", Integer.MIN_VALUE, Integer.MAX_VALUE));
        return this;
    }

    private WindChargingKubeRecipe selectEffect(WindChargingAction action, int duration) {
        if (shorthand && effectSelected) {
            throw invalidRecipe("Wind charging recipe must select only one effect; got action '" + action.getSerializedName() + "' after an effect was already selected.");
        }

        setValue(ACTION, action.getSerializedName());
        setValue(DURATION, duration);
        effectSelected = true;
        return this;
    }

    private long requireInteger(@Nullable Object from, String parameter, long min, long max) {
        try {
            return KubeJSIntegers.requireInRange(from, parameter, min, max);
        }
        catch (IllegalArgumentException exception) {
            if (newRecipe) {
                remove();
            }

            throw exception;
        }
    }

    private IllegalArgumentException invalidRecipe(String message) {
        if (newRecipe) {
            remove();
        }

        return new IllegalArgumentException(message);
    }
}
