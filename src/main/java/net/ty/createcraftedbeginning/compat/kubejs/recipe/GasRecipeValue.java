package net.ty.createcraftedbeginning.compat.kubejs.recipe;

import dev.latvian.mods.rhino.util.HideFromJS;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.ty.createcraftedbeginning.api.gas.Gas;
import net.ty.createcraftedbeginning.api.gas.GasRegistries;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.compat.kubejs.KubeJSIntegers;
import net.ty.createcraftedbeginning.recipe.gas.GasRecipeRequirement;
import net.ty.createcraftedbeginning.recipe.pressure.PressureRequirement;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Optional;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public record GasRecipeValue(String id, long amount, PressureRequirement pressure) {
    @HideFromJS
    public GasRecipeValue {
        ResourceLocation.parse(id.startsWith("#") ? id.substring(1) : id);
        if (amount <= 0) {
            throw new IllegalArgumentException("Gas amount must be positive; got " + amount + " GU for gas '" + id + "'.");
        }
    }

    public GasRecipeValue(String id, @Nullable Object amount, PressureRequirement pressure) {
        this(id, KubeJSIntegers.requireInRange(amount, "Gas amount in GU", 1, Long.MAX_VALUE), pressure);
    }

    public static GasRecipeValue of(String id, @Nullable Object amount) {
        return new GasRecipeValue(id, amount, PressureRequirement.NONE);
    }

    public GasRecipeValue minimumPressure(@Nullable Object pressurePa) {
        long minimum = KubeJSIntegers.requireInRange(pressurePa, "Minimum pressure in Pa", 0, Long.MAX_VALUE);
        return new GasRecipeValue(id, amount, new PressureRequirement(Optional.of(minimum), pressure.maximumPressurePa()));
    }

    public GasRecipeValue maximumPressure(@Nullable Object pressurePa) {
        long maximum = KubeJSIntegers.requireInRange(pressurePa, "Maximum pressure in Pa", 0, Long.MAX_VALUE);
        return new GasRecipeValue(id, amount, new PressureRequirement(pressure.minimumPressurePa(), Optional.of(maximum)));
    }

    public GasRecipeRequirement asIngredient() {
        if (id.startsWith("#")) {
            return GasRecipeRequirement.of(TagKey.create(GasRegistries.GAS_REGISTRY_KEY, ResourceLocation.parse(id.substring(1))), amount, pressure);
        }

        return GasRecipeRequirement.of(createStack(), pressure);
    }

    public GasStack asStack() {
        if (id.startsWith("#") || !pressure.equals(PressureRequirement.NONE)) {
            throw new IllegalArgumentException("Gas output must use a concrete gas ID without pressure conditions; got ID '" + id + "' and " + pressure + '.');
        }

        return createStack();
    }

    private GasStack createStack() {
        Gas gas = GasRegistries.GAS_REGISTRY.getOptional(ResourceLocation.parse(id)).orElseThrow(() -> new IllegalArgumentException("Gas ID must be registered; got '" + id + "'."));
        GasStack stack = new GasStack(gas, amount);
        if (stack.isEmpty()) {
            throw new IllegalArgumentException("Gas must not be empty; got '" + id + "'.");
        }

        return stack;
    }
}
