package net.ty.createcraftedbeginning.content.airtights.teslaturbine;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.ty.createcraftedbeginning.api.gas.GasAction;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gas.handler.GasTransferSnapshot;
import net.ty.createcraftedbeginning.api.gas.pressure.GasPressureCompartment;
import net.ty.createcraftedbeginning.api.turbinehandlers.AirtightTurbineHandlers;
import net.ty.createcraftedbeginning.gas.storage.GasPressureCompartmentView;
import net.ty.createcraftedbeginning.gas.storage.NetworkStorageSlots;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class TeslaTurbineNozzleGasHandler extends GasPressureCompartmentView implements NetworkStorageSlots {
    private final TeslaTurbineNozzleConnection connection;
    private final Slot slot;

    TeslaTurbineNozzleGasHandler(TeslaTurbineNozzleBlockEntity nozzle, TeslaTurbineNozzleConnection connection) {
        super(nozzle.getChamber());
        this.connection = connection;
        slot = new Slot(nozzle, this);
    }

    @Override
    public @Nullable Slot networkSlot(int index) {
        if (index != 0 || !connection.isCurrent(this)) {
            return null;
        }

        return slot;
    }

    @Override
    public GasPressureCompartment getPressureCompartment(int tank) {
        if (tank != 0) {
            throw new IndexOutOfBoundsException("Tank index must be 0; got " + tank + '.');
        }

        return this;
    }

    @Override
    public @Nullable GasTransferSnapshot captureTransferSnapshot() {
        if (!connection.isCurrent(this)) {
            return null;
        }

        return wrapped.captureTransferSnapshot();
    }

    @Override
    public boolean isGasValid(GasStack stack) {
        return !stack.isEmpty() && AirtightTurbineHandlers.resolve(stack).getMaxLevel() > 0 && connection.isCurrent(this);
    }

    @Override
    public long fill(GasStack resource, GasAction action) {
        if (!isGasValid(resource)) {
            return 0;
        }

        return wrapped.fill(resource, action);
    }

    @Override
    public GasStack drain(GasStack resource, GasAction action) {
        return GasStack.EMPTY;
    }

    @Override
    public GasStack drain(long maxDrain, GasAction action) {
        return GasStack.EMPTY;
    }

    @Override
    public boolean supportsExactDrainRecovery() {
        return false;
    }

    @Override
    public long restoreDrainedGas(GasStack resource, GasAction action) {
        return 0;
    }

    @Override
    public @Nullable PredictedTransferLimits predictTransferLimits(GasStack gas, long storedAmount) {
        if (!isGasValid(gas)) {
            return new PredictedTransferLimits(0, 0);
        }

        PredictedTransferLimits limits = wrapped.predictTransferLimits(gas, storedAmount);
        if (limits == null) {
            return null;
        }

        return new PredictedTransferLimits(0, limits.fillLimit());
    }
}
