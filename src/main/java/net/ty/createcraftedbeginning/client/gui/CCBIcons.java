package net.ty.createcraftedbeginning.client.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.foundation.gui.AllIcons;
import net.createmod.catnip.theme.Color;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.content.airtights.airtightupgrades.AirtightUpgradeIcon;
import org.jetbrains.annotations.Contract;
import org.joml.Matrix4f;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class CCBIcons extends AllIcons {
    private static final ResourceLocation CCB_ICON_ATLAS = CCBAPI.asResource("textures/gui/icons.png");
    private static final int CCB_ICON_ATLAS_SIZE = 256;

    private static int ccbX;
    private static int ccbY = -1;

    public static final CCBIcons I_NO_TRANSFER = newRow();
    public static final CCBIcons I_INPUT_ONLY = next();
    public static final CCBIcons I_OUTPUT_ONLY = next();
    public static final CCBIcons I_TARGET_PRESSURE = next();
    public static final CCBIcons I_FILTER = newRow();
    public static final CCBIcons I_FINISHED = next();
    public static final CCBIcons I_OUTLINE_DISPLAY = next();
    public static final CCBIcons I_CONTAINER_PROTECTION = next();
    public static final CCBIcons I_ATTACK_MODE = next();
    public static final CCBIcons I_HARVEST_OPTIMIZATION = next();
    public static final CCBIcons I_MAGNET = next();
    public static final CCBIcons I_EXPERIENCE_CONVERSION = next();
    public static final CCBIcons I_LIQUID_REPLACEMENT = next();
    public static final CCBIcons I_AEROGEL_PROTECTION = next();
    public static final CCBIcons I_NEGATIVE_EFFECT_PROTECTION = newRow();
    public static final CCBIcons I_WATER_BREATHING = next();
    public static final CCBIcons I_GOGGLES = next();
    public static final CCBIcons I_VISION_ENHANCEMENT = next();
    public static final CCBIcons I_ORE_VISION = next();
    public static final CCBIcons I_RESISTANCE = next();
    public static final CCBIcons I_ELYTRA = next();
    public static final CCBIcons I_CREATIVE_FLIGHT = next();
    public static final CCBIcons I_INVISIBILITY = next();
    public static final CCBIcons I_REGENERATION = next();
    public static final CCBIcons I_HASTE = next();
    public static final CCBIcons I_PROJECTILE_DEFLECTION = next();
    public static final CCBIcons I_QUICK_SWIMMING = next();
    public static final CCBIcons I_SWIFT_SNEAK = next();
    public static final CCBIcons I_ENTITY_CRAMMING_PROTECTION = next();
    public static final CCBIcons I_BLAST_PROTECTION = next();
    public static final CCBIcons I_MOVEMENT_EFFICIENCY = newRow();
    public static final CCBIcons I_JUMP_ENHANCEMENT = next();
    public static final CCBIcons I_ENVIRONMENTAL_PROTECTION = next(2);
    public static final CCBIcons I_FALL_DAMAGE_PROTECTION = next();
    public static final CCBIcons I_AUTO_FEEDING = next();
    public static final CCBIcons I_STOMP = next();
    public static final CCBIcons I_LOADER_DETAILS = newRow();
    public static final CCBIcons I_LOADER_BEAM = next();

    private final int iconX;
    private final int iconY;

    public CCBIcons(int x, int y) {
        super(x, y);
        iconX = x * 16;
        iconY = y * 16;
    }

    public static CCBIcons get(AirtightUpgradeIcon upgradeIcon) {
        return switch (upgradeIcon) {
            case MAGNET -> I_MAGNET;
            case EXPERIENCE_CONVERSION -> I_EXPERIENCE_CONVERSION;
            case ATTACK_MODE -> I_ATTACK_MODE;
            case FILTER -> I_FILTER;
            case OUTLINE_DISPLAY -> I_OUTLINE_DISPLAY;
            case HARVEST_OPTIMIZATION -> I_HARVEST_OPTIMIZATION;
            case LIQUID_REPLACEMENT -> I_LIQUID_REPLACEMENT;
            case CONTAINER_PROTECTION -> I_CONTAINER_PROTECTION;
            case AEROGEL_PROTECTION -> I_AEROGEL_PROTECTION;
            case ORE_VISION -> I_ORE_VISION;
            case NEGATIVE_EFFECT_PROTECTION -> I_NEGATIVE_EFFECT_PROTECTION;
            case RESISTANCE -> I_RESISTANCE;
            case GOGGLES -> I_GOGGLES;
            case VISION_ENHANCEMENT -> I_VISION_ENHANCEMENT;
            case WATER_BREATHING -> I_WATER_BREATHING;
            case AUTO_FEEDING -> I_AUTO_FEEDING;
            case ELYTRA -> I_ELYTRA;
            case HASTE -> I_HASTE;
            case INVISIBILITY -> I_INVISIBILITY;
            case REGENERATION -> I_REGENERATION;
            case CREATIVE_FLIGHT -> I_CREATIVE_FLIGHT;
            case ENVIRONMENTAL_PROTECTION -> I_ENVIRONMENTAL_PROTECTION;
            case STOMP -> I_STOMP;
            case JUMP_ENHANCEMENT -> I_JUMP_ENHANCEMENT;
            case FALL_DAMAGE_PROTECTION -> I_FALL_DAMAGE_PROTECTION;
            case MOVEMENT_EFFICIENCY -> I_MOVEMENT_EFFICIENCY;
            case ENTITY_CRAMMING_PROTECTION -> I_ENTITY_CRAMMING_PROTECTION;
            case QUICK_SWIMMING -> I_QUICK_SWIMMING;
            case BLAST_PROTECTION -> I_BLAST_PROTECTION;
            case SWIFT_SNEAK -> I_SWIFT_SNEAK;
            case PROJECTILE_DEFLECTION -> I_PROJECTILE_DEFLECTION;
        };
    }

    @Contract(" -> new")
    private static CCBIcons newRow() {
        return new CCBIcons(ccbX = 0, ++ccbY);
    }

    @Contract(" -> new")
    private static CCBIcons next() {
        return next(1);
    }

    private static CCBIcons next(int columns) {
        ccbX += columns;
        return new CCBIcons(ccbX, ccbY);
    }

    @OnlyIn(Dist.CLIENT)
    private static void vertex(VertexConsumer vertexConsumer, Matrix4f poseMatrix, Vec3 vertexPosition, Color tint, float u, float v, int packedLight) {
        vertexConsumer.addVertex(poseMatrix, (float) vertexPosition.x, (float) vertexPosition.y, (float) vertexPosition.z).setColor(tint.getRed(), tint.getGreen(), tint.getBlue(), 255).setUv(u, v).setLight(packedLight);
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void bind() {
        RenderSystem.setShaderTexture(0, CCB_ICON_ATLAS);
    }

    @OnlyIn(Dist.CLIENT)
    @Override
    public void render(GuiGraphics graphics, int x, int y) {
        graphics.blit(CCB_ICON_ATLAS, x, y, 0, iconX, iconY, 16, 16, CCB_ICON_ATLAS_SIZE, CCB_ICON_ATLAS_SIZE);
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void render(PoseStack poseStack, MultiBufferSource buffer, int color) {
        VertexConsumer vertexConsumer = buffer.getBuffer(RenderType.text(CCB_ICON_ATLAS));
        Matrix4f poseMatrix = poseStack.last().pose();
        Color tint = new Color(color);

        Vec3 bottomLeft = new Vec3(0, 0, 0);
        Vec3 topLeft = new Vec3(0, 1, 0);
        Vec3 topRight = new Vec3(1, 1, 0);
        Vec3 bottomRight = new Vec3(1, 0, 0);

        float u1 = iconX * 1.0f / CCB_ICON_ATLAS_SIZE;
        float u2 = (iconX + 16) * 1.0f / CCB_ICON_ATLAS_SIZE;
        float v1 = iconY * 1.0f / CCB_ICON_ATLAS_SIZE;
        float v2 = (iconY + 16) * 1.0f / CCB_ICON_ATLAS_SIZE;

        vertex(vertexConsumer, poseMatrix, bottomLeft, tint, u1, v1, LightTexture.FULL_BRIGHT);
        vertex(vertexConsumer, poseMatrix, topLeft, tint, u1, v2, LightTexture.FULL_BRIGHT);
        vertex(vertexConsumer, poseMatrix, topRight, tint, u2, v2, LightTexture.FULL_BRIGHT);
        vertex(vertexConsumer, poseMatrix, bottomRight, tint, u2, v1, LightTexture.FULL_BRIGHT);
    }
}
