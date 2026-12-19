package net.ty.createcraftedbeginning.content.fluids.testpaper;

import com.simibubi.create.AllRecipeTypes;
import com.simibubi.create.content.fluids.hosePulley.HosePulleyFluidHandler;
import com.simibubi.create.content.fluids.potion.PotionFluidHandler;
import com.simibubi.create.content.fluids.transfer.EmptyingRecipe;
import com.simibubi.create.foundation.fluid.CombinedTankWrapper;
import net.createmod.catnip.data.Iterate;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities.FluidHandler;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;
import net.ty.createcraftedbeginning.registry.CCBDataComponents;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class FluidSamples {
    private FluidSamples() {
    }

    public static FluidStack copySample(ItemStack paper) {
        return paper.getOrDefault(CCBDataComponents.FLUID_SAMPLE, SimpleFluidContent.EMPTY).copy();
    }

    static boolean record(ItemStack paper, FluidStack sample) {
        if (sample.isEmpty()) {
            return false;
        }

        paper.set(CCBDataComponents.FLUID_SAMPLE, SimpleFluidContent.copyOf(sample.copyWithAmount(1)));
        return true;
    }

    static @Nullable IFluidHandler findStorage(Level level, BlockPos pos) {
        IFluidHandler storage = level.getCapability(FluidHandler.BLOCK, pos, null);
        if (storage instanceof HosePulleyFluidHandler pulley) {
            return pulley.getInternalTank();
        }

        if (storage != null) {
            return storage;
        }

        List<IFluidHandler> ports = new ArrayList<>();
        for (Direction side : Iterate.directions) {
            IFluidHandler port = level.getCapability(FluidHandler.BLOCK, pos, side);
            if (port == null || ports.contains(port)) {
                continue;
            }

            ports.add(port);
        }

        if (ports.isEmpty()) {
            return null;
        }

        return new CombinedTankWrapper(ports.toArray(IFluidHandler[]::new));
    }

    static FluidStack read(Level level, ItemStack stack) {
        ItemStack single = stack.copyWithCount(1);
        if (PotionFluidHandler.isPotionItem(single)) {
            return PotionFluidHandler.getFluidFromPotionItem(single);
        }

        Optional<RecipeHolder<EmptyingRecipe>> recipe = AllRecipeTypes.EMPTYING.find(new SingleRecipeInput(single), level);
        if (recipe.isPresent()) {
            List<FluidStack> results = recipe.get().value().getFluidResults();
            if (results.size() != 1) {
                return FluidStack.EMPTY;
            }

            return results.getFirst().copy();
        }

        IFluidHandlerItem handler = single.getCapability(FluidHandler.ITEM);
        if (handler == null) {
            return FluidStack.EMPTY;
        }

        return read(handler).fluid();
    }

    static Sample read(IFluidHandler handler) {
        FluidStack sample = FluidStack.EMPTY;
        for (int tank = 0, count = handler.getTanks(); tank < count; tank++) {
            FluidStack fluid = handler.getFluidInTank(tank);
            if (fluid.isEmpty()) {
                continue;
            }

            if (sample.isEmpty()) {
                sample = fluid.copy();
                continue;
            }

            if (FluidStack.isSameFluidSameComponents(sample, fluid)) {
                continue;
            }

            return new Sample(FluidStack.EMPTY, true);
        }

        return new Sample(sample, false);
    }

    record Sample(FluidStack fluid, boolean mixed) {
    }
}
