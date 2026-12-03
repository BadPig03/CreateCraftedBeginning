package net.ty.createcraftedbeginning.content.opticalpower.laser.trace;

import it.unimi.dsi.fastutil.doubles.DoubleList;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.phys.shapes.ArrayVoxelShape;
import net.minecraft.world.phys.shapes.BitSetDiscreteVoxelShape;
import net.minecraft.world.phys.shapes.CubeVoxelShape;
import net.minecraft.world.phys.shapes.DiscreteVoxelShape;
import net.minecraft.world.phys.shapes.Shapes.DoubleLineConsumer;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.ty.createcraftedbeginning.mixin.common.accessor.BitSetDiscreteVoxelShapeAccessor;
import net.ty.createcraftedbeginning.mixin.common.accessor.VoxelShapeAccessor;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.lang.ref.WeakReference;
import java.util.BitSet;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class LaserVoxelBoxLayout {
    private final WeakReference<VoxelShape> source;
    private final BitSet occupied;
    private final int[] corners;
    private final int cells;

    private LaserVoxelBoxLayout(VoxelShape source, BitSet occupied, int[] corners, int cells) {
        this.source = new WeakReference<>(source);
        this.occupied = occupied;
        this.corners = corners;
        this.cells = cells;
    }

    @SuppressWarnings("DataFlowIssue")
    static @Nullable LaserVoxelBoxLayout capture(VoxelShape shape, int remainingCells) {
        Class<? extends VoxelShape> type = shape.getClass();
        if (type != ArrayVoxelShape.class && type != CubeVoxelShape.class) {
            return null;
        }

        DiscreteVoxelShape grid = ((VoxelShapeAccessor) shape).ccb$getShape();
        if (!(grid instanceof BitSetDiscreteVoxelShape)) {
            return null;
        }

        long plane = (long) grid.getXSize() * grid.getYSize();
        int depth = grid.getZSize();
        if (depth <= 0 || plane <= 0 || plane > remainingCells / depth) {
            return null;
        }

        BitSet occupied = ((BitSetDiscreteVoxelShapeAccessor) grid).ccb$getStorage();
        IntArrayList corners = new IntArrayList();
        grid.forAllBoxes((x1, y1, z1, x2, y2, z2) -> {
            corners.add(x1);
            corners.add(y1);
            corners.add(z1);
            corners.add(x2);
            corners.add(y2);
            corners.add(z2);
        }, true);
        return new LaserVoxelBoxLayout(shape, (BitSet) occupied.clone(), corners.toIntArray(), (int) plane * depth);
    }

    int cells() {
        return cells;
    }

    boolean replay(VoxelShape shape, DoubleLineConsumer consumer) {
        if (source.get() != shape) {
            return false;
        }

        DiscreteVoxelShape grid = ((VoxelShapeAccessor) shape).ccb$getShape();
        if (!occupied.equals(((BitSetDiscreteVoxelShapeAccessor) grid).ccb$getStorage())) {
            return false;
        }

        DoubleList x = shape.getCoords(Axis.X);
        DoubleList y = shape.getCoords(Axis.Y);
        DoubleList z = shape.getCoords(Axis.Z);
        for (int i = 0; i < corners.length; i += 6) {
            consumer.consume(x.getDouble(corners[i]), y.getDouble(corners[i + 1]), z.getDouble(corners[i + 2]), x.getDouble(corners[i + 3]), y.getDouble(corners[i + 4]), z.getDouble(corners[i + 5]));
        }
        return true;
    }
}
