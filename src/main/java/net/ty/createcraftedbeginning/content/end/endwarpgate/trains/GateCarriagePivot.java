package net.ty.createcraftedbeginning.content.end.endwarpgate.trains;

import com.simibubi.create.content.trains.entity.Carriage;
import com.simibubi.create.content.trains.entity.Carriage.DimensionalCarriageEntity;
import com.simibubi.create.content.trains.entity.CarriageContraptionEntity;
import com.simibubi.create.content.trains.graph.TrackNodeLocation;
import com.simibubi.create.content.trains.track.TrackBlock;
import com.simibubi.create.content.trains.track.TrackShape;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.registry.CCBBlocks;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class GateCarriagePivot {
    private GateCarriagePivot() {
    }

    public static @Nullable Boolean isEndGate(CarriageContraptionEntity entity) {
        Level level = entity.level();
        Carriage carriage = entity.getCarriage();
        DimensionalCarriageEntity dimensional = carriage == null ? null : carriage.getDimensionalIfPresent(level.dimension());
        if (dimensional == null) {
            return null;
        }

        return isEndGate(level, dimensional.pivot);
    }

    public static @Nullable Boolean isEndGate(Level level, @Nullable TrackNodeLocation pivot) {
        if (pivot == null || pivot.dimension != level.dimension()) {
            return null;
        }

        Vec3 point = pivot.getLocation();
        BlockPos pos = BlockPos.containing(point);
        Direction normal = point.x == pos.getX() ? Direction.WEST : Direction.NORTH;
        BlockPos adjacent = pos.relative(normal);
        if (!level.isLoaded(pos) || !level.isLoaded(adjacent)) {
            return null;
        }

        BlockState first = level.getBlockState(pos);
        BlockState second = level.getBlockState(adjacent);
        if (CCBBlocks.END_WARP_GATE.has(first)) {
            return second.getOptionalValue(TrackBlock.SHAPE).orElse(null) == TrackShape.asPortal(normal.getOpposite());
        }

        return CCBBlocks.END_WARP_GATE.has(second) && first.getOptionalValue(TrackBlock.SHAPE).orElse(null) == TrackShape.asPortal(normal);
    }
}
