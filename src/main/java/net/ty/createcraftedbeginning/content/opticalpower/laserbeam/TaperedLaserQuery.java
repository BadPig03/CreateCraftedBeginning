package net.ty.createcraftedbeginning.content.opticalpower.laserbeam;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.ty.createcraftedbeginning.api.optics.AxialLens;
import net.ty.createcraftedbeginning.api.optics.LaserOptic;
import net.ty.createcraftedbeginning.api.optics.LaserOpticBlock;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.MountedTrace.Strike;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.OpticStrike.Panel;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.OpticStrike.Pass;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.OpticalOcclusion.Candidates;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.OpticalOcclusion.Kind;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserBeam.Launch;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Fold;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Reflection;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Stop;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Transmission;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserQuery.Trace;
import net.ty.createcraftedbeginning.platform.SubLevelBridge;
import net.ty.createcraftedbeginning.registry.CCBBlocks;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayDeque;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class TaperedLaserQuery {
    private final LoadedBlocks blocks;
    private final @Nullable BlockPos source;
    private final @Nullable VoxelShape sourceFrame;
    private final Vec3 start;
    private final BeamWidthProfile profile;
    private final @Nullable Direction travel;
    private final OpticalOcclusion occlusion;
    private final double range;
    private @Nullable Vec3 mirrorNormal;
    private @Nullable Pass opticPass;
    private @Nullable BeamContact impact;
    private boolean reusable = true;
    private double firstFiberContact = Double.POSITIVE_INFINITY;
    private final TaperedBeamSweep sweep;
    private final Vec3 extentPerWidth;
    private @Nullable LongOpenHashSet missing;
    private final MutableBlockPos owner = new MutableBlockPos();
    private final double columnBottom;
    private final double columnTop;
    private double distance;
    private Stop reason = Stop.RANGE;
    private @Nullable BlockPos obstacle;

    private TaperedLaserQuery(LoadedBlocks blocks, @Nullable BlockPos source, @Nullable VoxelShape sourceFrame, Vec3 start, Vec3 heading, Vec3 transverse, BeamWidthProfile profile, double range, @Nullable Direction travel, OpticalOcclusion occlusion) {
        if (!Double.isFinite(start.x) || !Double.isFinite(start.y) || !Double.isFinite(start.z)) {
            throw new IllegalArgumentException("Beam origin must have finite coordinates; got " + start + '.');
        }

        this.blocks = blocks;
        this.source = source;
        this.sourceFrame = sourceFrame;
        this.start = start;
        this.profile = profile;
        this.travel = travel;
        this.occlusion = occlusion;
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

    static Trace project(Level level, BlockPos emitter, Direction facing, int range, @Nullable Launch launch, @Nullable MountedTrace moving, @Nullable List<Stationary> prefix) {
        return project(level, emitter, facing, range, launch, moving, prefix, null);
    }

    static Trace project(Level level, BlockPos emitter, Direction facing, int range, @Nullable Launch launch, @Nullable MountedTrace moving, @Nullable List<Stationary> prefix, @Nullable VisibleEntityClip entities) {
        Vec3 start = launch == null ? Vec3.atCenterOf(emitter).relative(facing, 0.5) : launch.start();
        BearingBeamFrame initial = launch == null ? BearingBeamFrame.axial(start, facing, range) : launch.frame(range);
        TaperedLaserQuery query = new TaperedLaserQuery(new LoadedBlocks(level, false), launch == null ? emitter : null, null, start, initial.direction(), initial.transverse(), initial.profile(), range, launch == null ? facing : null, new OpticalOcclusion(entities));
        return query.project(moving, prefix);
    }

    static Trace project(Level level, @Nullable BlockPos source, @Nullable VoxelShape sourceFrame, BearingBeamFrame initial, @Nullable Direction travel, @Nullable MountedTrace moving, @Nullable List<Stationary> prefix) {
        TaperedLaserQuery query = new TaperedLaserQuery(new LoadedBlocks(level, false), source, sourceFrame, initial.start(), initial.direction(), initial.transverse(), initial.profile(), initial.length(), travel, new OpticalOcclusion());
        return query.project(moving, prefix);
    }

    static StraightLaserHit scene(Level level, BlockPos source, Direction facing, int range) {
        BearingBeamFrame initial = BearingBeamFrame.axial(Vec3.atCenterOf(source).relative(facing, 0.5), facing, range);
        TaperedLaserQuery query = new TaperedLaserQuery(new LoadedBlocks(level, true), source, null, initial.start(), initial.direction(), initial.transverse(), initial.profile(), range, facing, new OpticalOcclusion());
        return query.project(null, null).hit();
    }

    private Trace project(@Nullable MountedTrace moving, @Nullable List<Stationary> prefix) {
        Trace trace = followOptics(null, true, moving, prefix);
        return new Trace(occlusion.complete(trace.hit()), trace.reusable());
    }

    static Trace throughOptic(Level level, Trace incoming, Pass pass, Vec3 direction, Vec3 transverse, double remaining, @Nullable Direction travel, OpticalOcclusion path) {
        StraightLaserHit hit = incoming.hit();
        BeamWidthProfile profile = pass.profile();
        TaperedLaserQuery query = new TaperedLaserQuery(new LoadedBlocks(level, false), hit.obstacle(), pass.frame(), hit.center(), direction, transverse, profile, remaining, travel, path);
        return query.followOptics(LensExit.of(hit, pass), incoming.reusable(), null, null);
    }

    private Trace followOptics(@Nullable Exit entrance, boolean cacheable, @Nullable MountedTrace moving, @Nullable List<Stationary> prefix) {
        ArrayDeque<Exit> exits = null;
        int index = 0;
        TaperedLaserQuery query = this;
        while (true) {
            Trace trace;
            if (prefix != null && index < prefix.size()) {
                Stationary saved = prefix.get(index);
                trace = saved.trace();
                query.mirrorNormal = saved.normal();
                query.opticPass = saved.pass();
                occlusion.restore(saved.candidates());
            }
            else {
                trace = query.solve();
                if (prefix != null && trace.reusable()) {
                    prefix.add(new Stationary(trace, query.mirrorNormal, query.opticPass, occlusion.candidates()));
                }
            }
            index++;
            StraightLaserHit hit = trace.hit();
            Panel panel = null;
            if (moving != null) {
                Strike strike = moving.scan(query.start, query.sweep, hit.distance(), occlusion);
                if (strike != null && (strike.hit().distance() < hit.distance() || hit.reason() == Stop.RANGE && strike.hit().distance() == hit.distance())) {
                    hit = strike.hit();
                    query.mirrorNormal = strike.mirror();
                    query.opticPass = strike.pass();
                    panel = strike.panel();
                    prefix = null;
                }
            }
            StraightLaserHit resolved = occlusion.trace(query.start, query.sweep, hit, query.mirrorNormal, query.opticPass);
            if (resolved != hit) {
                hit = resolved;
                query.mirrorNormal = null;
                query.opticPass = null;
            }
            if (!trace.reusable()) {
                cacheable = false;
                prefix = null;
            }
            double remaining = query.range - hit.distance();
            Vec3 normal = query.mirrorNormal;
            Pass pass = query.opticPass;
            if (remaining <= 0 || remaining >= query.range || normal == null && pass == null) {
                if (entrance != null) {
                    hit = entrance.join(hit, hit.portLight());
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
                if (panel != null) {
                    occlusion.reflected(panel);
                }
                MirrorExit exit = MirrorExit.at(hit, normal, frame, query.profile, remaining);
                entrance = exit;
                query = exit.depart(blocks, occlusion);
                continue;
            }

            BeamWidthProfile outgoing = pass.profile();
            entrance = LensExit.of(hit, pass);
            boolean mounted = hit.reason() == Stop.MOVING_BLOCK;
            query = new TaperedLaserQuery(blocks, mounted ? null : hit.obstacle(), mounted ? null : pass.frame(), hit.center(), frame.direction, frame.transverse, outgoing, remaining, mounted ? null : query.travel, occlusion);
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
        Vec3 fromExtent = extentPerWidth.scale(profile.envelopeWidth(0));
        Long2ObjectOpenHashMap<short[]> visited = new Long2ObjectOpenHashMap<>(4);
        while (true) {
            double end = Math.min(next, distance);
            Vec3 to = start.add(direction.scale(end));
            Vec3 toExtent = extentPerWidth.scale(profile.envelopeWidth(end));
            visit(from, fromExtent, to, toExtent, visited);
            if (next >= distance || extentPerWidth.get(axis) == 0 && occlusion.coversLayer(axis, speed, to, extentPerWidth.scale(profile.widthAt(end)))) {
                break;
            }

            from = to;
            fromExtent = toExtent;
            next += stride;
        }

        boolean cacheable = reusable && firstFiberContact > distance;
        Vec3 center = start.add(direction.scale(distance));
        StraightLaserHit hit = new StraightLaserHit(distance, center, reason, obstacle).surface(impact);
        return new Trace(hit, cacheable);
    }

    private void visit(Vec3 a, Vec3 ea, Vec3 b, Vec3 eb, Long2ObjectOpenHashMap<short[]> visited) {
        int pad = StraightLaserQuery.OWNER_PADDING;
        int x0 = Mth.ceil(Math.min(a.x - ea.x, b.x - eb.x)) - 1 - pad;
        int z0 = Mth.ceil(Math.min(a.z - ea.z, b.z - eb.z)) - 1 - pad;
        int x1 = Mth.floor(Math.max(a.x + ea.x, b.x + eb.x)) + pad;
        int z1 = Mth.floor(Math.max(a.z + ea.z, b.z + eb.z)) + pad;
        int y0 = Math.max(blocks.getMinBuildHeight(), Mth.ceil(Math.min(a.y - ea.y, b.y - eb.y)) - 1 - pad);
        int y1 = Math.min(blocks.getMaxBuildHeight() - 1, Mth.floor(Math.max(a.y + ea.y, b.y + eb.y)) + pad);
        int firstSection = SectionPos.blockToSectionCoord(y0);
        int lastSection = SectionPos.blockToSectionCoord(y1);
        int maxChunkX = SectionPos.blockToSectionCoord(x1);
        int minChunkZ = SectionPos.blockToSectionCoord(z0);
        int maxChunkZ = SectionPos.blockToSectionCoord(z1);
        for (int cx = SectionPos.blockToSectionCoord(x0); cx <= maxChunkX; cx++) {
            for (int cz = minChunkZ; cz <= maxChunkZ; cz++) {
                BlockGetter chunk = blocks.column(cx, cz);
                if (chunk == null) {
                    if (missing == null) {
                        missing = new LongOpenHashSet();
                    }
                    if (missing.add(ChunkPos.asLong(cx, cz))) {
                        stopAtColumn(cx, cz);
                    }
                    if (reason == Stop.UNLOADED && distance == 0) {
                        return;
                    }

                    continue;
                }

                if (y0 > y1) {
                    continue;
                }

                int bx = SectionPos.sectionToBlockCoord(cx);
                int bz = SectionPos.sectionToBlockCoord(cz);
                int maxX = Math.min(x1, bx + SectionPos.SECTION_MAX_INDEX);
                int minZ = Math.max(z0, bz);
                int maxZ = Math.min(z1, bz + SectionPos.SECTION_MAX_INDEX);
                short[] first = visited.computeIfAbsent(SectionPos.asLong(cx, firstSection, cz), ignored -> new short[SectionPos.SECTION_SIZE * SectionPos.SECTION_SIZE]);
                for (int x = Math.max(x0, bx); x <= maxX; x++) {
                    for (int z = minZ; z <= maxZ; z++) {
                        int column = (x - bx) * SectionPos.SECTION_SIZE + z - bz;
                        for (int section = firstSection; section <= lastSection; section++) {
                            short[] seen = section == firstSection ? first : visited.computeIfAbsent(SectionPos.asLong(cx, section, cz), ignored -> new short[SectionPos.SECTION_SIZE * SectionPos.SECTION_SIZE]);
                            int base = SectionPos.sectionToBlockCoord(section);
                            int low = Math.max(0, y0 - base);
                            int high = Math.min(SectionPos.SECTION_MAX_INDEX, y1 - base);
                            int unread = (2 << high) - (1 << low) & ~seen[column];
                            seen[column] |= (short) unread;
                            while (unread != 0) {
                                owner.set(x, base + Integer.numberOfTrailingZeros(unread), z);
                                inspect(chunk);
                                unread &= unread - 1;
                            }
                        }
                    }
                }
            }
        }
    }

    private void inspect(BlockGetter chunk) {
        VoxelShape shape;
        if ((sourceFrame != null || travel != null) && owner.equals(source)) {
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

            if (state.is(CCBBlocks.PHOTOTHERMAL_CHAMBER_BLOCK.get()) && !blocks.onShip(owner)) {
                occlusion.detector(owner, Kind.CHAMBER);
                return;
            }
            if (state.is(CCBBlocks.AMETHYST_CAPTURE_CAGE_BLOCK.get())) {
                occlusion.detector(owner, Kind.CAGE);
                return;
            }
            if (state.is(CCBBlocks.AMETHYST_SOUND_SUPPRESSOR_BLOCK.get()) && !blocks.onShip(owner)) {
                occlusion.detector(owner, Kind.CRYSTAL);
                return;
            }

            Block block = state.getBlock();
            boolean solidOptic = false;
            if (block instanceof LaserOpticBlock provider) {
                boolean onShip = blocks.onShip(owner);
                LaserOptic optic = onShip ? null : provider.findLaserOptic(blocks, owner, state);
                solidOptic = onShip || optic != null;
                if (optic != null) {
                    OpticStrike strike = OpticStrike.resolve(optic, owner, start, sweep, travel == null && owner.equals(source), travel, range, 1);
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

            shape = state.getCollisionShape(blocks, owner);
            boolean dynamic = reusable && block.hasDynamicShape();
            if (!solidOptic) {
                double entry = occlusion.inspect(owner, shape, start, sweep);
                if (dynamic && state.is(CCBBlocks.OPTICAL_FIBER_BLOCK.get())) {
                    firstFiberContact = ReflectedFiberPorts.firstContact(blocks, owner, state, start, distance, Math.min(entry, firstFiberContact), sweep::firstContact);
                }
                else if (dynamic) {
                    reusable = false;
                }
                return;
            }
            if (dynamic && (travel != null || !(block instanceof AxialLens.Block))) {
                reusable = false;
            }
        }
        double entry = sweep.firstBlockContact(start, owner, shape);
        if (wins(entry)) {
            recordHit(entry, null);
            impact = sweep.surface(entry);
        }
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
        obstacle = null;
        opticPass = null;
    }

    // Only stationary candidates before the first redirect survive a change in mounted pose.
    record Stationary(Trace trace, @Nullable Vec3 normal, @Nullable Pass pass, Candidates candidates) {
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

        private TaperedLaserQuery depart(LoadedBlocks blocks, OpticalOcclusion occlusion) {
            return new TaperedLaserQuery(blocks, contact.reason() == Stop.MOVING_BLOCK ? null : contact.obstacle(), null, contact.center(), direction, transverse, profile, remaining, null, occlusion);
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
