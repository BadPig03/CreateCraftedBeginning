package net.ty.createcraftedbeginning.content.airtights.airtightcannon.windcharge;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.ty.createcraftedbeginning.api.cannonhandlers.visual.AirtightCannonVisualHandler;
import net.ty.createcraftedbeginning.api.cannonhandlers.visual.CannonModelType;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.EnumMap;
import java.util.Map;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@OnlyIn(Dist.CLIENT)
public final class CannonWindChargeRenderer {
    private final Map<CannonModelType, AirtightCannonWindChargeModel> models = new EnumMap<>(CannonModelType.class);

    public void render(AirtightCannonVisualHandler visual, float animationTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
        AirtightCannonWindChargeModel model = models.computeIfAbsent(visual.getModelType(), type -> new AirtightCannonWindChargeModel(AirtightCannonWindChargeModel.createLayerDefinition(type).bakeRoot()));
        model.setupAnimation(visual.getAnimationType(), visual.getRotationSpeed(), animationTick);
        VertexConsumer vertices = buffers.getBuffer(RenderType.breezeWind(visual.getTextureLocation(), animationTick * 0.03F % 1, 0));
        model.renderToBuffer(poseStack, vertices, light, OverlayTexture.NO_OVERLAY);
    }
}
