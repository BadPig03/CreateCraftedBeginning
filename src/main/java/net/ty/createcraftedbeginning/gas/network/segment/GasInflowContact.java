package net.ty.createcraftedbeginning.gas.network.segment;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.gas.behaviour.GasTransportBehaviour;
import net.ty.createcraftedbeginning.gas.network.GasConnectionResolver;
import net.ty.createcraftedbeginning.gas.network.segment.LocalGasExchange.FlowObservation;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
record GasInflowContact(LocalGasNode firstNode, @Nullable GasTransportBehaviour firstReceiver, @Nullable GasTransportBehaviour lastReceiver) implements FlowObservation {
    static GasInflowContact forEndpoints(ServerLevel level, LocalGasNode firstNode, BlockPos firstPos, @Nullable BlockPos lastPos) {
        GasTransportBehaviour first = GasConnectionResolver.getTransportBehaviour(level, firstPos);
        GasTransportBehaviour last = lastPos == null ? null : GasConnectionResolver.getTransportBehaviour(level, lastPos);
        return new GasInflowContact(firstNode, first, last);
    }

    @Override
    public void record(long now, LocalGasNode target, GasStack gas, long confirmedGu) {
        if (gas.isEmpty()) {
            return;
        }

        GasTransportBehaviour receiver = target == firstNode ? firstReceiver : lastReceiver;
        if (receiver == null || !receiver.watchesIncoming(now)) {
            return;
        }

        receiver.recordIncoming(now, gas.copyWithAmount(confirmedGu));
    }
}
