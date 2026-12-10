package net.ty.createcraftedbeginning.content.airtights.steampiston;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.content.kinetics.steamEngine.SteamEngineBlock;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.math.AngleHelper;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class TankSteamEngineRenderer extends SafeBlockEntityRenderer<TankSteamEngineBlockEntity> {
    public TankSteamEngineRenderer(Context ignoredContext) {
    }

    private static SuperByteBuffer transformed(PartialModel model, BlockState blockState, Direction facing, boolean roll90) {
        return CachedBuffers.partial(model, blockState).center().rotateYDegrees(AngleHelper.horizontalAngle(facing)).rotateXDegrees(AngleHelper.verticalAngle(facing) + 90).rotateYDegrees(roll90 ? -90 : 0).uncenter();
    }

    @SuppressWarnings("ConstantExpression")
    @Override
    protected void renderSafe(TankSteamEngineBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer, int light, int overlay) {
        Level level = be.getLevel();
        if (level == null) {
            return;
        }

        BlockState blockState = be.getBlockState();
        Direction facing = SteamEngineBlock.getFacing(blockState);
        Axis facingAxis = facing.getAxis();
        BlockPos target = SteamEngineBlock.getShaftPos(blockState, be.getBlockPos());
        if (!level.isLoaded(target) || !(level.getBlockEntity(target) instanceof SteamDriveShaftBlockEntity shaft)) {
            return;
        }

        Axis axis = KineticBlockEntityRenderer.getRotationAxisOf(shaft);
        if (axis == facingAxis) {
            return;
        }

        float angle = TankSteamEngineMotion.getPistonAngle(shaft, axis, facing);
        boolean roll90 = facingAxis.isHorizontal() && axis == Axis.Y || facingAxis.isVertical() && axis == Axis.Z;
        float pistonOffset = 0.375F * Mth.sin(angle);
        float cosine = Mth.cos(angle);
        float piston = pistonOffset - Mth.sqrt(Mth.square(0.875F) - Mth.square(0.375F) * Mth.square(cosine));
        float distance = Mth.sqrt(Mth.square(piston - pistonOffset));
        float linkageAngle = (float) Math.acos(distance / 0.875F) * (cosine >= 0 ? 1.0F : -1.0F);
        VertexConsumer vb = buffer.getBuffer(RenderType.solid());
        transformed(AllPartialModels.ENGINE_PISTON, blockState, facing, roll90).translate(0, piston + 1.25F, 0).light(light).renderInto(ms, vb);
        transformed(AllPartialModels.ENGINE_LINKAGE, blockState, facing, roll90).center().translate(0, 1, 0).uncenter().translate(0, piston + 1.25F, 0).translate(0, 0.25F, 0.5F).rotateX(linkageAngle).translate(0, -0.25F, -0.5F).light(light).renderInto(ms, vb);
        transformed(AllPartialModels.ENGINE_CONNECTOR, blockState, facing, roll90).translate(0, 2, 0).center().rotateX(-(angle + Mth.HALF_PI)).uncenter().light(light).renderInto(ms, vb);
    }

    @Override
    public int getViewDistance() {
        return 128;
    }
}
