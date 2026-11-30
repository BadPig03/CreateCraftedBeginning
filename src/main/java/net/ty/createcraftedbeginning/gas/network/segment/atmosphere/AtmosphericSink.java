package net.ty.createcraftedbeginning.gas.network.segment.atmosphere;

import net.minecraft.MethodsReturnNonnullByDefault;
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
public final class AtmosphericSink implements GasPressureBoundary {
    private final long fillPressurePa;

    private AtmosphericSink(long fillPressurePa) {
        this.fillPressurePa = fillPressurePa;
    }

    public static GasPressureTransferEndpoint at(long fillPressurePa) {
        return GasPressureTransferEndpoint.pressureBoundary(new AtmosphericSink(fillPressurePa));
    }

    @Override
    public int getTanks() {
        return 1;
    }

    @Override
    public GasStack getGasInTank(int tank) {
        return GasStack.EMPTY;
    }

    @Override
    public boolean isGasValid(int tank, GasStack gas) {
        return tank == 0 && !gas.isEmpty();
    }

    @Override
    public long getFillPressurePa(int tank, GasStack gas) {
        return fillPressurePa;
    }

    @Override
    public long fill(GasStack gas, GasAction action) {
        return gas.getAmount();
    }

    @Override
    public GasStack drain(long limit, GasAction action) {
        return GasStack.EMPTY;
    }

    @Override
    public GasStack drain(GasStack gas, GasAction action) {
        return GasStack.EMPTY;
    }

    @Override
    public GasTransferSnapshot captureTransferSnapshot() {
        return () -> {};
    }
}
