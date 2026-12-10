package net.ty.createcraftedbeginning.content.opticalpower.amethystcapturecage;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.item.render.CustomRenderedItemModel;
import com.simibubi.create.foundation.item.render.CustomRenderedItemModelRenderer;
import com.simibubi.create.foundation.item.render.PartialItemModelRenderer;
import com.simibubi.create.foundation.item.render.SimpleCustomRenderer;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.client.render.CCBPartialModels;
import net.ty.createcraftedbeginning.content.opticalpower.amethystcapturecage.AmethystCaptureCageOccupantRenderer.OccupantPose;
import net.ty.createcraftedbeginning.registry.CCBItems;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@EventBusSubscriber(modid = CCBAPI.MOD_ID, value = Dist.CLIENT)
final class AmethystCaptureCageRenderer extends CustomRenderedItemModelRenderer {
    private final AmethystCaptureCageOccupantRenderer occupantRenderer = new AmethystCaptureCageOccupantRenderer();

    @SubscribeEvent
    private static void register(RegisterClientExtensionsEvent event) {
        Item cage = CCBItems.AMETHYST_CAPTURE_CAGE.asItem();
        event.registerItem(SimpleCustomRenderer.create(cage, new AmethystCaptureCageRenderer()), cage);
    }

    @Override
    protected void render(ItemStack cage, CustomRenderedItemModel model, PartialItemModelRenderer renderer, ItemDisplayContext context, PoseStack poses, MultiBufferSource buffer, int light, int overlay) {
        float phase = AmethystCaptureCageAnimation.phase();
        RenderType cutout = Sheets.cutoutBlockSheet();
        poses.pushPose();
        try {
            if (context == ItemDisplayContext.GROUND) {
                float scale = AmethystCaptureCageAnimation.frameScale(phase);
                poses.scale(scale, scale, scale);
            }
            renderer.render(model.getOriginalModel(), cutout, light);
        }
        finally {
            poses.popPose();
        }
        renderer.render(CCBPartialModels.AMETHYST_CAPTURE_CAGE_LINING.get(), cutout, light);

        OccupantPose pose = switch (context) {
            case GUI, GROUND, FIRST_PERSON_LEFT_HAND, FIRST_PERSON_RIGHT_HAND, THIRD_PERSON_LEFT_HAND, THIRD_PERSON_RIGHT_HAND -> OccupantPose.IDLE;
            default -> OccupantPose.STILL;
        };
        occupantRenderer.render(cage.getComponents(), null, pose, phase, renderer, poses, buffer, light, overlay);
    }
}
