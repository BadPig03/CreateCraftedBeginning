package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.BeamContact.Surface;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.BeamPolygon;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.BeamWidthProfile;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.BeamBoundary.Plane;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.ImpactSite.Section;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
record GrazingBeamStrip(BeamShell shell, List<Vec3> vertices, List<Vec3> glowCenters) {
    private static final double PARALLEL_TOLERANCE = 1.0E-8;

    static List<GrazingBeamStrip> of(ImpactSite hit) {
        Section section = hit.section();
        Vec3 dir = hit.incoming();
        Vec3 across = section.across();
        Vec3 side = dir.cross(across);
        Vec3 end = section.offset().scale(-1);
        BeamWidthProfile profile = new BeamWidthProfile(section.signedWidth(), section.slope());
        Vec3 normal = hit.normal();
        Plane wall = new Plane(Vec3.ZERO, normal);
        Surface surface = hit.surface();
        BlockFaceEnd face = new BlockFaceEnd(wall, surface, normal.cross(surface.tangent()));
        if (!grazes(hit, end, side, face)) {
            return List.of();
        }

        double endWidth = profile.widthAt(0);
        double length = section.length();
        List<GrazingBeamStrip> strips = new ArrayList<>(BeamShell.LAYERS.size());
        for (BeamShell shell : BeamShell.LAYERS) {
            double radius = shell.radius(endWidth);
            double depth = Math.min(length, radius * 0.25);
            List<Vec3> rim = FoldedLaserColumn.ring(end, across, side, 2 * radius);
            List<Vec3> back = FoldedLaserColumn.ring(end.subtract(dir.scale(depth)), across, side, 2 * shell.radius(profile.widthAt(-depth)));
            List<Vec3> vertices = new ArrayList<>();
            List<Vec3> cap = BeamPolygon.clip(rim, wall::inside);
            append(vertices, cap);
            append(vertices, cap.reversed());
            for (int i = 0, corners = rim.size(); i < corners; i++) {
                int next = (i + 1) % corners;
                append(vertices, BeamPolygon.clip(List.of(back.get(i), back.get(next), rim.get(next), rim.get(i)), wall::inside));
            }
            List<Vec3> glowCenters = shell == BeamShell.OUTER && cap.size() >= 3 ? cap.stream().filter(face::touches).distinct().toList() : List.of();
            strips.add(new GrazingBeamStrip(shell, vertices, glowCenters));
        }
        return strips;
    }

    static double glowRadius(double width) {
        return Math.min(0.14, 0.60 * BeamShell.OUTER.radius(width));
    }

    private static boolean grazes(ImpactSite hit, Vec3 end, Vec3 side, BlockFaceEnd face) {
        Section section = hit.section();
        Vec3 dir = hit.incoming();
        double incidence = -hit.normal().dot(dir);
        double length = section.length();
        if (length <= 0 || incidence < 0) {
            return false;
        }

        if (incidence < PARALLEL_TOLERANCE) {
            return true;
        }

        Vec3 start = end.subtract(dir.scale(length));
        Vec3 across = section.across();
        double slope = section.slope();
        BeamWidthProfile profile = new BeamWidthProfile(section.signedWidth() - length * slope, slope);
        double far = face.face().farDepth(start, dir, across, profile);
        return !Double.isFinite(far) || !face.covers(start, dir, across, side, profile, 0, far);
    }

    private static void append(List<Vec3> vertices, List<Vec3> face) {
        int last = face.size() - 1;
        if (last < 2) {
            return;
        }

        Vec3 first = face.getFirst();
        for (int i = 1; i < last; i += 2) {
            vertices.add(first);
            vertices.add(face.get(i));
            vertices.add(face.get(i + 1));
            vertices.add(face.get(Math.min(i + 2, last)));
        }
    }
}
