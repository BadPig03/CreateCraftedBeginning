package net.ty.createcraftedbeginning.content.opticalpower.laserbeam;

import it.unimi.dsi.fastutil.HashCommon;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.QuartPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.EntityBeamPath.Blockage;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.ShutterMotion.Mounted;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.ShutterMotion.Target;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserBeam.Launch;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Leg;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Reflection;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Stop;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserQuery.Trace;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.TaperedLaserQuery.Stationary;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.DoubleSupplier;
import java.util.function.IntSupplier;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@Internal
public final class LaserBeamTracker {
    private static final int ENTITY_SAMPLE_TICKS = 4;
    private static final double BEAM_HALF_DIAGONAL = 1.4142135623730951 * StraightLaserQuery.HALF_WIDTH;

    private final BlockEntity owner;
    private final int entitySamplePhase;
    private final IntSupplier rangeSetting;
    private final DoubleSupplier allocatedFlux;
    private final Consumer<@Nullable StraightLaserHit> onPublication;
    private @Nullable StraightLaserRuntime runtime;
    private @Nullable StraightLaserCache cache;
    private @Nullable EntityBeamPath entityPath;
    private List<Entity> blockers = List.of();
    private @Nullable StraightLaserBeam published;
    private @Nullable StraightLaserHit publishedWorld;
    private @Nullable AABB directBounds;
    private @Nullable AABB extendedBounds;
    private @Nullable ShutterOpticalPath opticalPath;
    private @Nullable ShutterOpticalPath redirectedPath;
    private boolean retryReflection;
    private boolean motionDirty;

    public LaserBeamTracker(BlockEntity owner, IntSupplier rangeSetting, DoubleSupplier allocatedFlux, Consumer<@Nullable StraightLaserHit> onPublication) {
        this.owner = owner;
        BlockPos pos = owner.getBlockPos();
        long cell = BlockPos.asLong(QuartPos.fromBlock(pos.getX()), QuartPos.fromBlock(pos.getY()), QuartPos.fromBlock(pos.getZ()));
        entitySamplePhase = Math.floorMod(HashCommon.murmurHash3(cell) - pos.hashCode(), ENTITY_SAMPLE_TICKS);
        this.rangeSetting = rangeSetting;
        this.allocatedFlux = allocatedFlux;
        this.onPublication = onPublication;
    }

    private static Trace traceWorld(ServerLevel level, BlockPos pos, Direction facing, int range, @Nullable Launch launch) {
        if (launch == null) {
            return StraightLaserQuery.trace(level, pos, facing, range);
        }

        return TaperedLaserQuery.project(level, pos, facing, range, launch, null, null);
    }

    public void supply(ServerLevel level, boolean assigned) {
        if (!assigned || owner.isRemoved()) {
            detach();
            return;
        }

        StraightLaserRuntime target = StraightLaserRuntime.in(level);
        if (runtime == target) {
            return;
        }

        detach();
        runtime = target;
        target.add(this);
    }

    public void enqueue() {
        if (runtime == null) {
            return;
        }

        runtime.enqueue(this);
    }

    public void detach() {
        withdraw();
        if (runtime == null) {
            return;
        }

        runtime.remove(this);
        runtime = null;
    }

    public @Nullable StraightLaserBeam current() {
        if (published == null || owner.isRemoved() || !(owner.getLevel() instanceof ServerLevel level) || !level.isLoaded(owner.getBlockPos()) || fluxLm() <= 0) {
            return null;
        }

        return published;
    }

    public StraightLaserHit preview(ServerLevel level) {
        BlockPos pos = owner.getBlockPos();
        Direction facing = owner.getBlockState().getValue(DirectionalBlock.FACING);
        int range = rangeSetting.getAsInt();
        Launch launch = Launch.of(level, pos, facing);
        Trace world = traceWorld(level, pos, facing, range, launch);
        return clip(level, pos, facing, range, world.hit(), launch).hit();
    }

    public @Nullable StraightLaserHit query() {
        if (!(owner.getLevel() instanceof ServerLevel level) || owner.isRemoved()) {
            withdraw();
            return null;
        }

        double flux = fluxLm();
        if (flux <= 0) {
            withdraw();
            return null;
        }

        BlockPos pos = owner.getBlockPos();
        Direction facing = owner.getBlockState().getValue(DirectionalBlock.FACING);
        int range = rangeSetting.getAsInt();
        Launch launch = Launch.of(level, pos, facing);
        StraightLaserHit hit = clip(level, pos, facing, range, geometry(level, pos, facing, range, launch), launch).hit();
        StraightLaserBeam beam = new StraightLaserBeam(pos, facing, range, flux, hit, launch);
        Blockage blockage = resolveEntityPath(beam).sample(level, cache);
        if (blockage == null) {
            return hit;
        }

        return blockage.stop();
    }

