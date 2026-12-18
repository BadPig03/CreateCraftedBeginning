package net.ty.createcraftedbeginning.compat.jei.category.animations;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.compat.jei.category.animations.AnimatedKinetics;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource.BufferSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.content.magmacubeburner.animation.MagmaCubeBurnerRenderer;
import net.ty.createcraftedbeginning.registry.CCBBlocks;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class AnimatedMagmaCubeBurner extends AnimatedKinetics {
    private static final int SCALE = 23;
    private final BlockState state;

    public AnimatedMagmaCubeBurner(HeatLevel heat) {
        state = CCBBlocks.MAGMA_CUBE_BURNER.getDefaultState().setValue(BlazeBurnerBlock.HEAT_LEVEL, heat);
    }

    @SuppressWarnings("ConstantExpression")
    @Override
    public void draw(GuiGraphics graphics, int xOffset, int yOffset) {
        Level level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }

        PoseStack pose = graphics.pose();
        pose.pushPose();
        try {
            pose.translate(xOffset, yOffset, 192);
            pose.mulPose(Axis.XP.rotationDegrees(-15.5F));
            pose.mulPose(Axis.YP.rotationDegrees(22.5F));
            pose.translate(0, SCALE, 0);
            pose.scale(SCALE, -SCALE, SCALE);

            DEFAULT_LIGHTING.applyLighting();
            BufferSource buffers = graphics.bufferSource();
            MagmaCubeBurnerRenderer.renderInGui(pose, buffers, level, state, false, false);
            buffers.endBatch();
        }
        finally {
            Lighting.setupFor3DItems();
            pose.popPose();
        }
    }
}
