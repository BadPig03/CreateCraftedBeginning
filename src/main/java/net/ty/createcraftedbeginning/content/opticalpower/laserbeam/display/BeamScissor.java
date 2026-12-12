package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector4f;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
record BeamScissor(int left, int bottom, int right, int top) {
    private static final float CLIP_EPSILON = 1.0E-5F;
    private static final int ALL_CORNERS = 0xFF;
    private static final int PIXEL_MARGIN = 2;

    static @Nullable BeamScissor project(AABB bounds, Vec3 eye, Matrix4f clip, int width, int height) {
        ScreenBounds screen = new ScreenBounds();
        Vector4f point = new Vector4f();
        int visible = 0;
        for (int corner = 0; corner < 8; corner++) {
            transformCorner(bounds, eye, clip, corner, point);
            if ((double) point.z + point.w < 0) {
                continue;
            }

            visible |= 1 << corner;
            screen.include(point.x, point.y, point.w);
        }
        if (visible == 0) {
            return null;
        }

        if (visible != ALL_CORNERS) {
            Vector4f neighbor = new Vector4f();
            for (int corner = 0; corner < 8; corner++) {
                if ((visible & 1 << corner) != 0) {
                    continue;
                }

                transformCorner(bounds, eye, clip, corner, point);
                double outside = (double) point.z + point.w;
                for (int axis = 1; axis <= 4; axis <<= 1) {
                    int adjacent = corner ^ axis;
                    if ((visible & 1 << adjacent) == 0) {
                        continue;
                    }

                    transformCorner(bounds, eye, clip, adjacent, neighbor);
                    double inside = (double) neighbor.z + neighbor.w;
                    double t = outside / (outside - inside);
                    screen.include(Mth.lerp(t, point.x, neighbor.x), Mth.lerp(t, point.y, neighbor.y), Mth.lerp(t, point.w, neighbor.w));
                }
            }
        }

        return screen.scissor(width, height);
    }

    private static void transformCorner(AABB bounds, Vec3 eye, Matrix4f clip, int corner, Vector4f point) {
        float x = (float) (((corner & 1) == 0 ? bounds.minX : bounds.maxX) - eye.x);
        float y = (float) (((corner & 2) == 0 ? bounds.minY : bounds.maxY) - eye.y);
        float z = (float) (((corner & 4) == 0 ? bounds.minZ : bounds.maxZ) - eye.z);
        clip.transform(point.set(x, y, z, 1));
    }

    boolean overlaps(BeamScissor other) {
        return left < other.right && right > other.left && bottom < other.top && top > other.bottom;
    }

    boolean contains(BeamScissor other) {
        return left <= other.left && right >= other.right && bottom <= other.bottom && top >= other.top;
    }

    void addOutside(@Nullable BeamScissor inner, List<BeamScissor> regions) {
        if (inner == null) {
            regions.add(this);
            return;
        }

        if (left < inner.left) {
            regions.add(new BeamScissor(left, bottom, inner.left, top));
        }
        if (right > inner.right) {
            regions.add(new BeamScissor(inner.right, bottom, right, top));
        }
        if (bottom < inner.bottom) {
            regions.add(new BeamScissor(inner.left, bottom, inner.right, inner.bottom));
        }
        if (top <= inner.top) {
            return;
        }

        regions.add(new BeamScissor(inner.left, inner.top, inner.right, top));
    }

    int width() {
        return right - left;
    }

    int height() {
        return top - bottom;
    }

    long area() {
        return (long) width() * height();
    }

    BeamScissor intersect(BeamScissor other) {
        return new BeamScissor(Math.max(left, other.left), Math.max(bottom, other.bottom), Math.min(right, other.right), Math.min(top, other.top));
    }

    BeamScissor union(BeamScissor other) {
        return new BeamScissor(Math.min(left, other.left), Math.min(bottom, other.bottom), Math.max(right, other.right), Math.max(top, other.top));
    }

    private static final class ScreenBounds {
        private double minX = Double.POSITIVE_INFINITY;
        private double minY = Double.POSITIVE_INFINITY;
        private double maxX = Double.NEGATIVE_INFINITY;
        private double maxY = Double.NEGATIVE_INFINITY;

        private void include(double x, double y, double w) {
            if (w <= CLIP_EPSILON) {
                minX = minY = 0;
                maxX = maxY = 1;
                return;
            }

            double screenX = 0.5 + 0.5 * x / w;
            double screenY = 0.5 + 0.5 * y / w;
            minX = Math.min(minX, screenX);
            minY = Math.min(minY, screenY);
            maxX = Math.max(maxX, screenX);
            maxY = Math.max(maxY, screenY);
        }

        private @Nullable BeamScissor scissor(int width, int height) {
            int left = (int) Math.clamp(Math.floor(minX * width) - PIXEL_MARGIN, 0, width);
            int bottom = (int) Math.clamp(Math.floor(minY * height) - PIXEL_MARGIN, 0, height);
            int right = (int) Math.clamp(Math.ceil(maxX * width) + PIXEL_MARGIN, 0, width);
            int top = (int) Math.clamp(Math.ceil(maxY * height) + PIXEL_MARGIN, 0, height);
            if (left >= right || bottom >= top) {
                return null;
            }

            return new BeamScissor(left, bottom, right, top);
        }
    }
}
