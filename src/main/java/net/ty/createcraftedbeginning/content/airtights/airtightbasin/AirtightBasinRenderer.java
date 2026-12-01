package net.ty.createcraftedbeginning.content.airtights.airtightbasin;

import com.mojang.blaze3d.vertex.PoseStack.Pose;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import com.simibubi.create.content.processing.basin.BasinRenderer;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context;
import net.minecraft.resources.ResourceLocation;
import net.ty.createcraftedbeginning.api.CCBAPI;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class AirtightBasinRenderer extends BasinRenderer {
    private static final ResourceLocation FILM = CCBAPI.asResource("textures/block/airtight_basin/aerogel.png");
    private static final float INNER_MIN = 2 / 16.0F;
    private static final float INNER_MAX = 14 / 16.0F;
    private static final float FILM_HEIGHT = 15 / 16.0F;

    public AirtightBasinRenderer(Context context) {
        super(context);
    }

    @Override
    protected void renderSafe(BasinBlockEntity basin, float partialTicks, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay) {
        super.renderSafe(basin, partialTicks, poseStack, buffers, light, overlay);
        if (!(basin instanceof AirtightBasinBlockEntity airtightBasin) || !airtightBasin.hasGas()) {
            return;
        }

        Pose pose = poseStack.last();
        VertexConsumer film = buffers.getBuffer(RenderType.entityTranslucent(FILM));
        film.addVertex(pose, INNER_MIN, FILM_HEIGHT, INNER_MIN).setColor(-1).setUv(0, 0).setOverlay(overlay).setLight(light).setNormal(pose, 0, 1, 0);
        film.addVertex(pose, INNER_MIN, FILM_HEIGHT, INNER_MAX).setColor(-1).setUv(0, 1).setOverlay(overlay).setLight(light).setNormal(pose, 0, 1, 0);
        film.addVertex(pose, INNER_MAX, FILM_HEIGHT, INNER_MAX).setColor(-1).setUv(1, 1).setOverlay(overlay).setLight(light).setNormal(pose, 0, 1, 0);
        film.addVertex(pose, INNER_MAX, FILM_HEIGHT, INNER_MIN).setColor(-1).setUv(1, 0).setOverlay(overlay).setLight(light).setNormal(pose, 0, 1, 0);
    }
}
