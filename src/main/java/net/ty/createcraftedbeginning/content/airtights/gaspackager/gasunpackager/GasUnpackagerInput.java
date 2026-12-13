package net.ty.createcraftedbeginning.content.airtights.gaspackager.gasunpackager;

import com.simibubi.create.AllDataComponents;
import com.simibubi.create.api.packager.unpacking.UnpackingHandler;
import com.simibubi.create.content.logistics.box.PackageItem;
import com.simibubi.create.foundation.item.ItemHelper;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gas.handler.GasHandler;
import net.ty.createcraftedbeginning.compat.fluidlogistics.FluidPackageCargo;
import net.ty.createcraftedbeginning.content.airtights.balloon.BalloonContents;
import net.ty.createcraftedbeginning.content.airtights.balloon.BalloonGasTransferPlan;
import net.ty.createcraftedbeginning.content.airtights.balloon.BalloonGasTransferPlan.PartialResult;
import net.ty.createcraftedbeginning.content.airtights.balloon.BalloonGasTransferPlan.TransferPolicy;
import net.ty.createcraftedbeginning.content.airtights.balloon.BalloonPressureSemantics;
import net.ty.createcraftedbeginning.content.airtights.balloon.BalloonStyles;
import net.ty.createcraftedbeginning.content.airtights.balloon.GasPackageCargo;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@SuppressWarnings("UnstableApiUsage")
record GasUnpackagerInput(Level level, BlockPos port, BlockState state, Direction side, @Nullable IItemHandler items, @Nullable GasHandler gas, @Nullable IFluidHandler fluids) {
    String blockId() {
        return BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
    }

    boolean isItemInventoryOnly() {
        return items != null && gas == null && fluids == null;
    }

    boolean canAccept(ItemStack box, BalloonContents contents) {
        if (gas != null && !contents.isEmpty()) {
            long pressurePa = BalloonPressureSemantics.ambientPressurePa(level, port.relative(side));
            for (GasStack stack : contents.gases()) {
                if (!BalloonGasTransferPlan.plan(gas, stack, pressurePa, TransferPolicy.BEST_EFFORT).canTransfer()) {
                    continue;
                }

                return true;
            }
        }

        return transferItems(box, true) || fluids != null && FluidPackageCargo.transfer(box, fluids, FluidAction.SIMULATE);
    }

    InsertionResult deliver(ItemStack box, BalloonContents contents) {
        ItemStack remainder = box.copyWithCount(1);
        BalloonContents transferred = BalloonContents.EMPTY;
        if (gas != null && !contents.isEmpty()) {
            long pressurePa = BalloonPressureSemantics.ambientPressurePa(level, port.relative(side));
            PartialResult result = BalloonGasTransferPlan.unloadAvailable(gas, contents, pressurePa);
            transferred = result.transferred();
            if (!transferred.isEmpty()) {
                GasPackageCargo.write(remainder, result.remainder());
            }
        }

        boolean fluidMoved = fluids != null && FluidPackageCargo.transfer(remainder, fluids, FluidAction.EXECUTE);
        boolean itemsMoved = transferItems(remainder, false);
        boolean otherCargoMoved = fluidMoved || itemsMoved;
        if (GasPackageCargo.hasItemCargo(remainder) || !otherCargoMoved && transferred.isEmpty()) {
            return new InsertionResult(remainder, transferred);
        }

        boolean hasGas = GasPackageCargo.containsGas(remainder);
        if (FluidPackageCargo.hasFluid(remainder)) {
            if (!hasGas) {
                remainder = FluidPackageCargo.fluidOnly(remainder);
            }

            return new InsertionResult(remainder, transferred);
        }

        if (!hasGas) {
            return new InsertionResult(ItemStack.EMPTY, transferred);
        }

        if (!otherCargoMoved) {
            return new InsertionResult(remainder, transferred);
        }

        ItemStack balloon = BalloonStyles.createDefaultBalloon();
        balloon.applyComponents(remainder.getComponentsPatch());
        return new InsertionResult(balloon, transferred);
    }

    private boolean transferItems(ItemStack box, boolean simulate) {
        ItemContainerContents cargo = box.getOrDefault(AllDataComponents.PACKAGE_CONTENTS, ItemContainerContents.EMPTY);
        if (cargo.equals(ItemContainerContents.EMPTY)) {
            return false;
        }

        UnpackingHandler unpacker = UnpackingHandler.REGISTRY.get(state);
        if (unpacker != null) {
            if (!unpackItems(unpacker, box, true)) {
                return false;
            }

            if (simulate) {
                return true;
            }

            if (!unpackItems(unpacker, box, false)) {
                return false;
            }

            box.remove(AllDataComponents.PACKAGE_CONTENTS);
            return true;
        }

        if (items == null) {
            return false;
        }

        if (simulate) {
            for (ItemStack stack : cargo.nonEmptyItemsCopy()) {
                int offered = stack.getCount();
                if (ItemHandlerHelper.insertItemStacked(items, stack, true).getCount() >= offered) {
                    continue;
                }

                return true;
            }

            return false;
        }

        int slots = cargo.getSlots();
        List<ItemStack> leftovers = new ArrayList<>(slots);
        boolean moved = false;
        for (int slot = 0; slot < slots; slot++) {
            ItemStack stack = cargo.getStackInSlot(slot);
            int offered = stack.getCount();
            ItemStack left = ItemHandlerHelper.insertItemStacked(items, stack, false);
            moved |= left.getCount() < offered;
            leftovers.add(left);
        }

        if (!moved) {
            return false;
        }

        ItemContainerContents remaining = ItemContainerContents.fromItems(leftovers);
        if (remaining.equals(ItemContainerContents.EMPTY)) {
            box.remove(AllDataComponents.PACKAGE_CONTENTS);
            return true;
        }

        box.set(AllDataComponents.PACKAGE_CONTENTS, remaining);
        return true;
    }

    private boolean unpackItems(UnpackingHandler unpacker, ItemStack box, boolean simulate) {
        List<ItemStack> stacks = ItemHelper.getNonEmptyStacks(PackageItem.getContents(box));
        return unpacker.unpack(level, port, state, side, stacks, PackageItem.getOrderContext(box), simulate);
    }

    record InsertionResult(ItemStack returnedPackage, BalloonContents transferred) {}
}
