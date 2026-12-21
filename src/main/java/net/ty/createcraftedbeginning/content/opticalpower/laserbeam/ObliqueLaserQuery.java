package net.ty.createcraftedbeginning.content.opticalpower.laserbeam;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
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
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.OpticalOcclusion.Kind;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Stop;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserQuery.MirrorTurn;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserQuery.Trace;
import net.ty.createcraftedbeginning.platform.SubLevelBridge;
import net.ty.createcraftedbeginning.registry.CCBBlocks;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayDeque;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class ObliqueLaserQuery implements DoubleLineConsumer {
    private static final int REGION_PADDING = 3;

    private final Level level;
    private final @Nullable BlockPos source;
    private final Vec3 start;
    private final SquareBeamSweep sweep;
    private final PathNavigationRegion blocks;
    private final LongOpenHashSet visited = new LongOpenHashSet();
    private final MutableBlockPos owner = new MutableBlockPos();
    private final MutableBlockPos columnProbe = new MutableBlockPos();
    private double distance;
    private boolean reusable = true;
    private double firstFiberContact = Double.POSITIVE_INFINITY;
    private final OpticalOcclusion occlusion;
    private final TaperedBeamSweep projection;
    private @Nullable Vec3 mirrorNormal;
    private @Nullable Pass opticPass;
    private @Nullable BeamContact impact;
    private Stop reason = Stop.RANGE;
    private @Nullable BlockPos obstacle;

    private ObliqueLaserQuery(Level level, @Nullable BlockPos source, Vec3 start, SquareBeamSweep sweep, double range, OpticalOcclusion occlusion) {
        this.level = level;
        this.source = source;
        this.start = start;
        this.occlusion = occlusion;
        projection = new TaperedBeamSweep(sweep, BeamWidthProfile.ONE_PIXEL, range);
        this.sweep = sweep;
        distance = range;
        BlockPos origin = BlockPos.containing(start);
        BlockPos end = BlockPos.containing(start.add(sweep.direction.scale(range)));
        blocks = new PathNavigationRegion(level, BlockPos.min(origin, end).offset(-REGION_PADDING, -REGION_PADDING, -REGION_PADDING), BlockPos.max(origin, end).offset(REGION_PADDING, REGION_PADDING, REGION_PADDING));
    }

    static Trace solve(Level level, @Nullable BlockPos source, Vec3 start, Vec3 heading, Vec3 transverse, double range, OpticalOcclusion path) {
        if (!Double.isFinite(start.x) || !Double.isFinite(start.y) || !Double.isFinite(start.z) || !(range >= 0 && range <= StraightLaserBeam.MAX_RANGE)) {
            throw new IllegalArgumentException("Expected a finite beam origin and remaining range from 0 to " + StraightLaserBeam.MAX_RANGE + " blocks.");
        }

        ArrayDeque<MirrorTurn> turns = null;
        boolean cacheable = true;
        while (true) {
            SquareBeamSweep frame = new SquareBeamSweep(heading, transverse);
            ObliqueLaserQuery query = new ObliqueLaserQuery(level, source, start, frame, range, path);
            Trace trace = query.firstHit();
            cacheable &= trace.reusable();
            StraightLaserHit hit = trace.hit();
            StraightLaserHit resolved = path.trace(start, query.projection, hit, query.mirrorNormal, query.opticPass);
            if (resolved != hit) {
                query.mirrorNormal = null;
                query.opticPass = null;
                hit = resolved;
            }
            double remaining = range - hit.distance();
            if (remaining > 0 && remaining < range) {
                Pass pass = query.opticPass;
                Vec3 normal = query.mirrorNormal;
                if (pass != null) {
                    trace = TaperedLaserQuery.throughOptic(level, trace, pass, frame.direction, frame.transverse, remaining, null, path);
                    hit = trace.hit();
                    cacheable &= trace.reusable();
                }
                else if (normal != null) {
                    MirrorTurn turn = MirrorTurn.at(hit, normal, frame.direction, frame.transverse, remaining);
                    if (turns == null) {
                        turns = new ArrayDeque<>();
                    }
                    turns.push(turn);
                    source = hit.obstacle();
                    start = hit.center();
                    heading = turn.direction();
                    transverse = turn.width();
                    range = remaining;
                    continue;
                }
            }
            while (turns != null && !turns.isEmpty()) {
                hit = turns.pop().join(hit);
            }
            return new Trace(hit, cacheable);
        }
    }

    @Override
    public void consume(double x0, double y0, double z0, double x1, double y1, double z1) {
        if (x0 >= x1 || y0 >= y1 || z0 >= z1) {
            return;
        }

        int pixels = StraightLaserQuery.PIXELS_PER_BLOCK;
        double x = owner.getX() - start.x;
        double y = owner.getY() - start.y;
        double z = owner.getZ() - start.z;
        double minX = x + Math.floor(x0 * pixels) / pixels;
        double minY = y + Math.floor(y0 * pixels) / pixels;
        double minZ = z + Math.floor(z0 * pixels) / pixels;
        double maxX = x + Math.ceil(x1 * pixels) / pixels;
        double maxY = y + Math.ceil(y1 * pixels) / pixels;
        double maxZ = z + Math.ceil(z1 * pixels) / pixels;
        double entry = sweep.firstContact(minX, minY, minZ, maxX, maxY, maxZ, false);
        if (entry > distance || entry == distance && (reason == Stop.UNLOADED || obstacle != null && owner.compareTo(obstacle) >= 0)) {
            return;
        }

        distance = entry;
        reason = Stop.BLOCK;
        obstacle = owner.immutable();
        Vec3 direction = sweep.direction;
        impact = BeamContact.onBox(new AABB(minX, minY, minZ, maxX, maxY, maxZ), direction.scale(entry), direction, sweep.transverse, BeamWidthProfile.PIXEL);
        mirrorNormal = null;
        opticPass = null;
    }

    private Trace firstHit() {
        Vec3 direction = sweep.direction;
        Axis axis = Direction.getNearest(direction.x, direction.y, direction.z).getAxis();
        double origin = start.get(axis);
        double speed = direction.get(axis);
        double plane = speed > 0 ? Math.floor(origin) + 1 : Math.ceil(origin) - 1;
        double next = (plane - origin) / speed;
        double stride = 1 / Math.abs(speed);
        Vec3 from = start;
        while (true) {
            Vec3 to = start.add(direction.scale(Math.min(next, distance)));
            visit(from, to);
            if (next >= distance) {
                break;
            }

            from = to;
            next += stride;
        }

        boolean cacheable = reusable && firstFiberContact > distance;
        Vec3 center = start.add(direction.scale(distance));
        StraightLaserHit hit = new StraightLaserHit(distance, center, reason, obstacle).surface(impact);
        return new Trace(hit, cacheable);
    }

    private void visit(Vec3 from, Vec3 to) {
        Vec3 extent = sweep.extent;
        int pad = StraightLaserQuery.OWNER_PADDING;
        int x0 = Mth.floor(Math.min(from.x, to.x) - extent.x) - pad;
        int y0 = Mth.floor(Math.min(from.y, to.y) - extent.y) - pad;
        int z0 = Mth.floor(Math.min(from.z, to.z) - extent.z) - pad;
        int x1 = Mth.floor(Math.max(from.x, to.x) + extent.x) + pad;
        int y1 = Mth.floor(Math.max(from.y, to.y) + extent.y) + pad;
        int z1 = Mth.floor(Math.max(from.z, to.z) + extent.z) + pad;
        for (int x = x0; x <= x1; x++) {
            for (int y = y0; y <= y1; y++) {
                for (int z = z0; z <= z1; z++) {
                    if (!visited.add(BlockPos.asLong(x, y, z))) {
                        continue;
                    }

                    owner.set(x, y, z);
                    inspect();
                }
            }
        }
    }

    private void inspect() {
        int x = owner.getX();
        int y = owner.getY();
        int z = owner.getZ();
        columnProbe.set(x, Mth.clamp(y, level.getMinBuildHeight(), level.getMaxBuildHeight() - 1), z);
        if (!level.isLoaded(columnProbe)) {
            double dx = x - start.x;
            double dy = y - start.y;
            double dz = z - start.z;
            double boundary = sweep.firstContact(dx, dy, dz, dx + 1, dy + 1, dz + 1, true);
            if (boundary > distance) {
                return;
            }

            distance = boundary;
            reason = Stop.UNLOADED;
            obstacle = null;
            mirrorNormal = null;
            opticPass = null;
            return;
        }

        if (level.isOutsideBuildHeight(y)) {
            return;
        }

        BlockState state = blocks.getBlockState(owner);
        if (LaserTransparency.passes(state)) {
            return;
        }

        if (state.is(CCBBlocks.AMETHYST_SOUND_SUPPRESSOR_BLOCK.get()) && !SubLevelBridge.resolve(level, owner).inSubLevel()) {
            occlusion.detector(owner, Kind.CRYSTAL);
            return;
        }

        Block block = state.getBlock();
        boolean solidOptic = false;
        if (block instanceof LaserOpticBlock provider) {
            boolean onShip = SubLevelBridge.resolve(level, owner).inSubLevel();
            LaserOptic optic = onShip ? null : provider.findLaserOptic(blocks, owner, state);
            solidOptic = onShip || optic != null;
            if (optic != null) {
                OpticStrike strike = OpticStrike.resolve(optic, owner, start, projection, owner.equals(source), null, distance, 1);
                if (strike != null) {
                    double entry = strike.distance();
                    if (entry < distance || entry == distance && reason != Stop.UNLOADED && (obstacle == null || owner.compareTo(obstacle) < 0)) {
                        distance = entry;
                        reason = Stop.BLOCK;
                        obstacle = owner.immutable();
                        impact = strike.impact();
                        mirrorNormal = strike.mirrorNormal();
                        opticPass = strike.pass();
                    }
                    return;
                }
            }
        }

        if (!solidOptic) {
            if (state.is(CCBBlocks.PHOTOTHERMAL_CHAMBER_BLOCK.get()) && !SubLevelBridge.resolve(level, owner).inSubLevel()) {
                occlusion.detector(owner, Kind.CHAMBER);
            }
            else if (state.is(CCBBlocks.AMETHYST_CAPTURE_CAGE_BLOCK.get())) {
                occlusion.detector(owner, Kind.CAGE);
            }
            else {
                double entry = occlusion.inspect(owner, state.getCollisionShape(blocks, owner), start, projection);
                if (state.is(CCBBlocks.OPTICAL_FIBER_BLOCK.get())) {
                    firstFiberContact = ReflectedFiberPorts.firstContact(blocks, owner, state, start, distance, Math.min(entry, firstFiberContact), sweep::firstContact);
                }
                else if (block.hasDynamicShape()) {
                    reusable = false;
                }
            }
            return;
        }

        state.getCollisionShape(blocks, owner).forAllBoxes(this);
        if (block.hasDynamicShape() && !(block instanceof AxialLens.Block)) {
            reusable = false;
        }
    }
}
