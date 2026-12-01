package net.ty.createcraftedbeginning.content.airtights.creativeairtighttank;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkEvent.Load;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.api.gas.GasStack;
import net.ty.createcraftedbeginning.gas.multiblock.GasTankMultiblockConnectivity;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.HashMap;
import java.util.Map;
import java.util.Map.Entry;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@EventBusSubscriber(modid = CCBAPI.MOD_ID)
final class CreativeAirtightTankPendingSplits extends SavedData {
    private static final String DATA_NAME = "createcraftedbeginning_creative_tank_splits";
    private static final String COMPOUND_KEY_PARTS = "Parts";
    private static final String COMPOUND_KEY_POS = "Pos";
    private static final String COMPOUND_KEY_CONTROLLER = "Controller";
    private static final String COMPOUND_KEY_GAS = "Gas";
    private static final String COMPOUND_KEY_PRESSURE = "Pressure";
    private static final Factory<CreativeAirtightTankPendingSplits> FACTORY = new Factory<>(CreativeAirtightTankPendingSplits::new, CreativeAirtightTankPendingSplits::load);

    private final Map<ChunkPos, Map<BlockPos, Split>> chunks = new HashMap<>();

    static void defer(ServerLevel level, CreativeAirtightTankBlockEntity part, BlockPos unavailable) {
        CreativeAirtightTankPendingSplits pending = level.getDataStorage().computeIfAbsent(FACTORY, DATA_NAME);
        Map<BlockPos, Split> entries = pending.chunks.computeIfAbsent(new ChunkPos(unavailable), ignored -> new HashMap<>());
        if (part.isController()) {
            entries.put(unavailable.immutable(), new Split(part.getBlockPos(), part.getTankInventory().getGasStack(), part.getFixedPressurePa()));
        }
        else {
            entries.putIfAbsent(unavailable.immutable(), new Split(unavailable.immutable(), GasStack.EMPTY, 0));
        }
        pending.setDirty();
    }

    static void restore(ServerLevel level, CreativeAirtightTankBlockEntity part) {
        Split split = take(level, part.getBlockPos());
        if (split == null || !split.controller.equals(part.getController())) {
            return;
        }

        if (part.isController()) {
            GasTankMultiblockConnectivity.splitMultiblock(part);
            return;
        }

        part.removeController(true);
        part.setLocalFixedPressurePa(split.pressure);
        part.setContainedGas(split.gas);
    }

    static void onRemoval(ServerLevel level, CreativeAirtightTankBlockEntity part) {
        Split split = take(level, part.getBlockPos());
        if (split != null && !part.isController() && split.controller.equals(part.getController())) {
            return;
        }

        GasTankMultiblockConnectivity.splitMultiblockOnRemoval(part, false);
    }

    @SubscribeEvent
    private static void onChunkLoad(Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getChunk() instanceof LevelChunk chunk)) {
            return;
        }

        CreativeAirtightTankPendingSplits pending = level.getDataStorage().get(FACTORY, DATA_NAME);
        if (pending == null) {
            return;
        }

        ChunkPos key = chunk.getPos();
        Map<BlockPos, Split> entries = pending.chunks.get(key);
        if (entries == null || !entries.keySet().removeIf(pos -> !(chunk.getBlockState(pos).getBlock() instanceof CreativeAirtightTankBlock))) {
            return;
        }

        if (entries.isEmpty()) {
            pending.chunks.remove(key);
        }
        pending.setDirty();
    }

    private static @Nullable Split take(ServerLevel level, BlockPos pos) {
        CreativeAirtightTankPendingSplits pending = level.getDataStorage().get(FACTORY, DATA_NAME);
        if (pending == null) {
            return null;
        }

        ChunkPos key = new ChunkPos(pos);
        Map<BlockPos, Split> entries = pending.chunks.get(key);
        if (entries == null) {
            return null;
        }

        Split split = entries.remove(pos);
        if (split == null) {
            return null;
        }

        if (entries.isEmpty()) {
            pending.chunks.remove(key);
        }
        pending.setDirty();
        return split;
    }

    private static CreativeAirtightTankPendingSplits load(CompoundTag tag, Provider provider) {
        CreativeAirtightTankPendingSplits pending = new CreativeAirtightTankPendingSplits();
        ListTag parts = tag.getList(COMPOUND_KEY_PARTS, Tag.TAG_COMPOUND);
        for (int i = 0; i < parts.size(); i++) {
            CompoundTag entry = parts.getCompound(i);
            BlockPos pos = BlockPos.of(entry.getLong(COMPOUND_KEY_POS));
            BlockPos controller = BlockPos.of(entry.getLong(COMPOUND_KEY_CONTROLLER));
            GasStack gas = GasStack.parseOptional(provider, entry.getCompound(COMPOUND_KEY_GAS));
            pending.chunks.computeIfAbsent(new ChunkPos(pos), ignored -> new HashMap<>()).put(pos, new Split(controller, gas, entry.getLong(COMPOUND_KEY_PRESSURE)));
        }
        return pending;
    }

    @Override
    public CompoundTag save(CompoundTag tag, Provider provider) {
        ListTag parts = new ListTag();
        for (Map<BlockPos, Split> entries : chunks.values()) {
            for (Entry<BlockPos, Split> part : entries.entrySet()) {
                Split split = part.getValue();
                CompoundTag entry = new CompoundTag();
                entry.putLong(COMPOUND_KEY_POS, part.getKey().asLong());
                entry.putLong(COMPOUND_KEY_CONTROLLER, split.controller.asLong());
                if (!part.getKey().equals(split.controller)) {
                    entry.put(COMPOUND_KEY_GAS, split.gas.saveOptional(provider));
                    entry.putLong(COMPOUND_KEY_PRESSURE, split.pressure);
                }
                parts.add(entry);
            }
        }
        tag.put(COMPOUND_KEY_PARTS, parts);
        return tag;
    }

    private record Split(BlockPos controller, GasStack gas, long pressure) {
    }
}
