package net.ty.createcraftedbeginning.gas.network.segment.atmosphere;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.ty.createcraftedbeginning.api.atmosphere.AtmosphereState;
import net.ty.createcraftedbeginning.api.gas.GasAction;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gas.handler.GasTransferSnapshot;
import net.ty.createcraftedbeginning.api.gas.pressure.GasPressureBoundary;
import net.ty.createcraftedbeginning.gas.transfer.GasPressureTransferEndpoint;
import org.jetbrains.annotations.ApiStatus.Internal;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Internal
public final class AtmosphericSource implements GasPressureBoundary {
    private static final GasTransferSnapshot STATELESS_BOUNDARY = () -> {};

    private final GasStack gas;
    private final long pressurePa;

    private AtmosphericSource(GasStack gas, long pressurePa) {
        this.gas = gas;
        this.pressurePa = pressurePa;
    }

    public static GasPressureTransferEndpoint at(AtmosphereState state, long pressurePa) {
        return GasPressureTransferEndpoint.pressureBoundary(new AtmosphericSource(new GasStack(state.gas(), 1), pressurePa));
    }

    @Override
    public int getTanks() {
        return 1;
    }

    @Override
    public GasStack getGasInTank(int tank) {
        if (tank != 0) {
            return GasStack.EMPTY;
        }

        return gas.copy();
    }

    @Override
    public boolean isGasValid(int tank, GasStack resource) {
        return tank == 0 && GasStack.isSameGasSameComponents(gas, resource);
    }

    @Override
    public long getDrainPressurePa(int tank, GasStack resource) {
        if (!isGasValid(tank, resource)) {
            return 0;
        }

        return pressurePa;
    }

    @Override
    public GasStack drain(GasStack resource, GasAction action) {
        if (!isGasValid(0, resource)) {
            return GasStack.EMPTY;
        }

        return resource.copy();
    }

    @Override
    public GasStack drain(long maxDrain, GasAction action) {
        return gas.copyWithAmount(maxDrain);
    }

    @Override
    public long fill(GasStack resource, GasAction action) {
        return 0;
    }

    @Override
    public boolean supportsExactDrainRecovery(int tank) {
        return tank == 0;
    }

    @Override
    public long restoreDrainedGas(int tank, GasStack resource, GasAction action) {
        if (!isGasValid(tank, resource)) {
            return 0;
        }

        return resource.getAmount();
    }

    @Override
    public GasTransferSnapshot captureTransferSnapshot() {
        return STATELESS_BOUNDARY;
    }
}
