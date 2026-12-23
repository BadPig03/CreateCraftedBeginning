package net.ty.createcraftedbeginning.content.airtights.airtightmeters;

import dev.engine_room.flywheel.api.instance.Instance;
import dev.engine_room.flywheel.api.visualization.VisualizationContext;
import dev.engine_room.flywheel.lib.instance.InstanceTypes;
import dev.engine_room.flywheel.lib.instance.TransformedInstance;
import dev.engine_room.flywheel.lib.model.Models;
import dev.engine_room.flywheel.lib.visual.AbstractBlockEntityVisual;
import dev.engine_room.flywheel.lib.visual.SimpleDynamicVisual;
import net.createmod.catnip.data.Iterate;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.client.render.CCBPartialModels;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.EnumMap;
import java.util.function.Consumer;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class AirtightMeterVisual extends AbstractBlockEntityVisual<AbstractAirtightMeterBlockEntity> implements SimpleDynamicVisual {
    private final EnumMap<Direction, TransformedInstance> needles = new EnumMap<>(Direction.class);
    private float lastAngle = Float.NaN;
    private BlockState displayState;

    public AirtightMeterVisual(VisualizationContext context, AbstractAirtightMeterBlockEntity meter, float partialTick) {
        super(context, meter, partialTick);
        displayState = blockState;
        animate(partialTick);
    }

    @Override
    public void beginFrame(Context context) {
        animate(context.partialTick());
    }

    @Override
    public void updateLight(float partialTick) {
        int light = computePackedLight();
        for (TransformedInstance needle : needles.values()) {
            needle.light(light).setChanged();
        }
    }

    @Override
    public void collectCrumblingInstances(Consumer<Instance> consumer) {
        needles.values().forEach(consumer);
    }

    @Override
    protected void _delete() {
        needles.values().forEach(Instance::delete);
    }

    private void animate(float partialTick) {
        float angle = blockEntity.getNeedleAngle(partialTick);
        BlockState state = blockEntity.getBlockState();
        if (angle == lastAngle && state == displayState) {
            return;
        }

        for (Direction face : Iterate.horizontalDirections) {
            TransformedInstance needle = needles.get(face);
            if (!AbstractAirtightMeterBlock.isDisplayFace(state, face)) {
                if (needle != null) {
                    needles.remove(face);
                    needle.delete();
                }
                continue;
            }

            if (needle == null) {
                needle = instancerProvider().instancer(InstanceTypes.TRANSFORMED, Models.partial(CCBPartialModels.AIRTIGHT_METER_NEEDLE)).createInstance();
                needles.put(face, needle);
                relight(needle);
            }
            AirtightMeterRenderer.poseNeedle(needle.setIdentityTransform().translate(visualPos), face, angle);
            needle.setChanged();
        }
        displayState = state;
        lastAngle = angle;
    }
}
