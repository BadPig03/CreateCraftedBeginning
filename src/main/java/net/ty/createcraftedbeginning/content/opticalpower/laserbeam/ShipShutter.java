package net.ty.createcraftedbeginning.content.opticalpower.laserbeam;

import net.createmod.catnip.data.Iterate;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes.DoubleLineConsumer;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.ty.createcraftedbeginning.api.optics.AxialLens;
import net.ty.createcraftedbeginning.api.optics.LaserOptic;
import net.ty.createcraftedbeginning.api.optics.LaserOptic.Mirror;
import net.ty.createcraftedbeginning.api.optics.LaserOpticBlock;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.CrystalFootprint.Spot;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.MountedPose.Basis;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.ShutterBeamClip.BoxEntry;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.ShutterBeamClip.Panel;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.ShutterMotion.Target;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.PortFace;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Stop;
import net.ty.createcraftedbeginning.content.opticalpower.photothermalchamber.PhotothermalChamberPort;
import net.ty.createcraftedbeginning.foundation.block.CCBShapes;
import net.ty.createcraftedbeginning.platform.SubLevelBridge.BodyPose;
import net.ty.createcraftedbeginning.platform.SubLevelBridge.RenderGeometry;
import net.ty.createcraftedbeginning.registry.CCBBlocks;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniond;
import org.joml.Vector3d;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;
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

    @Override
    public AABB bounds() {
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

    @Nullable Contact firstContact(BearingBeamFrame beam, @Nullable BlockPos emitter, boolean reflect, @Nullable Panel departing) {
        RenderGeometry pose = body.geometry();
        Vec3 position = pose.position();
        Vec3 start = basis.local(beam.start().subtract(position));
        SquareBeamSweep frame = new SquareBeamSweep(basis.local(beam.direction()), basis.local(beam.transverse()));
        double range = beam.length();
        Vec3 direction = frame.direction;
        AABB path = beam.bounds(start, start.add(direction.scale(range)), frame);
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
        Contact hit = new Contact(beam.contact(frame), scale, frame, beam.profile());
        for (BlockPos owner : BlockPos.betweenClosed(min, max)) {
            if (!level.isLoaded(owner)) {
                continue;
            }

            BlockState state = level.getBlockState(owner);
            if (LaserTransparency.passes(state)) {
                continue;
            }

            hit.offset = Vec3.atLowerCornerOf(owner).subtract(pivot).multiply(scale).subtract(start);
            if (state.is(CCBBlocks.PHOTOTHERMAL_CHAMBER_BLOCK.get())) {
                hit.chamber(owner, range);
                continue;
            }

            if (state.is(CCBBlocks.AMETHYST_SOUND_SUPPRESSOR_BLOCK.get()) && scale.x == 1 && scale.y == 1 && scale.z == 1) {
                hit.suppressor(owner, range);
                continue;
            }

            if (state.getBlock() instanceof LaserOpticBlock provider && tryOptic(provider, owner, state, hit, range, reflect, departing)) {
                continue;
            }

            hit.solid(state.getCollisionShape(level, owner), owner.equals(emitter));
        }
        if (hit.first > range) {
            return null;
        }

        PhotothermalChamberPort port = hit.port;
        BlockPos obstacle = hit.obstaclePos;
        if (port != null && obstacle != null) {
            Vec3 origin = start.subtract(Vec3.atLowerCornerOf(obstacle).subtract(pivot).multiply(scale));
            hit.light = PortExposure.measure(level, obstacle, port, origin, frame, hit.profile, range, hit.first, scale, plot);
            if (hit.light == null) {
                hit.port = null;
            }
            else {
                Direction side = port.getDirection();
                Vec3 normal = Vec3.atLowerCornerOf(side.getNormal());
                Vec3 localFace = Vec3.atCenterOf(obstacle).subtract(pivot).add(normal.scale(0.5)).multiply(scale);
                Vec3 alongFace = direction.multiply(scale).with(side.getAxis(), 0);
                double halfExtent = (Math.abs(alongFace.x) + Math.abs(alongFace.y) + Math.abs(alongFace.z)) / 2;
                hit.portFace = new PortFace(position.add(basis.world(localFace)), basis.world(normal).normalize(), halfExtent);
            }
        }
        BeamContact impact = hit.impact;
        if (impact != null) {
            hit.impact = impact.rotated(basis::world);
        }
        return hit;
    }

    private boolean tryOptic(LaserOpticBlock provider, BlockPos owner, BlockState state, Contact hit, double range, boolean reflect, @Nullable Panel departing) {
        Vec3 scale = hit.scale;
        if (scale.x != scale.y || scale.x != scale.z) {
            return false;
        }

        LaserOptic optic = provider.findLaserOptic(level, owner, state);
        if (optic == null || scale.x != 1 && !(optic instanceof Mirror)) {
            return false;
        }

        boolean leaving = departing != null && departing.carrier() == null && owner.equals(departing.pos()) && (!(optic instanceof AxialLens) || departing.transmission() != null);
        OpticStrike strike = OpticStrike.resolve(optic, BlockPos.ZERO, hit.offset.scale(-1), new TaperedBeamSweep(hit.frame, hit.profile, range), leaving, reflect, null, range, scale.x);
        if (strike == null) {
            hit.solid(state.getCollisionShape(level, owner), false);
            return true;
        }

        double depth = strike.distance();
        if (!Double.isFinite(depth)) {
            return true;
        }

        Panel panel = strike.panel(null, owner);
        if (panel != null) {
            panel = new Panel(null, panel.pos(), basis.world(panel.normal()), panel.transmission());
        }
        hit.optic(depth, panel, strike.impact());
        return true;
    }

    private AABB worldBounds(AABB local) {
        RenderGeometry pose = body.geometry();
        Vec3 scale = pose.scale();
        Vec3 center = basis.world(local.getCenter().subtract(pose.pivot()).multiply(scale)).add(pose.position());
        Vec3 extent = basis.extent(local.getXsize() * scale.x / 2, local.getYsize() * scale.y / 2, local.getZsize() * scale.z / 2);
        return new AABB(center.subtract(extent), center.add(extent));
    }

    static final class Contact implements DoubleLineConsumer {
        private static final double DEPARTURE_TOLERANCE = 1.0E-8;

        private final BoxEntry query;
        private final SquareBeamSweep frame;
        private final BeamWidthProfile profile;
        private final Vec3 scale;
        private @Nullable AABB shapeBox;
        private @Nullable BeamContact impact;
        private Vec3 offset = Vec3.ZERO;
        private double entry;
        private double first = Double.POSITIVE_INFINITY;
        private @Nullable Panel panel;
        private @Nullable BlockPos obstaclePos;
        private @Nullable PhotothermalChamberPort port;
        private @Nullable PortFace portFace;
        private @Nullable PortFootprint light;
        private List<Spot> crystal = List.of();

        private Contact(BoxEntry query, Vec3 scale, SquareBeamSweep frame, BeamWidthProfile profile) {
            this.frame = frame;
            this.profile = profile;
            this.query = query;
            this.scale = scale;
        }

        @Override
        public void consume(double x0, double y0, double z0, double x1, double y1, double z1) {
            int pixels = StraightLaserQuery.PIXELS_PER_BLOCK;
            double minX = offset.x + scale.x * Math.floor(x0 * pixels) / pixels;
            double minY = offset.y + scale.y * Math.floor(y0 * pixels) / pixels;
            double minZ = offset.z + scale.z * Math.floor(z0 * pixels) / pixels;
            double maxX = offset.x + scale.x * Math.ceil(x1 * pixels) / pixels;
            double maxY = offset.y + scale.y * Math.ceil(y1 * pixels) / pixels;
            double maxZ = offset.z + scale.z * Math.ceil(z1 * pixels) / pixels;
            double depth = query.first(minX, minY, minZ, maxX, maxY, maxZ);
            if (!(depth < entry)) {
                return;
            }

            entry = depth;
            shapeBox = new AABB(minX, minY, minZ, maxX, maxY, maxZ);
        }

        double distance() {
            return first;
        }

        @Nullable Panel panel() {
            return panel;
        }

        @Nullable StraightLaserHit beamHit(BearingBeamFrame beam) {
            if (obstaclePos == null && impact == null) {
                return null;
            }

            Vec3 center = beam.start().add(beam.direction().scale(first));
            return new StraightLaserHit(first, center, Stop.MOVING_BLOCK, obstaclePos, port, null, null, crystal, light, null, portFace).surface(impact);
        }

        private void optic(double distance, @Nullable Panel surface, @Nullable BeamContact contact) {
            if (!(distance < first || distance == first && surface == null)) {
                return;
            }

            replace(distance, surface);
            impact = contact;
        }

        private void solid(VoxelShape shape, boolean departing) {
            double obstacle = distance(shape);
            if (!(obstacle <= first) || departing && obstacle <= DEPARTURE_TOLERANCE) {
                return;
            }

            replace(obstacle, null);
            impact = surface(obstacle);
        }

        private void suppressor(BlockPos owner, double range) {
            double nearest = distance(CrystalFootprint.SHAPE);
            if (nearest > range || nearest >= first) {
                return;
            }

            replace(nearest, null);
            impact = surface(nearest);
            obstaclePos = owner.immutable();
            crystal = CrystalFootprint.measure(BlockPos.ZERO, offset.scale(-1), frame, profile, range);
        }

        private void chamber(BlockPos owner, double range) {
            double nearest = distance(CCBShapes.PHOTOTHERMAL_CHAMBER);
            AABB nearestBox = shapeBox;
            PhotothermalChamberPort face = null;
            for (Direction side : Iterate.directions) {
                PhotothermalChamberPort candidate = PhotothermalChamberPort.facing(side);
                if (candidate == null || frame.direction.get(side.getAxis()) * side.getAxisDirection().getStep() >= 0) {
                    continue;
                }

                double depth = distance(candidate.getReceivingShape());
                if (!(depth <= nearest)) {
                    continue;
                }

                nearestBox = shapeBox;
                nearest = depth;
                face = candidate;
            }
            if (nearest > range || nearest >= first) {
                return;
            }

            replace(nearest, null);
            obstaclePos = owner.immutable();
            shapeBox = nearestBox;
            impact = surface(nearest);
            port = face;
        }

        private double distance(VoxelShape shape) {
            entry = Double.POSITIVE_INFINITY;
            shapeBox = null;
            shape.forAllBoxes(this);
            return entry;
        }

        private void replace(double distance, @Nullable Panel surface) {
            impact = null;
            first = distance;
            panel = surface;
            obstaclePos = null;
            port = null;
            light = null;
            crystal = List.of();
        }

        private @Nullable BeamContact surface(double depth) {
            if (shapeBox == null) {
                return null;
            }

            Vec3 direction = frame.direction;
            return BeamContact.onBox(shapeBox, direction.scale(depth), direction, frame.transverse, profile.widthAt(depth));
        }
    }
}
