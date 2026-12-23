package net.ty.createcraftedbeginning.content.opticalpower.photothermalchamber;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import dev.engine_room.flywheel.lib.transform.Affine;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.client.render.CCBPartialModels;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class PhotothermalChamberRenderer extends SafeBlockEntityRenderer<PhotothermalChamberBlockEntity> {
    private static final float SURFACE_OFFSET = 0.0005f;

    public PhotothermalChamberRenderer(Context ignoredContext) {
    }

    static PartialModel getPortModel(PhotothermalChamberPort port, boolean illuminated) {
        if (port == PhotothermalChamberPort.DOWN) {
            if (illuminated) {
                return CCBPartialModels.PHOTOTHERMAL_CHAMBER_VERTICAL_GLOW_PORT;
            }

            return CCBPartialModels.PHOTOTHERMAL_CHAMBER_VERTICAL_PORT;
        }

        if (illuminated) {
            return CCBPartialModels.PHOTOTHERMAL_CHAMBER_HORIZONTAL_GLOW_PORT;
        }

        return CCBPartialModels.PHOTOTHERMAL_CHAMBER_HORIZONTAL_PORT;
    }

    static <T extends Affine<T>> void posePort(T model, PhotothermalChamberPort port, Direction facing, boolean illuminated) {
        Direction direction = port.getDirection();
        if (direction == Direction.DOWN) {
            float offset = illuminated ? 2 * SURFACE_OFFSET : SURFACE_OFFSET;
            model.translateY(-offset).rotateYCenteredDegrees(180 - facing.toYRot());
            return;
        }

        model.translate(direction.getStepX() * SURFACE_OFFSET, 0, direction.getStepZ() * SURFACE_OFFSET).rotateYCenteredDegrees(180 - direction.toYRot());
    }

    @Override
    protected void renderSafe(PhotothermalChamberBlockEntity chamber, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay) {
        if (VisualizationManager.supportsVisualization(chamber.getLevel())) {
            return;
        }

        BlockState state = chamber.getBlockState();
        Direction facing = state.getValue(PhotothermalChamberBlock.FACING);
        VertexConsumer consumer = buffers.getBuffer(RenderType.cutoutMipped());
        for (PhotothermalChamberPort port : PhotothermalChamberPort.getPorts()) {
            boolean illuminated = chamber.isPortIlluminated(port);
            SuperByteBuffer model = CachedBuffers.partial(getPortModel(port, illuminated), state);
            posePort(model, port, facing, illuminated);
            model.light(illuminated ? LightTexture.FULL_BRIGHT : light).overlay(overlay).renderInto(poseStack, consumer);
        }
    }
}
