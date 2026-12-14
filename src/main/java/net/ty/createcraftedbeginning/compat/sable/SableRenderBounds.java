package net.ty.createcraftedbeginning.compat.sable;

import dev.ryanhcode.sable.companion.SubLevelAccess;
import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class SableRenderBounds {
    private SableRenderBounds() {
    }

    static @Nullable AABB localBounds(SubLevelAccess owner) {
        try {
            BoundingBox3ic bounds = ((SubLevel) owner).getPlot().getBoundingBox();
            if (bounds == null) {
                return null;
            }

            return new AABB(bounds.minX(), bounds.minY(), bounds.minZ(), bounds.maxX() + 1.0, bounds.maxY() + 1.0, bounds.maxZ() + 1.0);
        }
        catch (RuntimeException failure) {
            throw new IllegalStateException("Failed to read Sable optical local bounds.", failure);
        }
    }
}
