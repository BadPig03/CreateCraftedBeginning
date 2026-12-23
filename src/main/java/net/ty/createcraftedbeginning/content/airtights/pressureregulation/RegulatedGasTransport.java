package net.ty.createcraftedbeginning.content.airtights.pressureregulation;

import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gasreleasehandlers.GasReleaseCause;
import net.ty.createcraftedbeginning.content.airtights.airtightpipe.PassivePipeTransportBehaviour;
import net.ty.createcraftedbeginning.gas.atmosphere.AtmosphereStateResolver;
import net.ty.createcraftedbeginning.gas.flow.GasFlowForces;
import net.ty.createcraftedbeginning.gas.release.GasReleaseRequest;
import net.ty.createcraftedbeginning.gas.release.GasReleaseService;
import net.ty.createcraftedbeginning.gas.release.GasReleaseState;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class RegulatedGasTransport extends PassivePipeTransportBehaviour {
    private static final String COMPOUND_KEY_EXHAUST = "RegulatorExhaust";

    private GasReleaseState exhaust = new GasReleaseState();
    private long flowTick = Long.MIN_VALUE;
    private long usedFlow;

    public RegulatedGasTransport(SmartBlockEntity owner) {
        super(owner);
    }

    @Override
    public void read(CompoundTag compoundTag, Provider provider, boolean clientPacket) {
        super.read(compoundTag, provider, clientPacket);
        if (clientPacket) {
            return;
        }

        exhaust = GasReleaseState.read(compoundTag.getCompound(COMPOUND_KEY_EXHAUST), provider);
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
        return direction.getAxis() == state.getValue(BlockStateProperties.FACING).getAxis();
    }

    long remainingFlow(long now, long limit) {
        long used = flowTick == now ? usedFlow : 0;
        return Math.max(0, limit - used);
    }

    void recordFlow(long now, long amount) {
        usedFlow = (flowTick == now ? usedFlow : 0) + amount;
        flowTick = now;
    }

    void release(ServerLevel level, GasStack gas, long sourcePressurePa) {
        BlockPos pos = getPos();
        long exhaustPressurePa = Math.max(sourcePressurePa, AtmosphereStateResolver.resolvePressurePa(level, pos));
        GasReleaseRequest request = GasReleaseRequest.radial(gas, pos, GasReleaseCause.ATMOSPHERIC_OUTLET, exhaustPressurePa);
        blockEntity.setChanged();
        GasReleaseService.release(level, request, exhaust, GasFlowForces::reliefOutline);
    }
}
