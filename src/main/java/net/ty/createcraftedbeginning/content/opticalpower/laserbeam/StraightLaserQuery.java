package net.ty.createcraftedbeginning.content.opticalpower.laserbeam;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.PathNavigationRegion;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes.DoubleLineConsumer;
import net.ty.createcraftedbeginning.api.optics.AxialLens;
import net.ty.createcraftedbeginning.api.optics.AxialLens.Block;
import net.ty.createcraftedbeginning.api.optics.LaserOptic;
import net.ty.createcraftedbeginning.api.optics.LaserOpticBlock;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.OpticStrike.Pass;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Fold;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Reflection;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Stop;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Transmission;
import net.ty.createcraftedbeginning.content.opticalpower.photothermalchamber.PhotothermalChamberPort;
import net.ty.createcraftedbeginning.foundation.block.CCBShapes;
import net.ty.createcraftedbeginning.platform.SubLevelBridge;
import net.ty.createcraftedbeginning.registry.CCBBlocks;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class StraightLaserQuery implements DoubleLineConsumer {
    static final int OWNER_PADDING = 1;
    static final int PIXELS_PER_BLOCK = 16;
    static final double HALF_WIDTH = 0.5 / PIXELS_PER_BLOCK;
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
    private @Nullable AxialLens lens;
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

                    boolean offAxis = a != 0 || b != 0;
                    if (offAxis && state.getBlock() instanceof Block) {
                        continue;
                    }

                    if (state.getBlock() instanceof LaserOpticBlock provider && !SubLevelBridge.resolve(level, owner).inSubLevel() && !SubLevelBridge.resolve(level, emitter).inSubLevel()) {
                        LaserOptic optic = provider.findLaserOptic(blocks, owner, state);
                        if (optic instanceof AxialLens lens) {
                            if (!offAxis && slice >= 0 && lens.facing().getAxis() == axis) {
                                lens.frame().forAllBoxes(query);
                                double entry = slice - 0.5;
                                if (entry >= 0 && query.wins(entry)) {
                                    query.recordOptic(entry, null, null, null, lens);
                                }
                                continue;
                            }
                        }
                        else if (optic != null) {
                            Vec3 start = Vec3.atCenterOf(emitter).relative(facing, 0.5);
                            TaperedBeamSweep sweep = new TaperedBeamSweep(Vec3.atLowerCornerOf(facing.getNormal()), Vec3.atLowerCornerOf(first.getNormal()), BeamWidthProfile.ONE_PIXEL, limit);
                            OpticStrike strike = OpticStrike.resolve(optic, owner, start, sweep, false, true, facing, query.distance, 1);
                            if (strike != null && query.wins(strike.distance())) {
                                query.recordOptic(strike.distance(), strike.impact(), strike.mirrorNormal(), strike.pass(), null);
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
                    else {
                        state.getCollisionShape(blocks, owner).forAllBoxes(query);
                    }
                    if (reusable && !chamber && state.getBlock().hasDynamicShape()) {
                        boolean outsideBeam = offAxis || slice < 0 || slice - FIBER_PORT_REACH > query.distance;
                        reusable = outsideBeam && state.is(CCBBlocks.OPTICAL_FIBER_BLOCK.get());
                    }
                    if (a != 0 || b != 0 || !chamber) {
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
        }

        Vec3 center = Vec3.atCenterOf(emitter).relative(facing, 0.5 + query.distance);
        if (query.crystal != null && query.crystal.equals(query.obstacle)) {
            Vec3 start = Vec3.atCenterOf(emitter).relative(facing, 0.5);
            SquareBeamSweep frame = new SquareBeamSweep(Vec3.atLowerCornerOf(facing.getNormal()), Vec3.atLowerCornerOf(first.getNormal()));
            return new Trace(new StraightLaserHit(query.distance, center, query.reason, query.obstacle, null, null, null, CrystalFootprint.measure(query.obstacle, start, frame, new BeamWidthProfile(BeamWidthProfile.PIXEL, 0), limit)).surface(query.impact), reusable);
        }

        StraightLaserHit hit = new StraightLaserHit(query.distance, center, query.reason, query.obstacle, query.hitPort).surface(query.impact);
        if (query.reason == Stop.BLOCK && query.obstacle != null && blocks.getBlockState(query.obstacle).is(CCBBlocks.AMETHYST_CAPTURE_CAGE_BLOCK.get())) {
            Vec3 start = Vec3.atCenterOf(emitter).relative(facing, 0.5);
            SquareBeamSweep frame = new SquareBeamSweep(Vec3.atLowerCornerOf(facing.getNormal()), Vec3.atLowerCornerOf(first.getNormal()));
            return new Trace(hit.atCage(CageLaserInputs.fraction(query.obstacle, start, frame, BeamWidthProfile.ONE_PIXEL, limit)), reusable);
        }

        Trace trace = new Trace(hit, reusable);
        if (query.opticPass != null && query.distance < range) {
            return TaperedLaserQuery.throughOptic(level, trace, query.opticPass, Vec3.atLowerCornerOf(facing.getNormal()), Vec3.atLowerCornerOf(first.getNormal()), range - query.distance, facing);
        }

        if (query.lens != null && query.distance < range) {
            BeamWidthProfile profile = new BeamWidthProfile(BeamWidthProfile.PIXEL, query.lens.slopeChange(BeamWidthProfile.PIXEL));
            Trace next = TaperedLaserQuery.transmit(level, query.obstacle, query.lens.frame(), center, facing, Vec3.atLowerCornerOf(first.getNormal()), profile, range - query.distance);
            Transmission transmission = new Transmission(profile, next.hit());
            return new Trace(new StraightLaserHit(query.distance, center, query.reason, query.obstacle, null, null, transmission), reusable && next.reusable());
        }

        if (query.mirrorNormal == null || query.distance >= range) {
            return trace;
        }

        return trace.reflect(level, query.mirrorNormal, Vec3.atLowerCornerOf(facing.getNormal()), Vec3.atLowerCornerOf(first.getNormal()), range - query.distance);
    }

    static int lastOwnerStep(double distance) {
        return (int) distance + 1 + OWNER_PADDING;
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
        Vec3 direction = Vec3.atLowerCornerOf(facing.getNormal());
        Vec3 center = new Vec3(0.5, 0.5, 0.5).relative(facing, 0.5 + entry);
        Vec3 across = axis.isVertical() ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        impact = testingPort == null ? BeamContact.onBox(new AABB(minX, minY, minZ, maxX, maxY, maxZ), center, direction, across, BeamWidthProfile.PIXEL) : null;
        hitPort = testingPort;
        mirrorNormal = null;
        lens = null;
        opticPass = null;
    }

    private boolean wins(double entry) {
        return entry < distance || entry == distance && reason != Stop.UNLOADED && (obstacle == null || owner.compareTo(obstacle) < 0);
    }

    private void recordOptic(double entry, @Nullable BeamContact contact, @Nullable Vec3 normal, @Nullable Pass pass, @Nullable AxialLens axialLens) {
        distance = entry;
        reason = Stop.BLOCK;
        obstacle = owner.immutable();
        hitPort = null;
        impact = contact;
        mirrorNormal = normal;
        opticPass = pass;
        lens = axialLens;
    }

    record Trace(StraightLaserHit hit, boolean reusable) {
        Trace reflect(Level level, Vec3 normal, Vec3 incident, Vec3 transverse, double remaining) {
            MirrorTurn turn = MirrorTurn.at(hit, normal, incident, transverse, remaining);
            Trace next = hit.reason() == Stop.MOVING_BLOCK ? ObliqueLaserQuery.afterBearing(level, hit.obstacle(), hit.center(), turn.direction(), turn.width(), remaining) : ObliqueLaserQuery.solve(level, hit.obstacle(), hit.center(), turn.direction(), turn.width(), remaining, true);
            return new Trace(turn.join(next.hit()), reusable && next.reusable());
        }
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
