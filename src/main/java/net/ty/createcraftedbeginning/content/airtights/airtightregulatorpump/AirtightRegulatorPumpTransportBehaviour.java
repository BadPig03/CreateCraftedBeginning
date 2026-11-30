package net.ty.createcraftedbeginning.content.airtights.airtightregulatorpump;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.gas.behaviour.GasTransportBehaviour;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class AirtightRegulatorPumpTransportBehaviour extends GasTransportBehaviour {
    private static final String COMPOUND_KEY_EXHAUST = "RegulatorExhaust";

    final AirtightRegulatorPumpExhaust exhaust;

    AirtightRegulatorPumpTransportBehaviour(AirtightRegulatorPumpBlockEntity regulatorPump) {
        super(regulatorPump);
        exhaust = new AirtightRegulatorPumpExhaust(regulatorPump);
    }

    @Override
    public void read(CompoundTag compoundTag, Provider provider, boolean clientPacket) {
        super.read(compoundTag, provider, clientPacket);
        if (clientPacket) {
            return;
        }

        exhaust.read(compoundTag.getCompound(COMPOUND_KEY_EXHAUST), provider);
    }

    @Override
    public void write(CompoundTag compoundTag, Provider provider, boolean clientPacket) {
        super.write(compoundTag, provider, clientPacket);
        if (clientPacket) {
            return;
        }

        compoundTag.put(COMPOUND_KEY_EXHAUST, exhaust.write(provider));
    }

    @Override
    public boolean canConnectOnFace(BlockState state, Direction direction) {
        return isConnectionFaceEnabled(state, direction);
    }

    @Override
    public boolean isConnectionFaceEnabled(BlockState state, Direction direction) {
        return direction.getAxis() == AirtightRegulatorPumpBlock.getOutputDirection(state).getAxis();
    }
}