    double fluxLm() {
        return allocatedFlux.getAsDouble();
    }

    boolean needsRefresh(double flux) {
        if (flux <= 0) {
            return published != null || cache != null;
        }

        StraightLaserBeam beam = published;
        StraightLaserCache worldCache = cache;
        return retryReflection || beam == null || worldCache == null || worldCache.tagsChanged() || publishedWorld != worldCache.hit || beam.fluxLm() != flux;
    }

    void motionChanged() {
        motionDirty = true;
    }

    private static AABB directBounds(BlockPos pos, Direction facing, StraightLaserHit world, @Nullable Launch launch) {
        return launch == null ? BearingBeamFrame.axialBounds(pos, facing, world.center()) : new AABB(launch.start(), world.center()).inflate(BEAM_HALF_DIAGONAL);
    }

    private static boolean crosses(@Nullable AABB direct, @Nullable ShutterOpticalPath path, AABB bounds, @Nullable ShipShutter ship) {
        return direct != null && bounds.intersects(direct) && (ship == null || ship.overlaps(direct)) || path != null && path.crosses(bounds, ship);
    }

    boolean crosses(AABB bounds, @Nullable ShipShutter ship) {
        return crosses(directBounds, opticalPath, bounds, ship) || crosses(extendedBounds, redirectedPath, bounds, ship);
    }

    void refresh(ServerLevel level) {
        double flux = fluxLm();
        if (flux <= 0 || owner.isRemoved()) {
            withdraw();
            return;
        }

        BlockPos pos = owner.getBlockPos();
        if (!level.isLoaded(pos)) {
            withdraw();
            return;
        }

        Direction facing = owner.getBlockState().getValue(DirectionalBlock.FACING);
        int range = rangeSetting.getAsInt();
        Launch launch = Launch.of(level, pos, facing);
        StraightLaserHit world = geometry(level, pos, facing, range, launch);
        boolean reuse = world == publishedWorld && !motionDirty && !retryReflection && entityPath != null;
        if (world != publishedWorld) {
            publishedWorld = world;
            directBounds = directBounds(pos, facing, world, launch);
            opticalPath = launch == null ? ShutterOpticalPath.of(world, facing) : launch.path(world);
        }

        Trace trace = reuse ? new Trace(entityPath.beam.hit(), true) : clip(level, pos, facing, range, world, launch);
        motionDirty = false;
        StraightLaserHit hit = trace.hit();
        retryReflection = !trace.reusable();
        StraightLaserHit redirect = null;
        Reflection incoming = null;
        extendedBounds = null;
        if (hit != world) {
            StraightLaserHit stationary = world;
            StraightLaserHit previous = null;
            StraightLaserHit turn = hit;
            while (true) {
                Leg leg = turn.outgoing();
                Leg original = stationary.outgoing();
                if (turn.distance() > stationary.distance() || original == null && leg != null) {
                    redirect = previous == null ? hit : previous;
                    if (previous == null && turn.distance() > stationary.distance()) {
                        extendedBounds = directBounds(pos, facing, hit, launch);
                    }
                    break;
                }

                if (leg == null) {
                    break;
                }

                if (turn.reason() == Stop.MOVING_BLOCK) {
                    redirect = turn;
                    break;
                }

                if (leg instanceof Reflection mirror) {
                    incoming = mirror;
                }
                previous = turn;
                turn = leg.end();
                stationary = original.end();
            }
        }

        if (redirect != null && redirect.transmission() != null && incoming != null) {
            redirectedPath = ShutterOpticalPath.of(redirect, incoming.redirectDirection(), incoming.transverse());
        }
        else {
            incoming = null;
            if (redirect == null) {
                redirectedPath = null;
            }
            else {
                redirectedPath = launch == null ? ShutterOpticalPath.of(redirect, facing) : launch.path(redirect);
            }
        }
        if (cache != null) {
            cache.redirect(redirect, incoming, extendedBounds != null);
        }
        StraightLaserBeam base = new StraightLaserBeam(pos.immutable(), facing, range, flux, hit, launch);
        EntityBeamPath nextPath = resolveEntityPath(base);
        boolean due = samplesAt(level.getGameTime());
        if (nextPath == entityPath && !due) {
            return;
        }

        entityPath = nextPath;
        sampleEntities(level, due);
    }

