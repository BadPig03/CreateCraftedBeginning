package net.ty.createcraftedbeginning.content.airtights.airtightbasin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import com.simibubi.create.content.processing.basin.BasinRenderer;
import net.createmod.catnip.animation.AnimationTickHolder;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.ty.createcraftedbeginning.api.cannonhandlers.DefaultCannonHandler;
import net.ty.createcraftedbeginning.api.cannonhandlers.visual.AirtightCannonVisualHandler;
import net.ty.createcraftedbeginning.api.cannonhandlers.visual.AirtightCannonVisualHandlers;
import net.ty.createcraftedbeginning.api.gas.Gas;
import net.ty.createcraftedbeginning.content.airtights.airtightcannon.windcharge.CannonWindChargeRenderer;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class AirtightBasinRenderer extends BasinRenderer {
    private static final float CHARGE_HEIGHT = 0.8125f;
    private static final float VANILLA_ROTATION_SPEED = 16;
    private static final ResourceLocation VANILLA_TEXTURE = ResourceLocation.withDefaultNamespace("textures/entity/projectiles/wind_charge.png");

    private final CannonWindChargeRenderer chargeRenderer = new CannonWindChargeRenderer();
    private final ModelPart vanillaCharge;
    private final ModelPart core;
    private final ModelPart wind;

    public AirtightBasinRenderer(Context context) {
        super(context);
        vanillaCharge = context.bakeLayer(ModelLayers.WIND_CHARGE).getChild("bone");
        core = vanillaCharge.getChild("wind_charge");
        wind = vanillaCharge.getChild("wind");
    }

    @Override
    protected void renderSafe(BasinBlockEntity basin, float partialTicks, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay) {
        super.renderSafe(basin, partialTicks, poseStack, buffers, light, overlay);
        if (!(basin instanceof AirtightBasinBlockEntity airtightBasin)) {
            return;
        }

        Gas gas = airtightBasin.getDisplayedGas();
        if (gas.isEmpty()) {
            return;
        }

        AirtightCannonVisualHandler visual = AirtightCannonVisualHandlers.resolveForEquipment(gas);
        float animationTick = AnimationTickHolder.getRenderTime(basin.getLevel());
        poseStack.pushPose();
        try {
            poseStack.translate(0.5, CHARGE_HEIGHT, 0.5);
            if (visual != DefaultCannonHandler.INSTANCE) {
                chargeRenderer.render(visual, animationTick, poseStack, buffers, light);
                return;
            }

            float rotation = animationTick * VANILLA_ROTATION_SPEED * Mth.DEG_TO_RAD;
            core.yRot = -rotation;
            wind.yRot = rotation;
            VertexConsumer vertices = buffers.getBuffer(RenderType.breezeWind(VANILLA_TEXTURE, animationTick * 0.03F % 1, 0));
            vanillaCharge.render(poseStack, vertices, light, OverlayTexture.NO_OVERLAY);
        }
        finally {
            poseStack.popPose();
        }
    }
}
