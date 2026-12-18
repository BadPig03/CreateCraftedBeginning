package net.ty.createcraftedbeginning.content.magmacubeburner;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities.FluidHandler;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.config.CCBConfig;
import net.ty.createcraftedbeginning.recipe.CCBRecipeReloads;
import net.ty.createcraftedbeginning.recipe.CCBRecipeReloads.Generation;
import net.ty.createcraftedbeginning.recipe.MagmaFuelRecipe;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class MagmaCubeBurnerTank extends FluidTank {
    private static final int REFILL_THRESHOLD = 500;
    private static final TagKey<Block> SOURCES = TagKey.create(Registries.BLOCK, CCBAPI.asResource("magma_burner_sources"));
    private final MagmaCubeBurnerBlockEntity burner;
    private @Nullable BlockCapabilityCache<IFluidHandler, Direction> source;
    private @Nullable Generation generation;
    private @Nullable MagmaFuelRecipe recipe;
    private FluidStack cached = FluidStack.EMPTY;

    MagmaCubeBurnerTank(MagmaCubeBurnerBlockEntity burner) {
        super(CCBConfig.server().machines.magmaCubeBurner.fluidCapacity.get() * FluidType.BUCKET_VOLUME);
        this.burner = burner;
    }

    @Override
    public boolean isFluidValid(FluidStack stack) {
        Level level = burner.getLevel();
        return level != null && !stack.isEmpty() && (MagmaCubeBurnerFuel.isCold(stack) || lookup(level, stack) != null);
    }

    @Override
    public int fill(FluidStack resource, FluidAction action) {
        if (getFluidAmount() >= getCapacity()) {
            return 0;
        }

        return super.fill(resource, action);
    }

    @Override
    protected void onContentsChanged() {
        burner.onTankChanged();
    }

    void clearSource() {
        source = null;
    }

    void refill(ServerLevel level, MagmaCubeBurnerTimes times) {
        BlockPos below = burner.getBlockPos().below();
        if (!level.isLoaded(below) || !level.getBlockState(below).is(SOURCES)) {
            return;
        }

        if (source == null) {
            source = BlockCapabilityCache.create(FluidHandler.BLOCK, level, below, Direction.UP, () -> !burner.isRemoved(), () -> {});
        }
        IFluidHandler handler = source.getCapability();
        if (handler == null) {
            return;
        }

        FluidStack stored = getFluid();
        int tankCount = handler.getTanks();
        for (int index = 0; index < tankCount; index++) {
            FluidStack offered = handler.getFluidInTank(index);
            if (offered.isEmpty() || !stored.isEmpty() && !FluidStack.isSameFluidSameComponents(stored, offered)) {
                continue;
            }

            MagmaFuelRecipe fuel = lookup(level, offered);
            if (fuel == null) {
                continue;
            }

            boolean special = fuel.isSuperheated();
            int remaining = times.remaining(special);
            if (remaining > REFILL_THRESHOLD) {
                continue;
            }

            int limit = MagmaCubeBurnerTimes.limit(special);
            if (limit - remaining < Math.min(limit, fuel.getProcessingDuration())) {
                continue;
            }

            int missing = fuel.getFuel().amount() - stored.getAmount();
            if (missing <= 0 || missing > getSpace()) {
                return;
            }

            FluidStack request = offered.copyWithAmount(missing);
            if (!FluidStack.matches(request, handler.drain(request.copy(), FluidAction.SIMULATE))) {
                continue;
            }

            FluidStack taken = handler.drain(request.copy(), FluidAction.EXECUTE);
            int accepted = FluidStack.isSameFluidSameComponents(request, taken) ? fill(taken, FluidAction.EXECUTE) : 0;
            int excess = taken.getAmount() - accepted;
            if (excess > 0) {
                handler.fill(taken.copyWithAmount(excess), FluidAction.EXECUTE);
            }
            return;
        }
    }

    boolean convert(Level level, MagmaCubeBurnerTimes times) {
        if (isEmpty()) {
            return false;
        }

        MagmaFuelRecipe fuel = lookup(level, getFluid());
        if (fuel == null) {
            return false;
        }

        int batch = fuel.getFuel().amount();
        boolean special = fuel.isSuperheated();
        int limit = MagmaCubeBurnerTimes.limit(special);
        int ticks = Math.min(limit, fuel.getProcessingDuration());
        int space = Math.max(0, limit - times.remaining(special));
        int count = Math.min(getFluidAmount() / batch, space / ticks);
        if (count == 0) {
            return false;
        }

        FluidStack before = getFluid().copy();
        FluidStack cost = before.copyWithAmount(count * batch);
        if (!FluidStack.matches(cost, drain(cost.copy(), FluidAction.SIMULATE))) {
            return false;
        }

        if (!FluidStack.matches(cost, drain(cost.copy(), FluidAction.EXECUTE))) {
            setFluid(before);
            return false;
        }

        times.add(special, ticks * count);
        return true;
    }

    private @Nullable MagmaFuelRecipe lookup(Level level, FluidStack stack) {
        Generation current = CCBRecipeReloads.getGeneration(level.getRecipeManager());
        if (generation != current || !FluidStack.isSameFluidSameComponents(cached, stack)) {
            generation = current;
            cached = stack.copyWithAmount(1);
            recipe = MagmaCubeBurnerFuel.find(level, stack);
        }

        return recipe;
    }
}
