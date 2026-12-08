package net.ty.createcraftedbeginning.content.opticalpower.laserbeam;

import com.simibubi.create.content.contraptions.Contraption;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes.DoubleLineConsumer;
import net.ty.createcraftedbeginning.api.optics.AxialLens;
import net.ty.createcraftedbeginning.api.optics.LaserOptic;
import net.ty.createcraftedbeginning.api.optics.LaserOpticBlock;
import net.ty.createcraftedbeginning.api.optics.LaserOpticBlock.Framed;
import net.ty.createcraftedbeginning.api.optics.MirrorPlate;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.ShipShutter.Contact;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.ShutterMotion.Mounted;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.ShutterMotion.Target;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserBeam.Launch;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Stop;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Transmission;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserQuery.Trace;
import net.ty.createcraftedbeginning.platform.SubLevelBridge;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;
import java.util.Map;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class ShutterBeamClip implements DoubleLineConsumer {
    private final BoxEntry contact;
    private final Vec3 origin;
    private final Vec3 direction;
    private final Vec3 across;
    private final BeamWidthProfile profile;
    @Nullable BeamContact impact;
    private @Nullable StraightLaserHit shipHit;
    @Nullable Panel panel;
    double distance = Double.POSITIVE_INFINITY;
    private double dx;
    private double dy;
    private double dz;

    private ShutterBeamClip(BoxEntry contact, Vec3 origin, Vec3 direction, Vec3 across, BeamWidthProfile profile) {
        this.origin = origin;
        this.direction = direction;
        this.across = across;
        this.profile = profile;
        this.contact = contact;
    }

    static AABB bounds(BlockPos source, Direction facing, Vec3 end) {
        Vec3 start = Vec3.atCenterOf(source).relative(facing, 0.5);
        double half = StraightLaserQuery.HALF_WIDTH;
        return new AABB(start, end).inflate(half * (1 - Math.abs(facing.getStepX())), half * (1 - Math.abs(facing.getStepY())), half * (1 - Math.abs(facing.getStepZ())));
    }

    static @Nullable ShutterBeamClip clip(ServerLevel level, BlockPos source, Direction facing, StraightLaserHit world) {
        List<Target> targets = StraightLaserRuntime.mountedTargets(level);
        if (targets.isEmpty()) {
            return null;
        }

        Axis axis = facing.getAxis();
        boolean positive = facing.getAxisDirection() == AxisDirection.POSITIVE;
        Vec3 face = Vec3.atCenterOf(source).relative(facing, 0.5);
        double worldDistance = world.distance();
        BearingBeamFrame frame = BearingBeamFrame.axial(face, facing, worldDistance);
        ShutterBeamClip hit = scan(targets, Vec3.atLowerCornerOf(source), bounds(source, facing, world.center()), frame, (x0, y0, z0, x1, y1, z1) -> StraightLaserQuery.axialEntry(axis, positive, x0, y0, z0, x1, y1, z1), true, null);
        if (hit.distance > worldDistance || hit.distance == worldDistance && world.reason() != Stop.RANGE) {
            return null;
        }

        return hit;
    }

    static @Nullable ShutterBeamClip fromShip(ServerLevel level, BlockPos emitter, Launch launch, StraightLaserHit world) {
        return fromShip(StraightLaserRuntime.mountedTargets(level), emitter, launch, world);
    }

    static @Nullable ShutterBeamClip fromShip(List<Target> targets, BlockPos emitter, Launch launch, StraightLaserHit world) {
        double worldDistance = world.distance();
        Vec3 start = launch.start();
        BearingBeamFrame beam = launch.frame(worldDistance);
        SquareBeamSweep axes = new SquareBeamSweep(launch.direction(), launch.transverse());
        AABB path = beam.bounds(start, world.center(), axes);
        ShutterBeamClip hit = scan(targets, start, path, beam, beam.contact(axes), true, null, emitter);
        if (!(hit.distance < worldDistance || hit.distance == worldDistance && world.reason() == Stop.RANGE)) {
            return null;
        }

        return hit;
    }

    static ShutterBeamClip scan(List<Target> targets, Vec3 origin, AABB path, BearingBeamFrame frame, BoxEntry contact, boolean reflect, @Nullable Panel departing) {
        return scan(targets, origin, path, frame, contact, reflect, departing, null);
    }

    static ShutterBeamClip rotatedDistance(Contraption contraption, Vec3 start, SquareBeamSweep frame, BearingBeamFrame beam, boolean reflect, @Nullable Panel departing) {
        double length = beam.length();
        Vec3 direction = frame.direction;
        AABB path = beam.bounds(start, start.add(direction.scale(length)), frame);
        ShutterBeamClip clip = new ShutterBeamClip(beam.contact(frame), Vec3.ZERO, direction, frame.transverse, beam.profile());
        clip.scanBlocks(contraption, path, start.scale(-1), new PanelQuery(contraption, start, frame, beam, reflect, departing));
        if (clip.distance > length) {
            clip.distance = Double.POSITIVE_INFINITY;
            clip.panel = null;
        }

        return clip;
    }

    private static ShutterBeamClip scan(List<Target> targets, Vec3 origin, AABB path, BearingBeamFrame frame, BoxEntry contact, boolean reflect, @Nullable Panel departing, @Nullable BlockPos emitter) {
        Vec3 start = frame.start();
        ShutterBeamClip clip = new ShutterBeamClip(contact, start.subtract(origin), frame.direction(), frame.transverse(), frame.profile());
        for (Target target : targets) {
            switch (target) {
                case ShipShutter ship -> {
                    if (!ship.bounds().intersects(path)) {
                        continue;
                    }

                    Contact hit = ship.firstContact(frame, emitter, reflect, departing);
                    if (hit == null || !clip.consider(hit.distance(), hit.panel())) {
                        continue;
                    }

                    clip.shipHit = hit.beamHit(frame);
                }
                case Mounted mounted -> {
                    Contraption contraption = mounted.carrier();
                    MountedPose pose = mounted.pose();
                    if (pose.translated()) {
                        Vec3 anchor = pose.anchor();
                        AABB local = path.move(-anchor.x, -anchor.y, -anchor.z);
                        PanelQuery optics = new PanelQuery(contraption, start.subtract(anchor), null, frame, reflect, departing);
                        clip.scanBlocks(contraption, local, anchor.subtract(origin), optics);
                        continue;
                    }

                    if (!mounted.bounds().inflate(StraightLaserQuery.OWNER_PADDING).intersects(path)) {
                        continue;
                    }

                    ShutterBeamClip hit = frame.strike(contraption, pose, reflect, departing);
                    if (!clip.consider(hit.distance, hit.panel)) {
                        continue;
                    }

                    clip.impact = hit.impact;
                }
            }
        }
        return clip;
    }

    @Override
    public void consume(double x0, double y0, double z0, double x1, double y1, double z1) {
        int pixels = StraightLaserQuery.PIXELS_PER_BLOCK;
        double minX = dx + Math.floor(x0 * pixels) / pixels;
        double minY = dy + Math.floor(y0 * pixels) / pixels;
        double minZ = dz + Math.floor(z0 * pixels) / pixels;
        double maxX = dx + Math.ceil(x1 * pixels) / pixels;
        double maxY = dy + Math.ceil(y1 * pixels) / pixels;
        double maxZ = dz + Math.ceil(z1 * pixels) / pixels;
        double entry = contact.first(minX, minY, minZ, maxX, maxY, maxZ);
        if (!Double.isFinite(entry) || !consider(entry, null)) {
            return;
        }

        AABB box = new AABB(minX, minY, minZ, maxX, maxY, maxZ);
        impact = BeamContact.onBox(box, origin.add(direction.scale(entry)), direction, across, profile.widthAt(entry));
    }

    StraightLaserHit stopAt(Vec3 center) {
        if (shipHit != null) {
            return shipHit;
        }

        return new StraightLaserHit(distance, center, Stop.MOVING_BLOCK, null).surface(impact);
    }

    Trace follow(Level level, BlockPos source, BearingBeamFrame incident, double range, List<Target> targets) {
        Trace redirected = redirect(level, incident, range, false);
        ShutterOpticalPath path = ShutterOpticalPath.of(redirected.hit(), incident.direction(), incident.transverse());
        if (path == null) {
            return redirected;
        }

        Trace clipped = path.trace(level, source, range, panel, targets);
        return new Trace(clipped.hit(), redirected.reusable() && clipped.reusable());
    }

    Trace redirect(Level level, BearingBeamFrame incident, double range, boolean throughLens) {
        Vec3 incoming = incident.direction();
        Vec3 turn = incident.start().add(incoming.scale(distance));
        StraightLaserHit contact = stopAt(turn);
        Trace strike = new Trace(contact, true);
        double remaining = range - distance;
        Panel surface = panel;
        if (surface == null || remaining <= 0) {
            return strike;
        }

        Contraption carrier = surface.carrier();
        if (carrier != null && SubLevelBridge.resolve(level, carrier.anchor).inSubLevel()) {
            return strike;
        }

        Vec3 normal = surface.normal();
        BeamWidthProfile outgoing = surface.transmission();
        if (outgoing != null) {
            if (!incident.direct()) {
                return TaperedLaserQuery.transmitSegment(level, contact, incident, outgoing, normal, remaining);
            }

            Direction facing = Direction.getNearest(incoming.x, incoming.y, incoming.z);
            Trace traced = TaperedLaserQuery.transmit(level, null, null, turn, facing, incident.transverse(), outgoing, remaining);
            Transmission leg = new Transmission(outgoing, traced.hit(), null, null, normal);
            return new Trace(new StraightLaserHit(distance, turn, Stop.MOVING_BLOCK, null, null, null, leg), traced.reusable());
        }

        BeamWidthProfile incomingProfile = incident.profile();
        if (!throughLens && BeamWidthProfile.ONE_PIXEL.equals(incomingProfile)) {
            return strike.reflect(level, normal, incoming, incident.transverse(), remaining);
        }

        SquareBeamSweep frame = new SquareBeamSweep(incoming, incident.transverse());
        return TaperedLaserQuery.reflect(level, strike, normal, frame, incomingProfile, remaining);
    }

    private boolean consider(double entry, @Nullable Panel surface) {
        if (!(entry < distance || entry == distance && surface == null)) {
            return false;
        }

        distance = entry;
        panel = surface;
        shipHit = null;
        impact = null;
        return true;
    }

    private void scanBlocks(Contraption contraption, AABB path, Vec3 offset, PanelQuery optics) {
        AABB local = path.inflate(StraightLaserQuery.OWNER_PADDING);
        AABB bounds = contraption.bounds;
        if (!local.intersects(bounds)) {
            return;
        }

        local = local.intersect(bounds);
        BlockPos min = BlockPos.containing(local.minX, local.minY, local.minZ);
        BlockPos max = BlockPos.containing(local.maxX, local.maxY, local.maxZ);
        Map<BlockPos, StructureBlockInfo> blocks = contraption.getBlocks();
        for (BlockPos owner : BlockPos.betweenClosed(min, max)) {
            StructureBlockInfo block = blocks.get(owner);
            if (block == null) {
                continue;
            }

            BlockState state = block.state();
            if (LaserTransparency.passes(state)) {
                continue;
            }

            if (state.getBlock() instanceof LaserOpticBlock provider) {
                LaserOptic optic = provider instanceof Framed framed ? framed.mountedOptic(state, block.nbt()) : provider.findLaserOptic(new MountedOpticBlocks(contraption), owner, state);
                if (optic != null && optics.tryOptic(this, owner, optic)) {
                    continue;
                }
            }

            dx = offset.x + owner.getX();
            dy = offset.y + owner.getY();
            dz = offset.z + owner.getZ();
            state.getCollisionShape(contraption.getContraptionWorld(), owner).forAllBoxes(this);
        }
    }

    record Panel(@Nullable Contraption carrier, BlockPos pos, Vec3 normal, @Nullable BeamWidthProfile transmission) {
    }

    private record PanelQuery(Contraption carrier, Vec3 start, @Nullable SquareBeamSweep rotated, BearingBeamFrame beam, boolean reflect, @Nullable Panel departing) {
        private boolean tryOptic(ShutterBeamClip clip, BlockPos owner, LaserOptic optic) {
            SquareBeamSweep frame = rotated == null ? new SquareBeamSweep(beam.direction(), beam.transverse()) : rotated;
            boolean leaving = departing != null && departing.carrier() == carrier && departing.pos().equals(owner) && (!(optic instanceof AxialLens) || departing.transmission() != null);
            double range = beam.length();
            TaperedBeamSweep sweep = new TaperedBeamSweep(frame, beam.profile(), range);
            OpticStrike strike = rotated == null && optic instanceof MirrorPlate plate ? OpticStrike.plate(plate, owner, start, beam.direction(), beam.transverse(), sweep, leaving, reflect, range, 1) : OpticStrike.resolve(optic, owner, start, sweep, leaving, reflect, null, range, 1);
            if (strike == null) {
                return false;
            }

            double depth = strike.distance();
            if (Double.isFinite(depth) && clip.consider(depth, strike.panel(carrier, owner))) {
                clip.impact = strike.impact();
            }
            return true;
        }
    }

    @FunctionalInterface
    interface BoxEntry {
        double first(double x0, double y0, double z0, double x1, double y1, double z1);
    }
}
