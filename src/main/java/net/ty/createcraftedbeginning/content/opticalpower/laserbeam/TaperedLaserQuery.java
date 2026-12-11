package net.ty.createcraftedbeginning.content.opticalpower.laserbeam;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.createmod.catnip.data.Iterate;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.SectionPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.ty.createcraftedbeginning.api.optics.AxialLens;
import net.ty.createcraftedbeginning.api.optics.AxialLens.Block;
import net.ty.createcraftedbeginning.api.optics.LaserOptic;
import net.ty.createcraftedbeginning.api.optics.LaserOpticBlock;
import net.ty.createcraftedbeginning.api.optics.MirrorPlate;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.OpticStrike.Pass;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Fold;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Reflection;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Stop;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Transmission;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserQuery.Trace;
import net.ty.createcraftedbeginning.content.opticalpower.photothermalchamber.PhotothermalChamberPort;
import net.ty.createcraftedbeginning.platform.SubLevelBridge;
import net.ty.createcraftedbeginning.registry.CCBBlocks;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayDeque;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class TaperedLaserQuery {
    private static final double FACE_TOLERANCE = 1.0E-8;

    private final LoadedBlocks blocks;
    private final @Nullable BlockPos source;
    private final @Nullable VoxelShape sourceFrame;
    private final Vec3 start;
    private final BeamWidthProfile profile;
    private final @Nullable Direction travel;
    private final boolean reflected;
    private final double range;
    private @Nullable Vec3 mirrorNormal;
    private @Nullable Pass opticPass;
    private @Nullable BeamContact impact;
    private @Nullable PortFootprint light;
    private @Nullable PhotothermalChamberPort hitPort;
    private boolean reusable = true;
    private double firstFiberContact = Double.POSITIVE_INFINITY;
    private final TaperedBeamSweep sweep;
    private final Vec3 extentPerWidth;
    private final LongOpenHashSet visited = new LongOpenHashSet();
    private final LongOpenHashSet missing = new LongOpenHashSet();
    private final MutableBlockPos owner = new MutableBlockPos();
    private final double columnBottom;
    private final double columnTop;
    private double distance;
    private Stop reason = Stop.RANGE;
    private @Nullable BlockPos obstacle;
    private @Nullable BlockPos crystal;

    private TaperedLaserQuery(LoadedBlocks blocks, @Nullable BlockPos source, @Nullable VoxelShape sourceFrame, Vec3 start, Vec3 heading, Vec3 transverse, BeamWidthProfile profile, double range, @Nullable Direction travel, boolean reflected) {
        if (!Double.isFinite(start.x) || !Double.isFinite(start.y) || !Double.isFinite(start.z)) {
            throw new IllegalArgumentException("Beam origin must have finite coordinates; got " + start + '.');
        }

        this.blocks = blocks;
        this.source = source;
        this.sourceFrame = sourceFrame;
        this.start = start;
        this.profile = profile;
        this.travel = travel;
        this.reflected = reflected;
        this.range = range;
        sweep = new TaperedBeamSweep(heading, transverse, profile, range);
        extentPerWidth = sweep.frame.extent.scale(1 / BeamWidthProfile.PIXEL);
        double startY = extentPerWidth.y * profile.widthAt(0);
        double endY = sweep.frame.direction.y * range;
        double endExtent = extentPerWidth.y * profile.widthAt(range);
        columnBottom = Math.min(-startY, endY - endExtent) - 1;
        columnTop = Math.max(startY, endY + endExtent) + 1;
        distance = range;
    }

    static StraightLaserHit scene(Level level, BlockPos source, Direction facing, int range) {
        Vec3 start = Vec3.atCenterOf(source).relative(facing, 0.5);
        Vec3 heading = Vec3.atLowerCornerOf(facing.getNormal());
        Vec3 transverse = Vec3.atLowerCornerOf((facing.getAxis().isVertical() ? Direction.EAST : Direction.UP).getNormal());
        TaperedLaserQuery query = new TaperedLaserQuery(new LoadedBlocks(level, true), source, null, start, heading, transverse, BeamWidthProfile.ONE_PIXEL, range, facing, false);
        return query.followOptics(null, true).hit();
    }

    static StraightLaserHit trace(Level level, @Nullable BlockPos source, Vec3 start, Vec3 heading, Vec3 transverse, BeamWidthProfile profile, double range) {
        return solve(level, source, null, start, heading, transverse, profile, range).hit();
    }

    static Trace solve(Level level, @Nullable BlockPos source, @Nullable VoxelShape sourceFrame, Vec3 start, Vec3 heading, Vec3 transverse, BeamWidthProfile profile, double range) {
        return new TaperedLaserQuery(new LoadedBlocks(level, false), source, sourceFrame, start, heading, transverse, profile, range, null, false).solve();
    }

    static Trace transmit(Level level, @Nullable BlockPos lens, @Nullable VoxelShape frame, Vec3 start, Direction facing, Vec3 transverse, BeamWidthProfile profile, double range) {
        Vec3 heading = Vec3.atLowerCornerOf(facing.getNormal());
        TaperedLaserQuery query = new TaperedLaserQuery(new LoadedBlocks(level, false), lens, frame, start, heading, transverse, profile, range, facing, false);
        return query.followOptics(null, true);
    }

    static Trace transmitSegment(Level level, StraightLaserHit contact, BearingBeamFrame incident, BeamWidthProfile outgoing, Vec3 normal, double remaining) {
        TaperedLaserQuery query = new TaperedLaserQuery(new LoadedBlocks(level, false), null, null, contact.center(), incident.direction(), incident.transverse(), outgoing, remaining, null, true);
        return query.followOptics(new LensExit(contact, outgoing, null, normal), true);
    }

    static Trace throughOptic(Level level, Trace incoming, Pass pass, Vec3 direction, Vec3 transverse, double remaining, @Nullable Direction travel) {
        StraightLaserHit hit = incoming.hit();
        BeamWidthProfile profile = pass.profile();
        TaperedLaserQuery query = new TaperedLaserQuery(new LoadedBlocks(level, false), hit.obstacle(), pass.frame(), hit.center(), direction, transverse, profile, remaining, travel, travel == null);
        return query.followOptics(LensExit.of(hit, pass), incoming.reusable());
    }

    static Trace reflect(Level level, Trace trace, Vec3 normal, SquareBeamSweep frame, BeamWidthProfile profile, double remaining) {
        MirrorExit exit = MirrorExit.at(trace.hit(), normal, frame, profile, remaining);
        TaperedLaserQuery query = exit.depart(new LoadedBlocks(level, false));
        return query.followOptics(exit, trace.reusable());
    }

    private Trace followOptics(@Nullable Exit entrance, boolean cacheable) {
        ArrayDeque<Exit> exits = null;
        TaperedLaserQuery query = this;
        while (true) {
            Trace trace = query.solve();
            StraightLaserHit hit = trace.hit();
            cacheable &= trace.reusable();
            double remaining = query.range - hit.distance();
            Vec3 normal = query.mirrorNormal;
            Pass pass = query.opticPass;
            if (remaining <= 0 || remaining >= query.range || normal == null && pass == null) {
                if (entrance != null) {
                    hit = entrance.join(hit, query.light);
                }
                while (exits != null && !exits.isEmpty()) {
                    hit = exits.pop().join(hit, null);
                }
                return new Trace(hit, cacheable);
            }

            if (entrance != null) {
                if (exits == null) {
                    exits = new ArrayDeque<>();
                }
                exits.push(entrance);
            }
            SquareBeamSweep frame = query.sweep.frame;
            if (normal != null) {
                MirrorExit exit = MirrorExit.at(hit, normal, frame, query.profile, remaining);
                entrance = exit;
                query = exit.depart(blocks);
                continue;
            }

            BeamWidthProfile outgoing = pass.profile();
            entrance = LensExit.of(hit, pass);
            query = new TaperedLaserQuery(blocks, hit.obstacle(), pass.frame(), hit.center(), frame.direction, frame.transverse, outgoing, remaining, query.travel, query.reflected);
        }
    }

    private Trace solve() {
        SquareBeamSweep frame = sweep.frame;
        Vec3 direction = frame.direction;
        Axis axis = Direction.getNearest(direction.x, direction.y, direction.z).getAxis();
        double origin = start.get(axis);
        double speed = direction.get(axis);
        double plane = speed > 0 ? Math.floor(origin) + 1 : Math.ceil(origin) - 1;
        double stride = 1 / Math.abs(speed);
        double next = (plane - origin) / speed;
        Vec3 from = start;
        Vec3 fromExtent = extentPerWidth.scale(profile.widthAt(0));
        while (true) {
            double end = Math.min(next, distance);
            Vec3 to = start.add(direction.scale(end));
            Vec3 toExtent = extentPerWidth.scale(profile.widthAt(end));
            visit(from, fromExtent, to, toExtent);
            if (next >= distance) {
                break;
            }

            from = to;
            fromExtent = toExtent;
            next += stride;
        }

        boolean cacheable = reusable && firstFiberContact > distance;
        Vec3 center = start.add(direction.scale(distance));
        BlockPos hitPos = obstacle;
        if (hitPos != null && hitPos.equals(crystal)) {
            return new Trace(new StraightLaserHit(distance, center, reason, hitPos, null, null, null, CrystalFootprint.measure(hitPos, start, frame, profile, range)).surface(impact), cacheable);
        }

        PhotothermalChamberPort port = hitPort;
        if (hitPos != null && light != null && port != null) {
            light = PortExposure.measure(blocks, hitPos, port, start, frame, profile, range, distance);
        }
        StraightLaserHit hit = new StraightLaserHit(distance, center, reason, hitPos, port).surface(impact);
        if (reason == Stop.BLOCK && hitPos != null && blocks.getBlockState(hitPos).is(CCBBlocks.AMETHYST_CAPTURE_CAGE_BLOCK.get())) {
            hit = hit.atCage(CageLaserInputs.fraction(hitPos, start, frame, profile, range));
        }
        return new Trace(hit, cacheable);
    }

    private void visit(Vec3 a, Vec3 ea, Vec3 b, Vec3 eb) {
        int pad = StraightLaserQuery.OWNER_PADDING;
        int x0 = Mth.ceil(Math.min(a.x - ea.x, b.x - eb.x)) - 1 - pad;
        int z0 = Mth.ceil(Math.min(a.z - ea.z, b.z - eb.z)) - 1 - pad;
        int x1 = Mth.floor(Math.max(a.x + ea.x, b.x + eb.x)) + pad;
        int z1 = Mth.floor(Math.max(a.z + ea.z, b.z + eb.z)) + pad;
        int y0 = Math.max(blocks.getMinBuildHeight(), Mth.ceil(Math.min(a.y - ea.y, b.y - eb.y)) - 1 - pad);
        int y1 = Math.min(blocks.getMaxBuildHeight() - 1, Mth.floor(Math.max(a.y + ea.y, b.y + eb.y)) + pad);
        int maxChunkX = SectionPos.blockToSectionCoord(x1);
        int minChunkZ = SectionPos.blockToSectionCoord(z0);
        int maxChunkZ = SectionPos.blockToSectionCoord(z1);
        for (int cx = SectionPos.blockToSectionCoord(x0); cx <= maxChunkX; cx++) {
            for (int cz = minChunkZ; cz <= maxChunkZ; cz++) {
                BlockGetter chunk = blocks.column(cx, cz);
                if (chunk == null) {
                    if (missing.add(ChunkPos.asLong(cx, cz))) {
                        stopAtColumn(cx, cz);
                    }
                    if (reason == Stop.UNLOADED && distance == 0) {
                        return;
                    }

                    continue;
                }

                int bx = SectionPos.sectionToBlockCoord(cx);
                int bz = SectionPos.sectionToBlockCoord(cz);
                int maxX = Math.min(x1, bx + SectionPos.SECTION_MAX_INDEX);
                int minZ = Math.max(z0, bz);
                int maxZ = Math.min(z1, bz + SectionPos.SECTION_MAX_INDEX);
                for (int x = Math.max(x0, bx); x <= maxX; x++) {
                    for (int z = minZ; z <= maxZ; z++) {
                        for (int y = y0; y <= y1; y++) {
                            if (!visited.add(BlockPos.asLong(x, y, z))) {
                                continue;
                            }

                            owner.set(x, y, z);
                            inspect(chunk);
                        }
                    }
                }
            }
        }
    }

    private void inspect(BlockGetter chunk) {
        VoxelShape shape;
        BlockState reflectedFiber = null;
        PhotothermalChamberPort port = null;
        if ((sourceFrame != null || !reflected) && owner.equals(source)) {
            if (sourceFrame == null) {
                return;
            }

            shape = sourceFrame;
        }
        else {
            BlockState state = chunk.getBlockState(owner);
            if (LaserTransparency.passes(state)) {
                return;
            }

            if (reflected && state.is(CCBBlocks.PHOTOTHERMAL_CHAMBER_BLOCK.get()) && !blocks.onShip(owner)) {
                receive();
                return;
            }

            if (state.getBlock() instanceof LaserOpticBlock provider && !blocks.onShip(owner)) {
                LaserOptic optic = provider.findLaserOptic(blocks, owner, state);
                if (optic != null && (travel != null || reflected || !(optic instanceof AxialLens || optic instanceof MirrorPlate))) {
                    OpticStrike strike = OpticStrike.resolve(optic, owner, start, sweep, reflected && owner.equals(source), true, travel, range, 1);
                    if (strike != null) {
                        double entry = strike.distance();
                        if (wins(entry)) {
                            recordHit(entry, strike.mirrorNormal());
                            opticPass = strike.pass();
                            impact = strike.impact();
                        }
                        return;
                    }
                }
            }

            if (state.is(CCBBlocks.AMETHYST_SOUND_SUPPRESSOR_BLOCK.get()) && !blocks.onShip(owner) && (source == null || !blocks.onShip(source))) {
                double entry = sweep.firstBlockContact(start, owner, CrystalFootprint.SHAPE);
                if (wins(entry)) {
                    recordHit(entry, null);
                    impact = sweep.surface(entry);
                    crystal = obstacle;
                }
                return;
            }

            if (travel != null && state.is(CCBBlocks.PHOTOTHERMAL_CHAMBER_BLOCK.get()) && !blocks.onShip(owner)) {
                shape = PhotothermalChamberPort.getLaserShape();
                port = PhotothermalChamberPort.facing(travel.getOpposite());
            }
            else {
                if (reusable && state.getBlock().hasDynamicShape()) {
                    if (sourceFrame == null && reflected && state.is(CCBBlocks.OPTICAL_FIBER_BLOCK.get())) {
                        reflectedFiber = state;
                    }
                    else if (!reflected || !(state.getBlock() instanceof Block)) {
                        reusable = false;
                    }
                }
                shape = state.getCollisionShape(blocks, owner);
            }
        }
        double entry = sweep.firstBlockContact(start, owner, shape);
        if (reflectedFiber != null) {
            firstFiberContact = ReflectedFiberPorts.firstContact(blocks, owner, reflectedFiber, start, distance, Math.min(entry, firstFiberContact), sweep::firstContact);
        }
        if (!wins(entry)) {
            return;
        }

        recordHit(entry, null);
        impact = sweep.surface(entry);
        if (port == null) {
            return;
        }

        Vec3 center = start.add(sweep.frame.direction.scale(entry));
        if (port.illuminatedArea(owner, center, profile.widthAt(entry)) <= 0) {
            return;
        }

        hitPort = port;
    }

    private boolean wins(double entry) {
        return entry < distance || entry == distance && reason != Stop.UNLOADED && (obstacle == null || owner.compareTo(obstacle) < 0);
    }

    private void recordHit(double entry, @Nullable Vec3 normal) {
        distance = entry;
        reason = Stop.BLOCK;
        obstacle = owner.immutable();
        opticPass = null;
        mirrorNormal = normal;
        hitPort = null;
        light = null;
    }

    private void receive() {
        double entry = sweep.firstBlockContact(start, owner, PhotothermalChamberPort.getLaserShape());
        if (!wins(entry)) {
            return;
        }

        recordHit(entry, null);
        impact = sweep.surface(entry);
        for (Direction side : Iterate.directions) {
            PhotothermalChamberPort port = PhotothermalChamberPort.facing(side);
            if (port == null || sweep.frame.direction.get(side.getAxis()) * side.getAxisDirection().getStep() >= 0) {
                continue;
            }

            PortFootprint patch = PortFootprint.measure(owner, port, side, start, sweep.frame, profile, range);
            if (patch == null || Math.abs(patch.near() - entry) > FACE_TOLERANCE) {
                continue;
            }

            hitPort = port;
            light = patch;
            return;
        }
    }

    private void stopAtColumn(int cx, int cz) {
        double x = SectionPos.sectionToBlockCoord(cx) - start.x;
        double z = SectionPos.sectionToBlockCoord(cz) - start.z;
        double entry = sweep.firstContact(x, columnBottom, z, x + SectionPos.SECTION_SIZE, columnTop, z + SectionPos.SECTION_SIZE, true);
        if (entry > distance) {
            return;
        }

        distance = entry;
        reason = Stop.UNLOADED;
        mirrorNormal = null;
        light = null;
        obstacle = null;
        opticPass = null;
        hitPort = null;
    }

    @FunctionalInterface
    private interface Exit {
        StraightLaserHit join(StraightLaserHit end, @Nullable PortFootprint light);
    }

    private record LensExit(StraightLaserHit contact, BeamWidthProfile outgoing, @Nullable Direction side, @Nullable Vec3 normal) implements Exit {
        private static LensExit of(StraightLaserHit hit, Pass pass) {
            Vec3 normal = pass.normal();
            Direction side = Direction.getNearest(normal.x, normal.y, normal.z);
            if (normal.with(side.getAxis(), 0).lengthSqr() == 0) {
                return new LensExit(hit, pass.profile(), side, null);
            }

            return new LensExit(hit, pass.profile(), null, normal);
        }

        @Override
        public StraightLaserHit join(StraightLaserHit end, @Nullable PortFootprint light) {
            Transmission leg = new Transmission(outgoing, end, light, side, normal);
            return new StraightLaserHit(contact.distance(), contact.center(), contact.reason(), contact.obstacle(), null, null, leg);
        }
    }

    private record MirrorExit(StraightLaserHit contact, Vec3 front, Vec3 direction, Vec3 transverse, BeamWidthProfile profile, double remaining) implements Exit {
        private static MirrorExit at(StraightLaserHit hit, Vec3 normal, SquareBeamSweep frame, BeamWidthProfile profile, double remaining) {
            Vec3 front = normal.dot(frame.direction) > 0 ? normal.scale(-1) : normal;
            BeamWidthProfile outgoing = new BeamWidthProfile(profile.signedWidthAt(hit.distance()), profile.slope());
            return new MirrorExit(hit, front, MirrorStrike.reflected(frame.direction, normal), MirrorStrike.reflected(frame.transverse, normal), outgoing, remaining);
        }

        @Override
        public StraightLaserHit join(StraightLaserHit end, @Nullable PortFootprint light) {
            Fold fold = new Fold(front, direction, profile, remaining, light);
            Reflection leg = new Reflection(transverse, end, fold);
            return new StraightLaserHit(contact.distance(), contact.center(), contact.reason(), contact.obstacle(), null, leg);
        }

        private TaperedLaserQuery depart(LoadedBlocks blocks) {
            return new TaperedLaserQuery(blocks, contact.obstacle(), null, contact.center(), direction, transverse, profile, remaining, null, true);
        }
    }

    private record LoadedBlocks(Level level, boolean scene) implements BlockGetter {
        @Override
        public @Nullable BlockEntity getBlockEntity(BlockPos pos) {
            BlockGetter chunk = column(pos);
            if (chunk == null) {
                return null;
            }

            return chunk.getBlockEntity(pos);
        }

        @Override
        public BlockState getBlockState(BlockPos pos) {
            BlockGetter chunk = column(pos);
            if (chunk == null) {
                return Blocks.AIR.defaultBlockState();
            }

            return chunk.getBlockState(pos);
        }

        @Override
        public FluidState getFluidState(BlockPos pos) {
            BlockGetter chunk = column(pos);
            if (chunk == null) {
                return Fluids.EMPTY.defaultFluidState();
            }

            return chunk.getFluidState(pos);
        }

        @Override
        public int getMinBuildHeight() {
            return level.getMinBuildHeight();
        }

        @Override
        public int getHeight() {
            return level.getHeight();
        }

        private boolean onShip(BlockPos pos) {
            return !scene && SubLevelBridge.resolve(level, pos).inSubLevel();
        }

        private @Nullable BlockGetter column(BlockPos pos) {
            return column(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()));
        }

        private @Nullable BlockGetter column(int x, int z) {
            if (scene) {
                return level;
            }

            return level.getChunkSource().getChunkNow(x, z);
        }
    }
}
