package net.ty.createcraftedbeginning.content.airtights.airtightextendarm;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import dev.engine_room.flywheel.lib.transform.PoseTransformStack;
import dev.engine_room.flywheel.lib.transform.TransformStack;
import net.createmod.catnip.animation.AnimationTickHolder;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MapItem;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.ClientHooks;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.ty.createcraftedbeginning.client.render.CCBPartialModels;
import net.ty.createcraftedbeginning.platform.client.FirstPersonItemRenderBridge;
import net.ty.createcraftedbeginning.platform.client.FirstPersonItemRenderBridge.HandItems;
import net.ty.createcraftedbeginning.registry.CCBItems;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@OnlyIn(Dist.CLIENT)
public class AirtightExtendArmRenderHandler {
    public static final AirtightExtendArmRenderHandler INSTANCE = new AirtightExtendArmRenderHandler();

    private static final float RETRACTION_FRACTION_PER_TICK = 0.35F;
    private static final float MIN_RETRACTION_STEP = 0.05F;

    private float handAnimation;
    private float lastHandAnimation;
    private int lastSwingTime = -1;
    private @Nullable LocalPlayer animationPlayer;
    private @Nullable ClientLevel animationLevel;
    private PartialModel pose = CCBPartialModels.AIRTIGHT_EXTEND_ARM_PUNCHING;

    private AirtightExtendArmRenderHandler() {
    }

    private static void renderPlayerArm(RenderHandEvent event, EntityRenderDispatcher renderDispatcher, LocalPlayer player, boolean isRightHand, float handSign) {
        PoseStack poseStack = event.getPoseStack();
        poseStack.pushPose();

        PoseTransformStack transformStack = TransformStack.of(poseStack);
        transformStack.rotateYDegrees(handSign * 75);
        poseStack.translate(handSign * -1, 3.6, 3.5);
        transformStack.rotateZDegrees(handSign * 120).rotateXDegrees(200).rotateYDegrees(handSign * -135);
        poseStack.translate(handSign * 5.6, 0, 0);
        transformStack.rotateYDegrees(handSign * 40);
        poseStack.translate(handSign * 0.05, -0.3, -0.3);

        if (renderDispatcher.getRenderer(player) instanceof PlayerRenderer playerRenderer) {
            if (isRightHand) {
                playerRenderer.renderRightHand(poseStack, event.getMultiBufferSource(), event.getPackedLight(), player);
            }
            else {
                playerRenderer.renderLeftHand(poseStack, event.getMultiBufferSource(), event.getPackedLight(), player);
            }
        }

        poseStack.popPose();
    }

    public void tick() {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        boolean holdingArm = player != null && AirtightArmPower.isHoldingArms(player);
        if (player != animationPlayer || minecraft.level != animationLevel || !holdingArm) {
            animationPlayer = player;
            animationLevel = minecraft.level;
            handAnimation = 0;
            lastHandAnimation = 0;
            lastSwingTime = -1;
            pose = CCBPartialModels.AIRTIGHT_EXTEND_ARM_PUNCHING;
            if (!holdingArm) {
                return;
            }
        }

        lastHandAnimation = handAnimation;
        float retractionStep = Math.max(handAnimation * RETRACTION_FRACTION_PER_TICK, MIN_RETRACTION_STEP);
        handAnimation = Mth.approach(handAnimation, 0, retractionStep);
        if (player.swinging && player.swingingArm == InteractionHand.MAIN_HAND) {
            if (lastSwingTime < 0 || player.swingTime < lastSwingTime) {
                handAnimation = 0.95F;
            }
            lastSwingTime = Math.max(0, player.swingTime);
        }
        else {
            lastSwingTime = -1;
        }
        updatePose();
    }

    public void registerListeners(IEventBus bus) {
        bus.addListener(EventPriority.LOWEST, this::onRenderPlayerHand);
    }

    float getAnimation(float partialTicks) {
        return Mth.lerp(partialTicks, lastHandAnimation, handAnimation);
    }

    PartialModel getPose() {
        return pose;
    }

