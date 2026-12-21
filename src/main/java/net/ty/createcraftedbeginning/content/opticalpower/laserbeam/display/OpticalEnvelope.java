package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.SectionPos;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.BeamWidthProfile;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.OpticalSection;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.OpticalSection.Patch;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
record OpticalEnvelope(Vec3 start, Vec3 end, double padX, double padZ) {
    private static final double EPSILON = 1.0E-8;
    private static final double HALF_DIAGONAL = 0.7071067811865476;

    static OpticalEnvelope of(List<OpticalSection> path, int index, int range) {
        OpticalSection section = path.get(index);
        BeamWidthProfile profile = section.profile();
        double length = section.distance();
        double skewSquared = 0;
        for (Patch patch : section.patches()) {
            OpticalCut cut = OpticalCut.of(section, patch, range);
            for (Vec3 point : patch.vertices()) {
                length = Math.max(length, point.z);
                if (cut == null) {
                    continue;
                }

                Vec3 outer = cut.project(point, BeamShell.OUTER);
                length = Math.max(length, outer.z);
                skewSquared = Math.max(skewSquared, outer.x * outer.x + outer.y * outer.y);
            }
        }
        Vec3 start = section.start();
        Vec3 end = start.add(section.direction().scale(length));
        Vec3 across = section.transverse();
        Vec3 side = section.direction().cross(across);
        double radius = BeamShell.OUTER.radius(Math.max(profile.widthAt(0), profile.widthAt(length)));
        double x = radius * (Math.abs(across.x) + Math.abs(side.x));
        double z = radius * (Math.abs(across.z) + Math.abs(side.z));
        double entrance = index == 0 ? 0 : seamRadius(path.get(index - 1));
        double seam = Math.max(Math.sqrt(skewSquared), Math.max(entrance, seamRadius(section)));
        return new OpticalEnvelope(start, end, Math.max(x, seam) + EPSILON, Math.max(z, seam) + EPSILON);
    }

    private static double seamRadius(OpticalSection section) {
        Vec3 normal = section.exit();
        if (normal == null) {
            return 0;
        }

        Vec3 direction = section.direction();
        Vec3 across = section.transverse();
        double lateral = (Math.abs(across.dot(normal)) + Math.abs(direction.cross(across).dot(normal))) * 0.5;
        if (lateral == 0) {
            return 0;
        }

        double depthPerWidth = lateral / Math.abs(direction.dot(normal));
        BeamWidthProfile profile = section.profile();
        double slope = Math.abs(profile.slope());
        double width = profile.visualWidthAt(section.distance());
        if (width == 0) {
            return 0;
        }

        double coreDepth = BeamWidthProfile.crossingReach(width, slope, depthPerWidth);
        double coreRadius = (width + slope * coreDepth) * HALF_DIAGONAL;
        double scale = BeamShell.OUTER.radius(1) * 2;
        double shellDepth = BeamWidthProfile.crossingReach(width, slope, depthPerWidth * scale);
        double rayBound = shellDepth + (width + slope * shellDepth) * HALF_DIAGONAL * scale;
        double tangent = Math.hypot(1, scale * HALF_DIAGONAL * slope);
        double cutBound = coreDepth + coreRadius * (scale + (scale - 1) * BeamShell.MAX_CUT_STEP * tangent);
        return Math.min(rayBound, cutBound);
    }

    double minX() {
        return Math.min(start.x, end.x) - padX;
    }

    double maxX() {
        return Math.max(start.x, end.x) + padX;
    }

    double minZ() {
        return Math.min(start.z, end.z) - padZ;
    }

    double maxZ() {
        return Math.max(start.z, end.z) + padZ;
    }

    boolean intersects(int x, int z) {
        double half = SectionPos.SECTION_SIZE * 0.5;
        double left = SectionPos.sectionToBlockCoord(x);
        double back = SectionPos.sectionToBlockCoord(z);
        if (left + SectionPos.SECTION_SIZE <= minX() || left > maxX() || back + SectionPos.SECTION_SIZE <= minZ() || back > maxZ()) {
            return false;
        }

        double cx = left + half - start.x;
        double cz = back + half - start.z;
        double dx = end.x - start.x;
        double dz = end.z - start.z;
        return Math.abs(cx * dz - cz * dx) <= (half + padX) * Math.abs(dz) + (half + padZ) * Math.abs(dx);
    }
}
