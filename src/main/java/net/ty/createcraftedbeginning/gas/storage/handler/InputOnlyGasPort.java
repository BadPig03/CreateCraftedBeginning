package net.ty.createcraftedbeginning.gas.storage.handler;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.ty.createcraftedbeginning.api.gas.GasAction;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gas.handler.GasStorageHandler;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class InputOnlyGasPort extends CombinedGasStorageHandler {
    private final GasStorageHandler input;

    public InputOnlyGasPort(GasStorageHandler input) {
        super(input);
        this.input = input;
    }

    @Override
    public long fill(GasStack resource, GasAction action) {
        return input.fill(resource, action);
    }

    @Override
    public AtomicFillResult tryFillAtomically(List<GasStack> resources, GasAction action) {
        return input.tryFillAtomically(resources, action);
    }

    @Override
    public AtomicFillResult tryFillAtomicallyFromPressure(List<GasStack> resources, long sourcePressurePa, GasAction action) {
        return input.tryFillAtomicallyFromPressure(resources, sourcePressurePa, action);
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
    protected boolean canDrainPressureCompartment(int tank) {
        return false;
    }
}
