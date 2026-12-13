package net.ty.createcraftedbeginning.gas.network.segment;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.ty.createcraftedbeginning.api.atmosphere.AtmosphereState;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.gas.transfer.GasPressureTransferEndpoint;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.function.BooleanSupplier;
import java.util.function.ObjLongConsumer;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
interface AtmosphericPipeMouth {
    @Nullable AtmosphereState sampleIntake();

    long exhaustPressure(@Nullable GasStack gas);

    long refillRemainder(long now, GasPressureTransferEndpoint inventory, BlockPos destination, AtmosphereState atmosphere, long supplyPressurePa, BooleanSupplier connected, ObjLongConsumer<GasStack> receipt);
}
