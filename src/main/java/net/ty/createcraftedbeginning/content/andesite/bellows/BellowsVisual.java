package net.ty.createcraftedbeginning.content.andesite.bellows;

import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.SingleAxisRotatingVisual;
import dev.engine_room.flywheel.api.instance.Instance;
import dev.engine_room.flywheel.api.visual.DynamicVisual;
import dev.engine_room.flywheel.api.visualization.VisualizationContext;
import dev.engine_room.flywheel.lib.instance.FlatLit;
import dev.engine_room.flywheel.lib.instance.InstanceTypes;
import dev.engine_room.flywheel.lib.instance.TransformedInstance;
import dev.engine_room.flywheel.lib.model.Models;
import dev.engine_room.flywheel.lib.visual.SimpleDynamicVisual;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.Direction;
import net.ty.createcraftedbeginning.content.andesite.filtermesh.FilterMeshInstances;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.function.Consumer;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class BellowsVisual extends SingleAxisRotatingVisual<BellowsBlockEntity> implements SimpleDynamicVisual {
    private final TransformedInstance[] parts = new TransformedInstance[BellowsPart.PARTS.size()];
    private final FilterMeshInstances filter;
    private float lastCompression = Float.NaN;

    public BellowsVisual(VisualizationContext context, BellowsBlockEntity bellows, float partialTick) {
        super(context, bellows, partialTick, Models.partial(AllPartialModels.SHAFT));
        for (BellowsPart part : BellowsPart.PARTS) {
            parts[part.ordinal()] = instancerProvider().instancer(InstanceTypes.TRANSFORMED, Models.partial(part.model)).createInstance();
        }
        filter = new FilterMeshInstances(instancerProvider(), visualPos);
        animate(partialTick);
    }

    @Override
    public void beginFrame(DynamicVisual.Context context) {
        animate(context.partialTick());
    }

    @Override
    public void updateLight(float partialTick) {
        super.updateLight(partialTick);
        int light = computePackedLight();
        FlatLit.relight(light, parts);
        filter.updateLight(light);
    }

    @Override
    public void collectCrumblingInstances(Consumer<Instance> consumer) {
        super.collectCrumblingInstances(consumer);
        for (TransformedInstance part : parts) {
            consumer.accept(part);
        }
        filter.collectCrumblingInstances(consumer);
    }

    @Override
    protected void _delete() {
        super._delete();
        filter.delete();
        for (TransformedInstance part : parts) {
            part.delete();
        }
    }

    private void animate(float partialTick) {
        float compression = BellowsPart.compression(blockEntity.getRenderedCycle(partialTick));
        filter.update(blockEntity.getInstalledFilter(), BellowsPart.filterHeight(compression));
        if (compression == lastCompression) {
            return;
        }

        Direction facing = blockState.getValue(BellowsBlock.HORIZONTAL_FACING);
        for (BellowsPart part : BellowsPart.PARTS) {
            TransformedInstance instance = parts[part.ordinal()];
            part.pose(instance.setIdentityTransform().translate(getVisualPosition()), facing, compression);
            instance.setChanged();
        }
        lastCompression = compression;
    }
}
