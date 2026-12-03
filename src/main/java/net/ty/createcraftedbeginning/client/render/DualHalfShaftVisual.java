package net.ty.createcraftedbeginning.client.render;

import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityVisual;
import com.simibubi.create.content.kinetics.base.RotatingInstance;
import com.simibubi.create.foundation.render.AllInstanceTypes;
import dev.engine_room.flywheel.api.instance.Instance;
import dev.engine_room.flywheel.api.instance.Instancer;
import dev.engine_room.flywheel.api.visualization.VisualizationContext;
import dev.engine_room.flywheel.lib.model.Models;
import dev.engine_room.flywheel.lib.visual.SimpleTickableVisual;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.Direction.AxisDirection;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.function.Consumer;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class DualHalfShaftVisual extends KineticBlockEntityVisual<KineticBlockEntity> implements SimpleTickableVisual {
    private final RotatingInstance positiveShaft;
    private final RotatingInstance negativeShaft;

    public DualHalfShaftVisual(VisualizationContext context, KineticBlockEntity blockEntity, float partialTick) {
        super(context, blockEntity, partialTick);
        Instancer<RotatingInstance> instancer = instancerProvider().instancer(AllInstanceTypes.ROTATING, Models.partial(AllPartialModels.SHAFT_HALF));
        BlockPos visualPosition = getVisualPosition();
        positiveShaft = instancer.createInstance().setPosition(visualPosition);
        negativeShaft = instancer.createInstance().setPosition(visualPosition);
        update(partialTick);
    }

    @Override
    public void update(float partialTick) {
        Axis axis = rotationAxis(blockEntity.getBlockState());
        Direction facing = Direction.fromAxisAndDirection(axis, AxisDirection.POSITIVE);
        updateShaft(positiveShaft, facing);
        updateShaft(negativeShaft, facing.getOpposite());
    }

    @Override
    public void tick(Context context) {
        applyOverstressEffect(blockEntity, positiveShaft, negativeShaft);
    }

    @Override
    public void updateLight(float partialTick) {
        relight(positiveShaft, negativeShaft);
    }

    @Override
    public void collectCrumblingInstances(Consumer<Instance> consumer) {
        consumer.accept(positiveShaft);
        consumer.accept(negativeShaft);
    }

    @Override
    protected void _delete() {
        positiveShaft.delete();
        negativeShaft.delete();
    }

    private void updateShaft(RotatingInstance shaft, Direction facing) {
        shaft.rotation.identity();
        shaft.rotateToFace(Direction.SOUTH, facing).setup(blockEntity, facing.getAxis()).setChanged();
    }
}
