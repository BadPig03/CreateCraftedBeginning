package net.ty.createcraftedbeginning.content.airtights.portablegasinterface;

import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.contraptions.Contraption;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.server.level.ServerLevel;
import net.ty.createcraftedbeginning.api.gas.GasAction;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gas.handler.GasStorageHandler;
import net.ty.createcraftedbeginning.api.gas.handler.GasTransferSnapshot;
import net.ty.createcraftedbeginning.api.gas.pressure.GasPressureCompartment;
import net.ty.createcraftedbeginning.api.gas.pressure.GasPressureCompartment.PressureModel;
import net.ty.createcraftedbeginning.gas.mounted.MountedGasStorageAccess;
import net.ty.createcraftedbeginning.gas.mounted.MountedGasStorageWrapper;
import net.ty.createcraftedbeginning.gas.network.GasNetworkChunks;
import net.ty.createcraftedbeginning.gas.network.segment.SegmentGasNetworkRuntime;
import net.ty.createcraftedbeginning.gas.storage.GasPressureCompartmentView;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class PortableGasInterfaceGasHandler implements GasStorageHandler {
    private final PortableGasInterfaceBlockEntity gasInterface;
    private final GasStorageHandler wrapped;
    private final @Nullable Contraption carrier;

    PortableGasInterfaceGasHandler(PortableGasInterfaceBlockEntity gasInterface, GasStorageHandler wrapped, @Nullable Contraption carrier) {
        this.carrier = carrier;
        this.gasInterface = gasInterface;
        this.wrapped = wrapped;
    }

    @Override
    public GasPressureCompartment getPressureCompartment(int tankIndex) {
        return new PortablePressureCompartment(wrapped.getPressureCompartment(tankIndex), false);
    }

    @Override
    public boolean isGasValid(int tankIndex, GasStack gasStack) {
        return wrapped.isGasValid(tankIndex, gasStack);
    }

    @Override
    public GasStack drain(GasStack resource, GasAction action) {
        if (!canAccessStorage()) {
            return GasStack.EMPTY;
        }

        GasStack drainedGas = wrapped.drain(resource, action);
        keepAliveIfTransferred(!drainedGas.isEmpty(), action);
        return drainedGas;
    }

    @Override
    public GasStack drain(long maxDrain, GasAction action) {
        if (!canAccessStorage()) {
            return GasStack.EMPTY;
        }

        GasStack drainedGas = wrapped.drain(maxDrain, action);
        keepAliveIfTransferred(!drainedGas.isEmpty(), action);
        return drainedGas;
    }

    @Override
    public GasStack getGasInTank(int tankIndex) {
        return wrapped.getGasInTank(tankIndex);
    }

    @Override
    public int getTanks() {
        return wrapped.getTanks();
    }

    @Override
    public long fill(GasStack resource, GasAction action) {
        if (!canAccessStorage()) {
            return 0;
        }

        long filledAmount = wrapped.fill(resource, action);
        keepAliveIfTransferred(filledAmount > 0, action);
        return filledAmount;
    }

    @Override
    public AtomicFillResult tryFillAtomicallyFromPressure(List<GasStack> resources, long sourcePressurePa, GasAction action) {
        boolean hasGasToFill = resources.stream().anyMatch(resource -> resource != null && !resource.isEmpty());
        if (!hasGasToFill) {
            return AtomicFillResult.SUCCESS;
        }

        if (!canAccessStorage()) {
            return AtomicFillResult.REJECTED;
        }

        AtomicFillResult result = wrapped.tryFillAtomicallyFromPressure(resources, sourcePressurePa, action);
        keepAliveIfTransferred(result.isSuccess(), action);
        return result;
    }

    @Override
    public long getTankVolume(int tankIndex) {
        return wrapped.getTankVolume(tankIndex);
    }

    @Override
    public long getTankPressurePa(int tankIndex) {
        return wrapped.getTankPressurePa(tankIndex);
    }

    @Override
    public long getTankMaxPressurePa(int tankIndex) {
        return wrapped.getTankMaxPressurePa(tankIndex);
    }

    @Override
    public long getTankMaxAmount(int tankIndex) {
        return wrapped.getTankMaxAmount(tankIndex);
    }

    @Override
    public PressureModel getTankPressureModel(int tankIndex) {
        return wrapped.getTankPressureModel(tankIndex);
    }

    @Nullable GasPressureCompartment localCompartment(int slot) {
        if (!(wrapped instanceof MountedGasStorageWrapper storage) || !canAccessStorage()) {
            return null;
        }

        return new PortablePressureCompartment(storage.getTransferCompartment(slot), true);
    }

    void transferCommitted(Object inventory) {
        if (wrapped instanceof MountedGasStorageWrapper storage) {
            storage.transferCommitted();
        }

        if (!canAccessStorage() || !(gasInterface.getLevel() instanceof ServerLevel server)) {
            return;
        }

        gasInterface.onContentTransferred();
        SegmentGasNetworkRuntime.portStorageChanged(server, gasInterface.getBlockPos(), inventory);
    }

    private boolean ownsCargo() {
        if (carrier == null) {
            return false;
        }

        AbstractContraptionEntity entity = carrier.entity;
        return entity != null && entity.isAlive() && entity.getContraption() == carrier && entity.level() instanceof ServerLevel server && GasNetworkChunks.isLoaded(server, entity.blockPosition()) && carrier.getStorage() instanceof MountedGasStorageAccess storage && storage.ccb$getGasStorage() == wrapped;
    }

    private boolean canAccessStorage() {
        return !gasInterface.isRemoved() && gasInterface.getLevel() instanceof ServerLevel server && GasNetworkChunks.isLoaded(server, gasInterface.getBlockPos())
            && ownsCargo() && gasInterface.canAccessGasStorage(this);
    }

    private void keepAliveIfTransferred(boolean didTransfer, GasAction action) {
        if (!didTransfer || !action.execute()) {
            return;
        }

        gasInterface.onContentTransferred();
        if (!(gasInterface.getLevel() instanceof ServerLevel server)) {
            return;
        }

        SegmentGasNetworkRuntime.connectionChanged(server, gasInterface.getBlockPos());
    }

    private final class PortablePressureCompartment extends GasPressureCompartmentView {
        private final boolean local;

        private PortablePressureCompartment(GasPressureCompartment wrapped, boolean local) {
            super(wrapped);
            this.local = local;
        }

        @Override
        public @Nullable GasTransferSnapshot captureTransferSnapshot() {
            if (!local || !canAccessStorage()) {
                return null;
            }

            GasTransferSnapshot snapshot = super.captureTransferSnapshot();
            if (snapshot == null) {
                return null;
            }

            return new GasTransferSnapshot() {
                @Override
                public void restore() {
                    if (!ownsCargo()) {
                        throw new IllegalStateException("The mounted gas inventory is no longer available for recovery.");
                    }

                    snapshot.restore();
                }

                @Override
                public void afterRestore() {
                    snapshot.afterRestore();
                }
            };
        }

        @Override
        public GasStack drain(GasStack resource, GasAction action) {
            if (!canAccessStorage()) {
                return GasStack.EMPTY;
            }

            GasStack drainedGas = super.drain(resource, action);
            keepAliveIfTransferred(!local && !drainedGas.isEmpty(), action);
            return drainedGas;
        }

        @Override
        public GasStack drain(long maxDrain, GasAction action) {
            if (!canAccessStorage()) {
                return GasStack.EMPTY;
            }

            GasStack drainedGas = super.drain(maxDrain, action);
            keepAliveIfTransferred(!local && !drainedGas.isEmpty(), action);
            return drainedGas;
        }

        @Override
        public long fill(GasStack resource, GasAction action) {
            if (!canAccessStorage()) {
                return 0;
            }

            long filledAmount = super.fill(resource, action);
            keepAliveIfTransferred(!local && filledAmount > 0, action);
            return filledAmount;
        }

        @Override
        public long restoreDrainedGas(GasStack resource, GasAction action) {
            if (!ownsCargo()) {
                return 0;
            }

            long restoredAmount = super.restoreDrainedGas(resource, action);
            keepAliveIfTransferred(!local && canAccessStorage() && restoredAmount > 0, action);
            return restoredAmount;
        }
    }
}
