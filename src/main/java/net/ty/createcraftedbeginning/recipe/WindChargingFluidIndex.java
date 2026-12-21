package net.ty.createcraftedbeginning.recipe;

import com.simibubi.create.AllFluids;
import com.simibubi.create.AllItems;
import com.simibubi.create.AllRecipeTypes;
import com.simibubi.create.content.fluids.transfer.EmptyingRecipe;
import com.simibubi.create.content.fluids.transfer.FillingRecipe;
import com.simibubi.create.content.processing.recipe.ProcessingOutput;
import com.simibubi.create.content.processing.recipe.StandardProcessingRecipe;
import com.simibubi.create.content.processing.recipe.StandardProcessingRecipe.Builder;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.DataComponentFluidIngredient;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.recipe.WindChargingRecipe.WindChargingAction;
import net.ty.createcraftedbeginning.recipe.WindChargingRecipeLookup.WindChargingData;
import net.ty.createcraftedbeginning.registry.CCBTags.CCBFluidTags;
import net.ty.createcraftedbeginning.registry.CCBTags.CCBItemTags;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class WindChargingFluidIndex {
    private static final int CHOCOLATE_PER_BAR_MB = 250;

    private final List<RecipeHolder<WindChargingRecipe>> explicit;
    private final Map<FluidKey, Effect> automatic = new LinkedHashMap<>();

    WindChargingFluidIndex(Level level) {
        RecipeManager manager = level.getRecipeManager();
        explicit = manager.<SingleRecipeInput, WindChargingRecipe>getAllRecipesFor(CCBRecipeTypes.WIND_CHARGING.getType()).stream().filter(holder -> holder.value().isFluidRecipe()).toList();

        List<Transfer> emptying = new ArrayList<>();
        for (RecipeHolder<EmptyingRecipe> holder : manager.<SingleRecipeInput, EmptyingRecipe>getAllRecipesFor(AllRecipeTypes.EMPTYING.getType())) {
            EmptyingRecipe recipe = holder.value();
            if (!hasSingleItemPair(recipe) || !recipe.getFluidIngredients().isEmpty() || recipe.getFluidResults().size() != 1) {
                continue;
            }

            FluidStack fluid = recipe.getFluidResults().getFirst();
            ItemStack container = recipe.getRollableResults().getFirst().getStack();
            Ingredient input = recipe.getIngredients().getFirst();
            for (ItemStack food : input.getItems()) {
                if (!input.test(food)) {
                    continue;
                }

                Transfer transfer = new Transfer(container, food, fluid);
                emptying.add(transfer);
                consider(level, transfer, List.of());
            }
        }

        for (RecipeHolder<FillingRecipe> holder : manager.<SingleRecipeInput, FillingRecipe>getAllRecipesFor(AllRecipeTypes.FILLING.getType())) {
            FillingRecipe recipe = holder.value();
            if (!hasSingleItemPair(recipe) || recipe.getFluidIngredients().size() != 1 || !recipe.getFluidResults().isEmpty()) {
                continue;
            }

            ItemStack food = recipe.getRollableResults().getFirst().getStack();
            Ingredient input = recipe.getIngredients().getFirst();
            SizedFluidIngredient ingredient = recipe.getFluidIngredients().getFirst();
            for (FluidStack fluid : ingredient.getFluids()) {
                if (!ingredient.test(fluid)) {
                    continue;
                }

                for (ItemStack container : input.getItems()) {
                    if (!input.test(container)) {
                        continue;
                    }

                    consider(level, new Transfer(container, food, fluid), emptying);
                }
            }
        }

        addCandidate(new FluidStack(AllFluids.CHOCOLATE.get().getSource(), CHOCOLATE_PER_BAR_MB), WindChargingRecipeLookup.resolveWindChargingData(level, AllItems.BAR_OF_CHOCOLATE.asStack()));
    }

    private static boolean hasSingleItemPair(StandardProcessingRecipe<SingleRecipeInput> recipe) {
        if (recipe.getIngredients().size() != 1 || recipe.getRollableResults().size() != 1) {
            return false;
        }

        ProcessingOutput result = recipe.getRollableResults().getFirst();
        return result.getChance() == 1 && result.getStack().getCount() == 1;
    }

    public Effect resolve(FluidStack stack) {
        RecipeHolder<WindChargingRecipe> match = null;
        for (RecipeHolder<WindChargingRecipe> holder : explicit) {
            if (!holder.value().getFluidIngredients().getFirst().ingredient().test(stack)) {
                continue;
            }

            match = WindChargingRecipeLookup.preferred(match, holder);
        }

        if (match == null) {
            return automatic.getOrDefault(new FluidKey(stack), Effect.NONE);
        }

        WindChargingRecipe recipe = match.value();
        return new Effect(recipe.getAction(), recipe.getProcessingDuration(), recipe.getFluidIngredients().getFirst().amount());
    }

    public List<RecipeHolder<WindChargingRecipe>> getDisplayRecipes() {
        Map<FluidKey, FluidStack> variants = new LinkedHashMap<>();
        for (RecipeHolder<WindChargingRecipe> holder : explicit) {
            for (FluidStack stack : holder.value().getFluidIngredients().getFirst().getFluids()) {
                variants.put(new FluidKey(stack), stack);
            }
        }

        for (FluidKey key : automatic.keySet()) {
            variants.putIfAbsent(key, new FluidStack(key.fluid(), 1, key.components()));
        }

        List<RecipeHolder<WindChargingRecipe>> recipes = new ArrayList<>();
        for (FluidStack stack : variants.values()) {
            Effect effect = resolve(stack);
            if (effect.amount() <= 0) {
                continue;
            }

            Fluid fluid = stack.getFluid();
            if (fluid instanceof FlowingFluid flowing && flowing.getSource() != fluid) {
                FluidStack source = new FluidStack(BuiltInRegistries.FLUID.wrapAsHolder(flowing.getSource()), 1, stack.getComponentsPatch());
                if (effect.equals(resolve(source))) {
                    continue;
                }
            }

            ResourceLocation fluidId = BuiltInRegistries.FLUID.getKey(fluid);
            ResourceLocation id = CCBAPI.asResource("jei/wind_charging/fluid/" + fluidId.getNamespace() + '/' + fluidId.getPath() + '/' + recipes.size());
            SizedFluidIngredient input = new SizedFluidIngredient(DataComponentFluidIngredient.of(true, stack), effect.amount());
            WindChargingRecipe recipe = new Builder<>(params -> new WindChargingRecipe(params, effect.action(), 0), id).withFluidIngredients(input).duration(effect.time()).build();
            recipes.add(new RecipeHolder<>(id, recipe));
        }
        return recipes;
    }

    private void consider(Level level, Transfer transfer, List<Transfer> emptying) {
        ItemStack container = transfer.container();
        if (container.isEmpty() || container.getItem().getFoodProperties(container, null) != null || WindChargingRecipeLookup.resolveWindChargingData(level, container).amount() > 0) {
            return;
        }

        WindChargingData data = WindChargingRecipeLookup.resolveWindChargingData(level, transfer.food());
        if (!container.is(CCBItemTags.WIND_CHARGING_CONTAINERS.tag) && !ItemStack.matches(container, data.recipeResult()) && emptying.stream().noneMatch(transfer::matches)) {
            return;
        }

        addCandidate(transfer.fluid(), data);
    }

    private void addCandidate(FluidStack fluid, WindChargingData data) {
        if (fluid.isEmpty() || fluid.is(CCBFluidTags.WIND_CHARGING_FLUID_EXCLUDED.tag) || data.amount() <= 0 || data.action() == WindChargingAction.CYCLE_CREATIVE) {
            return;
        }

        automatic.merge(new FluidKey(fluid), new Effect(data.action(), data.time(), fluid.getAmount()), Effect::combine);
    }

    private record Transfer(ItemStack container, ItemStack food, FluidStack fluid) {
        private boolean matches(Transfer other) {
            return ItemStack.matches(container, other.container) && ItemStack.matches(food, other.food) && FluidStack.matches(fluid, other.fluid);
        }
    }

    private record FluidKey(Holder<Fluid> fluid, DataComponentPatch components) {
        private FluidKey(FluidStack stack) {
            this(stack.getFluidHolder(), stack.getComponentsPatch());
        }
    }

    public record Effect(WindChargingAction action, int time, int amount) {
        public static final Effect NONE = new Effect(WindChargingAction.CHARGE, 0, 0);
        public static final Effect CONFLICT = new Effect(WindChargingAction.CHARGE, 0, -1);

        private Effect combine(Effect other) {
            if (action != other.action || Integer.signum(time) != Integer.signum(other.time)) {
                return CONFLICT;
            }

            if (action == WindChargingAction.CLEAR_ILL) {
                if (amount >= other.amount) {
                    return this;
                }

                return other;
            }

            long first = Math.abs((long) time) * other.amount;
            long second = Math.abs((long) other.time) * amount;
            if (first < second || first == second && amount <= other.amount) {
                return this;
            }

            return other;
        }
    }
}
