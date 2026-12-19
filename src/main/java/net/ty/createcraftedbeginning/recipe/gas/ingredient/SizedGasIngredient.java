package net.ty.createcraftedbeginning.recipe.gas.ingredient;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.tags.TagKey;
import net.ty.createcraftedbeginning.api.gas.Gas;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Objects;
import java.util.stream.Stream;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class SizedGasIngredient {
    private final GasIngredient ingredient;
    private final long amount;
    @Nullable
    private GasStack[] cachedStacks;

    public SizedGasIngredient(GasIngredient ingredient, long amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("Gas ingredient amount must be positive; got " + amount + " GU.");
        }

        this.ingredient = ingredient;
        this.amount = amount;
    }

    @Contract("_, _ -> new")
    public static SizedGasIngredient of(Gas gasType, long amount) {
        return new SizedGasIngredient(GasIngredient.of(gasType), amount);
    }

    @Contract("_ -> new")
    public static SizedGasIngredient of(GasStack stack) {
        return new SizedGasIngredient(GasIngredient.single(stack), stack.getAmount());
    }

    @Contract("_, _ -> new")
    public static SizedGasIngredient of(TagKey<Gas> tag, long amount) {
        return new SizedGasIngredient(GasIngredient.tag(tag), amount);
    }

    @Override
    public int hashCode() {
        return Objects.hash(ingredient, amount);
    }

    @Override
    public boolean equals(Object object) {
        return this == object || object instanceof SizedGasIngredient other && other.amount() == amount && ingredient.equals(other.ingredient());
    }

    @Override
    public String toString() {
        return amount + "x " + ingredient;
    }

    public GasIngredient ingredient() {
        return ingredient;
    }

    public long amount() {
        return amount;
    }

    public boolean test(GasStack stack) {
        return ingredient.test(stack) && stack.getAmount() >= amount;
    }

    public GasStack[] getGases() {
        if (cachedStacks != null) {
            return cachedStacks;
        }

        cachedStacks = Stream.of(ingredient.getStacks()).map(stack -> stack.copyWithAmount(amount)).toArray(GasStack[]::new);
        return cachedStacks;
    }

    public GasStack getFirstGas() {
        return getGases()[0];
    }
}
