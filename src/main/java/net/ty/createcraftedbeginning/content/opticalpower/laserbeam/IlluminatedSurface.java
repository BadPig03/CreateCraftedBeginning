package net.ty.createcraftedbeginning.content.opticalpower.laserbeam;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.PortFootprint.Patch;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class IlluminatedSurface {
    static final double MIN_AREA = 9.765625E-4;
    static final double AREA_TOLERANCE = 1.0E-9;
    private static final double QUALIFYING_LUX_THRESHOLD = 4095.999995904;
    private List<Cell> cells;

    IlluminatedSurface(double extent) {
        cells = List.of(new Cell(List.of(Vec3.ZERO, new Vec3(extent, 0, 0), new Vec3(extent, extent, 0), new Vec3(0, extent, 0)), 0, List.of()));
    }

    private static double area(List<Vec3> polygon) {
        if (polygon.size() < 3) {
            return 0;
        }

        Vec3 origin = polygon.getFirst();
        double area = 0;
        for (int i = 2; i < polygon.size(); i++) {
            area += triangle(origin, polygon.get(i - 1), polygon.get(i));
        }
        return area;
    }

    private static double triangle(Vec3 a, Vec3 b, Vec3 c) {
        return Math.abs((b.x - a.x) * (c.y - a.y) - (b.y - a.y) * (c.x - a.x)) / 2;
    }

    record Measure(double area, double flux) {
    }

    private record Slice(Cell cell, Vec3 a, Vec3 b, Vec3 c, double area, double flux, double areaGap, double fluxGap) {
        private static Slice bound(Cell cell, Vec3 a, Vec3 b, Vec3 c) {
            double size = triangle(a, b, c);
            double va = cell.lux(a) - QUALIFYING_LUX_THRESHOLD;
            double vb = cell.lux(b) - QUALIFYING_LUX_THRESHOLD;
            double vc = cell.lux(c) - QUALIFYING_LUX_THRESHOLD;
            if (size == 0 || Math.max(va, Math.max(vb, vc)) < 0) {
                return new Slice(cell, a, b, c, 0, 0, 0, 0);
            }

            Vec3 mid = a.add(b).add(c).scale(0.3333333333333333);
            Vec3 tangent = cell.tangent(mid);
            double ta = tangent.z + tangent.x * a.x + tangent.y * a.y - QUALIFYING_LUX_THRESHOLD;
            double tb = tangent.z + tangent.x * b.x + tangent.y * b.y - QUALIFYING_LUX_THRESHOLD;
            double tc = tangent.z + tangent.x * c.x + tangent.y * c.y - QUALIFYING_LUX_THRESHOLD;
            if (Math.min(ta, Math.min(tb, tc)) >= 0) {
                return new Slice(cell, a, b, c, size, cell.integral(a, b, c, size), 0, 0);
            }

            Measure lower = clipped(cell, a, b, c, ta, tb, tc);
            Measure upper = clipped(cell, a, b, c, va, vb, vc);
            return new Slice(cell, a, b, c, lower.area, lower.flux, Math.max(0, upper.area - lower.area), Math.max(0, upper.flux - lower.flux));
        }

        private static Measure clipped(Cell cell, Vec3 a, Vec3 b, Vec3 c, double va, double vb, double vc) {
            List<Vec3> points = BeamPolygon.clip(List.of(new Vec3(a.x, a.y, va), new Vec3(b.x, b.y, vb), new Vec3(c.x, c.y, vc)), q -> q.z);
            if (points.size() < 3) {
                return new Measure(0, 0);
            }

            Vec3 first = points.getFirst();
            double area = 0;
            double flux = 0;
            for (int i = 2; i < points.size(); i++) {
                Vec3 prev = points.get(i - 1);
                Vec3 last = points.get(i);
                double size = triangle(first, prev, last);
                area += size;
                flux += cell.integral(first, prev, last, size);
            }
            return new Measure(area, flux);
        }
    }

    void add(Patch patch, double flux) {
        List<Cell> next = new ArrayList<>();
        List<Vec3> border = patch.polygon();
        Field field = new Field(flux * patch.weight(), patch);
        boolean constantLux = patch.du() == 0 && patch.dv() == 0;
        for (Cell cell : cells) {
            List<Vec3> inside = cell.polygon;
            Vec3 a = border.getLast();
            for (Vec3 b : border) {
                double x = a.x;
                double y = a.y;
                double dx = b.x - x;
                double dy = b.y - y;
                a = b;
                if (dx == 0 && dy == 0) {
                    continue;
                }

                List<Vec3> outside = BeamPolygon.clip(inside, q -> dy * (q.x - x) - dx * (q.y - y));
                if (area(outside) > 0) {
                    next.add(new Cell(outside, cell.constant, cell.fields));
                }
                inside = BeamPolygon.clip(inside, q -> dx * (q.y - y) - dy * (q.x - x));
                if (area(inside) == 0) {
                    break;
                }
            }
            if (area(inside) == 0) {
                continue;
            }

            if (constantLux) {
                next.add(new Cell(inside, cell.constant + field.at(inside.getFirst()), cell.fields));
                continue;
            }

            List<Field> fields = new ArrayList<>(cell.fields);
            fields.add(field);
            next.add(new Cell(inside, cell.constant, fields));
        }
        cells = next;
    }

    Measure measure() {
        double area = 0;
        double flux = 0;
        double areaGap = 0;
        double fluxGap = 0;
        PriorityQueue<Slice> pending = new PriorityQueue<>(Comparator.comparingDouble(Slice::areaGap).reversed());
        for (Cell cell : cells) {
            List<Vec3> polygon = cell.polygon;
            if (cell.fields.isEmpty()) {
                if (cell.constant >= QUALIFYING_LUX_THRESHOLD) {
                    double size = area(polygon);
                    area += size;
                    flux += size * cell.constant;
                }
                continue;
            }

            Vec3 first = polygon.getFirst();
            for (int i = 2; i < polygon.size(); i++) {
                Slice piece = Slice.bound(cell, first, polygon.get(i - 1), polygon.get(i));
                area += piece.area;
                flux += piece.flux;
                if (!(piece.areaGap > 0)) {
                    continue;
                }

                pending.add(piece);
                areaGap += piece.areaGap;
                fluxGap += piece.fluxGap;
            }
        }
        while (areaGap > AREA_TOLERANCE / 10 && !pending.isEmpty()) {
            Slice parent = pending.remove();
            area -= parent.area;
            flux -= parent.flux;
            areaGap -= parent.areaGap;
            fluxGap -= parent.fluxGap;
            Vec3 a = parent.a;
            Vec3 b = parent.b;
            Vec3 c = parent.c;
            Vec3 ab = a.lerp(b, 0.5);
            Vec3 bc = b.lerp(c, 0.5);
            Vec3 ca = c.lerp(a, 0.5);
            Cell cell = parent.cell;
            for (Slice part : List.of(Slice.bound(cell, a, ab, ca), Slice.bound(cell, ab, b, bc), Slice.bound(cell, ca, bc, c), Slice.bound(cell, ab, bc, ca))) {
                area += part.area;
                flux += part.flux;
                if (!(part.areaGap > 0)) {
                    continue;
                }

                pending.add(part);
                areaGap += part.areaGap;
                fluxGap += part.fluxGap;
            }
        }
        return new Measure(area + Math.max(0, areaGap) / 2, flux + Math.max(0, fluxGap) / 2);
    }

    private record Field(double weight, Patch patch) {
        private double at(Vec3 point) {
            return luxAtWidth(patch.width(point));
        }

        private double luxAtWidth(double width) {
            return weight / (width * width * width);
        }
    }

    private record Cell(List<Vec3> polygon, double constant, List<Field> fields) {
        private Vec3 tangent(Vec3 center) {
            double value = constant;
            double du = 0;
            double dv = 0;
            for (Field field : fields) {
                Patch patch = field.patch;
                double width = patch.width(center);
                double lux = field.luxAtWidth(width);
                value += lux;
                double slope = -3 * lux / width;
                du += slope * patch.du();
                dv += slope * patch.dv();
            }
            double intercept = value - du * center.x - dv * center.y;
            return new Vec3(du, dv, intercept);
        }

        private double integral(Vec3 a, Vec3 b, Vec3 c, double area) {
            double sum = constant;
            for (Field field : fields) {
                Patch patch = field.patch;
                sum += field.weight / (patch.width(a) * patch.width(b) * patch.width(c));
            }
            return area * sum;
        }

        private double lux(Vec3 point) {
            double value = constant;
            for (Field field : fields) {
                value += field.at(point);
            }
            return value;
        }
    }
}