    boolean samplesAt(long time) {
        return Math.floorMod(time, ENTITY_SAMPLE_TICKS) == entitySamplePhase;
    }

    void sampleEntities(ServerLevel level, boolean damage) {
        EntityBeamPath path = entityPath;
        if (path == null || owner.isRemoved() || fluxLm() <= 0) {
            return;
        }

        StraightLaserBeam base = path.beam;
        Blockage blockage = null;
        if (damage) {
            blockage = path.sample(level, cache);
        }
        else if (!blockers.isEmpty()) {
            blockage = path.reclip(level, cache, blockers);
        }
        StraightLaserBeam current = base;
        if (blockage == null) {
            blockers = List.of();
        }
        else {
            blockers = blockage.targets();
            current = new StraightLaserBeam(base.emitter(), base.facing(), base.range(), base.fluxLm(), blockage.stop(), base.mounted());
        }
        publish(current);
        if (!damage) {
            return;
        }

        StraightLaserHit hit = current.hit();
        if (runtime != null) {
            runtime.cages.hit(hit);
        }
        for (Entity target : blockers) {
            LaserDamage.hit(level, target);
        }
    }

    private EntityBeamPath resolveEntityPath(StraightLaserBeam beam) {
        EntityBeamPath path = entityPath;
        if (path != null && path.beam.equals(beam)) {
            return path;
        }

        ShutterOpticalPath outgoing = beam.hit() == publishedWorld ? opticalPath : ShutterOpticalPath.of(beam.hit(), beam.direction(), beam.transverse());
        return new EntityBeamPath(beam, outgoing);
    }

    private void publish(StraightLaserBeam next) {
        StraightLaserBeam beam = published;
        if (next.equals(beam)) {
            return;
        }

        published = next;
        if (runtime != null) {
            runtime.cages.change(beam, published);
            runtime.receivers.change(beam, published);
            runtime.crystals.change(beam, published);
            runtime.display.change(beam, published);
        }
        onPublication.accept(next.hit());
    }

    private Trace clip(ServerLevel level, BlockPos pos, Direction facing, int range, StraightLaserHit world, @Nullable Launch launch) {
        List<Target> targets = StraightLaserRuntime.mountedTargets(level);
        if (targets.isEmpty()) {
            return new Trace(world, true);
        }

        AABB direct = directBounds;
        ShutterOpticalPath path = opticalPath;
        if (world != publishedWorld) {
            direct = directBounds(pos, facing, world, launch);
            path = launch == null ? ShutterOpticalPath.of(world, facing) : launch.path(world);
        }
        for (Target target : targets) {
            boolean intersects = switch (target) {
                case ShipShutter ship -> crosses(direct, path, ship.bounds(), ship);
                case Mounted mounted -> crosses(direct, path, mounted.reach(), null);
            };
            if (!intersects) {
                continue;
            }

            List<Stationary> prefix = cache != null && world == cache.hit ? cache.prefix() : null;
            return TaperedLaserQuery.project(level, pos, facing, range, launch, new MountedTrace(level, pos, targets), prefix);
        }
        return new Trace(world, true);
    }

    private StraightLaserHit geometry(ServerLevel level, BlockPos pos, Direction facing, int range, @Nullable Launch launch) {
        StraightLaserCache worldCache = cache;
        if (worldCache != null && Objects.equals(worldCache.launch, launch) && worldCache.matches(level, pos, facing, range)) {
            return worldCache.hit;
        }

        clearCache();
        Trace trace = traceWorld(level, pos, facing, range, launch);
        StraightLaserHit hit = trace.hit();
        if (trace.reusable()) {
            cache = new StraightLaserCache(level, pos, facing, range, hit, this, runtime, launch);
        }
        return hit;
    }

    private void withdraw() {
        if (published != null) {
            if (runtime != null) {
                runtime.cages.change(published, null);
                runtime.receivers.change(published, null);
                runtime.crystals.change(published, null);
                runtime.display.change(published, null);
            }
            onPublication.accept(null);
        }
        published = null;
        publishedWorld = null;
        entityPath = null;
        blockers = List.of();
        directBounds = null;
        extendedBounds = null;
        opticalPath = null;
        redirectedPath = null;
        retryReflection = false;
        clearCache();
    }

    private void clearCache() {
        if (cache == null) {
            return;
        }

        cache.remove();
        cache = null;
    }
}
