package net.ty.createcraftedbeginning.content.opticalpower.amethystcapturecage;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.content.kinetics.belt.BeltHelper;
import com.simibubi.create.content.logistics.box.PackageItem;
import net.createmod.catnip.animation.AnimationTickHolder;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.ty.createcraftedbeginning.content.airtights.balloon.BalloonItem;
import net.ty.createcraftedbeginning.content.airtights.balloon.BalloonRenderHelper;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Random;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class AmethystCaptureStackRenderer {
    private static final double SPIN_RADIANS_PER_TICK = 0.05;
    private static final float UPRIGHT_LAYER_SPACING = 1 / 16.0F;
    private final Random itemOffsets = new Random();

    void render(ItemEntity drop, @Nullable BlockPos cagePos, PoseStack poses, MultiBufferSource buffer, int light, int overlay) {
        Minecraft minecraft = Minecraft.getInstance();
        ItemRenderer renderer = minecraft.getItemRenderer();
        ItemStack stack = drop.getItem();
        BakedModel model = renderer.getModel(stack, null, null, 0);
        boolean block = model.isGui3d();
        boolean upright = !block || BeltHelper.isItemUpright(stack);
        boolean parcel = block && PackageItem.isPackage(stack);
        float scale = parcel ? 1.5F : 0.5F;
        Level level = drop.level();
        float balloonScale = 1;
        if (BalloonItem.isBalloon(stack)) {
            BlockPos pos = cagePos == null ? minecraft.gameRenderer.getMainCamera().getBlockPosition() : cagePos;
            balloonScale = BalloonRenderHelper.getLinearScale(stack, level, pos);
        }

        double ticks = level.getGameTime() + (double) AnimationTickHolder.getPartialTicks(level);
        poses.mulPose(Axis.YP.rotation((float) (ticks * SPIN_RADIANS_PER_TICK % Math.TAU)));
        int lastLayer = Mth.log2(stack.getCount()) / 2;
        itemOffsets.setSeed(0);
        for (int layer = 0; layer <= lastLayer; layer++) {
            poses.pushPose();
            try {
                if (upright) {
                    poses.translate(0, 0, (lastLayer * 0.5F - layer) * UPRIGHT_LAYER_SPACING);
                }
                else {
                    poses.translate(0, layer / 64.0F, 0);
                }
                if (block) {
                    poses.translate(itemOffsets.nextFloat() * layer / 16.0F, 0, itemOffsets.nextFloat() * layer / 16.0F);
                }
                if (parcel) {
                    poses.translate(0, 0.25F, 0);
                }
                poses.scale(scale, scale, scale);
                BalloonRenderHelper.applyBottomAnchoredFixedItemScale(poses, balloonScale);
                renderer.render(stack, ItemDisplayContext.FIXED, false, poses, buffer, light, overlay, model);
            }
            finally {
                poses.popPose();
            }
        }
    }
}
