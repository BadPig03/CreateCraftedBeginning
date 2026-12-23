package net.ty.createcraftedbeginning.content.airtights.airtighttank;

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
import net.minecraft.core.Direction.Axis;
import net.ty.createcraftedbeginning.client.render.CCBPartialModels;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class AirtightTankVisual extends AbstractBlockEntityVisual<AirtightTankBlockEntity> implements SimpleDynamicVisual {
    private final List<Gauge> gauges = new ArrayList<>();
    private int lastXSize;
    private int lastZSize;
    private int visibleFaces;
    private float lastAngle = Float.NaN;

    public AirtightTankVisual(VisualizationContext context, AirtightTankBlockEntity tank, float partialTick) {
        super(context, tank, partialTick);
        animate(partialTick);
    }

    @Override
    public void beginFrame(Context context) {
        animate(context.partialTick());
    }

    @Override
    public void updateLight(float partialTick) {
        for (Gauge gauge : gauges) {
            relight(gauge.dial, gauge.needle);
        }
    }

    @Override
    public void collectCrumblingInstances(Consumer<Instance> consumer) {
        for (Gauge gauge : gauges) {
            consumer.accept(gauge.dial);
            consumer.accept(gauge.needle);
        }
    }

    @Override
    protected void _delete() {
        clearGauges();
    }

    private void animate(float partialTick) {
        if (!blockEntity.isController() || !blockEntity.isLocalTankGaugeInstalled()) {
            if (visibleFaces != 0) {
                clearGauges();
            }
            return;
        }

        Axis axis = blockEntity.getMainConnectionAxis();
        int width = blockEntity.getWidth();
        int xSize = axis == Axis.X ? blockEntity.getHeight() : width;
        int zSize = axis == Axis.Z ? blockEntity.getHeight() : width;
        int faces = 0;
        for (Direction face : Iterate.horizontalDirections) {
            if (blockEntity.isTankGaugeOccluded(face)) {
                continue;
            }

            faces |= 1 << face.get2DDataValue();
        }

        if (faces != visibleFaces || xSize != lastXSize || zSize != lastZSize) {
            rebuildGauges(faces, xSize, zSize);
        }
        float angle = blockEntity.getTankGaugeNeedleAngle(partialTick);
        if (angle == lastAngle) {
            return;
        }

        for (Gauge gauge : gauges) {
            AirtightTankRenderer.rotateNeedle(gauge.needle.setTransform(gauge.dial.pose), angle);
            gauge.needle.setChanged();
        }
        lastAngle = angle;
    }

    private void rebuildGauges(int faces, int xSize, int zSize) {
        clearGauges();
        for (Direction face : Iterate.horizontalDirections) {
            if ((faces & 1 << face.get2DDataValue()) == 0) {
                continue;
            }

            TransformedInstance dial = instancerProvider().instancer(InstanceTypes.TRANSFORMED, Models.partial(CCBPartialModels.AIRTIGHT_TANK_GAUGE)).createInstance();
            TransformedInstance needle = instancerProvider().instancer(InstanceTypes.TRANSFORMED, Models.partial(CCBPartialModels.AIRTIGHT_TANK_GAUGE_NEEDLE)).createInstance();
            AirtightTankRenderer.poseGauge(dial.translate(visualPos), face, xSize, zSize);
            gauges.add(new Gauge(dial, needle));
            relight(dial, needle);
        }
        visibleFaces = faces;
        lastXSize = xSize;
        lastZSize = zSize;
        lastAngle = Float.NaN;
    }

    private void clearGauges() {
        for (Gauge gauge : gauges) {
            gauge.dial.delete();
            gauge.needle.delete();
        }
        gauges.clear();
        visibleFaces = 0;
    }

    private record Gauge(TransformedInstance dial, TransformedInstance needle) {
    }
}
