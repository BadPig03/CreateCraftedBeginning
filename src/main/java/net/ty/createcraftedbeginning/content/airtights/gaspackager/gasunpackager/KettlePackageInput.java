package net.ty.createcraftedbeginning.content.airtights.gaspackager.gasunpackager;

import com.simibubi.create.AllDataComponents;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities.FluidHandler;
import net.neoforged.neoforge.capabilities.Capabilities.ItemHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.ty.createcraftedbeginning.api.gas.GasCapabilities;
import net.ty.createcraftedbeginning.api.gas.handler.GasHandler;
import net.ty.createcraftedbeginning.compat.fluidlogistics.FluidPackageCargo;
import net.ty.createcraftedbeginning.content.airtights.airtightreactorkettle.AirtightReactorKettleBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.airtightreactorkettle.AirtightReactorKettleStructuralBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.balloon.BalloonStyles;
import net.ty.createcraftedbeginning.content.airtights.balloon.GasPackageCargo;
import net.ty.createcraftedbeginning.content.airtights.gaspackager.gasunpackager.GasUnpackagerPendingGas.InsertionResult;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
record KettlePackageInput(IItemHandler items, GasHandler gas, @Nullable IFluidHandler fluids) {
    static @Nullable KettlePackageInput find(Level level, BlockPos port, Direction side) {
        if (!level.isLoaded(port)) {
            return null;
        }

        BlockEntity target = level.getBlockEntity(port);
        if (!(target instanceof AirtightReactorKettleBlockEntity || target instanceof AirtightReactorKettleStructuralBlockEntity)) {
            return null;
        }

        BlockState state = target.getBlockState();
        IItemHandler items = level.getCapability(ItemHandler.BLOCK, port, state, target, side);
        GasHandler gas = level.getCapability(GasCapabilities.BLOCK, port, state, target, side);
        if (items == null || gas == null) {
            return null;
        }

        return new KettlePackageInput(items, gas, level.getCapability(FluidHandler.BLOCK, port, state, target, side));
    }

    boolean canAcceptCargo(ItemStack box) {
        ItemContainerContents contents = box.getOrDefault(AllDataComponents.PACKAGE_CONTENTS, ItemContainerContents.EMPTY);
        for (ItemStack stack : contents.nonEmptyItemsCopy()) {
            int offered = stack.getCount();
            if (ItemHandlerHelper.insertItemStacked(items, stack, true).getCount() < offered) {
                return true;
            }
        }

        return fluids != null && FluidPackageCargo.transfer(box, fluids, FluidAction.SIMULATE);
    }

    InsertionResult deliver(GasUnpackagerPendingGas pending, ItemStack box, long pressurePa) {
        InsertionResult gasResult = pending.insertInto(gas, box, pressurePa);
        ItemStack remainder = gasResult.returnedPackage();
        ItemContainerContents cargo = remainder.getOrDefault(AllDataComponents.PACKAGE_CONTENTS, ItemContainerContents.EMPTY);
        int slots = cargo.getSlots();
        List<ItemStack> leftovers = new ArrayList<>(slots);
        boolean moved = fluids != null && FluidPackageCargo.transfer(remainder, fluids, FluidAction.EXECUTE);
        for (int slot = 0; slot < slots; slot++) {
            ItemStack stack = cargo.getStackInSlot(slot);
            int offered = stack.getCount();
            ItemStack left = ItemHandlerHelper.insertItemStacked(items, stack, false);
            moved |= left.getCount() < offered;
            leftovers.add(left);
        }

        if (!moved) {
            return gasResult;
        }

        ItemContainerContents remainingItems = ItemContainerContents.fromItems(leftovers);
        if (!remainingItems.equals(ItemContainerContents.EMPTY)) {
            remainder.set(AllDataComponents.PACKAGE_CONTENTS, remainingItems);
            return gasResult;
        }

        remainder.remove(AllDataComponents.PACKAGE_CONTENTS);
        if (FluidPackageCargo.hasFluid(remainder)) {
            if (GasPackageCargo.containsGas(remainder)) {
                return gasResult;
            }

            return new InsertionResult(FluidPackageCargo.fluidOnly(remainder), gasResult.transferred());
        }
        if (!GasPackageCargo.containsGas(remainder)) {
            return new InsertionResult(ItemStack.EMPTY, gasResult.transferred());
        }

        ItemStack balloon = BalloonStyles.createDefaultBalloon();
        balloon.applyComponents(remainder.getComponentsPatch());
        return new InsertionResult(balloon, gasResult.transferred());
    }
}
