package net.ty.createcraftedbeginning.content.airtights.airtighttank;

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
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.client.render.CCBPartialModels;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class AirtightTankRenderer<T extends AirtightTankBlockEntity> extends SmartBlockEntityRenderer<T> {
    public AirtightTankRenderer(Context context) {
        super(context);
    }

    static <T extends Affine<T>> void poseGauge(T model, Direction direction, int xSize, int zSize) {
        float x = switch (direction) {
            case EAST -> xSize - 0.9375f;
            case WEST -> -0.0625f;
            default -> xSize / 2.0f - 0.5f;
        };
        float z = switch (direction) {
            case SOUTH -> zSize - 0.9375f;
            case NORTH -> -0.0625f;
            default -> zSize / 2.0f - 0.5f;
        };
        float rotation = switch (direction) {
            case EAST -> 0;
            case WEST -> 180;
            case NORTH -> 90;
            case SOUTH -> -90;
            default -> throw new IllegalArgumentException("Airtight tank face must be horizontal; got " + direction + '.');
        };
        model.translate(x, 0, z).rotateYCenteredDegrees(rotation);
    }

    static <T extends Affine<T>> void rotateNeedle(T model, float angle) {
        model.translate(0, 0.375f, 0.5f).rotateXDegrees(angle).translate(0, -0.375f, -0.5f);
    }

    @Override
    protected void renderSafe(T tank, float partialTicks, PoseStack poseStack, MultiBufferSource buffer, int light, int overlay) {
        if (VisualizationManager.supportsVisualization(tank.getLevel()) || !tank.isController() || !tank.isLocalTankGaugeInstalled()) {
            return;
        }

        Axis mainAxis = tank.getMainConnectionAxis();
        int width = tank.getWidth();
        int xSize = mainAxis == Axis.X ? tank.getHeight() : width;
        int zSize = mainAxis == Axis.Z ? tank.getHeight() : width;
        float needleAngle = tank.getTankGaugeNeedleAngle(partialTicks);
        BlockState state = tank.getBlockState();
        for (Direction direction : Iterate.horizontalDirections) {
            if (tank.isTankGaugeOccluded(direction)) {
                continue;
            }

            SuperByteBuffer gauge = CachedBuffers.partial(CCBPartialModels.AIRTIGHT_TANK_GAUGE, state);
            poseGauge(gauge, direction, xSize, zSize);
            gauge.light(light).overlay(overlay).renderInto(poseStack, buffer.getBuffer(RenderType.cutout()));

            SuperByteBuffer needle = CachedBuffers.partial(CCBPartialModels.AIRTIGHT_TANK_GAUGE_NEEDLE, state);
            poseGauge(needle, direction, xSize, zSize);
            rotateNeedle(needle, needleAngle);
            needle.light(light).overlay(overlay).renderInto(poseStack, buffer.getBuffer(RenderType.cutoutMipped()));
        }
    }
}
