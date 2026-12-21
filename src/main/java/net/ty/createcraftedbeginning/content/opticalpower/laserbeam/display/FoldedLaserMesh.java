package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import com.mojang.blaze3d.vertex.PoseStack.Pose;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.BeamContact.Surface;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.BeamWidthProfile;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.BeamShell.Cut;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.BeamShell.Face;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.BeamSkin.Material;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.BeamSkin.Run;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.ImpactSite.Section;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.LensAndFoldedBeamDisplay.DrawUnit;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class FoldedLaserMesh extends DrawUnit {
    private static final int CONTACT_GLOW = -6;
    private static final int QUAD_VERTICES = 4;
    private static final int WALL_PHASE_SCALE = 511;

    private final boolean hitsBlock;
    private final Vec3 origin;
    private final AABB bounds;
    private final float[] positions;
    private final int[] samples;
    private final int[] layerStarts;
    private final AABB coreBounds;
    private final List<DepthPart> depthParts;
    private final FlowTrack flow;
    private final @Nullable ImpactSite wall;

    private FoldedLaserMesh(boolean hitsBlock, Vec3 origin, AABB bounds, float[] positions, int[] samples, int[] layerStarts, AABB coreBounds, List<DepthPart> depthParts, List<FlowRail> rails, @Nullable ImpactSite wall) {
        this.hitsBlock = hitsBlock;
        this.origin = origin;
        this.bounds = bounds;
        this.positions = positions;
        this.samples = samples;
        this.layerStarts = layerStarts;
        this.coreBounds = coreBounds;
        this.depthParts = depthParts;
        flow = new FlowTrack(rails);
        this.wall = wall;
    }

    static FoldedLaserMesh of(BlockPos source, List<List<Vec3>> faces, List<Run> runs) {
        int[] counts = new int[BeamShell.LAYERS.size()];
        int core = BeamShell.CORE.ordinal();
        int caps = 0;
        int cursor = 0;
        for (Run run : runs) {
            Material material = run.material();
            int capIndex = run.capIndex();
            for (int i = 0, faceCount = run.count(); i < faceCount; i++) {
                int count = faceVertexCount(faces.get(cursor++));
                if (material == Material.LAYERED) {
                    for (int layer = 0; layer < counts.length; layer++) {
                        counts[layer] += count;
                    }
                }
                else if (material != Material.FLOW) {
                    counts[material.shell().ordinal()] += count;
                }
                if (i != capIndex || material != Material.LAYERED && material != Material.CORE) {
                    continue;
                }

                caps += 2 * count;
            }
        }
        boolean hasRuns = !runs.isEmpty();
        if (!hasRuns) {
            for (List<Vec3> face : faces) {
                counts[core] += faceVertexCount(face);
            }
        }

        LayerWriter writer = new LayerWriter(counts, caps);
        Vec3 origin = Vec3.atCenterOf(source);
        List<FlowRail> rails = new ArrayList<>();
        int nextRun = 0;
        int nextFace = 0;
        int capFace = -1;
        BeamSkin skin = null;
        Material material = Material.LAYERED;
        List<Cut> cuts = List.of();
        List<Cut> ends = List.of();
        List<DepthPart> parts = new ArrayList<>();
        int[] firstVertices = writer.offsets();
        for (int index = 0; index < faces.size(); index++) {
            if (hasRuns && index == nextFace) {
                Run group = runs.get(nextRun++);
                BeamSkin nextSkin = group.skin();
                if (skin != null && !skin.equals(nextSkin)) {
                    writer.finishPart(origin, skin, firstVertices, parts);
                    firstVertices = writer.offsets();
                }
                skin = nextSkin;
                nextFace += group.count();
                material = group.material();
                ends = material == Material.LAYERED || material == Material.FLOW ? BeamShell.cuts(skin, faces.subList(index, nextFace)) : List.of();
                Vec3 direction = skin.direction();
                cuts = ends.isEmpty() ? List.of() : ends.stream().filter(cut -> cut.clipsSide(direction)).toList();
                int capIndex = group.capIndex();
                capFace = capIndex < 0 ? -1 : index + capIndex;
            }
            List<Vec3> face = faces.get(index);
            if (skin != null && index != capFace && (material == Material.FLOW || material == Material.LAYERED)) {
                FlowRail.cut(rails, face, skin, origin, ends);
            }
            if (material == Material.FLOW) {
                continue;
            }

            writer.face(face, skin, cuts, index == capFace && (material == Material.CORE || material == Material.LAYERED), material);
        }
        int firstCore = writer.starts[core];
        AABB bounds = writer.bounds(origin, 0, writer.capVertex);
        AABB coreBounds = counts[core] == 0 ? bounds : writer.bounds(origin, firstCore, writer.capVertex);
        writer.finishPart(origin, skin, firstVertices, parts);
        return new FoldedLaserMesh(hasRuns && runs.getFirst().skin().boundary().path().hitsBlock(), origin, bounds, writer.positions, writer.samples, writer.starts, coreBounds, List.copyOf(parts), rails, null);
    }

    static FoldedLaserMesh axial(Vec3 origin, BeamSkin skin, List<Face> faces, List<FlowRail> rails) {
        int[] counts = new int[BeamShell.LAYERS.size()];
        Arrays.fill(counts, faces.size() * QUAD_VERTICES);
        int caps = 0;
        for (Face face : faces) {
            if (!face.cap()) {
                continue;
            }

            caps += 2 * QUAD_VERTICES;
        }

        LayerWriter writer = new LayerWriter(counts, caps);
        int[] offsets = writer.offsets();
        Vec3 direction = skin.direction();
        Vec3 lift = direction.scale(-BeamInk.CAP_LIFT);
        Vec3 outerAxes = new Vec3(1 - Math.abs(direction.x), 1 - Math.abs(direction.y), 1 - Math.abs(direction.z));
        double width = skin.profile().signedWidth();
        for (Face face : faces) {
            for (Vec3 point : face.vertices()) {
                int sample = BeamInk.sample(skin, point);
                Vec3 radial = point.multiply(outerAxes);
                double half = width / 2;
                Vec3 rim = new Vec3(Math.abs(radial.x) == half ? radial.x : 0, Math.abs(radial.y) == half ? radial.y : 0, Math.abs(radial.z) == half ? radial.z : 0);
                for (BeamShell layer : BeamShell.LAYERS) {
                    double extra = layer.radius(width) / half - 1;
                    writer.put(writer.cursors[layer.ordinal()]++, point.add(rim.scale(extra)), sample);
                }
            }
            if (!face.cap()) {
                continue;
            }

            writer.cap(lift);
        }

        List<DepthPart> parts = new ArrayList<>(1);
        writer.finishPart(origin, skin, offsets, parts);
        AABB core = writer.bounds(origin, writer.starts[BeamShell.CORE.ordinal()], writer.capVertex);
        return new FoldedLaserMesh(skin.boundary().path().hitsBlock(), origin, parts.getFirst().bounds(), writer.positions, writer.samples, writer.starts, core, List.copyOf(parts), rails, null);
    }

    static FoldedLaserMesh wall(ImpactSite hit) {
        Surface face = hit.surface();
        double width = face.width();
        double radius = 1.4 * Math.clamp(0.65 * width, 0.1, 0.24);
        double u0 = Math.max(-radius, face.minU());
        double u1 = Math.min(radius, face.maxU());
        double v0 = Math.max(-radius, face.minV());
        double v1 = Math.min(radius, face.maxV());
        Vec3 across = face.tangent();
        Vec3 normal = hit.normal();
        Vec3 up = normal.cross(across);
        List<GrazingBeamStrip> strips = GrazingBeamStrip.of(hit);
        int count = QUAD_VERTICES + strips.stream().mapToInt(strip -> strip.vertices().size() + QUAD_VERTICES * strip.glowCenters().size()).sum();
        float[] positions = new float[count * 3];
        int[] samples = new int[count];
        Vec3 tangent = normal.cross(new Vec3(0, 1, 0));
        if (tangent.lengthSqr() < 0.01) {
            tangent = normal.cross(new Vec3(1, 0, 0));
        }
        tangent = tangent.normalize();
        Vec3 bitangent = normal.cross(tangent);
        Vec3 point = hit.point();
        AABB bounds = new AABB(point, point);
        for (int i = 0; i < QUAD_VERTICES; i++) {
            double u = i == 0 || i == 3 ? u0 : u1;
            double v = i < 2 ? v0 : v1;
            Vec3 delta = across.scale(u).add(up.scale(v));
            positions[i * 3] = (float) delta.x;
            positions[i * 3 + 1] = (float) delta.y;
            positions[i * 3 + 2] = (float) delta.z;
            int phaseU = (int) Math.round((delta.dot(tangent) / radius + 2) * WALL_PHASE_SCALE);
            int phaseV = (int) Math.round((delta.dot(bitangent) / radius + 2) * WALL_PHASE_SCALE);
            samples[i] = phaseU | phaseV << 11;
            bounds = bounds.minmax(new AABB(point, point.add(delta)));
        }
        int index = QUAD_VERTICES;
        for (GrazingBeamStrip strip : strips) {
            int sample = -1 - strip.shell().ordinal();
            for (Vec3 delta : strip.vertices()) {
                positions[index * 3] = (float) delta.x;
                positions[index * 3 + 1] = (float) delta.y;
                positions[index * 3 + 2] = (float) delta.z;
                samples[index++] = sample;
                bounds = bounds.minmax(new AABB(point, point.add(delta)));
            }
        }
        double glowRadius = GrazingBeamStrip.glowRadius(width);
        for (GrazingBeamStrip strip : strips) {
            for (Vec3 center : strip.glowCenters()) {
                for (int corner = 0; corner < QUAD_VERTICES; corner++) {
                    positions[index * 3] = (float) center.x;
                    positions[index * 3 + 1] = (float) center.y;
                    positions[index * 3 + 2] = (float) center.z;
                    samples[index++] = CONTACT_GLOW;
                }
                Vec3 world = point.add(center);
                bounds = bounds.minmax(new AABB(world, world).inflate(glowRadius));
            }
        }
        return new FoldedLaserMesh(false, point, bounds, positions, samples, new int[0], bounds, List.of(), List.of(), hit);
    }

    private static int faceVertexCount(List<Vec3> face) {
        return QUAD_VERTICES * ((face.size() - 1) / 2);
    }

    @Override
    AABB bounds() {
        return bounds;
    }

    @Override
    FlowTrack flow() {
        return flow;
    }

    AABB coreBounds() {
        return coreBounds;
    }

    int vertexCount() {
        return positions.length / 3;
    }

    void collect(BeamCoverage coverage, BlockPos owner, FoldedLaserBatch batch, int first) {
        for (DepthPart part : depthParts) {
            int end = first + part.indexCount;
            coverage.slice(owner, part.skin, part.bounds, part.tileBounds, batch, first, end);
            first = end;
        }
    }

    void drawScene(VertexConsumer vertices, Pose pose) {
        if (wall != null) {
            writeWall(vertices, pose, Vec3.ZERO, wall, brightness);
            return;
        }

        for (int vertex = 0; vertex < samples.length; vertex++) {
            int i = vertex * 3;
            BeamInk.write(vertices.addVertex(pose, (float) (origin.x + positions[i]), (float) (origin.y + positions[i + 1]), (float) (origin.z + positions[i + 2])), samples[vertex], brightness, shell(vertex), hitsBlock);
        }
    }

    void write(VertexConsumer vertices, Vec3 anchor, short brightness) {
        if (wall != null) {
            writeWall(vertices, null, anchor, wall, brightness);
            return;
        }

        double x = origin.x - anchor.x;
        double y = origin.y - anchor.y;
        double z = origin.z - anchor.z;
        for (DepthPart part : depthParts) {
            for (VertexRange range : part.ranges) {
                for (int vertex = range.first; vertex < range.end; vertex++) {
                    int i = vertex * 3;
                    BeamInk.write(vertices.addVertex((float) (x + positions[i]), (float) (y + positions[i + 1]), (float) (z + positions[i + 2])), samples[vertex], brightness, shell(vertex), hitsBlock);
                }
            }
        }
    }

    private void writeWall(VertexConsumer vertices, @Nullable Pose pose, Vec3 anchor, ImpactSite site, short brightness) {
        Section section = site.section();
        Vec3 across = section.across();
        Vec3 dir = site.incoming();
        Vec3 side = dir.cross(across);
        Vec3 offset = origin.subtract(anchor);
        BeamWidthProfile profile = new BeamWidthProfile(section.signedWidth(), section.slope());
        boolean hasStrips = samples.length > QUAD_VERTICES;
        Vector3f contactAxis = hasStrips ? dir.toVector3f() : new Vector3f();
        float glowRadius = (float) GrazingBeamStrip.glowRadius(site.surface().width());
        if (pose != null) {
            glowRadius *= pose.pose().getScale(new Vector3f()).x;
            if (hasStrips) {
                pose.pose().transformDirection(contactAxis).normalize();
            }
        }
        Vec3 sectionOffset = section.offset();
        float sectionLength = (float) section.length();
        float sectionSlope = (float) profile.slope();
        short encodedWidth = Float.floatToFloat16((float) profile.signedWidth());
        for (int i = 0; i < samples.length; i++) {
            Vec3 delta = new Vec3(positions[i * 3], positions[i * 3 + 1], positions[i * 3 + 2]);
            Vec3 coord = delta.add(sectionOffset);
            double u = coord.dot(across);
            double v = coord.dot(side);
            double z = coord.dot(dir);
            int sample = samples[i];
            float length = sectionLength;
            float slope = sectionSlope;
            if (sample == CONTACT_GLOW) {
                int corner = i & 3;
                u = corner == 0 || corner == 3 ? -1 : 1;
                v = corner < 2 ? -1 : 1;
                length = CONTACT_GLOW;
                slope = glowRadius;
            }
            else if (sample < 0) {
                BeamShell shell = BeamShell.LAYERS.get(-1 - sample);
                double radius = shell.radius(profile.widthAt(z));
                u /= radius;
                v /= radius;
                z /= shell.radius(profile.widthAt(0));
                length = sample;
            }

            int phases = Math.max(0, sample) | brightness << 22;
            float x = (float) (offset.x + delta.x);
            float y = (float) (offset.y + delta.y);
            float pz = (float) (offset.z + delta.z);
            VertexConsumer vertex = pose == null ? vertices.addVertex(x, y, pz) : vertices.addVertex(pose, x, y, pz);
            vertex.setColor(phases & 255, phases >>> 8 & 255, phases >>> 16 & 255, phases >>> 24).setUv(length, slope).setUv1(Float.floatToFloat16((float) u), Float.floatToFloat16((float) v)).setUv2(Float.floatToFloat16((float) z), encodedWidth).setNormal(contactAxis.x, contactAxis.y, contactAxis.z);
        }
    }

    private BeamShell shell(int vertex) {
        for (int i = layerStarts.length - 1; i > 0; i--) {
            if (vertex >= layerStarts[i]) {
                return BeamShell.LAYERS.get(i);
            }
        }
        return BeamShell.OUTER;
    }

    record VertexRange(int first, int end) {
    }

    private record DepthPart(@Nullable BeamSkin skin, AABB bounds, List<VertexRange> ranges, int indexCount, List<AABB> tileBounds) {
    }

    private static final class LayerWriter {
        private final float[] positions;
        private final int[] samples;
        private final int[] starts;
        private final int[] cursors;
        private int capVertex;

        private LayerWriter(int[] counts, int caps) {
            starts = new int[counts.length];
            for (int i = 0; i < counts.length; i++) {
                starts[i] = capVertex;
                capVertex += counts[i];
            }
            cursors = starts.clone();
            samples = new int[capVertex + caps];
            positions = new float[samples.length * 3];
        }

        private int[] offsets() {
            int[] offsets = Arrays.copyOf(cursors, cursors.length + 1);
            offsets[cursors.length] = capVertex;
            return offsets;
        }

        private void finishPart(Vec3 origin, @Nullable BeamSkin skin, int[] from, List<DepthPart> parts) {
            List<VertexRange> ranges = new ArrayList<>();
            int vertexCount = 0;
            AABB extent = null;
            for (int i = 0; i < from.length; i++) {
                int start = from[i];
                int end = i == cursors.length ? capVertex : cursors[i];
                if (end == start) {
                    continue;
                }

                AABB section = bounds(origin, start, end);
                extent = extent == null ? section : extent.minmax(section);
                vertexCount += end - start;
                if (!ranges.isEmpty() && ranges.getLast().end == start) {
                    start = ranges.removeLast().first;
                }
                ranges.add(new VertexRange(start, end));
            }
            if (extent == null) {
                return;
            }

            parts.add(new DepthPart(skin, extent, List.copyOf(ranges), Mode.QUADS.indexCount(vertexCount), BeamTileBounds.mesh(extent, origin, positions, ranges)));
        }

        private void face(List<Vec3> face, @Nullable BeamSkin skin, List<Cut> cuts, boolean cap, Material material) {
            Vec3 capLift = cap && skin != null ? skin.direction().scale(-BeamInk.CAP_LIFT) : null;
            int last = face.size() - 1;
            for (int i = 1; i < last; i += 2) {
                vertex(face.getFirst(), skin, cuts, material);
                vertex(face.get(i), skin, cuts, material);
                vertex(face.get(i + 1), skin, cuts, material);
                vertex(face.get(Math.min(i + 2, last)), skin, cuts, material);
                if (capLift == null) {
                    continue;
                }

                cap(capLift);
            }
        }

        private void cap(Vec3 lift) {
            for (int k = 0; k < 8; k++) {
                int source = cursors[BeamShell.CORE.ordinal()] - QUAD_VERTICES + (k < QUAD_VERTICES ? k : 7 - k);
                samples[capVertex] = BeamInk.endFace(samples[source]);
                positions[capVertex * 3] = (float) (positions[source * 3] + lift.x);
                positions[capVertex * 3 + 1] = (float) (positions[source * 3 + 1] + lift.y);
                positions[capVertex * 3 + 2] = (float) (positions[source * 3 + 2] + lift.z);
                capVertex++;
            }
        }

        private void vertex(Vec3 point, @Nullable BeamSkin skin, List<Cut> cuts, Material material) {
            int ink = skin == null ? 0 : BeamInk.sample(skin, point);
            if (material != Material.LAYERED) {
                put(cursors[material.shell().ordinal()]++, point, ink);
                return;
            }

            if (skin == null) {
                put(cursors[BeamShell.CORE.ordinal()]++, point, ink);
                return;
            }

            for (BeamShell layer : BeamShell.LAYERS) {
                put(cursors[layer.ordinal()]++, layer.offset(skin, point, cuts), ink);
            }
        }

        private void put(int vertex, Vec3 point, int ink) {
            int i = vertex * 3;
            positions[i] = (float) point.x;
            positions[i + 1] = (float) point.y;
            positions[i + 2] = (float) point.z;
            samples[vertex] = ink;
        }

        private AABB bounds(Vec3 origin, int from, int to) {
            double minX = Double.POSITIVE_INFINITY;
            double minY = Double.POSITIVE_INFINITY;
            double minZ = Double.POSITIVE_INFINITY;
            double maxX = Double.NEGATIVE_INFINITY;
            double maxY = Double.NEGATIVE_INFINITY;
            double maxZ = Double.NEGATIVE_INFINITY;
            for (int i = from * 3; i < to * 3; i += 3) {
                minX = Math.min(minX, positions[i]);
                minY = Math.min(minY, positions[i + 1]);
                minZ = Math.min(minZ, positions[i + 2]);
                maxX = Math.max(maxX, positions[i]);
                maxY = Math.max(maxY, positions[i + 1]);
                maxZ = Math.max(maxZ, positions[i + 2]);
            }
            return new AABB(minX, minY, minZ, maxX, maxY, maxZ).move(origin);
        }
    }
}
