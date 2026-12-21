package net.ty.createcraftedbeginning.content.airtights.airtighthandhelddrill;

import com.simibubi.create.content.logistics.filter.FilterItemStack;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.ty.createcraftedbeginning.content.airtights.airtighthandhelddrill.upgrades.OreVisionUpgrade;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayDeque;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.Predicate;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class DrillOreVisionScan {
    private static final int BLOCKS_PER_TICK = 8192;

    private final ClientLevel level;
    private final FilterItemStack filter;
    private final Map<BlockState, Boolean> matches = new IdentityHashMap<>();
    private final Predicate<BlockState> accepts = this::matchesFilter;
    private final Long2ObjectMap<Slice> sections = new Long2ObjectOpenHashMap<>();
    private final ArrayDeque<Slice> work = new ArrayDeque<>();
    private final DrillOreVisionLines lines;
    private @Nullable BlockPos center;

    DrillOreVisionScan(ClientLevel level, ItemStack sample, DrillOreVisionLines lines) {
        this.level = level;
        filter = FilterItemStack.of(sample.copy());
        this.lines = lines;
    }

    void tick(BlockPos origin) {
        boolean moved = !origin.equals(center);
        if (moved) {
            center = origin;
            sections.values().removeIf(slice -> slice.leaveRange(origin));
        }
        updateChunks(origin, moved);

        int budget = BLOCKS_PER_TICK;
        while (budget > 0 && !work.isEmpty()) {
            Slice slice = work.removeFirst();
            budget = slice.scan(budget);
            if (!slice.mask.hasWork()) {
                continue;
            }

            work.addLast(slice);
        }
        lines.rebuild();
    }

    void blockChanged(BlockPos pos) {
        Slice slice = sections.get(SectionPos.asLong(pos));
        if (slice == null) {
            return;
        }

        boolean queued = slice.mask.hasWork();
        slice.mask.invalidate(pos.getX(), pos.getY(), pos.getZ());
        if (queued || !slice.mask.hasWork()) {
            return;
        }

        work.addLast(slice);
    }

    void chunkLoaded(ChunkPos pos) {
        sections.values().removeIf(slice -> slice.replaceChunk(pos));
    }

    private boolean matchesFilter(BlockState state) {
        return !state.isAir() && matches.computeIfAbsent(state, candidate -> AirtightHandheldDrillMiningContext.matchesFilter(level, candidate, filter));
    }

    private void updateChunks(BlockPos origin, boolean moved) {
        int minY = Math.max(level.getMinSection(), origin.getY() - OreVisionUpgrade.RADIUS >> SectionPos.SECTION_BITS);
        int maxY = Math.min(level.getMaxSection() - 1, origin.getY() + OreVisionUpgrade.RADIUS >> SectionPos.SECTION_BITS);
        int minX = origin.getX() - OreVisionUpgrade.RADIUS >> SectionPos.SECTION_BITS;
        int maxX = origin.getX() + OreVisionUpgrade.RADIUS >> SectionPos.SECTION_BITS;
        int minZ = origin.getZ() - OreVisionUpgrade.RADIUS >> SectionPos.SECTION_BITS;
        int maxZ = origin.getZ() + OreVisionUpgrade.RADIUS >> SectionPos.SECTION_BITS;
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                LevelChunk chunk = level.getChunkSource().getChunk(x, z, ChunkStatus.FULL, false);
                for (int y = minY; y <= maxY; y++) {
                    long key = SectionPos.asLong(x, y, z);
                    Slice slice = sections.get(key);
                    if (chunk == null) {
                        if (slice != null) {
                            sections.remove(key);
                            slice.discard();
                        }
                        continue;
                    }

                    LevelChunkSection source = chunk.getSection(level.getSectionIndexFromSectionY(y));
                    if (slice == null || slice.source != source) {
                        if (slice != null) {
                            slice.discard();
                        }
                        slice = new Slice(x, y, z, source);
                        sections.put(key, slice);
                    }
                    else if (!moved) {
                        continue;
                    }

                    slice.move(origin);
                }
            }
        }
    }

    private final class Slice {
        private final int x;
        private final int y;
        private final int z;
        private final LevelChunkSection source;
        private final DrillOreVisionSection mask;

        private Slice(int x, int y, int z, LevelChunkSection source) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.source = source;
            mask = new DrillOreVisionSection(x << SectionPos.SECTION_BITS, y << SectionPos.SECTION_BITS, z << SectionPos.SECTION_BITS, lines);
        }

        private static boolean inRange(int section, int coordinate) {
            int start = section << SectionPos.SECTION_BITS;
            return start <= coordinate + OreVisionUpgrade.RADIUS && start + SectionPos.SECTION_MAX_INDEX >= coordinate - OreVisionUpgrade.RADIUS;
        }

        private boolean leaveRange(BlockPos origin) {
            if (inRange(x, origin.getX()) && inRange(y, origin.getY()) && inRange(z, origin.getZ())) {
                return false;
            }

            discard();
            return true;
        }

        private boolean replaceChunk(ChunkPos pos) {
            if (x != pos.x || z != pos.z) {
                return false;
            }

            discard();
            return true;
        }

        private void move(BlockPos origin) {
            boolean queued = mask.hasWork();
            mask.move(origin.getX(), origin.getY(), origin.getZ());
            if (queued == mask.hasWork()) {
                return;
            }

            if (queued) {
                work.remove(this);
                return;
            }

            work.addLast(this);
        }

        private void discard() {
            if (mask.hasWork()) {
                work.remove(this);
            }
            mask.discard();
        }

        private int scan(int budget) {
            if (source.hasOnlyAir() || !source.maybeHas(accepts)) {
                mask.discard();
                return budget;
            }

            return mask.scan(budget, cell -> matchesFilter(source.getBlockState(cell & SectionPos.SECTION_MASK, cell >> DrillOreVisionSection.CELL_Y_SHIFT, cell >> SectionPos.SECTION_BITS & SectionPos.SECTION_MASK)));
        }
    }
}
