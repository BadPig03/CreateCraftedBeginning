package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector4f;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
record BeamScissor(int left, int bottom, int right, int top) {
    private static final float CLIP_EPSILON = 1.0E-5F;

    static @Nullable BeamScissor project(AABB bounds, Vec3 eye, Matrix4f clip, int width, int height) {
        double minX = width;
        double minY = height;
        double maxX = 0;
        double maxY = 0;
        Vector4f point = new Vector4f();
        for (int corner = 0; corner < 8; corner++) {
            float x = (float) (((corner & 1) == 0 ? bounds.minX : bounds.maxX) - eye.x);
            float y = (float) (((corner & 2) == 0 ? bounds.minY : bounds.maxY) - eye.y);
            float z = (float) (((corner & 4) == 0 ? bounds.minZ : bounds.maxZ) - eye.z);
            clip.transform(point.set(x, y, z, 1));
            float w = point.w;
            if (w <= CLIP_EPSILON || point.z + w <= CLIP_EPSILON) {
                return new BeamScissor(0, 0, width, height);
            }

            double screenX = (0.5 + 0.5 * point.x / w) * width;
            double screenY = (0.5 + 0.5 * point.y / w) * height;
            minX = Math.min(minX, screenX);
            minY = Math.min(minY, screenY);
            maxX = Math.max(maxX, screenX);
            maxY = Math.max(maxY, screenY);
        }

        int left = (int) Math.clamp(Math.floor(minX) - 2, 0, width);
        int bottom = (int) Math.clamp(Math.floor(minY) - 2, 0, height);
        int right = (int) Math.clamp(Math.ceil(maxX) + 2, 0, width);
        int top = (int) Math.clamp(Math.ceil(maxY) + 2, 0, height);
        if (left >= right || bottom >= top) {
            return null;
        }

        return new BeamScissor(left, bottom, right, top);
    }

    boolean overlaps(BeamScissor other) {
        return left < other.right && right > other.left && bottom < other.top && top > other.bottom;
    }

    int width() {
        return right - left;
    }

    int height() {
        return top - bottom;
    }

    BeamScissor intersect(BeamScissor other) {
        return new BeamScissor(Math.max(left, other.left), Math.max(bottom, other.bottom), Math.min(right, other.right), Math.min(top, other.top));
    }

    BeamScissor union(BeamScissor other) {
        return new BeamScissor(Math.min(left, other.left), Math.min(bottom, other.bottom), Math.max(right, other.right), Math.max(top, other.top));
    }
}
