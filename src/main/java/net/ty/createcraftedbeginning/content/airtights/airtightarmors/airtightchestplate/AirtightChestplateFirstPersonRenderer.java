package net.ty.createcraftedbeginning.content.airtights.airtightarmors.airtightchestplate;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderArmEvent;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.config.CCBConfig;
import net.ty.createcraftedbeginning.registry.CCBItems;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@EventBusSubscriber(Dist.CLIENT)
public class AirtightChestplateFirstPersonRenderer {
    private static final ResourceLocation CHESTPLATE_ARM_LOCATION = CCBAPI.asResource("textures/models/armor/airtight_chestplate_arm.png");

    private AirtightChestplateFirstPersonRenderer() {
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onChestplateFirstPersonRender(RenderArmEvent event) {
        AbstractClientPlayer player = event.getPlayer();
        if (!CCBConfig.client().equipmentRendering.showChestplateFirstPersonArm.get() || !player.getItemBySlot(EquipmentSlot.CHEST).is(CCBItems.AIRTIGHT_CHESTPLATE)) {
            return;
        }

        Minecraft client = Minecraft.getInstance();
        if (!(client.getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRenderer renderer)) {
            return;
        }

        PlayerModel<AbstractClientPlayer> model = renderer.getModel();
        ModelPart sleeve = event.getArm() == HumanoidArm.LEFT ? model.leftSleeve : model.rightSleeve;
        model.attackTime = 0;
        model.crouching = false;
        model.swimAmount = 0;
        model.setupAnim(player, 0, 0, 0, 0, 0);
        sleeve.xRot = 0;
        boolean wasVisible = sleeve.visible;
        try {
            sleeve.visible = true;
            sleeve.render(event.getPoseStack(), event.getMultiBufferSource().getBuffer(RenderType.entitySolid(CHESTPLATE_ARM_LOCATION)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        }
        finally {
            sleeve.visible = wasVisible;
        }
        event.setCanceled(true);
    }
}
