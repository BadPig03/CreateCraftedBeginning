package net.ty.createcraftedbeginning.gas.transfer;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.ty.createcraftedbeginning.api.canister.GasCanisterContainer;
import net.ty.createcraftedbeginning.api.gas.GasAction;
import net.ty.createcraftedbeginning.api.gas.GasPressure;
import net.ty.createcraftedbeginning.api.gas.GasPressureLimits;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gas.handler.GasHandler;
import net.ty.createcraftedbeginning.api.gas.handler.GasStorageHandler;
import net.ty.createcraftedbeginning.api.gas.handler.GasTransferSnapshot;
import net.ty.createcraftedbeginning.api.gas.pressure.GasPressureBoundary;
import net.ty.createcraftedbeginning.api.gas.pressure.GasPressureCompartment;
import net.ty.createcraftedbeginning.api.gas.pressure.GasPressureCompartment.PressureModel;
import net.ty.createcraftedbeginning.gas.storage.GasTank.PipeTank;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Predicate;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class GasPressureTransferEndpoint {
    private final Access access;
    private final @Nullable BiConsumer<GasStack, GasStack> collision;
    private final @Nullable Predicate<GasStack> fillFilter;

    private GasPressureTransferEndpoint(Access access) {
        this(access, null, null);
    }

    private GasPressureTransferEndpoint(Access access, @Nullable BiConsumer<GasStack, GasStack> collision, @Nullable Predicate<GasStack> fillFilter) {
        this.access = access;
        this.collision = collision;
        this.fillFilter = fillFilter;
    }

    public static GasPressureTransferEndpoint compartment(GasPressureCompartment compartment) {
        return new GasPressureTransferEndpoint(new CompartmentAccess(compartment));
    }

    public static GasPressureTransferEndpoint storage(GasStorageHandler storage, int tank) {
        int tankCount = storage.getTanks();
        if (tank < 0 || tank >= tankCount) {
            throw new IndexOutOfBoundsException("Tank index must be in [0, " + tankCount + "); got " + tank + '.');
        }

        return compartment(storage.getPressureCompartment(tank));
    }

    public static GasPressureTransferEndpoint canister(GasCanisterContainer canister, int tank) {
        int tankCount = canister.getTanks();
        if (tank < 0 || tank >= tankCount) {
            throw new IndexOutOfBoundsException("Tank index must be in [0, " + tankCount + "); got " + tank + '.');
        }

        return new GasPressureTransferEndpoint(new CanisterAccess(canister, tank));
    }

    public static GasPressureTransferEndpoint pressureBoundary(GasPressureBoundary boundary) {
        int tankCount = boundary.getTanks();
        if (tankCount != 1) {
            throw new IllegalArgumentException("Pressure boundary direct-transfer endpoints must expose exactly one tank; got " + tankCount + '.');
        }

        return new GasPressureTransferEndpoint(new BoundaryAccess(boundary));
    }

    public static Optional<GasPressureTransferEndpoint> tryHandler(GasHandler handler, int tank) {
        if (tank < 0 || tank >= handler.getTanks()) {
            return Optional.empty();
        }

        return switch (handler) {
            case GasPressureCompartment compartment -> {
                if (tank != 0) {
                    yield Optional.empty();
                }

                yield Optional.of(compartment(compartment));
            }
            case GasStorageHandler storage -> Optional.of(storage(storage, tank));
            case GasPressureBoundary boundary when tank == 0 && boundary.getTanks() == 1 -> Optional.of(pressureBoundary(boundary));
            default -> Optional.empty();
        };
    }

    @Internal
    public GasPressureTransferEndpoint atPipeContact(BiConsumer<GasStack, GasStack> onCollision) {
        return new GasPressureTransferEndpoint(access, onCollision, fillFilter);
    }

    @Internal
    public GasPressureTransferEndpoint filteredPipe(Predicate<GasStack> filter) {
        return new GasPressureTransferEndpoint(access, null, filter);
    }

    public boolean identifiesSameCompartment(GasPressureTransferEndpoint other) {
        return access.identityOwner() == other.access.identityOwner() && access.identityTank() == other.access.identityTank();
    }

    public GasStack getGasStack() {
        return access.getGasStack();
    }

    public PressureModel getPressureModel() {
        return access.getPressureModel();
    }

    public long getStoredAmount() {
        return Math.max(0, access.getStoredAmount());
    }

    public long getVolume() {
        return Math.max(0, access.getVolume());
    }

    public long getMaxPressurePa() {
        return GasPressureLimits.clampToHardLimit(access.getMaxPressurePa());
    }

    public long getMaxAmount() {
        return Math.max(0, access.getMaxAmount());
    }

    public double getDrainPressurePa(GasStack gas) {
        return GasPressureLimits.clampToHardLimit(access.getDrainPressurePa(gas));
    }

    public double getFillPressurePa(GasStack gas) {
        return GasPressureLimits.clampToHardLimit(access.getFillPressurePa(gas));
    }

    public long simulateDrainAmount(GasStack gas, long maxAmount) {
        long requestedAmount = Math.max(0, maxAmount);
        if (gas.isEmpty() || requestedAmount <= 0) {
            return 0;
        }

        PipeTank pipe = findPipeTank();
        if (pipe != null) {
            if (!pipe.matchesGas(gas)) {
                return 0;
            }

            return Math.min(requestedAmount, pipe.getStoredAmount());
        }

        GasStack drained = access.drain(gas, requestedAmount, GasAction.SIMULATE);
        if (drained.isEmpty() || !GasStack.isSameGasSameComponents(drained, gas)) {
            return 0;
        }

        return Mth.clamp(drained.getAmount(), 0, requestedAmount);
    }

    public GasStack executeDrain(GasStack gas, long maxAmount) {
        if (gas.isEmpty() || maxAmount <= 0) {
            return GasStack.EMPTY;
        }

        GasStack drained = access.drain(gas, maxAmount, GasAction.EXECUTE);
        if (drained.isEmpty() || !GasStack.isSameGasSameComponents(drained, gas)) {
            return GasStack.EMPTY;
        }

        long drainedAmount = Mth.clamp(drained.getAmount(), 0, maxAmount);
        if (drainedAmount <= 0) {
            return GasStack.EMPTY;
        }

        return gas.copyWithAmount(drainedAmount);
    }

    public long simulateFillAmount(GasStack gas, long maxAmount, long sourcePressurePa) {
        return fillWithinLimit(gas, maxAmount, sourcePressurePa, GasAction.SIMULATE);
    }

    public long executeFill(GasStack gas, long maxAmount, long sourcePressurePa) {
        return fillWithinLimit(gas, maxAmount, sourcePressurePa, GasAction.EXECUTE);
    }

    public long restoreDrainedGas(GasStack gas) {
        if (gas.isEmpty()) {
            return 0;
        }

        long restored = access.restore(gas, GasAction.EXECUTE);
        return Mth.clamp(restored, 0, gas.getAmount());
    }

    GasStack copyGasUnit() {
        GasStack stored = getGasStack();
        if (stored.isEmpty()) {
            return GasStack.EMPTY;
        }

        if (findPipeTank() == null) {
            return stored.copyWithAmount(1);
        }

        stored.setAmount(1);
        return stored;
    }

    GasStack getConflictingGas(GasStack incoming) {
        PipeTank pipe = findPipeTank();
        if (pipe != null) {
            if (pipe.isEmpty() || pipe.matchesGas(incoming)) {
                return GasStack.EMPTY;
            }

            return pipe.getGasStack();
        }

        GasStack stored = getGasStack();
        if (stored.isEmpty() || GasStack.isSameGasSameComponents(stored, incoming)) {
            return GasStack.EMPTY;
        }

        return stored;
    }

    boolean lacksExactDrainRecovery() {
        return access.lacksExactDrainRecovery();
    }

    long executeAtomicDrain(GasStack gas, long amount) {
        GasStack drained = access.drain(gas, amount, GasAction.EXECUTE);
        if (drained.isEmpty()) {
            return 0;
        }

        long drainedAmount = drained.getAmount();
        if (drainedAmount > amount || !GasStack.isSameGasSameComponents(drained, gas)) {
            throw new IllegalStateException("The gas source returned a different gas or exceeded the requested " + amount + " GU.");
        }

        return drainedAmount;
    }

    long executeAtomicFill(GasStack gas, long amount, long sourcePressurePa) {
        long filled = fill(gas, amount, sourcePressurePa, GasAction.EXECUTE);
        if (filled < 0 || filled > amount) {
            throw new IllegalStateException("The gas destination reported " + filled + " GU after being offered " + amount + " GU.");
        }

        return filled;
    }

    @Nullable GasTransferSnapshot captureTransferSnapshot() {
        return switch (access) {
            case CompartmentAccess storage -> storage.compartment.captureTransferSnapshot();
            case BoundaryAccess boundary -> boundary.boundary.captureTransferSnapshot();
            default -> null;
        };
    }

    boolean isPipeContact() {
        return collision != null;
    }

    void resolveCollision(GasStack incoming, long amount) {
        if (collision == null) {
            throw new IllegalStateException("A collision requires a physical pipe inlet.");
        }

        GasStack stored = getConflictingGas(incoming);
        if (stored.isEmpty()) {
            return;
        }

        collision.accept(stored, incoming.copyWithAmount(amount));
    }

    @Nullable PipeTank findPipeTank() {
        if (access instanceof CompartmentAccess(GasPressureCompartment compartment) && compartment instanceof PipeTank pipe) {
            return pipe;
        }

        return null;
    }

    private long fillWithinLimit(GasStack gas, long maxAmount, long sourcePressurePa, GasAction action) {
        if (gas.isEmpty() || maxAmount <= 0) {
            return 0;
        }

        long filled = fill(gas, maxAmount, sourcePressurePa, action);
        return Mth.clamp(filled, 0, maxAmount);
    }

    private long fill(GasStack gas, long amount, long sourcePressurePa, GasAction action) {
        if (fillFilter != null && !fillFilter.test(gas)) {
            return 0;
        }

        PipeTank pipe = findPipeTank();
        if (pipe != null) {
            return pipe.fillAmount(gas, amount, action);
        }

        return access.fill(gas.copyWithAmount(amount), GasPressureLimits.clampToHardLimit(sourcePressurePa), action);
    }

    private interface Access {
        Object identityOwner();

        int identityTank();

        GasStack getGasStack();

        PressureModel getPressureModel();

        long getStoredAmount();

        long getVolume();

        long getMaxPressurePa();

        long getMaxAmount();

        boolean lacksExactDrainRecovery();

        double getDrainPressurePa(GasStack gas);

        double getFillPressurePa(GasStack gas);

        GasStack drain(GasStack gas, long maxAmount, GasAction action);

        long fill(GasStack gas, long sourcePressurePa, GasAction action);

        long restore(GasStack gas, GasAction action);
    }

    private record CompartmentAccess(GasPressureCompartment compartment) implements Access {
        private static double pressureExact(GasPressureCompartment compartment) {
            if (compartment.getPressureModel() == PressureModel.FIXED) {
                return Math.max(GasPressure.VACUUM_PA, compartment.getPressurePa());
            }

            return GasPressure.pressureExact(compartment.getStoredAmount(), compartment.getVolume());
        }

        @Override
        public Object identityOwner() {
            return compartment.getCompartmentIdentity();
        }

        @Override
        public int identityTank() {
            return 0;
        }

        @Override
        public GasStack getGasStack() {
            return compartment.getGasStack();
        }

        @Override
        public PressureModel getPressureModel() {
            return compartment.getPressureModel();
        }

        @Override
        public long getStoredAmount() {
            return compartment.getStoredAmount();
        }

        @Override
        public long getVolume() {
            return compartment.getVolume();
        }

        @Override
        public long getMaxPressurePa() {
            return compartment.getMaxPressurePa();
        }

        @Override
        public long getMaxAmount() {
            return compartment.getMaxAmount();
        }

        @Override
        public boolean lacksExactDrainRecovery() {
            return !compartment.supportsExactDrainRecovery();
        }

        @Override
        public double getDrainPressurePa(GasStack ignoredGas) {
            return pressureExact(compartment);
        }

        @Override
        public double getFillPressurePa(GasStack ignoredGas) {
            return pressureExact(compartment);
        }

        @Override
        public GasStack drain(GasStack gas, long maxAmount, GasAction action) {
            if (compartment instanceof PipeTank pipe) {
                if (!pipe.matchesGas(gas)) {
                    return GasStack.EMPTY;
                }

                return pipe.drain(maxAmount, action);
            }

            return compartment.drain(gas.copyWithAmount(maxAmount), action);
        }

        @Override
        public long fill(GasStack gas, long ignoredSourcePressurePa, GasAction action) {
            return compartment.fill(gas, action);
        }

        @Override
        public long restore(GasStack gas, GasAction action) {
            return compartment.restoreDrainedGas(gas, action);
        }
    }

    private static final class CanisterAccess implements Access {
        private final GasCanisterContainer canister;
        private final Object identityOwner;
        private final int tank;

        private CanisterAccess(GasCanisterContainer canister, int tank) {
            this.canister = canister;
            ItemStack container = canister.getContainer();
            identityOwner = container.isEmpty() ? canister : container;
            this.tank = tank;
        }

        @Override
        public Object identityOwner() {
            return identityOwner;
        }

        @Override
        public int identityTank() {
            return tank;
        }

        @Override
        public GasStack getGasStack() {
            return canister.getGasInTank(tank);
        }

        @Override
        public PressureModel getPressureModel() {
            return canister.getTankPressureModel(tank);
        }

        @Override
        public long getStoredAmount() {
            return canister.getGasInTank(tank).getAmount();
        }

        @Override
        public long getVolume() {
            return canister.getTankVolume(tank);
        }

        @Override
        public long getMaxPressurePa() {
            return canister.getTankMaxPressurePa(tank);
        }

        @Override
        public long getMaxAmount() {
            return canister.getTankMaxAmount(tank);
        }

        @Override
        public boolean lacksExactDrainRecovery() {
            return !canister.supportsExactDrainRecovery(tank);
        }

        @Override
        public double getDrainPressurePa(GasStack ignoredGas) {
            return pressureExact();
        }

        @Override
        public double getFillPressurePa(GasStack ignoredGas) {
            return pressureExact();
        }

        @Override
        public GasStack drain(GasStack gas, long maxAmount, GasAction action) {
            return canister.drain(tank, gas.copyWithAmount(maxAmount), action);
        }

        @Override
        public long fill(GasStack gas, long ignoredSourcePressurePa, GasAction action) {
            return canister.fill(tank, gas, action);
        }

        @Override
        public long restore(GasStack gas, GasAction action) {
            return canister.restoreDrainedGas(tank, gas, action);
        }

        private double pressureExact() {
            if (getPressureModel() == PressureModel.FIXED) {
                return Math.max(GasPressure.VACUUM_PA, canister.getTankPressurePa(tank));
            }

            return GasPressure.pressureExact(getStoredAmount(), getVolume());
        }
    }

    private record BoundaryAccess(GasPressureBoundary boundary) implements Access {
        @Override
        public Object identityOwner() {
            return boundary;
        }

        @Override
        public int identityTank() {
            return 0;
        }

        @Override
        public GasStack getGasStack() {
            return boundary.getGasInTank(0);
        }

        @Override
        public PressureModel getPressureModel() {
            return PressureModel.FIXED;
        }

        @Override
        public long getStoredAmount() {
            return boundary.getGasInTank(0).getAmount();
        }

        @Override
        public long getVolume() {
            return Long.MAX_VALUE;
        }

        @Override
        public long getMaxPressurePa() {
            return Long.MAX_VALUE;
        }

        @Override
        public long getMaxAmount() {
            return Long.MAX_VALUE;
        }

        @Override
        public boolean lacksExactDrainRecovery() {
            return !boundary.supportsExactDrainRecovery(0);
        }

        @Override
        public double getDrainPressurePa(GasStack gas) {
            return Math.max(GasPressure.VACUUM_PA, boundary.getDrainPressurePa(0, gas));
        }

        @Override
        public double getFillPressurePa(GasStack gas) {
            return Math.max(GasPressure.VACUUM_PA, boundary.getFillPressurePa(0, gas));
        }

        @Override
        public GasStack drain(GasStack gas, long maxAmount, GasAction action) {
            GasStack request = gas.copyWithAmount(maxAmount);
            GasStack drained = boundary.drain(request, action);
            if (!drained.isEmpty()) {
                return drained;
            }

            GasStack genericPreview = boundary.drain(maxAmount, GasAction.SIMULATE);
            if (genericPreview.isEmpty() || !GasStack.isSameGasSameComponents(genericPreview, gas)) {
                return GasStack.EMPTY;
            }

            if (action.execute()) {
                return boundary.drain(maxAmount, GasAction.EXECUTE);
            }

            return genericPreview;
        }

        @Override
        public long fill(GasStack gas, long sourcePressurePa, GasAction action) {
            return boundary.fillFromPressure(gas, sourcePressurePa, action);
        }

        @Override
        public long restore(GasStack gas, GasAction action) {
            return boundary.restoreDrainedGas(0, gas, action);
        }
    }
}
