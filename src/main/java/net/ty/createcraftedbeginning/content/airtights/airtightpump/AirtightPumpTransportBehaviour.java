package net.ty.createcraftedbeginning.content.airtights.airtightpump;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.gas.behaviour.GasTransportBehaviour;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class AirtightPumpTransportBehaviour extends GasTransportBehaviour {
    AirtightPumpTransportBehaviour(AirtightPumpBlockEntity pump) {
        super(pump);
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
