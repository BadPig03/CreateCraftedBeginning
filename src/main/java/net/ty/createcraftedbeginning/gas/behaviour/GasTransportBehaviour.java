package net.ty.createcraftedbeginning.gas.behaviour;

import com.simibubi.create.content.contraptions.StructureTransform;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BehaviourType;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.createmod.catnip.data.Iterate;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.api.gas.GasCapabilities;
import net.ty.createcraftedbeginning.api.gas.GasPressure;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.api.gasreleasehandlers.GasReleaseHandlers;
import net.ty.createcraftedbeginning.gas.network.GasConnectable;
import net.ty.createcraftedbeginning.gas.network.custody.GasPipeConnection;
import net.ty.createcraftedbeginning.gas.network.segment.SegmentGasNetworkRuntime;
import net.ty.createcraftedbeginning.gas.release.GasReleaseRequest;
import net.ty.createcraftedbeginning.gas.visual.OpenPipeOutlinePacket;
import net.ty.createcraftedbeginning.registry.CCBTags.CCBBlockTags;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Optional;
import java.util.function.Predicate;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public abstract class GasTransportBehaviour extends BlockEntityBehaviour {
    public static final BehaviourType<GasTransportBehaviour> TYPE = new BehaviourType<>();

    private static final String COMPOUND_KEY_RETIRED_CONNECTIONS = "RetiredGasConnections";
    private static final int RETIRED_RECOVERY_INTERVAL = 20;
    private static final int OUTLINE_INTERVAL = 4;

    private @Nullable EnumMap<Direction, GasPipeConnection> savedConnections;
    private @Nullable ListTag retiredConnections;
    private @Nullable Map<Direction, OutlineSample> outlineSamples;
    private int retiredRecoveryTicks = RETIRED_RECOVERY_INTERVAL;
    private int pendingFaces;
    private long watchedUntil = Long.MIN_VALUE;
    private long inflowTick = Long.MIN_VALUE;
    private @Nullable List<GasStack> inflows;

    protected GasTransportBehaviour(SmartBlockEntity blockEntity) {
        super(blockEntity);
    }

    public static boolean isValidConnectionTarget(@Nullable Level level, BlockPos pos, BlockState state, Direction directionFromPipe) {
        if (level == null) {
            return false;
        }

        Direction localFace = directionFromPipe.getOpposite();
        return state.getBlock() instanceof GasConnectable component && component.canConnectOnFace(pos, state, localFace) || state.getDestroySpeed(level, pos) != -1 && (state.canBeReplaced() || CCBBlockTags.GAS_SOURCES.matches(state)) || GasCapabilities.hasBlockHandler(level, pos, localFace);
    }

    private static Throwable recordRemovalFailure(@Nullable Throwable first, Throwable failure) {
        if (first == null) {
            return failure;
        }

        if (first != failure) {
            first.addSuppressed(failure);
        }
        return first;
    }

    @Override
    public BehaviourType<?> getType() {
        return TYPE;
    }

    @Override
    public void initialize() {
        super.initialize();
        if (!(getWorld() instanceof ServerLevel level) || blockEntity.isVirtual()) {
            return;
        }

        SegmentGasNetworkRuntime.pipeLoaded(level, getPos(), blockEntity.getBlockState());
    }

    @Override
    public void tick() {
        super.tick();
        if (retiredConnections == null && pendingFaces == 0 || !(getWorld() instanceof ServerLevel level) || blockEntity.isVirtual() || --retiredRecoveryTicks > 0) {
            return;
        }

        retiredRecoveryTicks = RETIRED_RECOVERY_INTERVAL;
        recoverActiveConnections(level);
        if (retiredConnections == null) {
            return;
        }

        for (int index = retiredConnections.size() - 1; index >= 0; index--) {
            if (!GasPipeConnection.recoverRetired(level, blockEntity, retiredConnections.getCompound(index))) {
                continue;
            }

            retiredConnections.remove(index);
        }

        if (!retiredConnections.isEmpty()) {
            return;
        }

        retiredConnections = null;
    }

    @Override
    public void read(CompoundTag compoundTag, Provider provider, boolean clientPacket) {
        super.read(compoundTag, provider, clientPacket);
        if (clientPacket) {
            return;
        }

        int before = pendingFaces;
        pendingFaces = 0;
        savedConnections = null;
        for (Direction side : Iterate.directions) {
            GasPipeConnection connection = GasPipeConnection.read(compoundTag, side);
            if (connection == null) {
                continue;
            }

            if (savedConnections == null) {
                savedConnections = new EnumMap<>(Direction.class);
            }

            savedConnections.put(side, connection);
            if (connection.hasNoPendingTransfer()) {
                continue;
            }

            pendingFaces |= 1 << side.ordinal();
        }

        if (before != pendingFaces && getWorld() instanceof ServerLevel level && !blockEntity.isVirtual()) {
            SegmentGasNetworkRuntime.connectionChanged(level, getPos());
        }

        ListTag retired = compoundTag.getList(COMPOUND_KEY_RETIRED_CONNECTIONS, Tag.TAG_COMPOUND);
        retiredConnections = retired.isEmpty() ? null : retired.copy();
        retiredRecoveryTicks = RETIRED_RECOVERY_INTERVAL;
    }

    @Override
    public void write(CompoundTag compoundTag, Provider provider, boolean clientPacket) {
        super.write(compoundTag, provider, clientPacket);
        if (clientPacket) {
            return;
        }

        if (savedConnections != null) {
            for (GasPipeConnection connection : savedConnections.values()) {
                connection.write(compoundTag);
            }
        }

        if (retiredConnections == null) {
            return;
        }

        compoundTag.put(COMPOUND_KEY_RETIRED_CONNECTIONS, retiredConnections.copy());
    }

    public void showMouthOutline(ServerLevel level, Direction face, boolean exhaust, long pressurePa, GasStack moved) {
        if (moved.isEmpty()) {
            return;
        }

        if (outlineSamples == null) {
            outlineSamples = new EnumMap<>(Direction.class);
        }

        long now = level.getGameTime();
        OutlineSample previous = outlineSamples.get(face);
        if (previous != null && previous.exhaust == exhaust && now < previous.nextTick) {
            return;
        }

        if (exhaust && !GasReleaseHandlers.resolve(moved, pressurePa).shouldShowOutline()) {
            return;
        }

        Optional<Integer> releaseColor = exhaust ? Optional.of(moved.getHint()) : Optional.empty();
        OpenPipeOutlinePacket.send(level, getPos(), face, releaseColor, pressurePa, moved.getAmount());
        outlineSamples.put(face, new OutlineSample(now + OUTLINE_INTERVAL, exhaust));
    }

    public void writeRecoveryContacts(CompoundTag tag, ServerLevel level) {
        BlockPos ownerPos = getPos();
        if (savedConnections != null) {
            for (Direction side : savedConnections.keySet()) {
                GasPipeConnection.captureExternalSource(tag.getCompound(side.getName()), level, ownerPos, side);
            }
        }

        if (retiredConnections == null) {
            return;
        }

        ListTag retired = tag.getList(COMPOUND_KEY_RETIRED_CONNECTIONS, Tag.TAG_COMPOUND);
        for (int index = 0; index < retired.size(); index++) {
            GasPipeConnection.captureRetiredSource(retired.getCompound(index), level, ownerPos);
        }
    }

    public void transformConnections(StructureTransform transform) {
        transformConnections(transform, null);
    }

    public void transformConnections(StructureTransform transform, @Nullable ServerLevel stationaryOrigin) {
        if (savedConnections == null && retiredConnections == null) {
            return;
        }

        if (retiredConnections != null) {
            for (int index = 0; index < retiredConnections.size(); index++) {
                CompoundTag retired = retiredConnections.getCompound(index);
                if (stationaryOrigin != null) {
                    GasPipeConnection.captureRetiredSource(retired, stationaryOrigin, getPos());
                }
                GasPipeConnection.preventUnboundRefund(retired);
            }
        }

        if (savedConnections != null) {
            EnumMap<Direction, GasPipeConnection> transformed = new EnumMap<>(Direction.class);
            int pending = 0;
            for (Entry<Direction, GasPipeConnection> entry : savedConnections.entrySet()) {
                Direction target = transform.rotateFacing(transform.mirrorFacing(entry.getKey()));
                GasPipeConnection original = entry.getValue();
                if (stationaryOrigin != null) {
                    original.captureExternalSource(stationaryOrigin, getPos());
                }
                GasPipeConnection connection = original.onTransformedSide(target);
                transformed.put(target, connection);
                if (connection.hasNoPendingTransfer()) {
                    continue;
                }

                pending |= 1 << target.ordinal();
            }
            savedConnections = transformed;
            int previous = pendingFaces;
            pendingFaces = pending;
            if (previous != pending && getWorld() instanceof ServerLevel level && !blockEntity.isVirtual()) {
                SegmentGasNetworkRuntime.connectionChanged(level, getPos());
            }
        }
        blockEntity.setChanged();
    }

    public void showExhaustOutline(ServerLevel level, GasReleaseRequest request) {
        request.direction().ifPresent(face -> showMouthOutline(level, face, true, request.sourcePressurePa().orElse(GasPressure.REFERENCE_PRESSURE_PA), request.gas()));
    }

    public boolean watchIncoming(long now, Predicate<GasStack> filter) {
        watchedUntil = now + 1;
        List<GasStack> recordedInflows = inflows;
        return recordedInflows != null && inflowTick == now - 1 && recordedInflows.stream().anyMatch(filter);
    }

    public boolean watchesIncoming(long now) {
        return now <= watchedUntil;
    }

    public void recordIncoming(long now, GasStack gas) {
        if (!watchesIncoming(now) || gas.isEmpty()) {
            return;
        }

        List<GasStack> recordedInflows = inflows;
        if (recordedInflows == null) {
            recordedInflows = new ArrayList<>();
            inflows = recordedInflows;
        }

        if (inflowTick != now) {
            inflowTick = now;
            recordedInflows.clear();
        }

        recordedInflows.add(gas);
    }

    public void finalizePendingTransfersBeforeBlockRemoval() {
        if (!(getWorld() instanceof ServerLevel level)) {
            return;
        }

        BlockPos pos = getPos();
        ListTag retired = retiredConnections;
        Throwable first = null;
        if (savedConnections != null) {
            for (GasPipeConnection connection : savedConnections.values()) {
                try {
                    connection.finishRemoval(level, pos);
                }
                catch (RuntimeException | Error failure) {
                    first = recordRemovalFailure(first, failure);
                }
            }
        }

        if (retired != null) {
            for (int index = 0; index < retired.size(); index++) {
                try {
                    GasPipeConnection.finishRemoval(level, pos, retired.getCompound(index));
                }
                catch (RuntimeException | Error failure) {
                    first = recordRemovalFailure(first, failure);
                }
            }
        }

        if (first instanceof RuntimeException failure) {
            throw failure;
        }
        if (first instanceof Error failure) {
            throw failure;
        }
    }

    public int getPendingFaces() {
        return pendingFaces;
    }

    public abstract boolean canConnectOnFace(BlockState state, Direction direction);

    public abstract boolean isConnectionFaceEnabled(BlockState state, Direction direction);

    private void recoverActiveConnections(ServerLevel level) {
        if (pendingFaces == 0 || savedConnections == null) {
            return;
        }

        int before = pendingFaces;
        BlockState state = blockEntity.getBlockState();
        for (Direction side : Iterate.directions) {
            int bit = 1 << side.ordinal();
            if ((pendingFaces & bit) == 0 || !isConnectionFaceEnabled(state, side)) {
                continue;
            }

            GasPipeConnection connection = savedConnections.get(side);
            if (connection == null || !connection.recoverActive(level, blockEntity)) {
                continue;
            }

            pendingFaces &= ~bit;
        }

        if (pendingFaces == before) {
            return;
        }

        SegmentGasNetworkRuntime.connectionChanged(level, getPos());
    }

    private record OutlineSample(long nextTick, boolean exhaust) {}
}
