package net.ty.createcraftedbeginning.content.opticalpower.laserbeam;

import net.createmod.catnip.data.Iterate;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.BeamWidthProfile.Span;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.PortFootprint.Patch;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.Unmodifiable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class VisibleBeamFaces {
    private static final List<Vec3> APERTURE = List.of(new Vec3(-0.5, -0.5, 0), new Vec3(0.5, -0.5, 0), new Vec3(0.5, 0.5, 0), new Vec3(-0.5, 0.5, 0));

    private VisibleBeamFaces() {
    }

    static <T> @Unmodifiable List<T> measure(Vec3 origin, SquareBeamSweep frame, BeamWidthProfile profile, double range, List<AABB> solids, int firstReceiver, @Nullable Direction receivingSide, Sample<T> sample) {
        Vec3 ray = frame.direction;
        Vec3 u = frame.transverse;
        Vec3 v = ray.cross(u);
        List<Face> faces = new ArrayList<>();
        for (Span span : profile.spans(range)) {
            double low = Math.max(0, span.from());
            double high = Math.min(range, span.to());
            if (low > high) {
                continue;
            }

            double intercept = span.intercept();
            double slope = span.slope();
            for (int i = 0; i < solids.size(); i++) {
                AABB box = solids.get(i);
                for (Direction side : Iterate.directions) {
                    Axis n = side.getAxis();
                    int sign = side.getAxisDirection().getStep();
                    double plane = sign < 0 ? box.min(n) : box.max(n);
                    double offset = plane - origin.get(n);
                    double weight = -sign * (ray.get(n) * intercept + slope * offset);
                    if (weight <= 0) {
                        continue;
                    }

                    Surface surface = new Surface(side, plane);
                    Projection mapping = new Projection(surface, origin, ray, u, v, span, weight);
                    List<Vec3> polygon = BeamPolygon.clip(APERTURE, q -> mapping.numerator(q) - low * mapping.denominator(q));
                    polygon = BeamPolygon.clip(polygon, q -> high * mapping.denominator(q) - mapping.numerator(q));
                    for (Axis axis : List.of(surface.horizontal(), surface.vertical())) {
                        double min = box.min(axis);
                        double max = box.max(axis);
                        polygon = BeamPolygon.clip(polygon, q -> mapping.coordinate(q, axis, min));
                        polygon = BeamPolygon.clip(polygon, q -> -mapping.coordinate(q, axis, max));
                    }
                    if (!(signedArea(polygon) > 0)) {
                        continue;
                    }

                    faces.add(new Face(mapping, polygon, i >= firstReceiver && (receivingSide == null || receivingSide == side)));
                }
            }
        }

        List<List<Vec3>> buried = new ArrayList<>();
        double startWidth = profile.widthAt(0);
        Axis[] axes = Axis.values();
        for (AABB solid : solids) {
            List<Vec3> region = APERTURE;
            for (Axis axis : axes) {
                double center = origin.get(axis);
                double dx = startWidth * u.get(axis);
                double dy = startWidth * v.get(axis);
                double min = solid.min(axis);
                double max = solid.max(axis);
                if (dx == 0 && dy == 0 && (center <= min || center >= max)) {
                    region = List.of();
                    break;
                }

                region = BeamPolygon.clip(region, q -> center - min + dx * q.x + dy * q.y);
                region = BeamPolygon.clip(region, q -> max - center - dx * q.x - dy * q.y);
            }
            if (!(signedArea(region) > 0)) {
                continue;
            }

            buried.add(region);
        }

        List<T> result = new ArrayList<>();
        for (Face face : faces) {
            if (!face.receiving) {
                continue;
            }

            Projection front = face.projection;
            Span span = front.span;
            double spanStart = span.from();
            List<List<Vec3>> visible = List.of(face.polygon);
            for (List<Vec3> shadow : buried) {
                visible = withoutShadow(visible, shadow);
            }
            for (Face other : faces) {
                Projection back = other.projection;
                if (face == other || back.span.from() > spanStart) {
                    continue;
                }

                List<Vec3> shadow = other.polygon;
                if (back.span == span) {
                    shadow = BeamPolygon.clip(shadow, q -> front.numerator(q) * back.denominator(q) - back.numerator(q) * front.denominator(q));
                }
                if (signedArea(shadow) <= 0) {
                    continue;
                }

                visible = withoutShadow(visible, shadow);
                if (visible.isEmpty()) {
                    break;
                }
            }

            Surface surface = front.surface;
            Axis horizontal = surface.horizontal();
            Axis vertical = surface.vertical();
            double slope = span.slope();
            double du = slope * ray.get(horizontal);
            double dv = slope * ray.get(vertical);
            for (List<Vec3> fragment : visible) {
                double fraction = signedArea(fragment);
                List<Vec3> points = new ArrayList<>(fragment.size());
                for (Vec3 q : fragment) {
                    double denominator = front.denominator(q);
                    points.add(new Vec3(front.coordinate(q, horizontal, 0) / denominator, front.coordinate(q, vertical, 0) / denominator, 0));
                }
                Vec3 anchor = points.getFirst();
                Vec3 q = fragment.getFirst();
                double depth = front.numerator(q) / front.denominator(q);
                double base = profile.widthAt(depth) - du * anchor.x - dv * anchor.y;
                Patch patch = new Patch(signedArea(points) < 0 ? points.reversed() : points, front.weight, base, du, dv);
                result.add(sample.create(surface, patch, fraction));
            }
        }
        return List.copyOf(result);
    }

    static double signedArea(List<Vec3> polygon) {
        int size = polygon.size();
        if (size < 3) {
            return 0;
        }

        Vec3 a = polygon.getFirst();
        double area = 0;
        for (int i = 2; i < size; i++) {
            Vec3 b = polygon.get(i - 1);
            Vec3 c = polygon.get(i);
            area += (b.x - a.x) * (c.y - a.y) - (b.y - a.y) * (c.x - a.x);
        }
        return area / 2;
    }

    private static List<List<Vec3>> withoutShadow(List<List<Vec3>> fragments, List<Vec3> shadow) {
        List<List<Vec3>> remaining = new ArrayList<>();
        for (List<Vec3> fragment : fragments) {
            subtract(fragment, shadow, remaining);
        }
        return remaining;
    }

    private static void subtract(List<Vec3> fragment, List<Vec3> shadow, List<List<Vec3>> remaining) {
        List<Vec3> inside = fragment;
        Vec3 a = shadow.getLast();
        for (Vec3 b : shadow) {
            double x = a.x;
            double y = a.y;
            double dx = b.x - x;
            double dy = b.y - y;
            a = b;
            if (dx == 0 && dy == 0) {
                continue;
            }

            List<Vec3> outside = BeamPolygon.clip(inside, q -> dy * (q.x - x) - dx * (q.y - y));
            if (signedArea(outside) > 0) {
                remaining.add(outside);
            }
            inside = BeamPolygon.clip(inside, q -> dx * (q.y - y) - dy * (q.x - x));
            if (signedArea(inside) <= 0) {
                return;
            }
        }
    }

    public record Surface(Direction side, double plane) {
        private Axis horizontal() {
            if (side.getAxis() == Axis.X) {
                return Axis.Z;
            }

            return Axis.X;
        }

        private Axis vertical() {
            if (side.getAxis() == Axis.Y) {
                return Axis.Z;
            }

            return Axis.Y;
        }
    }

    @FunctionalInterface
    interface Sample<T> {
        T create(Surface surface, Patch patch, double fraction);
    }

    private record Face(Projection projection, List<Vec3> polygon, boolean receiving) {
    }

    private record Projection(Surface surface, Vec3 origin, Vec3 ray, Vec3 u, Vec3 v, Span span, double weight) {
        private double numerator(Vec3 q) {
            Axis axis = surface.side.getAxis();
            return -surface.side.getAxisDirection().getStep() * (surface.plane - origin.get(axis) - span.intercept() * spread(q, axis));
        }

        private double denominator(Vec3 q) {
            Axis axis = surface.side.getAxis();
            return -surface.side.getAxisDirection().getStep() * (ray.get(axis) + span.slope() * spread(q, axis));
        }

        private double coordinate(Vec3 q, Axis axis, double relativeTo) {
            return (origin.get(axis) - relativeTo) * denominator(q) + ray.get(axis) * numerator(q) + weight * spread(q, axis);
        }

        private double spread(Vec3 q, Axis axis) {
            return u.get(axis) * q.x + v.get(axis) * q.y;
        }
    }
}
