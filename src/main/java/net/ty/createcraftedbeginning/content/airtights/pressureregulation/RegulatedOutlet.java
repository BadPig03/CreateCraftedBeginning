package net.ty.createcraftedbeginning.content.airtights.pressureregulation;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.api.gas.GasStack;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public interface RegulatedOutlet {
    BlockPos getBlockPos();

    BlockState getBlockState();

    long getReliefPressurePa();

    long getFlowRateLimit();

    RegulatedGasTransport getRegulatedTransport();

    default long remainingFlow(long now) {
        return getRegulatedTransport().remainingFlow(now, getFlowRateLimit());
    }

    default void recordFlow(long now, long amount) {
        getRegulatedTransport().recordFlow(now, amount);
    }

    default void releaseExhaust(ServerLevel level, GasStack gas, long sourcePressurePa) {
        getRegulatedTransport().release(level, gas, sourcePressurePa);
    }
}
