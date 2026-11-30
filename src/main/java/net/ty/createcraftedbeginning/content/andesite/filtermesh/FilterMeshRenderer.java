package net.ty.createcraftedbeginning.content.andesite.filtermesh;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.client.render.CCBPartialModels;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class FilterMeshRenderer {
    private FilterMeshRenderer() {
    }

    public static void render(ItemStack filterStack, BlockState blockState, PoseStack poseStack, MultiBufferSource buffer, int light, int overlay) {
        VertexConsumer vertexConsumer = buffer.getBuffer(RenderType.cutoutMipped());
        CachedBuffers.partial(CCBPartialModels.FILTER_MESH_FRAME, blockState).light(light).overlay(overlay).renderInto(poseStack, vertexConsumer);

        int filterColor = FilterMeshItem.getColor(filterStack);
        CachedBuffers.partial(CCBPartialModels.FILTER_MESH_INNER, blockState).color(filterColor >> 16 & 0xFF, filterColor >> 8 & 0xFF, filterColor & 0xFF, 0xFF).light(light).overlay(overlay).renderInto(poseStack, vertexConsumer);
    }
}
