package net.ty.createcraftedbeginning.content.airtights.gaspackager.gasunpackager;

import com.simibubi.create.AllDataComponents;
import com.simibubi.create.content.logistics.BigItemStack;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBehaviour;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBlock;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBlockEntity;
import com.simibubi.create.content.logistics.packager.InventorySummary;
import net.createmod.catnip.data.Iterate;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gas.handler.GasHandler;
import net.ty.createcraftedbeginning.compat.CCBCompatBootstrap;
import net.ty.createcraftedbeginning.compat.fluidlogistics.FluidLogisticsGaugeCompat;
import net.ty.createcraftedbeginning.content.airtights.gasfactorygauge.GasFactoryGaugeBehaviour;
import net.ty.createcraftedbeginning.content.airtights.gasfilter.VirtualGasItems;
import net.ty.createcraftedbeginning.content.airtights.gaspackager.gasunpackager.GasUnpackagerInput.InsertionResult;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class GasUnpackagerRestock {
    private GasUnpackagerRestock() {
    }

    static boolean hasInput(GasUnpackagerInput input, FactoryPanelBehaviour panel) {
        if (panel instanceof GasFactoryGaugeBehaviour) {
            GasHandler gas = input.gas();
            return gas != null && gas.getTanks() > 0;
        }

        if (isFluidGauge(panel)) {
            IFluidHandler fluids = input.fluids();
            return fluids != null && fluids.getTanks() > 0;
        }

        IItemHandler items = input.items();
        return items != null && items.getSlots() > 0;
    }

    static InventorySummary summary(GasUnpackagerInput input, FactoryPanelBehaviour panel) {
        ItemStack filter = panel.getFilter();
        if (filter.isEmpty()) {
            return InventorySummary.EMPTY;
        }

        long amount = 0;
        if (panel instanceof GasFactoryGaugeBehaviour) {
            GasHandler gas = input.gas();
            GasStack sample = VirtualGasItems.readGasSample(filter);
            if (gas == null || sample.isEmpty()) {
                return InventorySummary.EMPTY;
            }

            for (int tank = 0; tank < gas.getTanks(); tank++) {
                GasStack stored = gas.getGasInTank(tank);
                if (!GasStack.isSameGasSameComponents(stored, sample) || !gas.isGasValid(tank, sample)) {
                    continue;
                }

                amount += stored.getAmount();
            }
        }
        else if (isFluidGauge(panel)) {
            IFluidHandler fluids = input.fluids();
            FluidStack sample = FluidLogisticsGaugeCompat.fluidFilter(filter);
            if (fluids == null || sample.isEmpty()) {
                return InventorySummary.EMPTY;
            }

            for (int tank = 0; tank < fluids.getTanks(); tank++) {
                FluidStack stored = fluids.getFluidInTank(tank);
                if (!FluidStack.isSameFluidSameComponents(stored, sample) || !fluids.isFluidValid(tank, sample)) {
                    continue;
                }

                amount += stored.getAmount();
            }
        }
        else {
            IItemHandler items = input.items();
            if (items == null) {
                return InventorySummary.EMPTY;
            }

            for (int slot = 0; slot < items.getSlots(); slot++) {
                ItemStack stored = items.getStackInSlot(slot);
                if (!ItemStack.isSameItemSameComponents(stored, filter) || !items.isItemValid(slot, filter)) {
                    continue;
                }

                amount += stored.getCount();
            }
        }

        InventorySummary summary = new InventorySummary();
        summary.add(filter, (int) Math.min(amount, BigItemStack.INF));
        return summary;
    }

    static void settle(Level level, BlockPos machine, ItemStack box, InsertionResult result) {
        for (Direction direction : Iterate.directions) {
            BlockPos pos = machine.relative(direction);
            if (!level.isLoaded(pos)) {
                continue;
            }

            BlockState state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof FactoryPanelBlock) || FactoryPanelBlock.connectedDirection(state) != direction || !(level.getBlockEntity(pos) instanceof FactoryPanelBlockEntity host)) {
                continue;
            }

            for (FactoryPanelBehaviour panel : host.panels.values()) {
                if (!panel.isActive()) {
                    continue;
                }

                boolean restocking = panel instanceof GasFactoryGaugeBehaviour gas ? gas.isGasRestocker() : host.restocker;
                ItemStack filter = panel.getFilter();
                if (!restocking || filter.isEmpty()) {
                    continue;
                }

                long amount = delivered(panel, filter, box, result);
                if (amount <= 0) {
                    continue;
                }

                panel.restockerPromises.itemEnteredSystem(filter, (int) Math.min(amount, Integer.MAX_VALUE));
                host.setChanged();
            }
        }
    }

    private static boolean isFluidGauge(FactoryPanelBehaviour panel) {
        return CCBCompatBootstrap.hasFactoryGaugeApi() && FluidLogisticsGaugeCompat.isFluidGauge(panel);
    }

    private static long delivered(FactoryPanelBehaviour panel, ItemStack filter, ItemStack box, InsertionResult result) {
        if (panel instanceof GasFactoryGaugeBehaviour) {
            GasStack sample = VirtualGasItems.readGasSample(filter);
            for (GasStack stack : result.transferred().gases()) {
                if (!GasStack.isSameGasSameComponents(stack, sample)) {
                    continue;
                }

                return stack.getAmount();
            }

            return 0;
        }

        if (isFluidGauge(panel)) {
            FluidStack sample = FluidLogisticsGaugeCompat.fluidFilter(filter);
            return FluidLogisticsGaugeCompat.fluidAmount(box, sample) - FluidLogisticsGaugeCompat.fluidAmount(result.returnedPackage(), sample);
        }

        return itemAmount(box, filter) - itemAmount(result.returnedPackage(), filter);
    }

    private static long itemAmount(ItemStack box, ItemStack filter) {
        long amount = 0;
        for (ItemStack stack : box.getOrDefault(AllDataComponents.PACKAGE_CONTENTS, ItemContainerContents.EMPTY).nonEmptyItems()) {
            if (!ItemStack.isSameItemSameComponents(stack, filter)) {
                continue;
            }

            amount += stack.getCount();
        }
        return amount;
    }
}
