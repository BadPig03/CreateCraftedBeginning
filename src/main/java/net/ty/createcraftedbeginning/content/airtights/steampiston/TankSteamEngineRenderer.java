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
import net.ty.createcraftedbeginning.client.render.CCBPartialModels;
import net.ty.createcraftedbeginning.content.airtights.steampiston.TankSteamEngineMotion.Linkage;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class TankSteamEngineRenderer extends SafeBlockEntityRenderer<TankSteamEngineBlockEntity> {
    private static final float CRANK_RADIUS = 0.375f;
    private static final float ROD_LENGTH = 0.875f;

    public TankSteamEngineRenderer(Context ignoredContext) {
    }

    private static SuperByteBuffer transformed(PartialModel model, BlockState blockState, Direction facing, boolean roll90) {
        SuperByteBuffer buffer = CachedBuffers.partial(model, blockState).center().rotateYDegrees(AngleHelper.horizontalAngle(facing)).rotateXDegrees(AngleHelper.verticalAngle(facing) + 90);
        if (roll90) {
            buffer.rotateYDegrees(-90);
        }

        return buffer.uncenter();
    }

    private static SuperByteBuffer crank(PartialModel model, BlockState state, Direction facing, boolean roll90, float angle) {
        return transformed(model, state, facing, roll90).translate(0, 2, 0).center().rotateX(-(angle + Mth.HALF_PI)).uncenter();
    }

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

        Linkage linkage = Linkage.resolve(level, target, axis, facing);
        float angle = TankSteamEngineMotion.getPistonAngle(shaft, axis, facing, linkage);
        boolean roll90 = facingAxis.isHorizontal() && axis == Axis.Y || facingAxis.isVertical() && axis == Axis.Z;
        float transverse = CRANK_RADIUS * Mth.cos(angle);
        float piston = 1.25f + CRANK_RADIUS * Mth.sin(angle) - Mth.sqrt(Mth.square(ROD_LENGTH) - Mth.square(transverse));
        float linkageAngle = (float) Math.asin(transverse / ROD_LENGTH);
        PartialModel rod = linkage == Linkage.SINGLE ? AllPartialModels.ENGINE_LINKAGE : CCBPartialModels.STEAM_ENGINE_SHARED_LINKAGE;
        VertexConsumer vb = buffer.getBuffer(RenderType.solid());
        transformed(AllPartialModels.ENGINE_PISTON, blockState, facing, roll90).translate(0, piston, 0).light(light).renderInto(ms, vb);
        transformed(rod, blockState, facing, roll90).translate(0, piston + 1.25f, 0.5f).rotateX(linkageAngle).translate(0, -0.25f, -0.5f).light(light).renderInto(ms, vb);
        if (linkage == Linkage.ROD_ONLY) {
            return;
        }

        crank(AllPartialModels.ENGINE_CONNECTOR, blockState, facing, roll90, angle).light(light).renderInto(ms, vb);
        if (linkage == Linkage.SINGLE) {
            return;
        }

        crank(CCBPartialModels.STEAM_ENGINE_CRANK_PIN, blockState, facing, roll90, angle).light(light).renderInto(ms, vb);
    }

    @Override
    public int getViewDistance() {
        return 128;
    }
}
