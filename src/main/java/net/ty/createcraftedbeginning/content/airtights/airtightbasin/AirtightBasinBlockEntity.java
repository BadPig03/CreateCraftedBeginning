package net.ty.createcraftedbeginning.content.airtights.airtightbasin;

import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import com.simibubi.create.content.processing.basin.BasinInventory;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.fluid.SmartFluidTankBehaviour.InternalFluidHandler;
import com.simibubi.create.foundation.fluid.CombinedTankWrapper;
import net.minecraft.ChatFormatting;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities.FluidHandler;
import net.neoforged.neoforge.capabilities.Capabilities.ItemHandler;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.ty.createcraftedbeginning.api.gas.GasAction;
import net.ty.createcraftedbeginning.api.gas.GasCapabilities;
import net.ty.createcraftedbeginning.api.gas.GasPressure;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gas.GasUnits;
import net.ty.createcraftedbeginning.api.gas.handler.GasStorageHandler;
import net.ty.createcraftedbeginning.api.gasreleasehandlers.GasReleaseCause;
import net.ty.createcraftedbeginning.foundation.lang.CCBLang;
import net.ty.createcraftedbeginning.foundation.transaction.ResourceTransaction;
import net.ty.createcraftedbeginning.gas.behaviour.SmartGasTankBehaviour;
import net.ty.createcraftedbeginning.gas.release.GasReleaseRequest;
import net.ty.createcraftedbeginning.gas.release.GasReleaseService;
import net.ty.createcraftedbeginning.gas.storage.GasStoragePortProvider;
import net.ty.createcraftedbeginning.gas.storage.SmartGasTank;
import net.ty.createcraftedbeginning.gas.storage.handler.InputOutputGasPort;
import net.ty.createcraftedbeginning.gas.visual.GasStorageReadout;
import net.ty.createcraftedbeginning.gas.visual.GasStorageReadoutSource;
import net.ty.createcraftedbeginning.gas.visual.GasUnitFormat;
import net.ty.createcraftedbeginning.gas.visual.GasUnitsTooltips;
import net.ty.createcraftedbeginning.mixin.common.accessor.SmartInventoryAccessor;
import net.ty.createcraftedbeginning.platform.client.GoggleTooltip.Section;
import net.ty.createcraftedbeginning.platform.client.GoggleTooltip;
import net.ty.createcraftedbeginning.recipe.transaction.MachineResourceSnapshots;
import net.ty.createcraftedbeginning.registry.CCBBlockEntities;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class AirtightBasinBlockEntity extends BasinBlockEntity implements GasStoragePortProvider, GasStorageReadoutSource {
    public static final int FLUID_TANK_CAPACITY_MB = 4 * FluidType.BUCKET_VOLUME;
    private static final long MAX_GAS_PRESSURE_PA = 4 * GasPressure.REFERENCE_PRESSURE_PA;

    private SmartGasTankBehaviour inputGas;
    private SmartGasTankBehaviour outputGas;
    private GasStorageHandler gasPort;

    public AirtightBasinBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        BlockEntityType<AirtightBasinBlockEntity> type = CCBBlockEntities.AIRTIGHT_BASIN.get();
        event.registerBlockEntity(ItemHandler.BLOCK, type, (basin, side) -> basin.itemCapability);
        event.registerBlockEntity(FluidHandler.BLOCK, type, (basin, side) -> basin.fluidCapability);
        event.registerBlockEntity(GasCapabilities.BLOCK, type, (basin, side) -> {
            if (side != null && side.getAxis().isVertical()) {
                return null;
            }

            return basin.findGasPortHandler();
        });
    }

    public static float getFluidSurfaceCapacity(BlockEntity basin, float originalCapacity) {
        if (!(basin instanceof AirtightBasinBlockEntity airtightBasin)) {
            return originalCapacity;
        }

        return airtightBasin.inputTank.getTanks().length * FLUID_TANK_CAPACITY_MB;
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

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        inputGas = SmartGasTankBehaviour.single(this, GasUnits.LITERS_PER_KILOLITER, MAX_GAS_PRESSURE_PA);
        outputGas = new SmartGasTankBehaviour(SmartGasTankBehaviour.OUTPUT, this, 1, GasUnits.LITERS_PER_KILOLITER, MAX_GAS_PRESSURE_PA, false).forbidInsertion();
        gasPort = new InputOutputGasPort(inputGas.getCapability(), outputGas.getCapability());
        behaviours.add(inputGas);
        behaviours.add(outputGas);
    }

    @Override
    public GasStorageHandler findGasPortHandler() {
        return gasPort;
    }

    @Override
    public GasStorageReadout getGasStorageReadout() {
        return GasStorageReadout.PRESSURE_ONLY;
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        List<Component> contents = new ArrayList<>();
        boolean handled = super.addToGoggleTooltip(contents, isPlayerSneaking);
        if (!contents.isEmpty()) {
            contents.removeFirst();
        }

        if (GoggleTooltip.isVisible(tooltip, Section.GAS_STORAGE)) {
            for (int tank = 0; tank < gasPort.getTanks(); tank++) {
                GasStack gas = gasPort.getGasInTank(tank);
                if (gas.isEmpty()) {
                    continue;
                }

                CCBLang.gasName(gas).space().style(ChatFormatting.GRAY).add(GasUnitFormat.amount(gas.getAmount()).style(ChatFormatting.AQUA)).forGoggles(contents, 1);
                GasUnitsTooltips.addPressureReading(contents, gasPort, tank, 2, getGasStorageReadout());
            }
        }

        if (contents.isEmpty()) {
            return handled;
        }

        CCBLang.translate("gui.airtight_basin.contents").forGoggles(tooltip);
        tooltip.addAll(contents);
        return handled;
    }

    public boolean finishPrecipitation(GasStack cost, List<ItemStack> items, List<FluidStack> fluids) {
        ResourceTransaction transaction = new ResourceTransaction();
        if (!items.isEmpty()) {
            transaction.add(ResourceTransaction.participant(() -> canDepositItems(items), () -> MachineResourceSnapshots.copyItems(outputInventory), () -> depositItems(items), snapshot -> MachineResourceSnapshots.restoreItems(outputInventory, snapshot)));
        }
        if (!fluids.isEmpty()) {
            InternalFluidHandler tank = (InternalFluidHandler) outputTank.getCapability();
            transaction.add(ResourceTransaction.participant(() -> canDepositFluids(tank, fluids), () -> MachineResourceSnapshots.snapshotFluidTanks(level.registryAccess(), outputTank), () -> depositFluids(tank, fluids, FluidAction.EXECUTE), snapshot -> MachineResourceSnapshots.restoreFluidTanks(level.registryAccess(), snapshot, outputTank)));
        }
        addRecipeGasTo(transaction, cost, GasStack.EMPTY);
        return transaction.commit();
    }

    void addRecipeGasTo(ResourceTransaction transaction, GasStack ingredient, GasStack product) {
        if (!ingredient.isEmpty()) {
            GasStack required = ingredient.copy();
            SmartGasTank tank = inputGas.getPrimaryHandler();
            transaction.add(ResourceTransaction.participant(() -> GasStack.matches(tank.drain(required, GasAction.SIMULATE), required), tank::snapshot, () -> GasStack.matches(tank.drain(required, GasAction.EXECUTE), required), state -> MachineResourceSnapshots.restoreGas(tank, state)));
        }

        if (product.isEmpty()) {
            return;
        }

        GasStack produced = product.copy();
        SmartGasTank tank = outputGas.getPrimaryHandler();
        transaction.add(ResourceTransaction.participant(() -> tank.fill(produced, GasAction.SIMULATE) == produced.getAmount(), tank::snapshot, () -> tank.fill(produced, GasAction.EXECUTE) == produced.getAmount(), state -> MachineResourceSnapshots.restoreGas(tank, state)));
    }

    boolean hasGas() {
        return !inputGas.isEmpty() || !outputGas.isEmpty();
    }

    void releaseStoredGases(ServerLevel level) {
        try {
            releaseTank(level, inputGas.getPrimaryHandler());
        }
        finally {
            releaseTank(level, outputGas.getPrimaryHandler());
        }
    }

    private boolean canDepositItems(List<ItemStack> items) {
        int slots = outputInventory.getSlots();
        ItemStackHandler simulated = new ItemStackHandler(slots);
        for (int i = 0; i < slots; i++) {
            simulated.setStackInSlot(i, outputInventory.getStackInSlot(i).copy());
        }
        for (ItemStack item : items) {
            if (outputInventory instanceof BasinInventory inventory && inventory.packagerMode) {
                if (!ItemHandlerHelper.insertItemStacked(simulated, item, false).isEmpty()) {
                    return false;
                }

                continue;
            }

            int target = -1;
            for (int i = 0; i < slots; i++) {
                ItemStack stored = simulated.getStackInSlot(i);
                if (ItemStack.isSameItemSameComponents(stored, item)) {
                    target = i;
                    break;
                }

                if (target >= 0 || !stored.isEmpty()) {
                    continue;
                }

                target = i;
            }
            if (target < 0 || !simulated.insertItem(target, item, false).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    private void releaseTank(ServerLevel level, SmartGasTank tank) {
        long sourcePressurePa = tank.getPressurePa();
        GasStack gas = tank.drain(tank.getStoredAmount(), GasAction.EXECUTE);
        if (gas.isEmpty()) {
            return;
        }

        GasReleaseService.release(level, GasReleaseRequest.radial(gas, worldPosition, GasReleaseCause.TANK_REMOVAL, sourcePressurePa));
    }

    private boolean depositItems(List<ItemStack> items) {
        boolean wasOpen = ((SmartInventoryAccessor) outputInventory).ccb$isInsertionAllowed();
        if (!wasOpen) {
            outputInventory.allowInsertion();
        }
        try {
            for (ItemStack item : items) {
                if (!ItemHandlerHelper.insertItemStacked(outputInventory, item, false).isEmpty()) {
                    return false;
                }
            }
            return true;
        }
        finally {
            if (!wasOpen) {
                outputInventory.forbidInsertion();
            }
        }
    }
}
