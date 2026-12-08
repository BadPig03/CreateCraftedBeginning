package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.BeamWidthProfile;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.BeamBoundary.Plane;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.function.UnaryOperator;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
record BeamSkin(Vec3 start, Vec3 direction, Vec3 across, BeamWidthProfile profile, double travel, BeamBoundary boundary, boolean reflected) {
    BeamSkin(Vec3 start, Vec3 direction, Vec3 across, BeamWidthProfile profile, double travel, BeamBoundary boundary) {
        this(start, direction, across, profile, travel, boundary, false);
    }

    byte tip() {
        return boundary.tip();
    }

    BeamSkin transform(Vec3 origin, UnaryOperator<Vec3> rotate) {
        Plane plane = boundary.plane();
        BeamBoundary transformedBoundary = plane == null ? boundary : new BeamBoundary(tip(), plane.transform(origin, rotate), boundary.end(), boundary.path());
        return new BeamSkin(rotate.apply(start).add(origin), rotate.apply(direction), rotate.apply(across), profile, travel, transformedBoundary, reflected);
    }

    enum Material {
        LAYERED,
        FLOW,
        OUTER,
        MIDDLE,
        CORE,
        INNER,
        GOLD;

        BeamShell shell() {
            return switch (this) {
                case OUTER -> BeamShell.OUTER;
                case MIDDLE -> BeamShell.MIDDLE;
                case INNER -> BeamShell.INNER;
                case GOLD -> BeamShell.GOLD;
                case CORE -> BeamShell.CORE;
                default -> throw new IllegalStateException("Expected a single beam shell, got " + this + '.');
            };
        }
    }

    record Run(int count, BeamSkin skin, int capIndex, Material material) {
    }
}
