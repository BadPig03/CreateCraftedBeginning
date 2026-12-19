package net.ty.createcraftedbeginning.content.opticalpower.amethystcapturecage;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.item.render.PartialItemModelRenderer;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.ty.createcraftedbeginning.content.opticalpower.amethystcapturecage.AmethystCaptureCageOccupantRenderer.OccupantPose;
import net.ty.createcraftedbeginning.registry.CCBDataComponents;
import net.ty.createcraftedbeginning.registry.CCBItems;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class AmethystCaptureCageBlockEntityRenderer implements BlockEntityRenderer<AmethystCaptureCageBlockEntity> {
    private final AmethystCaptureCageOccupantRenderer occupantRenderer = new AmethystCaptureCageOccupantRenderer();
    private final ItemStack cage = CCBItems.AMETHYST_CAPTURE_CAGE.asStack();

    public AmethystCaptureCageBlockEntityRenderer(Context ignoredContext) {
    }

    @Override
    public void render(AmethystCaptureCageBlockEntity blockEntity, float partialTick, PoseStack poses, MultiBufferSource buffer, int light, int overlay) {
        DataComponentMap components = blockEntity.components();
        AmethystCaptureDeathPreview death = null;
        if (!AmethystCaptureCageItem.isFilled(components)) {
            death = AmethystCaptureDeathPreview.get(blockEntity);
            if (death == null) {
                return;
            }

            components = death.contents();
        }

        poses.pushPose();
        try {
            poses.translate(0.5, 0.5, 0.5);
            Level level = blockEntity.getLevel();
            if (level != null && (components.has(CCBDataComponents.CAGED_ITEM) || components.has(CCBDataComponents.CAGED_OUTPUT))) {
                Direction direction = blockEntity.conveyor.outlet();
                float offset = blockEntity.conveyor.offset(level.getGameTime(), partialTick);
                poses.translate(direction.getStepX() * offset, 0, direction.getStepZ() * offset);
            }
            OccupantPose pose = OccupantPose.IDLE;
            if (death != null) {
                if (level == null) {
                    return;
                }

                pose = OccupantPose.STILL;
                overlay = OverlayTexture.pack(0, true);
                AmethystCaptureCageAnimation.applyDeathPose(poses, death.progress(level.getGameTime(), partialTick));
            }
            PartialItemModelRenderer renderer = PartialItemModelRenderer.of(cage, ItemDisplayContext.NONE, poses, buffer, overlay);
            occupantRenderer.render(components, blockEntity.getBlockPos(), pose, AmethystCaptureCageAnimation.phase(), renderer, poses, buffer, light, overlay);
        }
        finally {
            poses.popPose();
        }
    }
}
