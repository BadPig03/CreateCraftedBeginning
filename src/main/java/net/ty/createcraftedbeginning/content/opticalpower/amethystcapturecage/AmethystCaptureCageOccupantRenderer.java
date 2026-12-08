package net.ty.createcraftedbeginning.content.opticalpower.amethystcapturecage;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.foundation.item.render.PartialItemModelRenderer;
import it.unimi.dsi.fastutil.objects.Reference2ObjectLinkedOpenHashMap;
import net.createmod.catnip.animation.AnimationTickHolder;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent.Unload;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.client.render.CCBPartialModels;
import net.ty.createcraftedbeginning.registry.CCBDataComponents;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@EventBusSubscriber(modid = CCBAPI.MOD_ID, value = Dist.CLIENT)
final class AmethystCaptureCageOccupantRenderer {
    private static final int MAX_PREVIEWS = 128;
    private static final double ITEM_SPIN_RADIANS_PER_TICK = 0.05;
    private static final CompoundTag SHULKER_TYPE = Util.make(new CompoundTag(), tag -> tag.putString(Entity.ID_TAG, EntityType.getKey(EntityType.SHULKER).toString()));
    private static final Reference2ObjectLinkedOpenHashMap<CustomData, Entity> PREVIEWS = new Reference2ObjectLinkedOpenHashMap<>();
    private static @Nullable ClientLevel previewLevel;
    private boolean renderingPreview;

    @SubscribeEvent
    private static void levelUnloaded(Unload event) {
        if (!(event.getLevel() instanceof ClientLevel level) || previewLevel != level) {
            return;
        }

        PREVIEWS.clear();
        previewLevel = null;
    }

    private static @Nullable Entity preview(CustomData data) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return null;
        }

        if (previewLevel != level) {
            PREVIEWS.clear();
            previewLevel = level;
        }

        Entity entity = PREVIEWS.getAndMoveToFirst(data);
        if (entity != null) {
            return entity;
        }

        entity = EntityType.create(data.copyTag(), level).orElse(null);
        if (entity == null) {
            return null;
        }

        if (entity instanceof Mob mob) {
            mob.setCustomNameVisible(false);
            mob.yBodyRot = mob.yBodyRotO = 0;
            mob.yHeadRot = mob.yHeadRotO = 0;
            mob.setXRot(0);
            mob.xRotO = 0;
        }
        if (PREVIEWS.size() == MAX_PREVIEWS) {
            PREVIEWS.removeLast();
        }
        PREVIEWS.putAndMoveToFirst(data, entity);
        return entity;
    }

    void render(DataComponentMap components, boolean animate, float phase, PartialItemModelRenderer renderer, PoseStack poses, MultiBufferSource buffer, int light, int overlay) {
        if (renderingPreview) {
            return;
        }

        CustomData item = components.get(CCBDataComponents.CAGED_ITEM);
        CustomData data = components.get(CCBDataComponents.CAGED_MOB);
        if (item == null && data == null) {
            return;
        }

        renderingPreview = true;
        poses.pushPose();
        try {
            if (item != null) {
                if (preview(item) instanceof ItemEntity drop) {
                    Level level = drop.level();
                    double ticks = level.getGameTime() + (double) AnimationTickHolder.getPartialTicks(level);
                    poses.mulPose(Axis.YP.rotation((float) (ticks * ITEM_SPIN_RADIANS_PER_TICK % Math.TAU)));
                    poses.scale(0.6F, 0.6F, 0.6F);
                    Minecraft.getInstance().getItemRenderer().renderStatic(drop.getItem(), ItemDisplayContext.NONE, light, overlay, poses, buffer, level, 0);
                }
                return;
            }

            if (animate) {
                AmethystCaptureCageAnimation.applyOccupantPose(poses, phase);
            }
            if (data.matchedBy(SHULKER_TYPE)) {
                renderer.render(CCBPartialModels.AMETHYST_CAPTURE_CAGE_SHULKER.get(), Sheets.cutoutBlockSheet(), light);
                renderer.renderSolidGlowing(CCBPartialModels.AMETHYST_CAPTURE_CAGE_SHULKER_OUTLINE.get(), light);
                return;
            }

            if (!(preview(data) instanceof Mob mob)) {
                return;
            }

            float height = mob.getBbHeight();
            float scale = 0.62F / Math.max(mob.getBbWidth(), height);
            poses.translate(0, -height * scale / 2, 0);
            poses.scale(scale, scale, scale);
            poses.mulPose(Axis.YP.rotationDegrees(180));
            Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(mob).render(mob, 0, 1, poses, buffer, light);
        }
        finally {
            poses.popPose();
            renderingPreview = false;
        }
    }
}
