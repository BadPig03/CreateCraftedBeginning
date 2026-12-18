package net.ty.createcraftedbeginning.content.magmacubeburner.animation;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import com.simibubi.create.content.contraptions.render.ContraptionMatrices;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel;
import com.simibubi.create.foundation.blockEntity.renderer.SmartBlockEntityRenderer;
import com.simibubi.create.foundation.virtualWorld.VirtualRenderWorld;
import net.createmod.catnip.animation.AnimationTickHolder;
import net.createmod.catnip.animation.LerpedFloat;
import net.createmod.catnip.math.AngleHelper;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.client.render.CCBPartialModels;
import net.ty.createcraftedbeginning.client.render.LitModelBuffer;
import net.ty.createcraftedbeginning.content.magmacubeburner.MagmaCubeBurnerBlockEntity;
import net.ty.createcraftedbeginning.content.magmacubeburner.MagmaCubeBurnerSerialization;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class MagmaCubeBurnerRenderer extends SmartBlockEntityRenderer<MagmaCubeBurnerBlockEntity> {
    public MagmaCubeBurnerRenderer(Context context) {
        super(context);
    }

    public static void renderKeeper(PoseStack pose, MultiBufferSource buffers, Level level, MagmaCubeBurnerBlockEntity burner) {
        renderInGui(pose, buffers, level, burner.getBlockState(), burner.hasGoggles(), true);
    }

    public static void renderInGui(PoseStack pose, MultiBufferSource buffers, Level level, BlockState state, boolean goggles, boolean keeper) {
        CachedBuffers.partial(CCBPartialModels.MAGMA_CAGE, state).light(LightTexture.FULL_BRIGHT).renderInto(pose, buffers.getBuffer(RenderType.cutoutMipped()));
        render(pose, null, buffers, level, state, Mth.PI, goggles, keeper, false, 0, LightTexture.FULL_BRIGHT, null);
    }

    static void renderInContraption(MovementContext context, ContraptionMatrices matrices, MultiBufferSource buffers, LerpedFloat headAngle, boolean driver, VirtualRenderWorld world) {
        Level level = context.world;
        boolean goggles = MagmaCubeBurnerSerialization.readContraptionGoggles(context.blockEntityData);
        float angle = AngleHelper.rad(headAngle.getValue(AnimationTickHolder.getPartialTicks(level)));
        render(matrices.getViewProjection(), matrices.getModel(), buffers, level, context.state, angle, goggles, false, driver, context.localPos.hashCode(), LevelRenderer.getLightColor(world, context.localPos), matrices.getWorld());
    }

    @SuppressWarnings("ConstantExpression")
    private static void render(PoseStack pose, @Nullable PoseStack transform, MultiBufferSource buffers, Level level, BlockState state, float angle, boolean goggles, boolean keeper, boolean driver, int seed, int light, @Nullable Matrix4f world) {
        float time = MagmaCubeBurnerPose.getAnimationTime(level, seed);
        HeatLevel heat = state.getValue(BlazeBurnerBlock.HEAT_LEVEL);
        boolean blazing = heat == HeatLevel.SEETHING;
        MagmaCubeBurnerPose.animate(heat, time, goggles, keeper, driver, (index, model, y, width, height) -> {
            SuperByteBuffer part = CachedBuffers.partial(model, state);
            if (blazing && index < MagmaCubeBurnerPose.BODY_PARTS) {
                part.shiftUV(CCBPartialModels.MAGMA_BLAZING);
            }
            if (transform != null) {
                part.transform(transform);
            }
            part.translate(0.5F, y, 0.5F).rotateY(angle).scale(width, height, width);
            if (index != MagmaCubeBurnerPose.HAT) {
                part.translate(-0.5F, 0, -0.5F);
            }
            LitModelBuffer.render(part, pose, buffers, RenderType.cutoutMipped(), level, light, world);
        });
    }

    @Override
    protected void renderSafe(MagmaCubeBurnerBlockEntity burner, float partialTicks, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Level level = burner.getLevel();
        if (level == null) {
            return;
        }

        BlockState state = burner.getBlockState();
        render(pose, null, buffers, level, state, burner.getHeadAngle(partialTicks), burner.hasGoggles(), burner.isStockKeeper(), false, burner.getBlockPos().hashCode(), light, null);
    }
}
