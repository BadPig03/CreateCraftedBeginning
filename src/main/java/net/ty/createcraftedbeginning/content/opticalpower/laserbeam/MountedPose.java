package net.ty.createcraftedbeginning.content.opticalpower.laserbeam;

import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.contraptions.ControlledContraptionEntity;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
record MountedPose(Vec3 anchor, Basis basis) {
    private static final Vec3 X = new Vec3(1, 0, 0);
    private static final Vec3 Y = new Vec3(0, 1, 0);
    private static final Vec3 Z = new Vec3(0, 0, 1);
    private static final Vec3 CENTER = new Vec3(0.5, 0.5, 0.5);
    private static final Basis IDENTITY = new Basis(X, Y, Z);

    static MountedPose of(AbstractContraptionEntity entity) {
        Vec3 anchor = entity.getAnchorVec();
        if (entity.getClass() == ControlledContraptionEntity.class) {
            ControlledContraptionEntity controlled = (ControlledContraptionEntity) entity;
            return axial(anchor, controlled.getRotationAxis(), controlled.getAngle(1));
        }

        Vec3 x = entity.applyRotation(X, 1);
        Vec3 y = entity.applyRotation(Y, 1);
        if (X.equals(x) && Y.equals(y)) {
            return new MountedPose(anchor, IDENTITY);
        }

        x = x.normalize();
        Vec3 z = x.cross(y).normalize();
        return new MountedPose(anchor, new Basis(x, z.cross(x), z));
    }

    static MountedPose axial(Vec3 anchor, @Nullable Axis axis, double degrees) {
        if (degrees == 0 || axis == null) {
            return new MountedPose(anchor, IDENTITY);
        }

        double radians = Math.toRadians(degrees);
        double cosine = Math.cos(radians);
        double sine = Math.sin(radians);
        Basis basis = switch (axis) {
            case X -> new Basis(X, new Vec3(0, cosine, sine), new Vec3(0, -sine, cosine));
            case Y -> new Basis(new Vec3(cosine, 0, -sine), Y, new Vec3(sine, 0, cosine));
            case Z -> new Basis(new Vec3(cosine, sine, 0), new Vec3(-sine, cosine, 0), Z);
        };
        return new MountedPose(anchor, basis);
    }

    boolean translated() {
        return basis == IDENTITY;
    }

    Vec3 localPoint(Vec3 point) {
        return basis.local(point.subtract(anchor).subtract(CENTER)).add(CENTER);
    }

    AABB worldBounds(AABB local) {
        if (translated()) {
            return local.move(anchor);
        }

        Vec3 center = basis.world(local.getCenter().subtract(CENTER)).add(CENTER).add(anchor);
        Vec3 extent = basis.extent(local.getXsize() / 2, local.getYsize() / 2, local.getZsize() / 2);
        return new AABB(center.subtract(extent), center.add(extent));
    }

    record Basis(Vec3 x, Vec3 y, Vec3 z) {
        Vec3 local(Vec3 vector) {
            return new Vec3(vector.dot(x), vector.dot(y), vector.dot(z));
        }

        Vec3 world(Vec3 vector) {
            return x.scale(vector.x).add(y.scale(vector.y)).add(z.scale(vector.z));
        }

        Vec3 extent(double halfX, double halfY, double halfZ) {
            return new Vec3(Math.abs(x.x) * halfX + Math.abs(y.x) * halfY + Math.abs(z.x) * halfZ, Math.abs(x.y) * halfX + Math.abs(y.y) * halfY + Math.abs(z.y) * halfZ, Math.abs(x.z) * halfX + Math.abs(y.z) * halfY + Math.abs(z.z) * halfZ);
        }
    }
}
