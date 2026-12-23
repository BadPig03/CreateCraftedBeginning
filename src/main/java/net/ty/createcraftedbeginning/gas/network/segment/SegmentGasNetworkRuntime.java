package net.ty.createcraftedbeginning.gas.network.segment;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.DimensionDataStorage;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.content.airtights.airtightpump.AirtightPumpBlockEntity;
import net.ty.createcraftedbeginning.gas.network.segment.ledger.SegmentGasLedger;
import net.ty.createcraftedbeginning.gas.network.segment.ledger.SegmentGasLedgerReader;
import net.ty.createcraftedbeginning.mixin.common.accessor.DimensionDataStorageAccessor;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.nio.file.Path;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class SegmentGasNetworkRuntime {
    private static final String LEDGER_ID = "createcraftedbeginning_gas_network_ledger";
    private static final Map<ServerLevel, SegmentGasNetwork> ACTIVE_NETWORKS = new IdentityHashMap<>();

    private SegmentGasNetworkRuntime() {
    }

    public static void load(ServerLevel level) {
        if (ACTIVE_NETWORKS.containsKey(level)) {
            return;
        }

        DimensionDataStorage storage = level.getDataStorage();
        Path ledgerPath = ((DimensionDataStorageAccessor) storage).ccb$getDataFile(LEDGER_ID).toPath();
        SegmentGasLedger<PipePageStorage, PumpFaceChambers> ledger = SegmentGasLedgerReader.readOrCreate(ledgerPath, level.registryAccess(), () -> new SegmentGasLedger<>(PipePageStorage[]::new, PumpFaceChambers::new), PipePageStorage::load);
        storage.set(LEDGER_ID, ledger);
        ACTIVE_NETWORKS.put(level, new SegmentGasNetwork(level, ledger));
    }

    public static void unload(ServerLevel level) {
        ACTIVE_NETWORKS.remove(level);
    }

    public static void tick(ServerLevel level) {
        SegmentGasNetwork network = ACTIVE_NETWORKS.get(level);
        if (network == null) {
            return;
        }

        network.tick();
    }

    public static long pressurePaAt(ServerLevel level, BlockPos pos, Direction face) {
        SegmentGasNetwork network = ACTIVE_NETWORKS.get(level);
        if (network == null) {
            return SegmentGasNetwork.NO_PRESSURE_READING;
        }

        return network.pressurePaAt(pos, face);
    }

    @Internal
    public static @Nullable PipePressures readManometer(ServerLevel level, BlockPos pos) {
        SegmentGasNetwork network = ACTIVE_NETWORKS.get(level);
        if (network == null) {
            return null;
        }

        return network.readManometer(pos);
    }

    @Internal
    public static Optional<PipeContents> readPipeContents(ServerLevel level, BlockPos pos) {
        SegmentGasNetwork network = ACTIVE_NETWORKS.get(level);
        if (network == null) {
            return Optional.empty();
        }

        return network.readPipeContents(pos);
    }

    @Internal
    public static Optional<PipeContents> readPipeContents(ServerLevel level, BlockPos pos, Direction face) {
        SegmentGasNetwork network = ACTIVE_NETWORKS.get(level);
        if (network == null) {
            return Optional.empty();
        }

        return network.readPipeContents(pos, face);
    }

    @Internal
    public static boolean hasStraightPipeInflow(ServerLevel level, BlockPos pos, Predicate<GasStack> filter) {
        SegmentGasNetwork network = ACTIVE_NETWORKS.get(level);
        return network != null && network.hasStraightPipeInflow(pos, filter);
    }

    @Internal
    public static @Nullable PipeOutflow readPipeOutflow(ServerLevel level, BlockPos pos) {
        SegmentGasNetwork network = ACTIVE_NETWORKS.get(level);
        if (network == null) {
            return null;
        }

        return network.readPipeOutflow(pos);
    }

    public static void pipeLoaded(ServerLevel level, BlockPos pos, BlockState state) {
        SegmentGasNetwork network = ACTIVE_NETWORKS.get(level);
        if (network == null) {
            return;
        }

        network.pipeLoaded(pos, state);
    }

    public static void blockChanged(ServerLevel level, BlockPos pos, BlockState before, BlockState after) {
        SegmentGasNetwork network = ACTIVE_NETWORKS.get(level);
        if (network == null) {
            return;
        }

        network.blockChanged(pos, before, after);
    }

    public static void connectionChanged(ServerLevel level, BlockPos pos) {
        SegmentGasNetwork network = ACTIVE_NETWORKS.get(level);
        if (network == null) {
            return;
        }

        network.connectionChanged(pos);
    }

    public static void chunkChanged(ServerLevel level, long chunk) {
        SegmentGasNetwork network = ACTIVE_NETWORKS.get(level);
        if (network == null) {
            return;
        }

        network.chunkChanged(chunk);
    }

    public static void deviceControlChanged(ServerLevel level, BlockPos pos) {
        SegmentGasNetwork network = ACTIVE_NETWORKS.get(level);
        if (network == null) {
            return;
        }

        network.deviceControlChanged(pos);
    }

    public static void pumpFaceRemoved(ServerLevel level, AirtightPumpBlockEntity pump, Direction former) {
        SegmentGasNetwork network = ACTIVE_NETWORKS.get(level);
        if (network == null) {
            return;
        }

        network.pumpFaceRemoved(pump, former);
    }

    public static void clearCapturedPortReceipt(ServerLevel level, BlockPos pos, CompoundTag capturedData) {
        SegmentGasNetwork network = ACTIVE_NETWORKS.get(level);
        if (network == null) {
            return;
        }

        network.clearCapturedPortReceipt(pos, capturedData);
    }

    public static void portStorageChanged(ServerLevel level, BlockPos pos, Object storageIdentity) {
        SegmentGasNetwork network = ACTIVE_NETWORKS.get(level);
        if (network == null) {
            return;
        }

        network.portStorageChanged(pos, storageIdentity);
    }

    @Internal
    public record PipePressures(long minimumPa, long maximumPa) {
    }

    @Internal
    public record PipeOutflow(Axis axis, int offset, int cells, long lowIn, long highOut, long highIn, long lowOut, int halfOffset, int halfCells) {
        public PipeOutflow(Axis axis, int offset, int cells, long lowIn, long highOut, long highIn, long lowOut) {
            this(axis, offset, cells, lowIn, highOut, highIn, lowOut, 2 * offset, 2 * cells);
        }
    }

    @Internal
    public record PipeContents(GasStack gas, long cells, long volumeLiters) {
        public PipeContents(GasStack gas, long cells) {
            this(gas, cells, cells * LocalGasExchange.LITERS_PER_PIPE);
        }
    }
}
