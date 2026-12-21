package net.ty.createcraftedbeginning.content.opticalpower.laserbeam;

import com.simibubi.create.content.contraptions.Contraption;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.api.optics.AxialLens;
import net.ty.createcraftedbeginning.api.optics.LaserOptic;
import net.ty.createcraftedbeginning.api.optics.LaserOpticBlock.Framed;
import net.ty.createcraftedbeginning.api.optics.LaserOpticBlock;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.MountedPose.Basis;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.OpticStrike.Panel;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.OpticStrike.Pass;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.ShutterMotion.Mounted;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.ShutterMotion.Target;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Stop;
import net.ty.createcraftedbeginning.platform.SubLevelBridge;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;
import java.util.Map;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class MountedTrace {
    private final Level level;
    private final List<Target> targets;
    private @Nullable BlockPos emitter;
    private @Nullable Panel departing;
    private @Nullable Candidate nearest;

    MountedTrace(Level level, BlockPos emitter, List<Target> targets) {
        this.level = level;
        this.emitter = emitter;
        this.targets = targets;
    }

    @Nullable Strike scan(Vec3 start, TaperedBeamSweep sweep, double limit, OpticalOcclusion occlusion) {
        SquareBeamSweep frame = sweep.frame;
        BearingBeamFrame beam = new BearingBeamFrame(start, frame.direction, frame.transverse, limit, sweep.profile, false);
        AABB bounds = beam.bounds(start, start.add(frame.direction.scale(limit)), frame);
        nearest = null;
        for (Target target : targets) {
            switch (target) {
                case ShipShutter ship -> {
                    if (ship.bounds().intersects(bounds) && ship.overlaps(bounds)) {
                        ship.inspect(beam, emitter, this, occlusion);
                    }
                }
                case Mounted mounted -> {
                    if (mounted.reach().intersects(bounds)) {
                        inspect(mounted, beam, occlusion);
                    }
                }
            }
        }

        emitter = null;
        Candidate candidate = nearest;
        departing = candidate == null ? null : candidate.panel();
        if (candidate == null) {
            return null;
        }

        double distance = candidate.distance();
        Vec3 center = start.add(frame.direction.scale(distance));
        StraightLaserHit hit = new StraightLaserHit(distance, center, Stop.MOVING_BLOCK, candidate.owner()).surface(candidate.impact());
        return new Strike(hit, candidate.mirror(), candidate.pass(), candidate.panel());
    }

    private void inspect(Mounted mounted, BearingBeamFrame beam, OpticalOcclusion occlusion) {
        Contraption carrier = mounted.carrier();
        MountedPose pose = mounted.pose();
        Basis basis = pose.basis();
        Vec3 start = pose.localPoint(beam.start());
        SquareBeamSweep frame = new SquareBeamSweep(basis.local(beam.direction()), basis.local(beam.transverse()));
        AABB path = beam.bounds(start, start.add(frame.direction.scale(beam.length())), frame);
        TaperedBeamSweep sweep = new TaperedBeamSweep(frame, beam.profile(), beam.length());
        Map<BlockPos, StructureBlockInfo> blocks = carrier.getBlocks();
        for (BlockPos owner : owners(carrier, path)) {
            StructureBlockInfo block = blocks.get(owner);
            if (block == null) {
                continue;
            }

            BlockState state = block.state();
            if (LaserTransparency.passes(state)) {
                continue;
            }

            Vec3 offset = Vec3.atLowerCornerOf(owner).subtract(start);
            if (state.getBlock() instanceof LaserOpticBlock provider) {
                LaserOptic optic = provider instanceof Framed framed ? framed.mountedOptic(state, block.nbt()) : provider.findLaserOptic(new MountedOpticBlocks(carrier), owner, state);
                if (optic != null) {
                    inspectOptic(owner, state, optic, carrier, offset, sweep, basis, 1);
                    continue;
                }
            }

            for (AABB box : state.getCollisionShape(carrier.getContraptionWorld(), owner).toAabbs()) {
                occlusion.inspectMoving(owner.immutable(), box.move(offset), sweep);
            }
        }
    }

    private static Iterable<BlockPos> owners(Contraption contraption, AABB path) {
        AABB local = path.inflate(StraightLaserQuery.OWNER_PADDING);
        AABB bounds = contraption.bounds;
        if (!local.intersects(bounds)) {
            return List.of();
        }

        local = local.intersect(bounds);
        BlockPos min = BlockPos.containing(local.minX, local.minY, local.minZ);
        BlockPos max = BlockPos.containing(local.maxX, local.maxY, local.maxZ);
        return BlockPos.betweenClosed(min, max);
    }

    void inspectOptic(BlockPos owner, BlockState state, LaserOptic optic, @Nullable Contraption carrier, Vec3 offset, TaperedBeamSweep sweep, Basis basis, double scale) {
        boolean leaving = departing != null && departing.carrier() == carrier && departing.pos().equals(owner) && (!(optic instanceof AxialLens) || departing.transmission() != null);
        Vec3 start = offset.scale(-1);
        OpticStrike strike = OpticStrike.resolve(optic, BlockPos.ZERO, start, sweep, leaving, null, sweep.range, scale);
        if (strike == null) {
            BlockGetter blocks = carrier == null ? level : carrier.getContraptionWorld();
            double entry = sweep.firstBlockContact(start, BlockPos.ZERO, state.getCollisionShape(blocks, owner), scale);
            strike = new OpticStrike(entry, null, null, sweep.surface(entry));
        }

        double depth = strike.distance();
        if (!(depth <= sweep.range) || nearest != null && depth > nearest.distance()) {
            return;
        }

        Panel panel = strike.panel(carrier, owner);
        if (panel != null && nearest != null && depth == nearest.distance()) {
            return;
        }

        BeamContact impact = strike.impact();
        if (impact != null) {
            impact = impact.rotated(basis::world);
        }
        Vec3 mirror = null;
        Pass pass = null;
        if (panel != null && (carrier == null || !SubLevelBridge.resolve(level, carrier.anchor).inSubLevel())) {
            Vec3 normal = basis.world(panel.normal());
            Pass lens = strike.pass();
            if (lens == null) {
                mirror = normal;
            }
            else {
                pass = new Pass(lens.profile(), lens.frame(), normal);
            }
        }
        nearest = new Candidate(depth, carrier == null ? owner.immutable() : null, panel, mirror, pass, impact);
    }

    record Strike(StraightLaserHit hit, @Nullable Vec3 mirror, @Nullable Pass pass, @Nullable Panel panel) {
    }

    private record Candidate(double distance, @Nullable BlockPos owner, @Nullable Panel panel, @Nullable Vec3 mirror, @Nullable Pass pass, @Nullable BeamContact impact) {
    }
}
