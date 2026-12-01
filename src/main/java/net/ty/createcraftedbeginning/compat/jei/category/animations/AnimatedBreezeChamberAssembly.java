package net.ty.createcraftedbeginning.compat.jei.category.animations;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.compat.jei.category.animations.AnimatedKinetics;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.level.block.state.BlockState;
import net.ty.createcraftedbeginning.client.render.CCBPartialModels;
import net.ty.createcraftedbeginning.registry.CCBBlocks;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class AnimatedBreezeChamberAssembly extends AnimatedKinetics {
    private static final int SCALE = 23;
    private final BlockState support;
    private final boolean illState;

    public AnimatedBreezeChamberAssembly(BlockState support, boolean illState) {
        this.support = support;
        this.illState = illState;
    }

    @SuppressWarnings("ConstantExpression")
    @Override
    public void draw(GuiGraphics graphics, int xOffset, int yOffset) {
        PoseStack poseStack = graphics.pose();
        poseStack.pushPose();
        try {
            poseStack.translate(xOffset, yOffset, 192);
            poseStack.mulPose(Axis.XP.rotationDegrees(-15.5F));
            poseStack.mulPose(Axis.YP.rotationDegrees(22.5F));
            blockElement(CCBBlocks.BREEZE_CHAMBER_BLOCK.getDefaultState()).scale(SCALE).render(graphics);
            if (illState) {
                blockElement(CCBPartialModels.BREEZE_ILL).rotateBlock(0, 180, 0).scale(SCALE).render(graphics);
            }
            else {
                blockElement(CCBPartialModels.BREEZE_GALE_ACTIVE).rotateBlock(0, 180, 0).scale(SCALE).render(graphics);
                blockElement(CCBPartialModels.BREEZE_CHAMBER_WIND).rotateBlock(0, getCurrentAngle() * 4, 0).scale(SCALE).render(graphics);
            }
            blockElement(support).atLocal(0, 1, 0).scale(SCALE).render(graphics);
        }
        finally {
            poseStack.popPose();
        }
    }
}
