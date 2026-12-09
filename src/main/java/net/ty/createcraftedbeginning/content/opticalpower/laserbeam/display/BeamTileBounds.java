package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.Direction.Axis;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.FoldedLaserMesh.Range;
import org.jetbrains.annotations.Unmodifiable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class BeamTileBounds {
    private static final int SLABS = 8;
    private static final double WORLD_MARGIN = 0.001;
    private static final int INDICES_PER_QUAD = 6;
    private static final int COORDINATES_PER_QUAD = 12;

    private final Axis axis;
    private final double start;
    private final double scale;
    private final double[][] extrema = new double[SLABS][6];

    private BeamTileBounds(AABB bounds) {
        double x = bounds.getXsize();
        double y = bounds.getYsize();
        double z = bounds.getZsize();
        if (x >= y && x >= z) {
            axis = Axis.X;
        }
        else if (y >= z) {
            axis = Axis.Y;
        }
        else {
            axis = Axis.Z;
        }
        start = bounds.min(axis);
        double length = axis.choose(x, y, z);
        scale = length == 0 ? 0 : SLABS / length;
        for (double[] slab : extrema) {
            Arrays.fill(slab, 0, 3, Double.POSITIVE_INFINITY);
            Arrays.fill(slab, 3, 6, Double.NEGATIVE_INFINITY);
        }
    }

    static @Unmodifiable List<AABB> brush(AABB bounds, Vec3[][] shells, int[][] clippedSamples, Vec3[] cap, int[] faces) {
        BeamTileBounds builder = new BeamTileBounds(bounds);
        for (int layer = 0; layer < shells.length; layer++) {
            Vec3[] vertices = shells[layer];
            if (clippedSamples.length != 0 && clippedSamples[layer] != null) {
                for (int i = 0; i < vertices.length; i += 4) {
                    builder.quad(vertices[i], vertices[i + 1], vertices[i + 2], vertices[i + 3]);
                }
                continue;
            }

            for (int i = 0; i < faces.length; i += 4) {
                builder.quad(vertices[faces[i]], vertices[faces[i + 1]], vertices[faces[i + 2]], vertices[faces[i + 3]]);
            }
        }
        if (cap.length != 0) {
            builder.quad(cap[0], cap[1], cap[2], cap[3]);
        }
        return builder.boxes();
    }

    static @Unmodifiable List<AABB> mesh(AABB bounds, Vec3 origin, float[] positions, List<Range> ranges) {
        BeamTileBounds builder = new BeamTileBounds(bounds);
        for (Range range : ranges) {
            int end = range.end() / INDICES_PER_QUAD * COORDINATES_PER_QUAD;
            for (int i = range.first() / INDICES_PER_QUAD * COORDINATES_PER_QUAD; i < end; i += COORDINATES_PER_QUAD) {
                builder.quad(vertex(origin, positions, i), vertex(origin, positions, i + 3), vertex(origin, positions, i + 6), vertex(origin, positions, i + 9));
            }
        }
        return builder.boxes();
    }

    private static Vec3 vertex(Vec3 origin, float[] positions, int i) {
        return origin.add(positions[i], positions[i + 1], positions[i + 2]);
    }

    private void quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d) {
        edge(a, b);
        edge(b, c);
        edge(c, d);
        edge(d, a);
        edge(a, c);
        edge(b, d);
    }

    private void edge(Vec3 a, Vec3 b) {
        double from = (a.get(axis) - start) * scale;
        double to = (b.get(axis) - start) * scale;
        int first = Math.clamp((int) Math.floor(from), 0, SLABS - 1);
        int last = Math.clamp((int) Math.floor(to), 0, SLABS - 1);
        include(first, a.x, a.y, a.z);
        include(last, b.x, b.y, b.z);
        for (int next = Math.min(first, last) + 1, end = Math.max(first, last); next <= end; next++) {
            double t = (next - from) / (to - from);
            double x = Mth.lerp(t, a.x, b.x);
            double y = Mth.lerp(t, a.y, b.y);
            double z = Mth.lerp(t, a.z, b.z);
            include(next - 1, x, y, z);
            include(next, x, y, z);
        }
    }

    private void include(int index, double x, double y, double z) {
        double[] slab = extrema[index];
        slab[0] = Math.min(slab[0], x);
        slab[1] = Math.min(slab[1], y);
        slab[2] = Math.min(slab[2], z);
        slab[3] = Math.max(slab[3], x);
        slab[4] = Math.max(slab[4], y);
        slab[5] = Math.max(slab[5], z);
    }

    private @Unmodifiable List<AABB> boxes() {
        List<AABB> boxes = new ArrayList<>(SLABS);
        for (double[] slab : extrema) {
            if (slab[0] > slab[3]) {
                continue;
            }

            boxes.add(new AABB(slab[0], slab[1], slab[2], slab[3], slab[4], slab[5]).inflate(WORLD_MARGIN));
        }
        return List.copyOf(boxes);
    }
}
