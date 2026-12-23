package net.ty.createcraftedbeginning.content.airtights.gasexchangechamber;

import dev.engine_room.flywheel.api.instance.Instance;
import dev.engine_room.flywheel.api.visualization.VisualizationContext;
import dev.engine_room.flywheel.lib.instance.FlatLit;
import dev.engine_room.flywheel.lib.instance.InstanceTypes;
import dev.engine_room.flywheel.lib.instance.TransformedInstance;
import dev.engine_room.flywheel.lib.model.Models;
import dev.engine_room.flywheel.lib.visual.AbstractBlockEntityVisual;
import dev.engine_room.flywheel.lib.visual.SimpleDynamicVisual;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.Vec3i;
import net.minecraft.world.phys.AABB;
import net.ty.createcraftedbeginning.client.render.CCBPartialModels;
import net.ty.createcraftedbeginning.content.andesite.filtermesh.FilterMeshInstances;
import org.joml.FrustumIntersection;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.function.Consumer;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class GasExchangeChamberVisual extends AbstractBlockEntityVisual<GasExchangeChamberBlockEntity> implements SimpleDynamicVisual {
    private final AABB renderBounds;
    private final TransformedInstance nozzle;
    private final TransformedInstance nozzleTop;
    private final TransformedInstance nozzleBottom;

    private final FilterMeshInstances filter;
    private float lastNozzleOffset = Float.NaN;
    private float lastPartOffset = Float.NaN;

    public GasExchangeChamberVisual(VisualizationContext context, GasExchangeChamberBlockEntity blockEntity, float partialTick) {
        super(context, blockEntity, partialTick);

        Vec3i origin = context.renderOrigin();
        renderBounds = blockEntity.getRenderBoundingBox().move(-origin.getX(), -origin.getY(), -origin.getZ());
        nozzle = instancerProvider().instancer(InstanceTypes.TRANSFORMED, Models.partial(CCBPartialModels.GAS_EXCHANGE_CHAMBER_NOZZLE)).createInstance();
        nozzleTop = instancerProvider().instancer(InstanceTypes.TRANSFORMED, Models.partial(CCBPartialModels.GAS_EXCHANGE_CHAMBER_NOZZLE_TOP)).createInstance();
        nozzleBottom = instancerProvider().instancer(InstanceTypes.TRANSFORMED, Models.partial(CCBPartialModels.GAS_EXCHANGE_CHAMBER_NOZZLE_BOTTOM)).createInstance();
        filter = new FilterMeshInstances(instancerProvider(), visualPos);
        animate(partialTick);
    }

    @Override
    public boolean isVisible(FrustumIntersection frustum) {
        return frustum.testAab((float) renderBounds.minX, (float) renderBounds.minY, (float) renderBounds.minZ, (float) renderBounds.maxX, (float) renderBounds.maxY, (float) renderBounds.maxZ);
    }

    @Override
    public void beginFrame(Context context) {
        if (!isVisible(context.frustum()) || doDistanceLimitThisFrame(context)) {
            return;
        }

        animate(context.partialTick());
    }

    @Override
    public void updateLight(float partialTick) {
        int light = computePackedLight();
        FlatLit.relight(light, nozzle, nozzleTop, nozzleBottom);
        filter.updateLight(light);
    }

    @Override
    protected void _delete() {
        nozzle.delete();
        nozzleTop.delete();
        nozzleBottom.delete();
        filter.delete();
    }

    @Override
    public void collectCrumblingInstances(Consumer<Instance> consumer) {
        consumer.accept(nozzle);
        consumer.accept(nozzleTop);
        consumer.accept(nozzleBottom);
        filter.collectCrumblingInstances(consumer);
    }

    private void animate(float partialTick) {
        float processingTicks = blockEntity.getRenderedProcessingTicks(partialTick);
        float nozzleOffset = GasExchangeChamberRenderer.getNozzleSqueeze(processingTicks);
        float partOffset = GasExchangeChamberRenderer.getNozzleSqueezePart(processingTicks);
        float attachedOffset = nozzleOffset + partOffset;
        filter.update(blockEntity.getInstalledFilter(), attachedOffset);
        if (lastNozzleOffset == nozzleOffset && lastPartOffset == partOffset) {
            return;
        }

        nozzle.setIdentityTransform().translate(visualPos).translateY(nozzleOffset).setChanged();
        nozzleTop.setIdentityTransform().translate(visualPos).translateY(attachedOffset).setChanged();
        nozzleBottom.setTransform(nozzleTop.pose).setChanged();
        lastNozzleOffset = nozzleOffset;
        lastPartOffset = partOffset;
    }
}
