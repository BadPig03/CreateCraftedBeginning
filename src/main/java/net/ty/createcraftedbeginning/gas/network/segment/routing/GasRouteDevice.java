package net.ty.createcraftedbeginning.gas.network.segment.routing;

import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.content.airtights.airtightcheckvalve.AirtightCheckValveBlock;
import net.ty.createcraftedbeginning.content.airtights.airtightcheckvalve.AirtightCheckValveBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.airtightmeters.AbstractAirtightMeterBlock;
import net.ty.createcraftedbeginning.content.airtights.airtightmeters.AirtightFlowmeterBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.airtightpressurereducingvalve.AirtightPressureReducingValveBlock;
import net.ty.createcraftedbeginning.content.airtights.airtightpressurereducingvalve.AirtightPressureReducingValveBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.airtightpump.AirtightPumpBlock;
import net.ty.createcraftedbeginning.content.airtights.airtightpump.AirtightPumpBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.airtightregulatorpump.AirtightRegulatorPumpBlock;
import net.ty.createcraftedbeginning.content.airtights.airtightregulatorpump.AirtightRegulatorPumpBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.airtightvalve.AirtightValveBlock;
import net.ty.createcraftedbeginning.content.airtights.airtightvalve.AirtightValveBlockEntity;
import net.ty.createcraftedbeginning.content.airtights.smartairtightpipe.SmartAirtightPipeBlock;
import net.ty.createcraftedbeginning.content.airtights.smartairtightpipe.SmartAirtightPipeBlockEntity;
import net.ty.createcraftedbeginning.gas.behaviour.GasFilteringBehaviour;
import net.ty.createcraftedbeginning.gas.behaviour.GasTransportBehaviour;
import net.ty.createcraftedbeginning.gas.network.GasNetworkChunks;
import net.ty.createcraftedbeginning.gas.transfer.GasPressureTransferService;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Internal
public record GasRouteDevice(BlockEntity entity, GasTransportBehaviour transport, Direction positiveFace) {
    private static final Direction[] POSITIVE_FACES = {Direction.EAST, Direction.UP, Direction.SOUTH};

    public static boolean isInlineDevice(Block block) {
        return block instanceof AirtightValveBlock || AirtightPumpBlock.isMechanicalPump(block) || block instanceof AirtightRegulatorPumpBlock || block instanceof AirtightPressureReducingValveBlock || block instanceof AirtightCheckValveBlock || block instanceof SmartAirtightPipeBlock || block instanceof AbstractAirtightMeterBlock<?>;
    }

    static @Nullable GasRouteDevice findAt(ServerLevel level, BlockPos pos) {
        if (!GasNetworkChunks.isLoaded(level, pos)) {
            return null;
        }

        BlockState state = level.getBlockState(pos);
        if (!isInlineDevice(state.getBlock())) {
            return null;
        }

        BlockEntity entity = level.getBlockEntity(pos);
        if (entity == null || entity.isRemoved()) {
            return null;
        }

        GasTransportBehaviour transport = BlockEntityBehaviour.get(entity, GasTransportBehaviour.TYPE);
        if (transport == null) {
            return null;
        }

        for (Direction face : POSITIVE_FACES) {
            if (!hasAxialFaces(transport, state, face)) {
                continue;
            }

            return new GasRouteDevice(entity, transport, face);
        }

        return null;
    }

    private static boolean hasAxialFaces(GasTransportBehaviour transport, BlockState state, Direction positiveFace) {
        return transport.isConnectionFaceEnabled(state, positiveFace) && transport.isConnectionFaceEnabled(state, positiveFace.getOpposite());
    }

    public BlockPos pos() {
        return entity.getBlockPos();
    }

    public boolean isContactUnavailable(ServerLevel level) {
        BlockPos pos = pos();
        if (!GasNetworkChunks.isLoaded(level, pos) || level.getBlockEntity(pos) != entity || entity.isRemoved() || transport.getPendingFaces() != 0) {
            return true;
        }

        return !hasAxialFaces(transport, level.getBlockState(pos), positiveFace);
    }

    public @Nullable Direction pumpOutputFace() {
        if (entity instanceof AirtightPumpBlockEntity) {
            return entity.getBlockState().getValue(AirtightPumpBlock.FACING);
        }

        if (entity instanceof AirtightRegulatorPumpBlockEntity) {
            return AirtightRegulatorPumpBlock.getOutputDirection(entity.getBlockState());
        }

        return null;
    }

    public @Nullable Direction pressureStageOutput() {
        if (entity instanceof AirtightPressureReducingValveBlockEntity) {
            return AirtightPressureReducingValveBlock.getOutputDirection(entity.getBlockState());
        }

        return pumpOutputFace();
    }

    boolean isFlowBlockedByCheckValve(Direction flow) {
        return entity instanceof AirtightCheckValveBlockEntity check && AirtightCheckValveBlock.getOutputDirection(check.getBlockState()) != flow;
    }

    boolean allowsFlow(Direction flow, GasStack gas) {
        if (entity instanceof AirtightValveBlockEntity valve) {
            return valve.isOpen();
        }

        if (isFlowBlockedByCheckValve(flow)) {
            return false;
        }

        if (entity instanceof SmartAirtightPipeBlockEntity smart) {
            GasFilteringBehaviour filter = smart.getBehaviour(GasFilteringBehaviour.TYPE);
            return filter != null && filter.test(gas);
        }

        return true;
    }

    void recordConfirmedFlow(long now, GasStack gas, long confirmedGu) {
        if (entity instanceof AirtightFlowmeterBlockEntity meter) {
            GasPressureTransferService.settleConfirmedDelivery(confirmedGu, amount -> meter.recordThroughput(now, amount), amount -> recordObservedInflow(now, gas, amount));
            return;
        }

        recordObservedInflow(now, gas, confirmedGu);
    }

    private void recordObservedInflow(long now, GasStack gas, long confirmedGu) {
        if (gas.isEmpty() || !transport.watchesIncoming(now)) {
            return;
        }

        transport.recordIncoming(now, gas.copyWithAmount(confirmedGu));
    }
}
