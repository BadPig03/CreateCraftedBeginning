package net.ty.createcraftedbeginning.gas.network.segment;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.gas.network.segment.routing.GasDevicePath;
import net.ty.createcraftedbeginning.gas.transfer.GasPressureTransferEndpoint;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleToLongFunction;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
record PipeTerminal(GasPressureTransferEndpoint port, @Nullable GasDevicePath path, BooleanSupplier current, DoubleToLongFunction limit, Receipt receipt, BlockPos position, @Nullable Object receiver) {
    static final DoubleToLongFunction UNLIMITED = pressure -> Long.MAX_VALUE;

    @FunctionalInterface
    interface Provider {
        @Nullable PipeTerminal quote(long now, @Nullable GasStack gas);
    }

    @FunctionalInterface
    interface Receipt {
        void record(GasStack gas, long amount, long pressurePa);
    }
}
