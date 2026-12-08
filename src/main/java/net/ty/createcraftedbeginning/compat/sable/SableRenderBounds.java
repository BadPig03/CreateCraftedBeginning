package net.ty.createcraftedbeginning.compat.sable;

import com.google.common.base.Throwables;
import dev.ryanhcode.sable.companion.SubLevelAccess;
import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class SableRenderBounds {
    private static final MethodHandle PLOT;
    private static final MethodHandle BOUNDS;

    static {
        try {
            Class<?> subLevel = Class.forName("dev.ryanhcode.sable.sublevel.SubLevel");
            Class<?> plot = Class.forName("dev.ryanhcode.sable.sublevel.plot.LevelPlot");
            PLOT = MethodHandles.publicLookup().findVirtual(subLevel, "getPlot", MethodType.methodType(plot)).asType(MethodType.methodType(Object.class, SubLevelAccess.class));
            BOUNDS = MethodHandles.publicLookup().findVirtual(plot, "getBoundingBox", MethodType.methodType(BoundingBox3ic.class)).asType(MethodType.methodType(BoundingBox3ic.class, Object.class));
        }
        catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("Failed to resolve Sable optical bounds access.", failure);
        }
    }

    private SableRenderBounds() {}

    static @Nullable AABB localBounds(SubLevelAccess owner) {
        try {
            Object plot = PLOT.invokeExact(owner);
            BoundingBox3ic bounds = (BoundingBox3ic) BOUNDS.invokeExact(plot);
            if (bounds == null) {
                return null;
            }

            return new AABB(bounds.minX(), bounds.minY(), bounds.minZ(), bounds.maxX() + 1.0, bounds.maxY() + 1.0, bounds.maxZ() + 1.0);
        }
        catch (Throwable failure) {
            Throwables.throwIfInstanceOf(failure, Error.class);
            throw new IllegalStateException("Failed to read Sable optical local bounds.", failure);
        }
    }
}
