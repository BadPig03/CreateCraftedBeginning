package net.ty.createcraftedbeginning.content.opticalpower.laserbeam;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.BearingBeamFrame.BoxEntry;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Fold;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Leg;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Reflection;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Transmission;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class ShutterOpticalPath {
    private final List<Segment> segments;

    private ShutterOpticalPath(List<Segment> segments) {
        this.segments = segments;
    }

    static @Nullable ShutterOpticalPath of(StraightLaserHit world, Direction facing) {
        Direction side = facing.getAxis().isVertical() ? Direction.EAST : Direction.UP;
        return of(world, Vec3.atLowerCornerOf(facing.getNormal()), Vec3.atLowerCornerOf(side.getNormal()));
    }

    static @Nullable ShutterOpticalPath of(StraightLaserHit world, Vec3 incident, Vec3 transverse) {
        Leg first = world.outgoing();
        if (first == null) {
            return null;
        }

        Vec3 heading = incident;
        List<Segment> segments = new ArrayList<>();
        StraightLaserHit turn = world;
        for (Leg leg = first; leg != null; leg = turn.outgoing()) {
            StraightLaserHit end = leg.end();
            BeamWidthProfile profile;
            if (leg instanceof Reflection mirror) {
                Fold fold = mirror.fold();
                transverse = mirror.transverse();
                if (fold != null) {
                    heading = fold.direction();
                    profile = fold.profile();
                }
                else {
                    Vec3 delta = end.center().subtract(turn.center());
                    double length = delta.length();
                    if (length == 0) {
                        turn = end;
                        continue;
                    }

                    heading = delta.scale(1 / length);
                    profile = BeamWidthProfile.ONE_PIXEL;
                }
            }
            else {
                profile = ((Transmission) leg).profile();
            }
            if (end.distance() > 0) {
                segments.add(Segment.of(turn, end, new SquareBeamSweep(heading, transverse), profile));
            }
            turn = end;
        }
        if (segments.isEmpty()) {
            return null;
        }

        return new ShutterOpticalPath(segments);
    }

    void addBounds(List<AABB> areas) {
        for (Segment segment : segments) {
            areas.add(segment.bounds());
        }
    }

    boolean crosses(AABB reach, @Nullable ShipShutter ship) {
        for (Segment segment : segments) {
            if (segment.crosses(reach, ship)) {
                return true;
            }
        }
        return false;
    }

    private record Segment(StraightLaserHit turn, StraightLaserHit end, AABB bounds, BoxEntry contact) {
        private static Segment of(StraightLaserHit turn, StraightLaserHit end, SquareBeamSweep frame, BeamWidthProfile profile) {
            Vec3 start = turn.center();
            PortFootprint light = end.portLight();
            double range = light == null ? end.distance() : Math.max(end.distance(), light.far());
            BearingBeamFrame bearing = new BearingBeamFrame(start, frame.direction, frame.transverse, range, profile, false);
            return new Segment(turn, end, bearing.bounds(start, start.add(frame.direction.scale(range)), frame), bearing.contact(frame));
        }

        private boolean crosses(AABB reach, @Nullable ShipShutter ship) {
            if (!reach.intersects(bounds) || ship != null && !ship.overlaps(bounds)) {
                return false;
            }

            Vec3 start = turn.center();
            return contact.first(reach.minX - start.x, reach.minY - start.y, reach.minZ - start.z, reach.maxX - start.x, reach.maxY - start.y, reach.maxZ - start.z) <= end.distance();
        }
    }
}
