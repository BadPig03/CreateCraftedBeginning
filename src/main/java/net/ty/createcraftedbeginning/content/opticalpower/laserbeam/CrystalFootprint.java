package net.ty.createcraftedbeginning.content.opticalpower.laserbeam;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.PortFootprint.Patch;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.VisibleBeamFaces.Surface;
import net.ty.createcraftedbeginning.foundation.block.CCBShapes;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.Unmodifiable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class CrystalFootprint {
    private static final VoxelShape BODY = Block.box(6, 9, 6, 10, 11, 10);
    private static final VoxelShape MIDDLE = Block.box(5, 11, 5, 11, 17, 11);
    private static final VoxelShape TIP = Block.box(6, 17, 6, 10, 18, 10);
    static final VoxelShape SHAPE = Shapes.or(CCBShapes.AMETHYST_SOUND_SUPPRESSOR_COLLISION_SHAPE, BODY, MIDDLE, TIP);
    private static final List<AABB> SOLIDS = List.of(CCBShapes.AMETHYST_SOUND_SUPPRESSOR_COLLISION_SHAPE.bounds(), BODY.bounds(), MIDDLE.bounds(), TIP.bounds());
    private static final int FIRST_RECEIVING_SOLID = 1;

    private CrystalFootprint() {
    }

    @Internal
    public static VoxelShape getLaserShape() {
        return SHAPE;
    }

    static @Unmodifiable List<Spot> measure(BlockPos owner, Vec3 start, SquareBeamSweep frame, BeamWidthProfile profile, double range) {
        Vec3 localStart = start.subtract(Vec3.atLowerCornerOf(owner));
        return VisibleBeamFaces.measure(localStart, frame, profile, range, SOLIDS, FIRST_RECEIVING_SOLID, null, Spot::new);
    }

    public record Spot(Surface surface, Patch patch, double fraction) {
    }
}
