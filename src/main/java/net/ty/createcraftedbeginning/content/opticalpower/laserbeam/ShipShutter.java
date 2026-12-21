package net.ty.createcraftedbeginning.content.opticalpower.laserbeam;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.api.optics.LaserOptic;
import net.ty.createcraftedbeginning.api.optics.LaserOptic.Mirror;
import net.ty.createcraftedbeginning.api.optics.LaserOpticBlock;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.MountedPose.Basis;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.ShutterMotion.Target;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.PortFace;
import net.ty.createcraftedbeginning.content.opticalpower.photothermalchamber.PhotothermalChamberPort;
import net.ty.createcraftedbeginning.platform.SubLevelBridge.BodyPose;
import net.ty.createcraftedbeginning.platform.SubLevelBridge.RenderGeometry;
import net.ty.createcraftedbeginning.registry.CCBBlocks;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniond;
import org.joml.Vector3d;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.UUID;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class ShipShutter implements Target {
    private final Level level;
    private final BodyPose body;
    private final Basis basis;
    private final AABB bounds;
    private final Vec3 center;
    private final Vec3 halfSize;

    ShipShutter(Level level, BodyPose body) {
        this.level = level;
        this.body = body;
        RenderGeometry geometry = body.geometry();
        Quaterniond rotation = new Quaterniond(geometry.rotationX(), geometry.rotationY(), geometry.rotationZ(), geometry.rotationW());
        basis = new Basis(axis(rotation, 1, 0, 0), axis(rotation, 0, 1, 0), axis(rotation, 0, 0, 1));
        AABB local = body.localBounds().inflate(StraightLaserQuery.OWNER_PADDING);
        bounds = worldBounds(local);
        center = bounds.getCenter();
        halfSize = new Vec3(local.getXsize(), local.getYsize(), local.getZsize()).multiply(geometry.scale()).scale(0.5);
    }

    private static Vec3 axis(Quaterniond rotation, int x, int y, int z) {
        Vector3d axis = rotation.transform(new Vector3d(x, y, z));
        return new Vec3(axis.x, axis.y, axis.z);
    }

    private static double radius(Vec3 axis, double dx, double dy, double dz) {
        return Math.abs(axis.x) * dx + Math.abs(axis.y) * dy + Math.abs(axis.z) * dz;
    }

    AABB bounds() {
        return bounds;
    }

    boolean owns(UUID id) {
        return body.id().equals(id);
    }

    boolean matches(BodyPose current) {
        if (!body.localBounds().equals(current.localBounds())) {
            return false;
        }

        RenderGeometry previous = body.geometry();
        RenderGeometry next = current.geometry();
        return previous.position().equals(next.position()) && previous.pivot().equals(next.pivot()) && previous.scale().equals(next.scale()) && previous.rotationX() == next.rotationX() && previous.rotationY() == next.rotationY() && previous.rotationZ() == next.rotationZ() && previous.rotationW() == next.rotationW();
    }

    boolean overlaps(AABB candidate) {
        Vec3 offset = basis.local(candidate.getCenter().subtract(center));
        double dx = candidate.getXsize() / 2;
        double dy = candidate.getYsize() / 2;
        double dz = candidate.getZsize() / 2;
        return Math.abs(offset.x) <= halfSize.x + radius(basis.x(), dx, dy, dz) && Math.abs(offset.y) <= halfSize.y + radius(basis.y(), dx, dy, dz) && Math.abs(offset.z) <= halfSize.z + radius(basis.z(), dx, dy, dz);
    }

    AABB blockBounds(BlockPos pos) {
        return worldBounds(new AABB(pos).inflate(StraightLaserQuery.OWNER_PADDING));
    }

    private @Nullable LocalRay localRay(BearingBeamFrame beam) {
        RenderGeometry pose = body.geometry();
        Vec3 start = basis.local(beam.start().subtract(pose.position()));
        SquareBeamSweep frame = new SquareBeamSweep(basis.local(beam.direction()), basis.local(beam.transverse()));
        AABB path = beam.bounds(start, start.add(frame.direction.scale(beam.length())), frame);
        Vec3 scale = pose.scale();
        Vec3 pivot = pose.pivot();
        AABB owners = new AABB(path.minX / scale.x + pivot.x, path.minY / scale.y + pivot.y, path.minZ / scale.z + pivot.z, path.maxX / scale.x + pivot.x, path.maxY / scale.y + pivot.y, path.maxZ / scale.z + pivot.z).inflate(StraightLaserQuery.OWNER_PADDING);
        AABB plot = body.localBounds();
        if (!owners.intersects(plot)) {
            return null;
        }

        AABB search = owners.intersect(plot);
        BlockPos min = BlockPos.containing(search.minX, search.minY, search.minZ);
        BlockPos max = BlockPos.containing(Math.nextDown(search.maxX), Math.nextDown(search.maxY), Math.nextDown(search.maxZ));
        return new LocalRay(start, frame, scale, pivot, BlockPos.betweenClosed(min, max));
    }

    void inspect(BearingBeamFrame beam, @Nullable BlockPos emitter, MountedTrace trace, OpticalOcclusion occlusion) {
        LocalRay ray = localRay(beam);
        if (ray == null) {
            return;
        }

        Vec3 scale = ray.scale();
        TaperedBeamSweep sweep = new TaperedBeamSweep(ray.frame(), beam.profile(), beam.length());
        for (BlockPos owner : ray.owners()) {
            if (owner.equals(emitter) || !level.isLoaded(owner)) {
                continue;
            }

            BlockState state = level.getBlockState(owner);
            if (LaserTransparency.passes(state)) {
                continue;
            }

            Vec3 offset = ray.offset(owner);
            if (state.is(CCBBlocks.PHOTOTHERMAL_CHAMBER_BLOCK.get())) {
                occlusion.movingChamber(owner.immutable(), offset, sweep, scale, this);
                continue;
            }

            if (state.is(CCBBlocks.AMETHYST_SOUND_SUPPRESSOR_BLOCK.get()) && scale.x == 1 && scale.y == 1 && scale.z == 1) {
                occlusion.movingCrystal(owner.immutable(), offset, sweep);
                continue;
            }

            LaserOptic optic = optic(owner, state, scale);
            if (optic != null) {
                trace.inspectOptic(owner, state, optic, null, offset, sweep, basis, scale.x);
                continue;
            }

            for (AABB box : state.getCollisionShape(level, owner).toAabbs()) {
                AABB scaled = new AABB(box.minX * scale.x, box.minY * scale.y, box.minZ * scale.z, box.maxX * scale.x, box.maxY * scale.y, box.maxZ * scale.z);
                occlusion.inspectMoving(owner.immutable(), scaled.move(offset), sweep);
            }
        }
    }

    PortFace portFace(BlockPos owner, PhotothermalChamberPort port, Vec3 direction) {
        RenderGeometry pose = body.geometry();
        Direction side = port.getDirection();
        Vec3 normal = Vec3.atLowerCornerOf(side.getNormal());
        Vec3 localFace = Vec3.atCenterOf(owner).subtract(pose.pivot()).add(normal.scale(0.5)).multiply(pose.scale());
        Vec3 alongFace = direction.multiply(pose.scale()).with(side.getAxis(), 0);
        double halfExtent = (Math.abs(alongFace.x) + Math.abs(alongFace.y) + Math.abs(alongFace.z)) / 2;
        return new PortFace(pose.position().add(basis.world(localFace)), basis.world(normal).normalize(), halfExtent);
    }

    private @Nullable LaserOptic optic(BlockPos owner, BlockState state, Vec3 scale) {
        if (!(state.getBlock() instanceof LaserOpticBlock provider) || scale.x != scale.y || scale.x != scale.z) {
            return null;
        }

        LaserOptic optic = provider.findLaserOptic(level, owner, state);
        return scale.x == 1 || optic instanceof Mirror ? optic : null;
    }

    private AABB worldBounds(AABB local) {
        RenderGeometry pose = body.geometry();
        Vec3 scale = pose.scale();
        Vec3 center = basis.world(local.getCenter().subtract(pose.pivot()).multiply(scale)).add(pose.position());
        Vec3 extent = basis.extent(local.getXsize() * scale.x / 2, local.getYsize() * scale.y / 2, local.getZsize() * scale.z / 2);
        return new AABB(center.subtract(extent), center.add(extent));
    }

    private record LocalRay(Vec3 start, SquareBeamSweep frame, Vec3 scale, Vec3 pivot, Iterable<BlockPos> owners) {
        private Vec3 offset(BlockPos owner) {
            return Vec3.atLowerCornerOf(owner).subtract(pivot).multiply(scale).subtract(start);
        }
    }
}
