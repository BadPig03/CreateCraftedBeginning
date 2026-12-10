package net.ty.createcraftedbeginning.api.optics;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.ty.createcraftedbeginning.api.optics.LaserOptic.Mirror;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

/** A block-centered, two-sided mirror with a rim that rotates with the glass. */
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public non-sealed interface MirrorPlate extends Mirror {
    /**
     * Lists opaque rim boxes in plate-local coordinates, followed by the square glass slab centered on the origin.
     * Include the slab even without a rim: the default {@link #surface()} uses the last box's maximum X as the aperture half-width.
     */
    List<AABB> plateBoxes();

    Vec3 normal();

    Vec3 horizontal();

    /** Converts a displacement to orthonormal plate coordinates (local -Z is the reflecting normal). */
    Vec3 toLocal(Vec3 vector);

    /** The inverse of toLocal, with no translation. */
    Vec3 toWorld(Vec3 vector);

    @Override
    default OpticSurface surface() {
        return new OpticSurface(new Vec3(0.5, 0.5, 0.5), normal(), horizontal(), plateBoxes().getLast().maxX);
    }

    /** Additional block-fixed housing. The co-rotating rim is already described by the plate boxes. */
    @Override
    default VoxelShape frame() {
        return Shapes.empty();
    }
}
