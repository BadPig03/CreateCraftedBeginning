package net.ty.createcraftedbeginning.content.airtights.airtightmeters;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.blockEntity.renderer.SmartBlockEntityRenderer;
import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import dev.engine_room.flywheel.lib.transform.Affine;
import net.createmod.catnip.data.Iterate;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.client.render.CCBPartialModels;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class AirtightMeterRenderer<T extends AbstractAirtightMeterBlockEntity> extends SmartBlockEntityRenderer<T> {
    public AirtightMeterRenderer(Context context) {
        super(context);
    }

    static <T extends Affine<T>> void poseNeedle(T needle, Direction face, float angle) {
        float rotation = switch (face) {
            case NORTH -> 0;
            case EAST -> -90;
            case SOUTH -> 180;
            case WEST -> 90;
            default -> throw new IllegalArgumentException("Airtight meter needle face must be horizontal; got " + face + '.');
        };
        needle.translate(0.5f, 0.3125f, 0.5f).rotateYDegrees(rotation).rotateZDegrees(angle).translate(-0.5f, -0.3125f, -0.5f);
    }

    @Override
    protected void renderSafe(T blockEntity, float partialTicks, PoseStack poseStack, MultiBufferSource buffer, int light, int overlay) {
        if (VisualizationManager.supportsVisualization(blockEntity.getLevel())) {
            return;
        }

        BlockState state = blockEntity.getBlockState();
        float angle = blockEntity.getNeedleAngle(partialTicks);
        for (Direction direction : Iterate.horizontalDirections) {
            if (!AbstractAirtightMeterBlock.isDisplayFace(state, direction)) {
                continue;
            }

            SuperByteBuffer needle = CachedBuffers.partial(CCBPartialModels.AIRTIGHT_METER_NEEDLE, state);
            poseNeedle(needle, direction, angle);
            needle.light(light).overlay(overlay).renderInto(poseStack, buffer.getBuffer(RenderType.cutoutMipped()));
        }
    }
}
