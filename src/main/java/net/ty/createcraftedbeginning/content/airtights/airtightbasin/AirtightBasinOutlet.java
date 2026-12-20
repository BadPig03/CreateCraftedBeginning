package net.ty.createcraftedbeginning.content.airtights.airtightbasin;

import com.simibubi.create.content.processing.basin.BasinBlock;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.fluid.SmartFluidTankBehaviour.InternalFluidHandler;
import com.simibubi.create.foundation.blockEntity.behaviour.inventory.InvManipulationBehaviour;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities.FluidHandler;
import net.neoforged.neoforge.capabilities.Capabilities.ItemHandler;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
record AirtightBasinOutlet(@Nullable IItemHandler inventory, @Nullable FilteringBehaviour filter, @Nullable IFluidHandler tank) {
    static @Nullable AirtightBasinOutlet find(AirtightBasinBlockEntity basin, Direction facing) {
        Level level = basin.getLevel();
        BlockPos pos = basin.getBlockPos();
        BlockPos target = pos.relative(facing).below();
        if (level == null || !level.isLoaded(target) || !BasinBlock.canOutputTo(level, pos, facing)) {
            return null;
        }

        Direction side = facing.getOpposite();
        IItemHandler inventory = level.getCapability(ItemHandler.BLOCK, target, side);
        if (inventory == null) {
            InvManipulationBehaviour inserter = BlockEntityBehaviour.get(level, target, InvManipulationBehaviour.TYPE);
            if (inserter != null) {
                inventory = inserter.getInventory();
            }
        }
        FilteringBehaviour filter = BlockEntityBehaviour.get(level, target, FilteringBehaviour.TYPE);
        if (filter != null && filter.isRecipeFilter()) {
            filter = null;
        }
        return new AirtightBasinOutlet(inventory, filter, level.getCapability(FluidHandler.BLOCK, target, side));
    }

    boolean canAccept(List<ItemStack> items, List<FluidStack> fluids) {
        for (ItemStack item : items) {
            if (acceptedCount(item) != item.getCount()) {
                return false;
            }
        }
        if (tank == null) {
            return true;
        }

        for (FluidStack fluid : fluids) {
            if (acceptedAmount(fluid) != fluid.getAmount()) {
                return false;
            }
        }
        return true;
    }

    void queueStoredItems(IItemHandler source, List<ItemStack> buffer) {
        for (int slot = 0; slot < source.getSlots(); slot++) {
            ItemStack stack = source.getStackInSlot(slot);
            if (stack.isEmpty()) {
                continue;
            }

            int count = acceptedCount(stack);
            if (count <= 0) {
                continue;
            }

            buffer.add(source.extractItem(slot, count, false));
            return;
        }
    }

    void queueStoredFluid(IFluidHandler source, List<FluidStack> buffer) {
        if (tank == null) {
            return;
        }

        for (int slot = 0; slot < source.getTanks(); slot++) {
            FluidStack fluid = source.getFluidInTank(slot);
            if (fluid.isEmpty()) {
                continue;
            }

            int amount = acceptedAmount(fluid);
            if (amount <= 0) {
                continue;
            }

            buffer.add(source.drain(fluid.copyWithAmount(amount), FluidAction.EXECUTE));
            return;
        }
    }

    private int acceptedCount(ItemStack stack) {
        if (inventory == null || filter != null && !filter.test(stack)) {
            return 0;
        }

        return stack.getCount() - ItemHandlerHelper.insertItemStacked(inventory, stack.copy(), true).getCount();
    }

    private int acceptedAmount(FluidStack fluid) {
        if (tank == null) {
            return 0;
        }
        if (tank instanceof InternalFluidHandler internal) {
            return internal.forceFill(fluid.copy(), FluidAction.SIMULATE);
        }

        return tank.fill(fluid.copy(), FluidAction.SIMULATE);
    }
}
