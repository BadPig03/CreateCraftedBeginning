package net.ty.createcraftedbeginning.content.opticalpower.laserbeam;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.EntityBeamPath.Blockage;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.ShutterBeamClip.BoxEntry;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.ShutterBeamClip.Panel;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.ShutterMotion.Target;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Fold;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Leg;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Reflection;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Stop;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Transmission;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserQuery.Trace;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class ShutterOpticalPath {
    private final StraightLaserHit world;
    private final List<Segment> segments;
    private final Vec3 incident;

    private ShutterOpticalPath(StraightLaserHit world, List<Segment> segments, Vec3 incident) {
        this.world = world;
        this.incident = incident;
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

        return new ShutterOpticalPath(world, segments, incident);
    }

    private static StraightLaserHit truncate(StraightLaserHit turn, StraightLaserHit last, StraightLaserHit stop) {
        if (turn == last) {
            return shorten(turn, stop, true);
        }

        ArrayDeque<StraightLaserHit> prefix = new ArrayDeque<>();
        while (turn != last) {
            prefix.push(turn);
            Leg outgoing = Objects.requireNonNull(turn.outgoing(), "The optical path must continue to the clipping point.");
            turn = outgoing.end();
        }
        StraightLaserHit end = shorten(last, stop, true);
        while (!prefix.isEmpty()) {
            end = shorten(prefix.pop(), end, false);
        }
        return end;
    }

    private static StraightLaserHit shorten(StraightLaserHit turn, StraightLaserHit end, boolean clipped) {
        Transmission lens = turn.transmission();
        if (lens != null) {
            Transmission shortened = new Transmission(lens.profile(), end, clipped ? null : lens.light(), lens.exitSide(), lens.mountedNormal());
            return new StraightLaserHit(turn.distance(), turn.center(), turn.reason(), turn.obstacle(), turn.port(), null, shortened, turn.crystal());
        }

        Reflection mirror = Objects.requireNonNull(turn.reflection(), "An optical turn without transmission must have a reflection.");
        Fold fold = mirror.fold();
        if (clipped && fold != null && fold.light() != null) {
            fold = new Fold(fold.normal(), fold.direction(), fold.profile(), fold.range(), null);
        }
        Reflection shortened = new Reflection(mirror.transverse(), end, fold, clipped ? null : mirror.light());
        return new StraightLaserHit(turn.distance(), turn.center(), turn.reason(), turn.obstacle(), turn.port(), shortened, null, turn.crystal());
    }

    @Nullable Blockage firstEntity(Function<AABB, List<Entity>> candidates) {
        for (Segment segment : segments) {
            Blockage hit = EntityBeamPath.first(candidates.apply(segment.bounds()), segment.bearing(), segment.contact());
            if (hit == null) {
                continue;
            }

            return new Blockage(truncate(world, segment.turn(), hit.stop()), hit.entity());
        }
        return null;
    }

    boolean crosses(AABB reach, @Nullable ShipShutter ship) {
        for (Segment segment : segments) {
            if (segment.crosses(reach, ship)) {
                return true;
            }
        }
        return false;
    }

    StraightLaserHit clip(ServerLevel level) {
        return trace(level, null, 0).hit();
    }

    Trace trace(ServerLevel level, @Nullable BlockPos source, double range) {
        return trace(level, source, range, null, StraightLaserRuntime.mountedTargets(level));
    }

    Trace trace(Level level, @Nullable BlockPos source, double range, @Nullable Panel departing, List<Target> targets) {
        if (targets.isEmpty()) {
            return new Trace(world, true);
        }

        ShutterOpticalPath path = this;
        Prefix prefix = null;
        boolean reusable = true;
        boolean throughLens = false;
        StraightLaserHit result;
        while (true) {
            Contact contact = path.firstContact(targets, range, throughLens, source != null, departing);
            if (contact == null) {
                result = path.world;
                break;
            }

            int index = contact.index();
            Segment segment = path.segments.get(index);
            ShutterBeamClip hit = contact.hit();
            BearingBeamFrame frame = segment.bearing();
            double remaining = contact.remaining();
            if (source == null || hit.panel == null || remaining - hit.distance >= remaining) {
                Vec3 point = frame.start().add(frame.direction().scale(hit.distance));
                result = truncate(path.world, segment.turn(), hit.stopAt(point));
                break;
            }

            throughLens = contact.throughLens();
            Trace reflected = hit.redirect(level, frame, remaining, throughLens);
            reusable &= reflected.reusable();
            result = reflected.hit();
            if (result.outgoing() == null) {
                result = truncate(path.world, segment.turn(), result);
                break;
            }

            prefix = new Prefix(path, index, remaining, prefix);
            ShutterOpticalPath next = of(result, frame.direction(), frame.transverse());
            if (next == null) {
                break;
            }

            path = next;
            departing = hit.panel;
            range = remaining;
        }
        while (prefix != null) {
            result = prefix.path().attach(prefix.index(), result, prefix.remaining());
            prefix = prefix.previous();
        }
        return new Trace(result, reusable);
    }

    private @Nullable Contact firstContact(List<Target> targets, double remaining, boolean throughLens, boolean reflect, @Nullable Panel departing) {
        for (int i = 0; i < segments.size(); i++) {
            Segment segment = segments.get(i);
            StraightLaserHit turn = segment.turn();
            remaining -= turn.distance();
            throughLens |= turn.transmission() != null;
            ShutterBeamClip hit = ShutterBeamClip.scan(targets, turn.center(), segment.bounds(), segment.bearing(), segment.contact(), reflect, turn == world ? departing : null);
            StraightLaserHit end = segment.end();
            double distance = end.distance();
            if (hit.distance < distance || hit.distance == distance && end.reason() == Stop.RANGE) {
                return new Contact(i, remaining, throughLens, hit);
            }
        }
        return null;
    }

    private StraightLaserHit attach(int index, StraightLaserHit mounted, double remaining) {
        Leg outgoing = mounted.outgoing();
        boolean folded = outgoing instanceof Transmission || outgoing instanceof Reflection mirrorLeg && mirrorLeg.fold() != null;
        StraightLaserHit end = mounted;
        for (int i = index; i >= 0; i--) {
            Segment segment = segments.get(i);
            StraightLaserHit turn = segment.turn();
            Reflection mirror = turn.reflection();
            if (mirror == null) {
                end = shorten(turn, end, true);
            }
            else {
                Fold fold = null;
                if (folded) {
                    fold = mirror.fold();
                    if (fold == null) {
                        Vec3 incoming = i == 0 ? incident : segments.get(i - 1).bearing().direction();
                        BearingBeamFrame beam = segment.bearing();
                        Vec3 direction = beam.direction();
                        fold = new Fold(direction.subtract(incoming).normalize(), direction, beam.profile(), remaining, null);
                    }
                    else if (fold.light() != null) {
                        fold = new Fold(fold.normal(), fold.direction(), fold.profile(), fold.range(), null);
                    }
                }
                Reflection prefix = new Reflection(mirror.transverse(), end, fold);
                end = new StraightLaserHit(turn.distance(), turn.center(), turn.reason(), turn.obstacle(), turn.port(), prefix);
            }
            remaining += turn.distance();
        }
        return end;
    }

    private record Prefix(ShutterOpticalPath path, int index, double remaining, @Nullable Prefix previous) {
    }

    private record Contact(int index, double remaining, boolean throughLens, ShutterBeamClip hit) {
    }

    private record Segment(StraightLaserHit turn, StraightLaserHit end, AABB bounds, BoxEntry contact, BearingBeamFrame bearing) {
        private static Segment of(StraightLaserHit turn, StraightLaserHit end, SquareBeamSweep frame, BeamWidthProfile profile) {
            Vec3 start = turn.center();
            double range = end.distance();
            BearingBeamFrame bearing = new BearingBeamFrame(start, frame.direction, frame.transverse, range, profile, false);
            return new Segment(turn, end, bearing.bounds(start, end.center(), frame), bearing.contact(frame), bearing);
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
