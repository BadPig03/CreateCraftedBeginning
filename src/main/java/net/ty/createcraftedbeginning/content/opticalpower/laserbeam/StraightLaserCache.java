package net.ty.createcraftedbeginning.content.opticalpower.laserbeam;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserBeam.Launch;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Fold;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Leg;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Reflection;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Stop;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Transmission;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserSectionChanges.Watch;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.TaperedLaserQuery.Stationary;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class StraightLaserCache {
    private static final double MAX_HALF_EXTENT = 1.4142135623730951 * StraightLaserQuery.HALF_WIDTH;

    private final int transparencyRevision = LaserTransparency.revision();
    private final ServerLevel level;
    private final LaserBeamTracker owner;
    private final @Nullable StraightLaserRuntime runtime;
    private final BlockPos origin;
    private final Direction facing;
    private final int range;
    final StraightLaserHit hit;
    final @Nullable Launch launch;
    private final List<Watch> watches = new ArrayList<>();
    private final List<Column> columns = new ArrayList<>();

    private @Nullable Redirect redirect;
    private @Nullable List<Stationary> prefix;
    private int terminalIndex;

    StraightLaserCache(ServerLevel level, BlockPos origin, Direction facing, int range, StraightLaserHit hit, LaserBeamTracker owner, @Nullable StraightLaserRuntime runtime, @Nullable Launch launch) {
        this.launch = launch;
        this.level = level;
        this.owner = owner;
        this.runtime = runtime;
        this.origin = origin.immutable();
        this.facing = facing;
        this.range = range;
        this.hit = hit;
        if (launch != null) {
            LongOpenHashSet watched = new LongOpenHashSet();
            watchLeg(launch.start(), hit.center(), watched);
            watchOptics(hit, watched, null);
            return;
        }

        int padding = StraightLaserQuery.OWNER_PADDING;
        BlockPos start = origin.relative(facing, -padding);
        BlockPos end = origin.relative(facing, StraightLaserQuery.lastOwnerStep(hit.distance()));
        int padX = facing.getStepX() == 0 ? padding : 0;
        int padY = facing.getStepY() == 0 ? padding : 0;
        int padZ = facing.getStepZ() == 0 ? padding : 0;
        BlockPos min = BlockPos.min(start, end).offset(-padX, -padY, -padZ);
        BlockPos max = BlockPos.max(start, end).offset(padX, padY, padZ);
        if (hit.outgoing() == null) {
            watch(min, max, null);
            return;
        }

        LongOpenHashSet watched = new LongOpenHashSet();
        watch(min, max, watched);
        watchOptics(hit, watched, null);
    }

    private static Vec3 transverseExtent(Vec3 direction, Vec3 transverse) {
        Vec3 other = direction.cross(transverse);
        return new Vec3(Math.abs(transverse.x) + Math.abs(other.x), Math.abs(transverse.y) + Math.abs(other.y), Math.abs(transverse.z) + Math.abs(other.z));
    }

    List<Stationary> prefix() {
        if (prefix == null) {
            prefix = new ArrayList<>();
            StraightLaserHit terminal = hit;
            for (Leg leg = terminal.outgoing(); leg != null; leg = terminal.outgoing()) {
                terminal = leg.end();
                terminalIndex++;
            }
            if (terminal.reason() != Stop.BLOCK) {
                terminalIndex = Integer.MAX_VALUE;
            }
        }
        else if (prefix.size() > terminalIndex && !prefix.get(terminalIndex).candidates().detectors().isEmpty()) {
            prefix.subList(terminalIndex, prefix.size()).clear();
        }
        return prefix;
    }

    boolean tagsChanged() {
        return transparencyRevision != LaserTransparency.revision();
    }

    boolean matches(ServerLevel level, BlockPos pos, Direction facing, int range) {
        if (this.level != level || this.facing != facing || this.range != range || !origin.equals(pos) || tagsChanged()) {
            return false;
        }

        for (Watch watch : watches) {
            if (watch.isDirty()) {
                return false;
            }
        }

        ServerChunkCache chunks = level.getChunkSource();
        for (Column column : columns) {
            if (!column.matches(chunks)) {
                return false;
            }
        }

        return true;
    }

    void redirect(@Nullable StraightLaserHit turn, @Nullable Reflection incoming, boolean extendDirect) {
        if (redirect != null) {
            if (redirect.extendDirect() == extendDirect && redirect.path().equals(turn)) {
                return;
            }

            while (watches.size() > redirect.firstWatch()) {
                watches.removeLast().remove();
            }
            while (columns.size() > redirect.firstColumn()) {
                Column column = columns.removeLast();
                if (runtime == null) {
                    continue;
                }

                runtime.unwatch(ChunkPos.asLong(column.x(), column.z()), owner);
            }
            redirect = null;
        }
        if (turn == null) {
            return;
        }

        redirect = new Redirect(turn, watches.size(), columns.size(), extendDirect);
        LongOpenHashSet covered = new LongOpenHashSet();
        for (Column column : columns) {
            covered.add(ChunkPos.asLong(column.x(), column.z()));
        }
        if (extendDirect) {
            watchLeg(hit.center(), turn.center(), covered);
        }
        watchOptics(turn, covered, incoming);
    }

    void remove() {
        for (Watch watch : watches) {
            watch.remove();
        }
        if (runtime == null) {
            return;
        }

        for (Column column : columns) {
            runtime.unwatch(ChunkPos.asLong(column.x(), column.z()), owner);
        }
    }

    private void watchOptics(StraightLaserHit path, LongOpenHashSet watched, @Nullable Reflection incoming) {
        Vec3 startPoint = path.center();
        Vec3 direction;
        Vec3 extent;
        if (incoming != null) {
            direction = incoming.redirectDirection();
            extent = transverseExtent(direction, incoming.transverse());
        }
        else if (launch != null) {
            direction = launch.direction();
            extent = transverseExtent(direction, launch.transverse());
        }
        else {
            direction = Vec3.atLowerCornerOf(facing.getNormal());
            extent = new Vec3(1 - Math.abs(direction.x), 1 - Math.abs(direction.y), 1 - Math.abs(direction.z));
        }

        for (Leg leg = path.outgoing(); leg != null; leg = leg.end().outgoing()) {
            StraightLaserHit stop = leg.end();
            Vec3 end = stop.center();
            if (leg instanceof Transmission lens) {
                PortFootprint light = lens.light();
                double length = light == null ? stop.distance() : Math.max(stop.distance(), light.far());
                watchTaper(startPoint, direction, extent, lens.profile(), length, watched);
            }
            else if (leg instanceof Reflection mirror) {
                Fold fold = mirror.fold();
                if (fold == null) {
                    watchLeg(startPoint, end, watched);
                }
                else {
                    direction = fold.direction();
                    extent = transverseExtent(direction, mirror.transverse());
                    PortFootprint light = fold.light();
                    double length = light == null ? stop.distance() : Math.max(stop.distance(), light.far());
                    watchTaper(startPoint, direction, extent, fold.profile(), length, watched);
                }
            }
            startPoint = end;
        }
    }

    private void watchTaper(Vec3 start, Vec3 direction, Vec3 extent, BeamWidthProfile profile, double length, LongOpenHashSet watched) {
        int slices = Math.max(1, (int) Math.ceil(length));
        int pad = StraightLaserQuery.OWNER_PADDING;
        Vec3 from = start;
        double half = profile.envelopeWidth(0) / 2;
        for (int i = 1; i <= slices; i++) {
            double t = length * i / slices;
            Vec3 to = start.add(direction.scale(t));
            double nextHalf = profile.envelopeWidth(t) / 2;
            double radius = Math.max(half, nextHalf);
            double x = radius * extent.x;
            double y = radius * extent.y;
            double z = radius * extent.z;
            BlockPos lo = new BlockPos((int) Math.ceil(Math.min(from.x, to.x) - x) - 1, (int) Math.ceil(Math.min(from.y, to.y) - y) - 1, (int) Math.ceil(Math.min(from.z, to.z) - z) - 1);
            BlockPos hi = BlockPos.containing(Math.max(from.x, to.x) + x, Math.max(from.y, to.y) + y, Math.max(from.z, to.z) + z);
            watch(lo.offset(-pad, -pad, -pad), hi.offset(pad, pad, pad), watched);
            from = to;
            half = nextHalf;
        }
    }

    private void watchLeg(Vec3 turn, Vec3 stop, LongOpenHashSet watched) {
        int padding = StraightLaserQuery.OWNER_PADDING;
        int slices = Math.max(1, (int) Math.ceil(turn.distanceTo(stop) / 4));
        Vec3 from = turn;
        for (int i = 1; i <= slices; i++) {
            Vec3 to = turn.lerp(stop, i / (double) slices);
            BlockPos a = BlockPos.containing(Math.min(from.x, to.x) - MAX_HALF_EXTENT, Math.min(from.y, to.y) - MAX_HALF_EXTENT, Math.min(from.z, to.z) - MAX_HALF_EXTENT);
            BlockPos z = BlockPos.containing(Math.max(from.x, to.x) + MAX_HALF_EXTENT, Math.max(from.y, to.y) + MAX_HALF_EXTENT, Math.max(from.z, to.z) + MAX_HALF_EXTENT);
            watch(a.offset(-padding, -padding, -padding), z.offset(padding, padding, padding), watched);
            from = to;
        }
    }

    private void watch(BlockPos min, BlockPos max, @Nullable LongOpenHashSet watched) {
        ServerChunkCache chunks = level.getChunkSource();
        int minY = Math.max(level.getMinSection(), SectionPos.blockToSectionCoord(min.getY()));
        int maxY = Math.min(level.getMaxSection() - 1, SectionPos.blockToSectionCoord(max.getY()));
        int maxX = SectionPos.blockToSectionCoord(max.getX());
        int maxZ = SectionPos.blockToSectionCoord(max.getZ());
        for (int x = SectionPos.blockToSectionCoord(min.getX()); x <= maxX; x++) {
            for (int z = SectionPos.blockToSectionCoord(min.getZ()); z <= maxZ; z++) {
                boolean loaded = chunks.hasChunk(x, z);
                LevelChunk chunk = chunks.getChunkNow(x, z);
                long key = ChunkPos.asLong(x, z);
                if (watched == null || watched.add(key)) {
                    columns.add(new Column(x, z, loaded, chunk == null ? null : new WeakReference<>(chunk)));
                    if (runtime != null) {
                        runtime.watch(key, owner);
                    }
                }
                if (chunk == null || !loaded) {
                    continue;
                }

                int x0 = SectionPos.sectionToBlockCoord(x);
                int z0 = SectionPos.sectionToBlockCoord(z);
                for (int y = minY; y <= maxY; y++) {
                    int y0 = SectionPos.sectionToBlockCoord(y);
                    LevelChunkSection section = chunk.getSection(level.getSectionIndexFromSectionY(y));
                    StraightLaserSectionChanges changes = ((StraightLaserSectionAccess) section).ccb$getLaserChanges();
                    watches.add(changes.watch(Math.max(0, min.getX() - x0), Math.max(0, min.getY() - y0), Math.max(0, min.getZ() - z0), Math.min(SectionPos.SECTION_MAX_INDEX, max.getX() - x0), Math.min(SectionPos.SECTION_MAX_INDEX, max.getY() - y0), Math.min(SectionPos.SECTION_MAX_INDEX, max.getZ() - z0), owner));
                }
            }
        }
    }

    private record Redirect(StraightLaserHit path, int firstWatch, int firstColumn, boolean extendDirect) {
    }

    private record Column(int x, int z, boolean loaded, @Nullable WeakReference<LevelChunk> reference) {
        private boolean matches(ServerChunkCache chunks) {
            if (chunks.hasChunk(x, z) != loaded) {
                return false;
            }

            LevelChunk current = chunks.getChunkNow(x, z);
            if (reference == null) {
                return current == null;
            }

            return current != null && reference.get() == current;
        }
    }
}
