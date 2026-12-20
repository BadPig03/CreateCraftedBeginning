package net.ty.createcraftedbeginning.content.airtights.airtightbasin;

import com.simibubi.create.content.processing.basin.BasinInventory;
import com.simibubi.create.foundation.blockEntity.behaviour.fluid.SmartFluidTankBehaviour.InternalFluidHandler;
import com.simibubi.create.foundation.blockEntity.behaviour.fluid.SmartFluidTankBehaviour;
import com.simibubi.create.foundation.fluid.CombinedTankWrapper;
import com.simibubi.create.foundation.item.SmartInventory;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.ty.createcraftedbeginning.foundation.transaction.ResourceTransaction;
import net.ty.createcraftedbeginning.recipe.transaction.BasinItemOutputCapacity;
import net.ty.createcraftedbeginning.recipe.transaction.MachineResourceSnapshots;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class AirtightBasinPrecipitation {
    private AirtightBasinPrecipitation() {
    }

    static <T> void queue(ResourceTransaction transaction, List<T> buffer, List<T> outputs) {
        if (outputs.isEmpty()) {
            return;
        }

        transaction.add(ResourceTransaction.participant(buffer::isEmpty, buffer::size, () -> buffer.addAll(outputs), size -> buffer.subList(size, buffer.size()).clear()));
    }

    static void addOutputs(ResourceTransaction transaction, SmartInventory outputInventory, SmartFluidTankBehaviour outputTank, List<ItemStack> items, List<FluidStack> fluids) {
        if (!items.isEmpty()) {
            transaction.add(ResourceTransaction.participant(() -> BasinItemOutputCapacity.canFit(outputInventory, items), () -> MachineResourceSnapshots.copyItems(outputInventory), () -> depositItems(outputInventory, items), snapshot -> MachineResourceSnapshots.restoreItems(outputInventory, snapshot)));
        }
        if (fluids.isEmpty()) {
            return;
        }

        InternalFluidHandler tank = (InternalFluidHandler) outputTank.getCapability();
        transaction.add(ResourceTransaction.participant(() -> canDepositFluids(tank, fluids), () -> MachineResourceSnapshots.snapshotFluidTanks(outputTank.getWorld().registryAccess(), outputTank), () -> depositFluids(tank, fluids, FluidAction.EXECUTE), snapshot -> MachineResourceSnapshots.restoreFluidTanks(outputTank.getWorld().registryAccess(), snapshot, outputTank)));
    }

    private static boolean canDepositFluids(InternalFluidHandler tank, List<FluidStack> fluids) {
        if (fluids.size() == 1) {
            return depositFluids(tank, fluids, FluidAction.SIMULATE);
        }

        FluidTank[] segments = new FluidTank[tank.getTanks()];
        for (int i = 0; i < segments.length; i++) {
            segments[i] = new FluidTank(tank.getTankCapacity(i));
            segments[i].setFluid(tank.getFluidInTank(i).copy());
        }
        IFluidHandler simulated = new CombinedTankWrapper(segments).enforceVariety();
        for (FluidStack fluid : fluids) {
            if (simulated.fill(fluid, FluidAction.EXECUTE) != fluid.getAmount()) {
                return false;
            }
        }
        return true;
    }

    private static boolean depositFluids(InternalFluidHandler tank, List<FluidStack> fluids, FluidAction action) {
        for (FluidStack fluid : fluids) {
            if (tank.forceFill(fluid, action) != fluid.getAmount()) {
                return false;
            }
        }
        return true;
    }

    private static boolean depositItems(SmartInventory outputInventory, List<ItemStack> items) {
        for (ItemStack item : items) {
            if (item.isEmpty()) {
                continue;
            }
            if (outputInventory instanceof BasinInventory basin && basin.packagerMode) {
                if (!ItemHandlerHelper.insertItemStacked(outputInventory, item.copy(), false).isEmpty()) {
                    return false;
                }

                continue;
            }

            int slot = BasinItemOutputCapacity.findNormalOutputSlot(outputInventory, item);
            if (slot < 0 || !outputInventory.isItemValid(slot, item)) {
                return false;
            }

            int stored = outputInventory.getStackInSlot(slot).getCount();
            int accepted = Math.min(item.getCount(), outputInventory.getStackLimit(slot, item) - stored);
            if (accepted <= 0) {
                return false;
            }

            outputInventory.setStackInSlot(slot, item.copyWithCount(stored + accepted));
            if (accepted < item.getCount()) {
                return false;
            }
        }
        return true;
    }
}
