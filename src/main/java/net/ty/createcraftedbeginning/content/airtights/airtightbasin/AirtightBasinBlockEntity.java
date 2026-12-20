package net.ty.createcraftedbeginning.content.airtights.airtightbasin;

import com.simibubi.create.content.processing.basin.BasinBlock;
import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import com.simibubi.create.content.processing.basin.BasinOperatingBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities.FluidHandler;
import net.neoforged.neoforge.capabilities.Capabilities.ItemHandler;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.ty.createcraftedbeginning.api.gas.Gas;
import net.ty.createcraftedbeginning.api.gas.GasAction;
import net.ty.createcraftedbeginning.api.gas.GasCapabilities;
import net.ty.createcraftedbeginning.api.gas.GasPressure;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gas.GasUnits;
import net.ty.createcraftedbeginning.api.gas.handler.GasStorageHandler;
import net.ty.createcraftedbeginning.api.gasreleasehandlers.GasReleaseCause;
import net.ty.createcraftedbeginning.content.breezes.breezechamber.BreezeChamberBlockEntity;
import net.ty.createcraftedbeginning.foundation.block.WrenchRemoval;
import net.ty.createcraftedbeginning.foundation.transaction.ResourceTransaction;
import net.ty.createcraftedbeginning.gas.behaviour.SmartGasTankBehaviour;
import net.ty.createcraftedbeginning.gas.release.GasReleaseRequest;
import net.ty.createcraftedbeginning.gas.release.GasReleaseService;
import net.ty.createcraftedbeginning.gas.storage.GasStoragePortProvider;
import net.ty.createcraftedbeginning.gas.storage.SmartGasTank;
import net.ty.createcraftedbeginning.gas.storage.handler.InputOutputGasPort;
import net.ty.createcraftedbeginning.gas.visual.GasStorageReadout;
import net.ty.createcraftedbeginning.gas.visual.GasStorageReadoutSource;
import net.ty.createcraftedbeginning.recipe.transaction.MachineResourceSnapshots;
import net.ty.createcraftedbeginning.registry.CCBBlockEntities;

import javax.annotation.ParametersAreNonnullByDefault;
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
        AirtightBasinDisplay.append(tooltip, this, itemCapability, fluidCapability);
        return true;
    }

    @Override
    public void lazyTick() {
        super.lazyTick();
        if (!canContinueProcessing() || outputInventory.isEmpty() && outputTank.isEmpty()) {
            return;
        }

        Direction facing = getBlockState().getValue(BasinBlock.FACING);
        if (facing == Direction.DOWN || !hasPrecipitationChamber()) {
            return;
        }

        AirtightBasinOutlet outlet = AirtightBasinOutlet.find(this, facing);
        if (outlet == null) {
            return;
        }

        outlet.queueStoredItems(outputInventory, spoutputBuffer);
        outlet.queueStoredFluid(outputTank.getCapability(), spoutputFluidBuffer);
    }

    @Override
    public void onEmptied() {
        Level world = getLevel();
        if (!isRemoved() || world == null || WrenchRemoval.capturingAt(world, worldPosition) == null) {
            super.onEmptied();
            return;
        }

        BlockPos headPos = worldPosition.above(2);
        if (!world.isLoaded(headPos) || !(world.getBlockEntity(headPos) instanceof BasinOperatingBlockEntity operator)) {
            return;
        }

        WrenchRemoval.afterBlockRemoval(world, worldPosition, () -> {
            if (operator.isRemoved()) {
                return;
            }

            operator.basinRemoved = true;
        });
    }

    public boolean finishPrecipitation(GasStack cost, List<ItemStack> items, List<FluidStack> fluids) {
        if (!canContinueProcessing()) {
            return false;
        }

        ResourceTransaction transaction = new ResourceTransaction();
        Direction facing = getBlockState().getValue(BasinBlock.FACING);
        if (facing == Direction.DOWN) {
            AirtightBasinPrecipitation.addOutputs(transaction, outputInventory, outputTank, items, fluids);
        }
        else {
            AirtightBasinOutlet outlet = AirtightBasinOutlet.find(this, facing);
            if (outlet == null || !outlet.canAccept(items, fluids)) {
                return false;
            }

            AirtightBasinPrecipitation.queue(transaction, spoutputBuffer, items.stream().map(ItemStack::copy).toList());
            if (outlet.tank() == null) {
                AirtightBasinPrecipitation.addOutputs(transaction, outputInventory, outputTank, List.of(), fluids);
            }
            else {
                AirtightBasinPrecipitation.queue(transaction, spoutputFluidBuffer, fluids.stream().map(FluidStack::copy).toList());
            }
        }

        addRecipeGasTo(transaction, cost, GasStack.EMPTY);
        if (!transaction.commit()) {
            return false;
        }

        setChanged();
        return true;
    }

    public boolean handleRetractedOutlet() {
        if (getBlockState().getValue(BasinBlock.FACING) != Direction.DOWN || !hasPrecipitationChamber()) {
            return false;
        }

        ResourceTransaction transaction = new ResourceTransaction();
        AirtightBasinPrecipitation.addOutputs(transaction, outputInventory, outputTank, spoutputBuffer, spoutputFluidBuffer);
        if (!transaction.commit()) {
            return true;
        }

        spoutputBuffer.clear();
        spoutputFluidBuffer.clear();
        notifyChangeOfContents();
        notifyUpdate();
        return true;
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

    Gas getDisplayedGas() {
        Gas product = outputGas.getPrimaryHandler().getGasType();
        if (product.isEmpty()) {
            return inputGas.getPrimaryHandler().getGasType();
        }

        return product;
    }

    void settleRemoval(ServerLevel level, boolean moving) {
        if (moving) {
            WrenchRemoval.afterBlockRemoval(level, worldPosition, this::destroy);
            return;
        }

        WrenchRemoval.afterBlockRemoval(level, worldPosition, List.of(() -> releaseTank(level, inputGas.getPrimaryHandler()), () -> releaseTank(level, outputGas.getPrimaryHandler()), this::destroy));
    }

    private boolean hasPrecipitationChamber() {
        return level instanceof ServerLevel server && server.getBlockEntity(worldPosition.above()) instanceof BreezeChamberBlockEntity;
    }

    private void releaseTank(ServerLevel level, SmartGasTank tank) {
        long sourcePressurePa = tank.getPressurePa();
        GasStack gas = tank.drain(tank.getStoredAmount(), GasAction.EXECUTE);
        if (gas.isEmpty()) {
            return;
        }

        GasReleaseService.release(level, GasReleaseRequest.radial(gas, worldPosition, GasReleaseCause.TANK_REMOVAL, sourcePressurePa));
    }
}
