package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.LaserTransparency;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.ShipBeamProjection;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserBeam;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserBeam.Launch;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.BeamSkin.Run;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.LensAndFoldedBeamDisplay.DrawUnit;
import net.ty.createcraftedbeginning.content.opticalpower.laseremitter.LaserEmitterBlock;
import net.ty.createcraftedbeginning.platform.SubLevelBridge;
import net.ty.createcraftedbeginning.platform.SubLevelBridge.CoordinateTransform;
import net.ty.createcraftedbeginning.platform.SubLevelBridge.RenderSource;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class ShipBeamDisplay {
    final Map<BlockPos, Source> sources = new HashMap<>();
    private final Map<Long, Set<BlockPos>> projected = new HashMap<>();
    private final Map<Long, Map<BlockPos, List<DrawUnit>>> staticMembers = new HashMap<>();

    void track(BlockPos owner, long column, boolean active, @Nullable Patch patch) {
        if (!active) {
            Source source = sources.get(owner);
            if (source == null || !source.columns.remove(column)) {
                return;
            }

            if (source.projected()) {
                mask(column, owner, false);
            }
            source.attached.remove(column);
            if (source.columns.isEmpty()) {
                source.close();
                sources.remove(owner);
                return;
            }

            source.changed = true;
            return;
        }

        Source source = sources.computeIfAbsent(owner, Source::new);
        if (source.columns.add(column) && source.projected()) {
            mask(column, owner, true);
        }
        if (patch == null) {
            source.attached.remove(column);
        }
        else {
            source.attached.put(column, patch);
        }
        source.changed = true;
    }

    boolean projected(long column, BlockPos source) {
        Set<BlockPos> owners = projected.get(column);
        return owners != null && owners.contains(source);
    }

    void invalidate(long column) {
        staticMembers.remove(column);
    }

    Map<BlockPos, List<DrawUnit>> members(long column, Map<BlockPos, List<DrawUnit>> all) {
        Set<BlockPos> hidden = projected.get(column);
        if (hidden == null) {
            return all;
        }

        return staticMembers.computeIfAbsent(column, ignored -> {
            Map<BlockPos, List<DrawUnit>> visible = new HashMap<>(all);
            hidden.forEach(visible::remove);
            return visible;
        });
    }

    void update(ClientLevel level, float partialTick, Map<Long, FoldedLaserBatch> batches) {
        for (Source source : sources.values()) {
            boolean wasProjected = source.projected();
            source.update(level, partialTick);
            FoldedLaserMesh mesh = source.mesh;
            FoldedLaserBatch shipBatch = source.batch;
            if (source.tintDirty && mesh != null && shipBatch != null) {
                mesh.brightness = source.brightness;
                shipBatch.invalidate();
                shipBatch.prepare(Map.of(source.owner, List.of(mesh)));
                source.tintDirty = false;
            }

            boolean isProjected = source.projected();
            if (wasProjected == isProjected) {
                continue;
            }

            for (long column : source.columns) {
                mask(column, source.owner, isProjected);
                FoldedLaserBatch batch = batches.get(column);
                if (batch == null) {
                    continue;
                }

                batch.invalidate();
            }
        }
    }

    void clear() {
        sources.values().forEach(Source::close);
        sources.clear();
        staticMembers.clear();
        projected.clear();
    }

    private void mask(long column, BlockPos owner, boolean active) {
        if (active) {
            projected.computeIfAbsent(column, ignored -> new HashSet<>()).add(owner);
        }
        else {
            Set<BlockPos> owners = projected.get(column);
            if (owners != null && owners.remove(owner) && owners.isEmpty()) {
                projected.remove(column);
            }
        }
        invalidate(column);
    }

    record Patch(List<List<Vec3>> faces, List<Run> runs) {
    }

    static final class Source {
        private static final Vec3 UNIT_SCALE = new Vec3(1, 1, 1);

        private final Set<Long> columns = new HashSet<>();
        private final Map<Long, Patch> attached = new HashMap<>();
        private final ShipBeamClearance clearance = new ShipBeamClearance();
        private final BlockPos owner;
        private final ShipBeamProjection projection;
        private @Nullable Launch rigidPose;
        private @Nullable Launch testedPose;
        private @Nullable StraightLaserBeam last;
        private long section;
        @Nullable FoldedLaserBatch batch;
        @Nullable FoldedLaserMesh mesh;
        private short brightness = BeamBrightness.FULL;
        private boolean tintDirty;
        private boolean changed = true;
        private int transparencyRevision;

        private Source(BlockPos owner) {
            this.owner = owner;
            projection = new ShipBeamProjection(owner);
        }

        void tint(short next) {
            if (brightness == next) {
                return;
            }

            brightness = next;
            tintDirty = true;
        }

        private boolean projected() {
            return mesh != null || last != null && !last.hit().opticalSections().isEmpty();
        }

        private void update(ClientLevel level, float partialTick) {
            int revision = LaserTransparency.revision();
            boolean refresh = changed || transparencyRevision != revision;
            transparencyRevision = revision;
            changed = false;
            if (attached.size() == columns.size() && drawAttached(level, partialTick, refresh)) {
                last = null;
                return;
            }

            refresh |= rigidPose != null;
            rigidPose = null;
            StraightLaserBeam beam = projection.sample(level, partialTick, refresh);
            if (beam == last && !refresh) {
                return;
            }

            last = beam;
            if (beam == null) {
                close();
                return;
            }

            BlockPos anchor = BlockPos.containing(beam.start());
            if (!beam.hit().opticalSections().isEmpty()) {
                FoldedLaserMesh clipped = OpticalLaserMesh.project(anchor, beam, column -> level.hasChunk(ChunkPos.getX(column), ChunkPos.getZ(column)));
                if (clipped == null) {
                    close();
                    return;
                }

                upload(anchor, clipped);
                return;
            }

            List<List<Vec3>> faces = new ArrayList<>();
            List<Run> runs = new ArrayList<>();
            FoldedLaserColumn.split(beam, null, level).forEach((column, part) -> {
                if (!level.hasChunk(ChunkPos.getX(column), ChunkPos.getZ(column))) {
                    return;
                }

                faces.addAll(part.faces());
                runs.addAll(part.runs());
            });
            if (faces.isEmpty()) {
                close();
                return;
            }

            upload(anchor, FoldedLaserMesh.of(anchor, faces, runs));
        }

        private boolean drawAttached(ClientLevel level, float partialTick, boolean refresh) {
            Vec3 center = Vec3.atCenterOf(owner);
            if (!level.isLoaded(owner)) {
                return false;
            }

            BlockState state = level.getBlockState(owner);
            RenderSource body = SubLevelBridge.captureRenderSource(level, center, partialTick);
            if (body == null || !body.geometry().scale().equals(UNIT_SCALE) || !(state.getBlock() instanceof LaserEmitterBlock)) {
                return false;
            }

            CoordinateTransform pose = SubLevelBridge.createRenderTransform(level, center, partialTick);
            Launch launch = Launch.of(center, state.getValue(LaserEmitterBlock.FACING), pose);
            if (!refresh && launch.equals(testedPose)) {
                return rigidPose != null;
            }

            Vec3 start = launch.start();
            BlockPos anchor = BlockPos.containing(start);
            Vec3 offset = start.subtract(Vec3.atCenterOf(anchor));
            Vec3 direction = launch.direction();
            Vec3 transverse = launch.transverse();
            Vec3 side = direction.cross(transverse);
            UnaryOperator<Vec3> rotate = vector -> direction.scale(vector.x).add(transverse.scale(vector.y)).add(side.scale(vector.z));
            List<List<Vec3>> faces = new ArrayList<>();
            List<Run> runs = new ArrayList<>();
            for (Patch part : attached.values()) {
                for (Run run : part.runs()) {
                    BeamSkin skin = run.skin().transform(offset, rotate);
                    runs.add(new Run(run.count(), skin, run.capIndex(), run.material()));
                }
                for (List<Vec3> face : part.faces()) {
                    List<Vec3> transformed = new ArrayList<>(face.size());
                    for (Vec3 vertex : face) {
                        transformed.add(offset.add(rotate.apply(vertex)));
                    }
                    faces.add(transformed);
                }
            }
            testedPose = launch;
            FoldedLaserMesh next = FoldedLaserMesh.of(anchor, faces, runs);
            if (!clearance.clear(level, next.coreBounds(), refresh)) {
                return false;
            }

            rigidPose = launch;
            upload(anchor, next);
            return true;
        }

        private void upload(BlockPos anchor, FoldedLaserMesh next) {
            long nextSection = SectionPos.asLong(anchor);
            if (batch != null && section != nextSection) {
                close();
            }
            next.brightness = brightness;
            tintDirty = false;
            mesh = next;
            if (batch == null) {
                section = nextSection;
                batch = new FoldedLaserBatch(anchor);
            }
            batch.invalidate();
            batch.prepare(Map.of(owner, List.of(next)));
        }

        private void close() {
            if (batch != null) {
                batch.close();
                batch = null;
            }
            mesh = null;
        }
    }
}
