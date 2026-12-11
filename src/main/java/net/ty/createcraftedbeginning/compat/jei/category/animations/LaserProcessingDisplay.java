package net.ty.createcraftedbeginning.compat.jei.category.animations;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.compat.jei.category.animations.AnimatedKinetics;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.GuiLaserBeam;
import net.ty.createcraftedbeginning.registry.CCBBlocks;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class LaserProcessingDisplay {
    private static final BlockPos CAGE = BlockPos.ZERO;
    private static final BlockPos EMITTER = CAGE.above(2);
    private static final GuiLaserBeam BEAM = new GuiLaserBeam(EMITTER, CAGE);

    private LaserProcessingDisplay() {
    }

    @SuppressWarnings("ConstantExpression")
    public static void draw(GuiGraphics graphics, int centerX, int beamCenterY, int blockSize) {
        PoseStack poses = graphics.pose();
        poses.pushPose();
        try {
            poses.translate(centerX, beamCenterY, 100);
            poses.scale(blockSize, blockSize, blockSize);
            poses.mulPose(Axis.XP.rotationDegrees(-15.5F));
            poses.mulPose(Axis.YP.rotationDegrees(22.5F));
            poses.translate(-0.5, 1.5, -0.5);
            drawBlock(graphics, CCBBlocks.AMETHYST_CAPTURE_CAGE_BLOCK.getDefaultState(), CAGE);
            drawBlock(graphics, CCBBlocks.LASER_EMITTER_BLOCK.getDefaultState().setValue(DirectionalBlock.FACING, Direction.DOWN), EMITTER);
            poses.scale(1, -1, 1);
            BEAM.draw(graphics);
        }
        finally {
            poses.popPose();
        }
    }

    private static void drawBlock(GuiGraphics graphics, BlockState state, BlockPos pos) {
        AnimatedKinetics.defaultBlockElement(state).at(pos.getX(), -pos.getY(), pos.getZ()).render(graphics);
    }
}
