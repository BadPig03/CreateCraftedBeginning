package net.ty.createcraftedbeginning.content.andesite.bellows;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.content.kinetics.base.ShaftRenderer;
import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.content.andesite.filtermesh.FilterMeshRenderer;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class BellowsRenderer extends ShaftRenderer<BellowsBlockEntity> {
    public BellowsRenderer(Context context) {
        super(context);
    }

    @Override
    protected void renderSafe(BellowsBlockEntity bellows, float partialTicks, PoseStack poseStack, MultiBufferSource buffer, int light, int overlay) {
        super.renderSafe(bellows, partialTicks, poseStack, buffer, light, overlay);
        float compression = BellowsPart.compression(bellows.getRenderedCycle(partialTicks));
        BlockState state = bellows.getBlockState();
        if (!VisualizationManager.supportsVisualization(bellows.getLevel())) {
            Direction facing = state.getValue(BellowsBlock.HORIZONTAL_FACING);
            VertexConsumer vertices = buffer.getBuffer(RenderType.cutoutMipped());
            for (BellowsPart part : BellowsPart.PARTS) {
                SuperByteBuffer model = CachedBuffers.partial(part.model, state);
                part.pose(model, facing, compression);
                model.light(light).overlay(overlay).renderInto(poseStack, vertices);
            }
        }

        ItemStack filter = bellows.getInstalledFilter();
        if (filter.isEmpty()) {
            return;
        }

        poseStack.pushPose();
        try {
            poseStack.translate(0, BellowsPart.filterHeight(compression), 0);
            FilterMeshRenderer.render(filter, state, poseStack, buffer, light, overlay);
        }
        finally {
            poseStack.popPose();
        }
    }
}
