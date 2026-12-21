package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.BeamContact.Surface;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.BeamWidthProfile;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.AxialCut;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserHit.Stop;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.BeamBoundary.Path;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.BeamShell.Cut;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.BeamShell.Face;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.ImpactSite.Section;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.TreeMap;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class AxialLaserMesh {
    private static final double WIDTH = BeamWidthProfile.ONE_PIXEL.signedWidth();
    private static final double MIN = 0.5 - WIDTH / 2;
    private static final double MAX = 0.5 + WIDTH / 2;

    private final Vec3 origin;
    private final AxialLaserColumn span;
    private final boolean body;
    private final BeamSkin skin;
    private final Vec3 horizontal;
    private final Vec3 vertical;
    private final List<Face> faces = new ArrayList<>();
    private final List<FlowRail> rails = new ArrayList<>();

    private AxialLaserMesh(BlockPos source, AxialLaserColumn span) {
        this.span = span;
        origin = Vec3.atCenterOf(source);
        Direction facing = span.facing();
        body = span.window() == null || span.window() == ChunkPos.asLong(source.relative(facing, (int) span.from() + 1));
        Axis axis = facing.getAxis();
        horizontal = axis == Axis.X ? new Vec3(0, 0, 1) : new Vec3(1, 0, 0);
        vertical = axis == Axis.Y ? new Vec3(0, 0, 1) : new Vec3(0, 1, 0);
        Vec3 ray = Vec3.atLowerCornerOf(facing.getNormal());
        Vec3 across = axis.isVertical() ? horizontal : vertical;
        byte range = (byte) span.range();
        Path path = new Path(range, span.reason() == Stop.BLOCK);
        byte tip = span.reason() == Stop.RANGE ? range : BeamTip.NONE;
        BeamBoundary boundary = new BeamBoundary(tip, null, span.to() == span.distance(), path);
        skin = new BeamSkin(ray.scale(0.5), ray, across, BeamWidthProfile.ONE_PIXEL, 0, boundary);
    }

    static @Nullable FoldedLaserMesh build(BlockPos source, AxialLaserColumn span) {
        AxialLaserMesh mesh = new AxialLaserMesh(source, span);
        mesh.sweep(mesh.vertical, mesh.horizontal, false);
        if (mesh.body) {
            mesh.sweep(mesh.horizontal, mesh.vertical, true);
        }
        if (mesh.faces.isEmpty()) {
            return null;
        }

        return FoldedLaserMesh.axial(mesh.origin, mesh.skin, mesh.faces, mesh.rails);
    }

    static @Nullable ImpactSite impact(BlockPos source, AxialLaserColumn span) {
        AxialCut largest = null;
        double area = 0;
        for (AxialCut cut : span.cuts()) {
            double size = (cut.maxU() - cut.minU()) * (cut.maxV() - cut.minV());
            if (size <= area) {
                continue;
            }

            largest = cut;
            area = size;
        }
        if (largest == null || !containsEnd(span, Vec3.atCenterOf(source), largest.distance())) {
            return null;
        }

        AxialLaserMesh mesh = new AxialLaserMesh(source, span);
        double u = (largest.minU() + largest.maxU()) / 2;
        double v = (largest.minV() + largest.maxV()) / 2;
        Vec3 offset = mesh.horizontal.scale(u - 0.5).add(mesh.vertical.scale(v - 0.5));
        Vec3 direction = mesh.skin.direction();
        Vec3 point = mesh.origin.add(direction.scale(0.5 + largest.distance())).add(offset);
        double halfU = (largest.maxU() - largest.minU()) / 2;
        double halfV = (largest.maxV() - largest.minV()) / 2;
        Surface surface = new Surface(mesh.horizontal, WIDTH, -halfU, halfU, -halfV, halfV);
        Section section = new Section(mesh.skin.across(), offset, largest.distance(), WIDTH, 0);
        return new ImpactSite(point, direction.scale(-1), direction, surface, section);
    }

    private static boolean containsEnd(AxialLaserColumn span, Vec3 origin, double depth) {
        if (span.window() != null) {
            return span.window() == span.columnAt(origin, depth);
        }

        return depth <= span.to() && (depth > span.from() || depth == 0 && span.from() == 0);
    }

    private static void append(List<Strip> row, double low, double high, double depth) {
        if (low >= high) {
            return;
        }

        if (!row.isEmpty() && row.getLast().depth == depth) {
            low = row.removeLast().low;
        }
        row.add(new Strip(low, high, depth));
    }

    private void sweep(Vec3 axis, Vec3 tangent, boolean transposed) {
        Map<Double, List<AxialCut>> events = new TreeMap<>();
        events.put(MIN, new ArrayList<>());
        events.put(MAX, new ArrayList<>());
        for (AxialCut cut : span.cuts()) {
            if (cut.distance() > span.to()) {
                continue;
            }

            double start = transposed ? cut.minU() : cut.minV();
            double end = transposed ? cut.maxU() : cut.maxV();
            events.computeIfAbsent(start, ignored -> new ArrayList<>()).add(cut);
            events.computeIfAbsent(end, ignored -> new ArrayList<>()).add(cut);
        }

        Map<Double, Strip> active = new TreeMap<>();
        Map<Strip, Double> open = new HashMap<>();
        List<Strip> outside = List.of(new Strip(MIN, MAX, span.from()));
        List<Strip> previous = outside;
        for (Entry<Double, List<AxialCut>> event : events.entrySet()) {
            double plane = event.getKey();
            List<AxialCut> changes = event.getValue();
            for (AxialCut cut : changes) {
                if ((transposed ? cut.maxU() : cut.maxV()) != plane) {
                    continue;
                }

                active.remove(transposed ? cut.minV() : cut.minU());
            }
            for (AxialCut cut : changes) {
                if ((transposed ? cut.minU() : cut.minV()) != plane) {
                    continue;
                }

                double low = transposed ? cut.minV() : cut.minU();
                double high = transposed ? cut.maxV() : cut.maxU();
                active.put(low, new Strip(low, high, cut.distance()));
            }

            List<Strip> row = new ArrayList<>();
            if (plane < MAX) {
                double cursor = MIN;
                for (Strip strip : active.values()) {
                    append(row, cursor, strip.low, span.distance());
                    append(row, strip.low, strip.high, strip.depth);
                    cursor = strip.high;
                }
                append(row, cursor, MAX, span.distance());
            }
            if (!transposed) {
                open = mergeCaps(open, row, plane);
            }

            List<Strip> next = plane == MAX ? outside : row;
            if (body) {
                walls(axis, tangent, plane, previous, next);
            }
            previous = next;
        }
    }

    private Map<Strip, Double> mergeCaps(Map<Strip, Double> open, List<Strip> row, double plane) {
        Map<Strip, Double> current = new HashMap<>();
        for (Strip strip : row) {
            Double start = open.remove(strip);
            current.put(strip, start == null ? plane : start);
        }
        for (Entry<Strip, Double> ended : open.entrySet()) {
            Strip strip = ended.getKey();
            double start = ended.getValue();
            if (span.from() == 0 && strip.depth > 0 && containsEnd(span, origin, 0)) {
                cap(strip, start, plane, 0, false);
            }
            if (!containsEnd(span, origin, strip.depth)) {
                continue;
            }

            cap(strip, start, plane, strip.depth, true);
        }
        return current;
    }

    private void cap(Strip strip, double bottom, double top, double depth, boolean end) {
        Vec3 ray = skin.direction();
        Vec3 corner = ray.scale(0.5 + depth).add(horizontal.scale(strip.low - 0.5)).add(vertical.scale(bottom - 0.5));
        Vec3 width = horizontal.scale(strip.high - strip.low);
        Vec3 height = vertical.scale(top - bottom);
        boolean reverse = horizontal.cross(vertical).dot(ray) < 0 == end;
        List<Vec3> points = List.of(corner, corner.add(width), corner.add(width).add(height), corner.add(height));
        boolean glow = end && (depth < span.distance() || span.reason() == Stop.BLOCK);
        faces.add(new Face(reverse ? points.reversed() : points, glow));
    }

    private void walls(Vec3 axis, Vec3 tangent, double plane, List<Strip> previous, List<Strip> next) {
        int i = 0;
        int j = 0;
        while (i < previous.size() && j < next.size()) {
            Strip before = previous.get(i);
            Strip after = next.get(j);
            if (before.high <= after.high) {
                i++;
            }
            if (after.high <= before.high) {
                j++;
            }

            double start = Math.max(span.from(), Math.min(before.depth, after.depth));
            double end = Math.min(span.to(), Math.max(before.depth, after.depth));
            if (start >= end) {
                continue;
            }

            double low = Math.max(before.low, after.low);
            double high = Math.min(before.high, after.high);
            Vec3 ray = skin.direction();
            Vec3 base = axis.scale(plane - 0.5).add(tangent.scale(low - 0.5));
            Vec3 first = base.add(ray.scale(0.5 + start));
            Vec3 last = base.add(ray.scale(0.5 + end));
            Vec3 side = tangent.scale(high - low);
            List<Vec3> vertices = List.of(first, first.add(side), last.add(side), last);
            if (tangent.cross(ray).dot(axis) < 0 == before.depth > after.depth) {
                vertices = vertices.reversed();
            }
            faces.add(new Face(vertices, false));
            if (plane != MIN && plane != MAX) {
                continue;
            }

            List<Cut> clips = new ArrayList<>();
            if (low > MIN) {
                clips.add(new Cut(first, tangent.scale(-1)));
            }
            if (high < MAX) {
                clips.add(new Cut(last.add(side), tangent));
            }
            FlowRail.cut(rails, vertices, skin, origin, List.copyOf(clips));
        }
    }

    private record Strip(double low, double high, double depth) {
    }
}
