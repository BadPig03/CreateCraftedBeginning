package net.ty.createcraftedbeginning.content.airtights.smartairtightpipe;

import com.simibubi.create.content.contraptions.StructureTransform;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.content.airtights.airtightpipe.AbstractAirtightPipeBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.airtightpipe.AxisGasTransportBehaviour;
import net.ty.createcraftedbeginning.gas.behaviour.GasFilteringBehaviour;
import net.ty.createcraftedbeginning.gas.behaviour.GasTransportBehaviour;
import net.ty.createcraftedbeginning.gas.network.segment.SegmentGasNetworkRuntime;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class SmartAirtightPipeBlockEntity extends AbstractAirtightPipeBlockEntity {
    public SmartAirtightPipeBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    protected void addPipeBehaviours(List<BlockEntityBehaviour> behaviours) {
        behaviours.add(new GasFilteringBehaviour(this, new SmartAirtightPipeFilterSlot()).withCallback(filter -> {
            if (!(level instanceof ServerLevel server)) {
                return;
            }

            SegmentGasNetworkRuntime.deviceControlChanged(server, worldPosition);
        }));
    }

    @Override
    protected GasTransportBehaviour createTransportBehaviour() {
        return new AxisGasTransportBehaviour(this);
    }

    @Override
    protected void write(CompoundTag tag, Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (clientPacket || !(level instanceof ServerLevel server)) {
            return;
        }

        getBehaviour(GasTransportBehaviour.TYPE).writeRecoveryContacts(tag, server);
    }

    @Override
    public void transform(BlockEntity entity, StructureTransform transform) {
        transformPorts(transform, null);
    }

    void transformPorts(StructureTransform transform, @Nullable ServerLevel stationaryOrigin) {
        super.transform(this, transform);
        getBehaviour(GasTransportBehaviour.TYPE).transformConnections(transform, stationaryOrigin);
    }
}
