package net.ty.createcraftedbeginning.content.end.endwarpgate;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;
import net.ty.createcraftedbeginning.mixin.common.accessor.DimensionDataStorageAccessor;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class GateStore extends SavedData {
    private static final String DATA_NAME = "createcraftedbeginning_end_warp_gates";
    private static final String COMPOUND_KEY_GATES = "Gates";
    private static final String COMPOUND_KEY_DIMENSION = "Dimension";
    private static final String COMPOUND_KEY_ORIGIN = "Origin";
    private static final String COMPOUND_KEY_AXIS = "Axis";
    private static final String COMPOUND_KEY_WIDTH = "Width";
    private static final String COMPOUND_KEY_HEIGHT = "Height";
    private static final String COMPOUND_KEY_SOURCE = "Source";
    private static final String COMPOUND_KEY_TARGET = "Target";
    private static final Factory<GateStore> FACTORY = new Factory<>(GateStore::new, GateStore::load);
    private static final Codec<Gate> FRAME = RecordCodecBuilder.create(instance -> instance.group(Level.RESOURCE_KEY_CODEC.fieldOf(COMPOUND_KEY_DIMENSION).forGetter(Gate::dimension), BlockPos.CODEC.fieldOf(COMPOUND_KEY_ORIGIN).forGetter(Gate::origin), Axis.CODEC.fieldOf(COMPOUND_KEY_AXIS).forGetter(Gate::axis), Codec.intRange(Gate.MIN_SIZE, Gate.MAX_SIZE).fieldOf(COMPOUND_KEY_WIDTH).forGetter(Gate::width), Codec.intRange(Gate.MIN_SIZE, Gate.MAX_SIZE).fieldOf(COMPOUND_KEY_HEIGHT).forGetter(Gate::height)).apply(instance, Gate::new));
    private static final Codec<List<Entry>> ENTRIES = RecordCodecBuilder.<Entry>create(instance -> instance.group(FRAME.fieldOf(COMPOUND_KEY_SOURCE).forGetter(Entry::source), FRAME.optionalFieldOf(COMPOUND_KEY_TARGET).forGetter(Entry::target)).apply(instance, Entry::new)).listOf();
    private final Map<ResourceKey<Level>, Map<ChunkPos, Set<Gate>>> index = new HashMap<>();
    private final Set<Gate> frames = new HashSet<>();
    private final Map<Gate, Gate> links = new HashMap<>();
    private final Map<ResourceKey<Level>, GateFrames> updates = new HashMap<>();

    static GateStore get(ServerLevel level) {
        DimensionDataStorage storage = level.getServer().overworld().getDataStorage();
        GateStore store = storage.get(FACTORY, DATA_NAME);
        if (store != null) {
            return store;
        }

        Path file = ((DimensionDataStorageAccessor) storage).ccb$getDataFile(DATA_NAME).toPath();
        if (!Files.notExists(file)) {
            throw new IllegalStateException("Failed to open the End Warp Gate data at '" + file + "'. Restore the file before restarting the server.");
        }

        store = new GateStore();
        storage.set(DATA_NAME, store);
        return store;
    }

    static GateStore load(CompoundTag tag, Provider registries) {
        GateStore store = new GateStore();
        for (Entry entry : ENTRIES.parse(NbtOps.INSTANCE, tag.get(COMPOUND_KEY_GATES)).getOrThrow()) {
            store.add(entry.source());
            entry.target().ifPresent(target -> store.bind(entry.source(), target));
        }
        store.setDirty(false);
        return store;
    }

    @Override
    public CompoundTag save(CompoundTag tag, Provider registries) {
        List<Entry> entries = frames.stream().filter(gate -> gate.dimension() == Level.OVERWORLD || !links.containsKey(gate)).map(gate -> new Entry(gate, Optional.ofNullable(links.get(gate)))).toList();
        tag.put(COMPOUND_KEY_GATES, ENTRIES.encodeStart(NbtOps.INSTANCE, entries).getOrThrow());
        return tag;
    }

    GateFrames updates(ServerLevel level) {
        return updates.computeIfAbsent(level.dimension(), ignored -> new GateFrames());
    }

    Set<Gate> in(ServerLevel level, ChunkPos chunk) {
        return index.getOrDefault(level.dimension(), Map.of()).getOrDefault(chunk, Set.of());
    }

    @Nullable Gate partner(Gate gate) {
        return links.get(gate);
    }

    boolean overlaps(ServerLevel level, Gate gate) {
        return !frames.contains(gate) && gate.chunks().anyMatch(chunk -> in(level, chunk).stream().anyMatch(gate::overlaps));
    }

    void add(Gate gate) {
        if (!frames.add(gate)) {
            return;
        }

        Map<ChunkPos, Set<Gate>> buckets = index.computeIfAbsent(gate.dimension(), ignored -> new HashMap<>());
        gate.chunks().forEach(chunk -> buckets.computeIfAbsent(chunk, ignored -> new HashSet<>()).add(gate));
        setDirty();
    }

    void remove(Gate gate) {
        if (!frames.remove(gate)) {
            return;
        }

        Map<ChunkPos, Set<Gate>> buckets = index.get(gate.dimension());
        gate.chunks().forEach(chunk -> {
            Set<Gate> bucket = buckets.get(chunk);
            bucket.remove(gate);
            if (!bucket.isEmpty()) {
                return;
            }

            buckets.remove(chunk);
        });
        setDirty();
    }

    void bind(Gate source, Gate target) {
        add(source);
        add(target);
        links.put(source, target);
        links.put(target, source);
        setDirty();
    }

    void unbind(Gate source, Gate target) {
        links.remove(source, target);
        links.remove(target, source);
        setDirty();
    }

    private record Entry(Gate source, Optional<Gate> target) {
    }
}
