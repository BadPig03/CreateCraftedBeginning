package net.ty.createcraftedbeginning.content.airtights.gasinjectionchamber;

import dev.engine_room.flywheel.api.instance.Instance;
import dev.engine_room.flywheel.api.visualization.VisualizationContext;
import dev.engine_room.flywheel.lib.instance.InstanceTypes;
import dev.engine_room.flywheel.lib.instance.TransformedInstance;
import dev.engine_room.flywheel.lib.model.Models;
import dev.engine_room.flywheel.lib.visual.AbstractBlockEntityVisual;
import dev.engine_room.flywheel.lib.visual.SimpleDynamicVisual;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.Vec3i;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.ty.createcraftedbeginning.client.render.CCBPartialModels;
import net.ty.createcraftedbeginning.content.andesite.filtermesh.FilterMeshItem;
import org.jetbrains.annotations.Nullable;
import org.joml.FrustumIntersection;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.function.Consumer;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class GasInjectionChamberVisual extends AbstractBlockEntityVisual<GasInjectionChamberBlockEntity> implements SimpleDynamicVisual {
    private final AABB renderBounds;
    private final TransformedInstance nozzle;
    private final TransformedInstance nozzleTop;
    private final TransformedInstance nozzleBottom;

    @Nullable
    private TransformedInstance filter;
    @Nullable
    private TransformedInstance filterInner;

    private float lastNozzleOffset = Float.NaN;
    private float lastPartOffset = Float.NaN;
    private int lastFilterColor;

    public GasInjectionChamberVisual(VisualizationContext context, GasInjectionChamberBlockEntity blockEntity, float partialTick) {
        super(context, blockEntity, partialTick);

        Vec3i origin = context.renderOrigin();
        renderBounds = blockEntity.getRenderBoundingBox().move(-origin.getX(), -origin.getY(), -origin.getZ());
        nozzle = instancerProvider().instancer(InstanceTypes.TRANSFORMED, Models.partial(CCBPartialModels.GAS_INJECTION_CHAMBER_NOZZLE)).createInstance();
        nozzleTop = instancerProvider().instancer(InstanceTypes.TRANSFORMED, Models.partial(CCBPartialModels.GAS_INJECTION_CHAMBER_NOZZLE_TOP)).createInstance();
        nozzleBottom = instancerProvider().instancer(InstanceTypes.TRANSFORMED, Models.partial(CCBPartialModels.GAS_INJECTION_CHAMBER_NOZZLE_BOTTOM)).createInstance();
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
        relight(nozzle, nozzleTop, nozzleBottom, filter, filterInner);
    }

    @Override
    protected void _delete() {
        nozzle.delete();
        nozzleTop.delete();
        nozzleBottom.delete();
        if (filter == null || filterInner == null) {
            return;
        }

        filter.delete();
        filterInner.delete();
    }

    @Override
    public void collectCrumblingInstances(Consumer<Instance> consumer) {
        consumer.accept(nozzle);
        consumer.accept(nozzleTop);
        consumer.accept(nozzleBottom);
        if (filter == null || filterInner == null) {
            return;
        }

        consumer.accept(filter);
        consumer.accept(filterInner);
    }

    private void animate(float partialTick) {
        ItemStack installedFilter = blockEntity.getInstalledFilter();
        boolean filterInstancesChanged = updateFilterInstances(installedFilter);

        float processingTicks = blockEntity.getRenderedProcessingTicks(partialTick);
        float nozzleOffset = GasInjectionChamberRenderer.getNozzleSqueeze(processingTicks);
        float nozzlePartOffset = GasInjectionChamberRenderer.getNozzleSqueezePart(processingTicks);
        if (filterInstancesChanged || Float.compare(nozzleOffset, lastNozzleOffset) != 0 || Float.compare(nozzlePartOffset, lastPartOffset) != 0) {
            updateTransforms(nozzleOffset, nozzlePartOffset);
            lastNozzleOffset = nozzleOffset;
            lastPartOffset = nozzlePartOffset;
        }

        if (filterInner == null) {
            return;
        }

        int filterColor = FilterMeshItem.getColor(installedFilter);
        if (!filterInstancesChanged && filterColor == lastFilterColor) {
            return;
        }

        filterInner.color(filterColor >> 16 & 0xFF, filterColor >> 8 & 0xFF, filterColor & 0xFF, 0xFF);
        filterInner.setChanged();
        lastFilterColor = filterColor;
    }

    private boolean updateFilterInstances(ItemStack installedFilter) {
        if (installedFilter.isEmpty()) {
            if (filter == null || filterInner == null) {
                return false;
            }

            filter.delete();
            filterInner.delete();
            filter = null;
            filterInner = null;
            return true;
        }

        if (filter != null && filterInner != null) {
            return false;
        }

        filter = instancerProvider().instancer(InstanceTypes.TRANSFORMED, Models.partial(CCBPartialModels.FILTER_MESH_FRAME)).createInstance();
        filterInner = instancerProvider().instancer(InstanceTypes.TRANSFORMED, Models.partial(CCBPartialModels.FILTER_MESH_INNER)).createInstance();
        relight(filter, filterInner);
        return true;
    }

    private void updateTransforms(float nozzleOffset, float partOffset) {
        nozzle.setIdentityTransform().translate(getVisualPosition()).translateY(nozzleOffset).setChanged();

        float attachedOffset = nozzleOffset + partOffset;
        nozzleTop.setIdentityTransform().translate(getVisualPosition()).translateY(attachedOffset).setChanged();
        nozzleBottom.setIdentityTransform().translate(getVisualPosition()).translateY(attachedOffset).setChanged();
        if (filter == null || filterInner == null) {
            return;
        }

        filter.setIdentityTransform().translate(getVisualPosition()).translateY(attachedOffset).setChanged();
        filterInner.setIdentityTransform().translate(getVisualPosition()).translateY(attachedOffset).setChanged();
    }
}
