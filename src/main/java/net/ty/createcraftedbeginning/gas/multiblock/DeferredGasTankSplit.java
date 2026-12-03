package net.ty.createcraftedbeginning.gas.multiblock;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import javax.annotation.ParametersAreNonnullByDefault;

@FunctionalInterface
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public interface DeferredGasTankSplit {
    void deferSplit(ServerLevel level, BlockPos unavailable);
}