    private void updatePose() {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        HandItems handItems = FirstPersonItemRenderBridge.getHandItems(minecraft);
        if (player == null || handItems == null) {
            return;
        }

        pose = CCBPartialModels.AIRTIGHT_EXTEND_ARM_PUNCHING;
        if (!handItems.offHandItem().is(CCBItems.AIRTIGHT_EXTEND_ARM)) {
            return;
        }

        ItemStack mainHandItem = handItems.mainHandItem();
        if (mainHandItem.is(CCBItems.AIRTIGHT_HANDHELD_DRILL)) {
            pose = CCBPartialModels.AIRTIGHT_EXTEND_ARM_HOLDING;
            return;
        }

        if (mainHandItem.isEmpty() || !(mainHandItem.getItem() instanceof BlockItem) || !minecraft.getItemRenderer().getModel(mainHandItem, null, null, 0).isGui3d()) {
            return;
        }

        pose = CCBPartialModels.AIRTIGHT_EXTEND_ARM_HOLDING;
    }

    private void onRenderPlayerHand(RenderHandEvent event) {
        if (event.isCanceled()) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        HandItems handItems = FirstPersonItemRenderBridge.getHandItems(minecraft);
        if (player == null || handItems == null) {
            return;
        }

        ItemStack offhandItem = handItems.offHandItem();
        ItemStack heldItem = event.getItemStack();
        boolean isArmInOffhand = offhandItem.is(CCBItems.AIRTIGHT_EXTEND_ARM);
        if (isArmInOffhand && handItems.mainHandItem().getItem() instanceof MapItem) {
            return;
        }

        if (!isArmInOffhand && !heldItem.is(CCBItems.AIRTIGHT_EXTEND_ARM)) {
            return;
        }

        if (event.getHand() != InteractionHand.MAIN_HAND) {
            event.setCanceled(true);
            return;
        }

        renderHand(event, minecraft, player, isArmInOffhand ? offhandItem : heldItem, isArmInOffhand ? heldItem : ItemStack.EMPTY);
        event.setCanceled(true);
    }

    private void renderHand(RenderHandEvent event, Minecraft minecraft, LocalPlayer player, ItemStack arm, ItemStack attachment) {
        boolean isRightHand = event.getHand() == InteractionHand.MAIN_HAND ^ player.getMainArm() == HumanoidArm.LEFT;
        float handSign = isRightHand ? 1 : -1;
        boolean isBlockItem = attachment.getItem() instanceof BlockItem;
        float equipProgress = isBlockItem ? 0 : event.getEquipProgress() / 4;

        float extensionProgress = getAnimation(AnimationTickHolder.getPartialTicks());
        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource bufferSource = event.getMultiBufferSource();
        int packedLight = event.getPackedLight();
        EntityRenderDispatcher renderDispatcher = minecraft.getEntityRenderDispatcher();

        poseStack.pushPose();
        poseStack.translate(handSign * 0.54, -0.4 - 0.6 * equipProgress, -0.42);
        if (!player.isInvisible()) {
            renderPlayerArm(event, renderDispatcher, player, isRightHand, handSign);
        }

        poseStack.pushPose();
        poseStack.translate(handSign * -0.1, 0, -0.3);

        ItemInHandRenderer firstPersonRenderer = renderDispatcher.getItemInHandRenderer();
        ItemDisplayContext displayContext = isRightHand ? ItemDisplayContext.FIRST_PERSON_RIGHT_HAND : ItemDisplayContext.FIRST_PERSON_LEFT_HAND;
        firstPersonRenderer.renderItem(player, arm, displayContext, !isRightHand, poseStack, bufferSource, packedLight);

        if (!attachment.isEmpty()) {
            ItemRenderer itemRenderer = minecraft.getItemRenderer();
            ClientHooks.handleCameraTransforms(poseStack, itemRenderer.getModel(arm, null, null, 0), displayContext, !isRightHand);
            if (attachment.is(CCBItems.AIRTIGHT_HANDHELD_DRILL)) {
                poseStack.translate(handSign * -0.125, 0, -1.375);
            }
            else {
                poseStack.translate(handSign * -0.05, 0.15, -1.2);
            }
            poseStack.translate(0, 0, -extensionProgress * 2.25);
            if (isBlockItem && itemRenderer.getModel(attachment, null, null, 0).isGui3d()) {
                TransformStack.of(poseStack).rotateYDegrees(handSign * 45);
                poseStack.translate(handSign * 0.15, -0.15, -0.05);
                poseStack.scale(1.25F, 1.25F, 1.25F);
            }

            firstPersonRenderer.renderItem(player, attachment, displayContext, !isRightHand, poseStack, bufferSource, packedLight);
        }

        poseStack.popPose();
        poseStack.popPose();
    }
}
