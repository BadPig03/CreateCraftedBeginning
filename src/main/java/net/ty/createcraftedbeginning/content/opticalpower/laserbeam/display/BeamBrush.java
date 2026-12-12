package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import com.mojang.blaze3d.vertex.PoseStack.Pose;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.BeamWidthProfile;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.BeamBoundary.Plane;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.BeamShell.Cut;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.BeamShell.Face;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.LensAndFoldedBeamDisplay.DrawUnit;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.LensLaserColumn.Span;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class BeamBrush extends DrawUnit {
    private static final int[] FACES = {3, 2, 1, 0, 4, 5, 6, 7, 0, 1, 5, 4, 1, 2, 6, 5, 2, 3, 7, 6, 3, 0, 4, 7};

    private static final int[][] NO_CLIPS = {};
    private static final int[] NO_CAP = {};
    private static final Vec3[] NO_CORNERS = {};

    private final BeamSkin skin;
    private final Vec3[][] shells;
    private final int[] samples;
    private final int[][] clippedSamples;
    private final int[] cap;
    private final Vec3[] capCorners;
    private final boolean hitsBlock;
    private final boolean startFace;
    private final boolean endFace;
    private final AABB bounds;
    private final List<AABB> tileBounds;
    private final FlowTrack flow;

    private BeamBrush(BeamSkin skin, Vec3[][] shells, int[] samples, int[][] clippedSamples, int[] cap, Vec3[] capCorners, boolean startFace, boolean endFace, AABB bounds, FlowTrack flow) {
        this.skin = skin;
        this.shells = shells;
        this.samples = samples;
        this.clippedSamples = clippedSamples;
        this.cap = cap;
        this.capCorners = capCorners;
        hitsBlock = skin.boundary().path().hitsBlock();
        this.startFace = startFace;
        this.endFace = endFace;
        this.bounds = bounds;
        tileBounds = BeamTileBounds.brush(bounds, shells, clippedSamples, capCorners, FACES);
        this.flow = flow;
    }

    static BeamBrush straight(Vec3 start, Vec3 end, Vec3 across, double travel, BeamBoundary boundary) {
        return straight(start, end, across, travel, boundary, false);
    }

    static BeamBrush straight(Vec3 start, Vec3 end, Vec3 across, double travel, BeamBoundary boundary, boolean reflected) {
        Vec3 direction = end.subtract(start).normalize();
        BeamSkin skin = new BeamSkin(start, direction, across, BeamWidthProfile.ONE_PIXEL, travel, boundary, reflected);
        Vec3[] corners = new Vec3[8];
        double width = skin.profile().signedWidth();
        ring(corners, 0, skin, start, width);
        ring(corners, 4, skin, end, width);
        return create(corners, skin, boundary.tip() == BeamTip.IMPACT);
    }

    static BeamBrush lens(Span span, Vec3 face, Direction facing, long column) {
        Vec3 direction = Vec3.atLowerCornerOf(facing.getNormal());
        double startDistance = span.start();
        double endDistance = span.end();
        double startWidth = span.startWidth();
        double endWidth = span.endWidth();
        Vec3 start = face.relative(facing, startDistance);
        Vec3 end = face.relative(facing, endDistance);
        double slope = (endWidth - startWidth) / (endDistance - startDistance);
        Vec3 across = facing.getAxis().isVertical() ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        BeamSkin skin = new BeamSkin(start, direction, across, new BeamWidthProfile(startWidth, slope), startDistance, span.boundary());
        Vec3[] corners = new Vec3[8];
        ring(corners, 0, skin, start, startWidth);
        ring(corners, 4, skin, end, endWidth);
        AABB near = span.clippedSection(face, facing, column, false);
        AABB far = span.clippedSection(face, facing, column, true);
        for (int i = 0; i < corners.length; i++) {
            AABB box = i < 4 ? near : far;
            Vec3 p = corners[i];
            corners[i] = new Vec3(Mth.clamp(p.x, box.minX, box.maxX), Mth.clamp(p.y, box.minY, box.maxY), Mth.clamp(p.z, box.minZ, box.maxZ));
        }
        return create(corners, skin, span.cap());
    }

    private static void ring(Vec3[] corners, int i, BeamSkin skin, Vec3 center, double width) {
        Vec3 across = skin.across();
        Vec3 x = across.scale(width / 2);
        Vec3 y = skin.direction().cross(across).normalize().scale(width / 2);
        corners[i] = center.subtract(x).subtract(y);
        corners[i + 1] = center.add(x).subtract(y);
        corners[i + 2] = center.add(x).add(y);
        corners[i + 3] = center.subtract(x).add(y);
    }

    private static BeamBrush create(Vec3[] corners, BeamSkin skin, boolean lit) {
        int[] samples = new int[corners.length];
        Vec3[][] shells = new Vec3[BeamShell.LAYERS.size()][];
        BeamBoundary boundary = skin.boundary();
        boolean startFace = skin.travel() == 0;
        boolean endFace = boundary.end();
        Plane obstacle = boundary.plane();
        int[][] clippedSamples = obstacle == null ? NO_CLIPS : new int[shells.length][];
        AABB bounds = new AABB(corners[0], corners[0]);
        for (BeamShell shell : BeamShell.LAYERS) {
            if (shell == BeamShell.CORE) {
                shells[shell.ordinal()] = corners;
                continue;
            }

            Vec3[] ring = new Vec3[corners.length];
            shells[shell.ordinal()] = ring;
            boolean crossing = false;
            for (int i = 0; i < corners.length; i++) {
                ring[i] = shell.offset(skin, corners[i], List.of());
                bounds = bounds.minmax(new AABB(ring[i], ring[i]));
                crossing |= obstacle != null && obstacle.inside(ring[i]) < 0;
            }
            if (!crossing) {
                continue;
            }

            List<Face> hull = new ArrayList<>(6);
            for (int i = 0; i < FACES.length; i += 4) {
                boolean internal = i == 0 && !startFace || i == 4 && !endFace;
                hull.add(new Face(List.of(ring[FACES[i]], ring[FACES[i + 1]], ring[FACES[i + 2]], ring[FACES[i + 3]]), false, internal));
            }
            List<Vec3> quads = new ArrayList<>();
            for (Face face : obstacle.cut(hull)) {
                if (face.internal()) {
                    continue;
                }

                List<Vec3> polygon = face.vertices();
                int last = polygon.size() - 1;
                for (int i = 1; i < last; i += 2) {
                    quads.add(polygon.getFirst());
                    quads.add(polygon.get(i));
                    quads.add(polygon.get(i + 1));
                    quads.add(polygon.get(Math.min(i + 2, last)));
                }
            }
            shells[shell.ordinal()] = quads.toArray(Vec3[]::new);
            clippedSamples[shell.ordinal()] = quads.stream().mapToInt(point -> BeamInk.sample(skin, point)).toArray();
        }
        for (int i = 0; i < corners.length; i++) {
            samples[i] = BeamInk.sample(skin, corners[i]);
        }
        Vec3 direction = skin.direction();
        List<Cut> cuts = new ArrayList<>(2);
        if (startFace) {
            cuts.add(new Cut(corners[0], direction.scale(-1)));
        }
        if (endFace) {
            cuts.add(new Cut(corners[4], direction));
        }
        List<FlowRail> rails = new ArrayList<>(4);
        for (int i = 0; i < 4; i++) {
            int next = (i + 1) % 4;
            FlowRail.cut(rails, List.of(corners[i], corners[next], corners[next + 4], corners[i + 4]), skin, Vec3.ZERO, cuts);
        }
        int[] cap = lit ? new int[4] : NO_CAP;
        Vec3[] capCorners = lit ? new Vec3[4] : NO_CORNERS;
        for (int i = 0; i < cap.length; i++) {
            capCorners[i] = corners[i + 4].subtract(direction.x * BeamInk.CAP_LIFT, direction.y * BeamInk.CAP_LIFT, direction.z * BeamInk.CAP_LIFT);
            cap[i] = BeamInk.endFace(samples[i + 4]);
        }
        return new BeamBrush(skin, shells, samples, clippedSamples, cap, capCorners, startFace, endFace, bounds, new FlowTrack(rails));
    }

    @Override
    AABB bounds() {
        return bounds;
    }

    @Override
    FlowTrack flow() {
        return flow;
    }

    BeamSkin skin() {
        return skin;
    }

    List<AABB> tileBounds() {
        return tileBounds;
    }

    void draw(VertexConsumer vertices, Pose pose, Vec3 eye) {
        for (BeamShell shell : BeamShell.LAYERS) {
            int layer = shell.ordinal();
            Vec3[] ring = shells[layer];
            int[] ink = clippedSamples.length == 0 ? null : clippedSamples[layer];
            if (ink != null) {
                for (int i = 0; i < ring.length; i++) {
                    write(vertices, pose, eye, ring[i], ink[i], shell);
                }
                continue;
            }

            for (int i = startFace ? 0 : 4; i < FACES.length; i++) {
                if (!endFace && i >= 4 && i < 8) {
                    continue;
                }

                int k = FACES[i];
                write(vertices, pose, eye, ring[k], samples[k], shell);
            }
        }
        for (int i = 0; i < cap.length * 2; i++) {
            int k = i < 4 ? i : 7 - i;
            write(vertices, pose, eye, capCorners[k], cap[k], BeamShell.CORE);
        }
    }

    private void write(VertexConsumer vertices, Pose pose, Vec3 eye, Vec3 p, int ink, BeamShell shell) {
        BeamInk.write(vertices.addVertex(pose, (float) (p.x - eye.x), (float) (p.y - eye.y), (float) (p.z - eye.z)), ink, brightness, shell, hitsBlock);
    }
}
