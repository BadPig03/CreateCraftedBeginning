package net.ty.createcraftedbeginning.content.opticalpower.laserbeam;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.PathNavigationRegion;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes.DoubleLineConsumer;
import net.ty.createcraftedbeginning.api.optics.AxialLens;
import net.ty.createcraftedbeginning.api.optics.LaserOptic;
import net.ty.createcraftedbeginning.api.optics.LaserOpticBlock;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.OpticStrike.Pass;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Fold;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Reflection;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Stop;
import net.ty.createcraftedbeginning.content.opticalpower.photothermalchamber.PhotothermalChamberPort;
import net.ty.createcraftedbeginning.foundation.block.CCBShapes;
import net.ty.createcraftedbeginning.platform.SubLevelBridge;
import net.ty.createcraftedbeginning.registry.CCBBlocks;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

import static net.ty.createcraftedbeginning.content.opticalpower.laserbeam.BeamWidthProfile.PIXELS_PER_BLOCK;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class StraightLaserQuery implements DoubleLineConsumer {
    static final int OWNER_PADDING = 1;
    static final double HALF_WIDTH = BeamWidthProfile.PIXEL / 2;
    private static final double FIBER_PORT_REACH = Math.ceil(CCBShapes.OPTICAL_FIBER_DEVICE_PORT.get(Direction.UP).max(Axis.Y) * PIXELS_PER_BLOCK) / PIXELS_PER_BLOCK;
    private final BlockPos emitter;
    private final Axis axis;
    private final boolean positive;
    private final MutableBlockPos owner = new MutableBlockPos();
    private double distance;
    private Stop reason;
    private @Nullable BlockPos obstacle;
    private @Nullable BlockPos crystal;
    private @Nullable Vec3 mirrorNormal;
    private @Nullable Pass opticPass;
    private @Nullable BeamContact impact;
    private @Nullable PhotothermalChamberPort testingPort;
    private @Nullable PhotothermalChamberPort hitPort;

    private StraightLaserQuery(BlockPos emitter, Direction facing, int limit, Stop reason) {
        this.emitter = emitter;
        axis = facing.getAxis();
        positive = facing.getAxisDirection() == AxisDirection.POSITIVE;
        distance = limit;
        this.reason = reason;
    }

    static Trace trace(ServerLevel level, BlockPos emitter, Direction facing, int range) {
        int limit = range;
        Stop reason = Stop.RANGE;
        Axis axis = facing.getAxis();
        MutableBlockPos path = emitter.mutable();
        for (int step = 0; axis != Axis.Y && step <= range; step++) {
            path.move(facing);
            if (level.isLoaded(path)) {
                continue;
            }

            limit = step;
            reason = Stop.UNLOADED;
            break;
        }

        StraightLaserQuery query = new StraightLaserQuery(emitter, facing, limit, reason);
        AxialOcclusion occlusion = new AxialOcclusion(emitter, facing, query.owner);
        BlockPos end = emitter.relative(facing, limit + 1);
        BlockPos min = BlockPos.min(emitter, end).offset(-2, -2, -2);
        BlockPos max = BlockPos.max(emitter, end).offset(2, 2, 2);
        PathNavigationRegion blocks = new PathNavigationRegion(level, min, max);
        Direction first = axis == Axis.Y ? Direction.EAST : Direction.UP;
        Direction second = axis == Axis.Z ? Direction.EAST : Direction.SOUTH;
        path.set(emitter).move(facing, -OWNER_PADDING);
        boolean reusable = true;
        for (int slice = -OWNER_PADDING; slice <= lastOwnerStep(query.distance); slice++, path.move(facing)) {
            for (int a = -OWNER_PADDING; a <= OWNER_PADDING; a++) {
                for (int b = -OWNER_PADDING; b <= OWNER_PADDING; b++) {
                    MutableBlockPos owner = query.owner.set(path).move(first, a).move(second, b);
                    if (owner.equals(emitter) || !level.isLoaded(owner)) {
                        continue;
                    }

                    BlockState state = blocks.getBlockState(owner);
                    if (LaserTransparency.passes(state)) {
                        continue;
                    }

                    if (state.is(CCBBlocks.AMETHYST_SOUND_SUPPRESSOR_BLOCK.get()) && !SubLevelBridge.resolve(level, owner).inSubLevel() && !SubLevelBridge.resolve(level, emitter).inSubLevel()) {
                        CrystalFootprint.SHAPE.forAllBoxes(query);
                        if (owner.equals(query.obstacle)) {
                            query.crystal = query.obstacle;
                        }
                        continue;
                    }

                    Block block = state.getBlock();
                    boolean offAxis = a != 0 || b != 0;
                    boolean solidOptic = false;
                    if (block instanceof LaserOpticBlock provider) {
                        boolean onShip = SubLevelBridge.resolve(level, owner).inSubLevel() || SubLevelBridge.resolve(level, emitter).inSubLevel();
                        LaserOptic optic = onShip ? null : provider.findLaserOptic(blocks, owner, state);
                        solidOptic = onShip || optic != null;
                        if (offAxis && solidOptic && provider instanceof AxialLens.Block) {
                            continue;
                        }

                        if (optic instanceof AxialLens lens) {
                            if (!offAxis && slice >= 0 && lens.facing().getAxis() == axis) {
                                lens.frame().forAllBoxes(query);
                                double entry = slice - 0.5;
                                if (entry >= 0 && query.wins(entry)) {
                                    BeamWidthProfile outgoing = new BeamWidthProfile(BeamWidthProfile.PIXEL, lens.slopeChange(BeamWidthProfile.PIXEL));
                                    Pass pass = new Pass(outgoing, lens.frame(), Vec3.atLowerCornerOf(facing.getNormal()));
                                    query.recordOptic(entry, null, null, pass);
                                }
                                continue;
                            }
                        }
                        else if (optic != null) {
                            Vec3 start = Vec3.atCenterOf(emitter).relative(facing, 0.5);
                            TaperedBeamSweep sweep = new TaperedBeamSweep(Vec3.atLowerCornerOf(facing.getNormal()), Vec3.atLowerCornerOf(first.getNormal()), BeamWidthProfile.ONE_PIXEL, limit);
                            OpticStrike strike = OpticStrike.resolve(optic, owner, start, sweep, false, facing, query.distance, 1);
                            if (strike != null && query.wins(strike.distance())) {
                                query.recordOptic(strike.distance(), strike.impact(), strike.mirrorNormal(), strike.pass());
                            }
                            continue;
                        }
                    }
                    if (offAxis && !state.hasLargeCollisionShape()) {
                        continue;
                    }

                    boolean chamber = state.is(CCBBlocks.PHOTOTHERMAL_CHAMBER_BLOCK.get());
                    if (chamber) {
                        CCBShapes.PHOTOTHERMAL_CHAMBER.forAllBoxes(query);
                    }
                    else if (!solidOptic && !state.is(CCBBlocks.AMETHYST_CAPTURE_CAGE_BLOCK.get())) {
                        state.getCollisionShape(blocks, owner).forAllBoxes(occlusion);
                    }
                    else {
                        state.getCollisionShape(blocks, owner).forAllBoxes(query);
                    }
                    if (reusable && !chamber && block.hasDynamicShape()) {
                        boolean outsideBeam = offAxis || slice < 0 || slice - FIBER_PORT_REACH > query.distance;
                        reusable = outsideBeam && state.is(CCBBlocks.OPTICAL_FIBER_BLOCK.get());
                    }
                    if (offAxis || !chamber) {
                        continue;
                    }

                    PhotothermalChamberPort port = PhotothermalChamberPort.facing(facing.getOpposite());
                    if (port == null || SubLevelBridge.resolve(level, owner).inSubLevel() || SubLevelBridge.resolve(level, emitter).inSubLevel()) {
                        continue;
                    }

                    query.testingPort = port;
                    port.getReceivingShape().forAllBoxes(query);
                    query.testingPort = null;
                }
            }
            StraightLaserHit blocked = occlusion.blocked(Math.min(slice - OWNER_PADDING, query.distance), false);
            if (blocked != null) {
                return new Trace(blocked, reusable);
            }
        }

        Vec3 center = Vec3.atCenterOf(emitter).relative(facing, 0.5 + query.distance);
        double depth = query.distance;
        if (query.hitPort != null && query.obstacle != null) {
            Vec3 local = center.subtract(Vec3.atLowerCornerOf(query.obstacle));
            depth = PortFootprint.axialDistance(query.hitPort.getDirection(), query.hitPort.getReceivingShape().bounds(), local, depth);
        }

        StraightLaserHit blocked = occlusion.blocked(depth, query.reason == Stop.RANGE);
        if (blocked != null) {
            return new Trace(blocked, reusable);
        }

        if (query.hitPort != null || query.reason != Stop.BLOCK) {
            StraightLaserHit endHit = new StraightLaserHit(query.distance, center, query.reason, query.obstacle, query.hitPort);
            return new Trace(occlusion.finish(endHit, depth), reusable);
        }

        Vec3 normal = query.mirrorNormal;
        Pass pass = query.opticPass;
        if (depth < range && (normal != null || pass != null)) {
            Vec3 start = Vec3.atCenterOf(emitter).relative(facing, 0.5);
            Vec3 direction = Vec3.atLowerCornerOf(facing.getNormal());
            Vec3 transverse = Vec3.atLowerCornerOf(first.getNormal());
            StraightLaserHit contact = new StraightLaserHit(depth, center, Stop.BLOCK, query.obstacle);
            OpticalOcclusion pathLight = new OpticalOcclusion(start, new SquareBeamSweep(direction, transverse), occlusion.finish(contact, depth), pass == null ? normal : pass.normal(), normal != null);
            Trace result;
            if (normal != null) {
                MirrorTurn turn = MirrorTurn.at(contact, normal, direction, transverse, range - depth);
                Trace next = ObliqueLaserQuery.solve(level, contact.obstacle(), center, turn.direction(), turn.width(), range - depth, pathLight);
                result = new Trace(turn.join(next.hit()), reusable && next.reusable());
            }
            else {
                result = TaperedLaserQuery.throughOptic(level, new Trace(contact, reusable), pass, direction, transverse, range - depth, facing, pathLight);
            }
            return new Trace(pathLight.complete(result.hit()), result.reusable());
        }

        if (occlusion.hasCuts()) {
            return TaperedLaserQuery.project(level, emitter, facing, range, null, null, null);
        }

        if (query.crystal != null && query.crystal.equals(query.obstacle)) {
            Vec3 start = Vec3.atCenterOf(emitter).relative(facing, 0.5);
            SquareBeamSweep frame = new SquareBeamSweep(Vec3.atLowerCornerOf(facing.getNormal()), Vec3.atLowerCornerOf(first.getNormal()));
            return new Trace(new StraightLaserHit(query.distance, center, query.reason, query.obstacle, null, null, null, CrystalFootprint.measure(query.obstacle, start, frame, new BeamWidthProfile(BeamWidthProfile.PIXEL, 0), limit)).surface(query.impact), reusable);
        }

        StraightLaserHit hit = new StraightLaserHit(query.distance, center, query.reason, query.obstacle, null).surface(query.impact);
        if (query.reason == Stop.BLOCK && query.obstacle != null && blocks.getBlockState(query.obstacle).is(CCBBlocks.AMETHYST_CAPTURE_CAGE_BLOCK.get())) {
            Vec3 start = Vec3.atCenterOf(emitter).relative(facing, 0.5);
            SquareBeamSweep frame = new SquareBeamSweep(Vec3.atLowerCornerOf(facing.getNormal()), Vec3.atLowerCornerOf(first.getNormal()));
            return new Trace(hit.atCage(CageLaserInputs.fraction(query.obstacle, start, frame, limit)), reusable);
        }

        return new Trace(hit, reusable);
    }

    static int lastOwnerStep(double distance) {
        return (int) distance + 1 + OWNER_PADDING;
    }

    static @Nullable BeamContact contact(Direction facing, double entry, AABB box) {
        Vec3 direction = Vec3.atLowerCornerOf(facing.getNormal());
        Vec3 center = new Vec3(0.5, 0.5, 0.5).relative(facing, 0.5 + entry);
        Vec3 across = facing.getAxis().isVertical() ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        return BeamContact.onBox(box, center, direction, across, BeamWidthProfile.PIXEL);
    }

    static double axialEntry(Axis axis, boolean positive, double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        if (axis != Axis.X && missesWidth(minX, maxX) || axis != Axis.Y && missesWidth(minY, maxY) || axis != Axis.Z && missesWidth(minZ, maxZ)) {
            return Double.POSITIVE_INFINITY;
        }

        double low = axis.choose(minX, minY, minZ);
        double high = axis.choose(maxX, maxY, maxZ);
        if (positive) {
            if (high < 1) {
                return Double.POSITIVE_INFINITY;
            }

            return Math.max(0, low - 1);
        }

        if (low > 0) {
            return Double.POSITIVE_INFINITY;
        }

        return Math.max(0, -high);
    }

    private static boolean missesWidth(double min, double max) {
        return max <= 0.5 - HALF_WIDTH || min >= 0.5 + HALF_WIDTH;
    }

    @Override
    public void consume(double x0, double y0, double z0, double x1, double y1, double z1) {
        if (x0 >= x1 || y0 >= y1 || z0 >= z1) {
            return;
        }

        int dx = owner.getX() - emitter.getX();
        int dy = owner.getY() - emitter.getY();
        int dz = owner.getZ() - emitter.getZ();
        double minX = dx + Math.floor(x0 * PIXELS_PER_BLOCK) / PIXELS_PER_BLOCK;
        double minY = dy + Math.floor(y0 * PIXELS_PER_BLOCK) / PIXELS_PER_BLOCK;
        double minZ = dz + Math.floor(z0 * PIXELS_PER_BLOCK) / PIXELS_PER_BLOCK;
        double maxX = dx + Math.ceil(x1 * PIXELS_PER_BLOCK) / PIXELS_PER_BLOCK;
        double maxY = dy + Math.ceil(y1 * PIXELS_PER_BLOCK) / PIXELS_PER_BLOCK;
        double maxZ = dz + Math.ceil(z1 * PIXELS_PER_BLOCK) / PIXELS_PER_BLOCK;
        double entry = axialEntry(axis, positive, minX, minY, minZ, maxX, maxY, maxZ);
        if (entry > distance || entry == distance && (reason == Stop.UNLOADED || obstacle != null && (owner.compareTo(obstacle) > 0 || owner.equals(obstacle) && testingPort == null))) {
            return;
        }

        distance = entry;
        reason = Stop.BLOCK;
        obstacle = owner.immutable();
        Direction facing = Direction.fromAxisAndDirection(axis, positive ? AxisDirection.POSITIVE : AxisDirection.NEGATIVE);
        impact = testingPort == null ? contact(facing, entry, new AABB(minX, minY, minZ, maxX, maxY, maxZ)) : null;
        hitPort = testingPort;
        mirrorNormal = null;
        opticPass = null;
    }

    private boolean wins(double entry) {
        return entry < distance || entry == distance && reason != Stop.UNLOADED && (obstacle == null || owner.compareTo(obstacle) < 0);
    }

    private void recordOptic(double entry, @Nullable BeamContact contact, @Nullable Vec3 normal, @Nullable Pass pass) {
        distance = entry;
        reason = Stop.BLOCK;
        obstacle = owner.immutable();
        hitPort = null;
        impact = contact;
        mirrorNormal = normal;
        opticPass = pass;
    }

    record Trace(StraightLaserHit hit, boolean reusable) {
    }

    record MirrorTurn(StraightLaserHit hit, Vec3 front, Vec3 direction, Vec3 width, double remaining) {
        static MirrorTurn at(StraightLaserHit hit, Vec3 normal, Vec3 incident, Vec3 transverse, double remaining) {
            Vec3 front = normal.dot(incident) > 0 ? normal.scale(-1) : normal;
            return new MirrorTurn(hit, front, MirrorStrike.reflected(incident, normal), MirrorStrike.reflected(transverse, normal), remaining);
        }

        StraightLaserHit join(StraightLaserHit end) {
            Fold fold = null;
            if (end.transmission() != null || end.reflection() != null && end.reflection().fold() != null) {
                fold = new Fold(front, direction, BeamWidthProfile.ONE_PIXEL, remaining, null);
            }
            Reflection reflection = new Reflection(width, end, fold, end.portLight());
            return new StraightLaserHit(hit.distance(), hit.center(), hit.reason(), hit.obstacle(), hit.port(), reflection);
        }
    }
}
