package net.ty.createcraftedbeginning.content.airtights.airtightpump;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.content.airtights.airtightpipe.PassivePipeTransportBehaviour;
import net.ty.createcraftedbeginning.gas.release.GasReleaseRequest;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class AirtightPumpTransportBehaviour extends PassivePipeTransportBehaviour {
    AirtightPumpTransportBehaviour(AirtightPumpBlockEntity pump) {
        super(pump);
    }

    @Override
    public void releaseToAtmosphere(ServerLevel server, GasReleaseRequest request) {
        ((AirtightPumpBlockEntity) blockEntity).releaseExhaust(server, request);
    }

    @Override
    public boolean canConnectOnFace(BlockState state, Direction direction) {
        return isConnectionFaceEnabled(state, direction);
    }

    @Override
    public boolean isConnectionFaceEnabled(BlockState state, Direction direction) {
        return AirtightPumpBlock.isMechanicalPump(state) && state.getValue(AirtightPumpBlock.FACING).getAxis() == direction.getAxis();
    }
}
