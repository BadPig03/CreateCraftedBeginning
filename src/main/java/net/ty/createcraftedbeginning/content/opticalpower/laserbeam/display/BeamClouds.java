package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent.Unload;
import net.ty.createcraftedbeginning.api.CCBAPI;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@EventBusSubscriber(modid = CCBAPI.MOD_ID, value = Dist.CLIENT)
public final class BeamClouds {
    private static @Nullable BeamCoverage frame;
    private static @Nullable RenderTarget cloudBuffer;
    private static @Nullable RenderTarget foregroundBuffer;

    private BeamClouds() {
    }

    public static void render(Runnable renderClouds) {
        BeamCoverage beams = frame;
        frame = null;
        if (beams == null) {
            renderClouds.run();
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        RenderTarget main = minecraft.getMainRenderTarget();
        RenderTarget fabulousClouds = minecraft.levelRenderer.getCloudsTarget();
        try (CloudDrawState ignored = new CloudDrawState()) {
            RenderSystem.disableScissor();
            RenderSystem.colorMask(true, true, true, true);
            RenderSystem.depthMask(true);
            RenderTarget temporary = prepareTarget(cloudBuffer, main);
            cloudBuffer = temporary;
            RenderTarget foreground = prepareForeground(main);
            temporary.clear(Minecraft.ON_OSX);
            foreground.clear(Minecraft.ON_OSX);
            RenderTarget clouds = fabulousClouds;
            if (clouds == null) {
                clouds = temporary;
                clouds.copyDepthFrom(main);
                clouds.bindWrite(true);
            }
            else {
                main.bindWrite(true);
            }

            renderClouds.run();
            foreground.copyDepthFrom(main);
            beams.draw(foreground, clouds.getDepthTextureId());

            RenderSystem.disableScissor();
            RenderSystem.disableDepthTest();
            RenderSystem.depthMask(false);
            RenderSystem.disableCull();
            RenderSystem.colorMask(true, true, true, true);
            ShaderInstance shader = BeamInk.cloudLayer(clouds, foreground);
            if (fabulousClouds != null) {
                temporary.bindWrite(true);
                RenderSystem.disableBlend();
                drawScreen(shader);
                GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, temporary.frameBufferId);
                GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, fabulousClouds.frameBufferId);
                GlStateManager._glBlitFrameBuffer(0, 0, main.width, main.height, 0, 0, main.width, main.height, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);
                return;
            }

            main.bindWrite(true);
            RenderSystem.enableBlend();
            RenderSystem.blendFuncSeparate(GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
            drawScreen(shader);
            main.copyDepthFrom(clouds);
        }
    }

    static void foreground(@Nullable BeamCoverage beams) {
        frame = beams;
    }

    static RenderTarget prepareForeground(RenderTarget main) {
        RenderTarget foreground = prepareTarget(foregroundBuffer, main);
        foregroundBuffer = foreground;
        return foreground;
    }

    @SubscribeEvent
    private static void clear(Unload event) {
        if (!event.getLevel().isClientSide()) {
            return;
        }

        frame = null;
        try (CloudDrawState ignored = new CloudDrawState()) {
            BeamCoverage.release();
            RenderTarget clouds = cloudBuffer;
            cloudBuffer = null;
            if (clouds != null) {
                clouds.destroyBuffers();
            }

            RenderTarget foreground = foregroundBuffer;
            foregroundBuffer = null;
            if (foreground == null) {
                return;
            }

            foreground.destroyBuffers();
        }
    }

    private static void drawScreen(ShaderInstance shader) {
        shader.apply();
        BufferBuilder builder = RenderSystem.renderThreadTesselator().begin(Mode.QUADS, DefaultVertexFormat.BLIT_SCREEN);
        builder.addVertex(0, 0, 0);
        builder.addVertex(1, 0, 0);
        builder.addVertex(1, 1, 0);
        builder.addVertex(0, 1, 0);
        BufferUploader.draw(builder.buildOrThrow());
        shader.clear();
    }

    private static RenderTarget prepareTarget(@Nullable RenderTarget target, RenderTarget main) {
        boolean stencil = main.isStencilEnabled();
        if (target == null || target.isStencilEnabled() != stencil) {
            if (target != null) {
                target.destroyBuffers();
            }

            target = new TextureTarget(main.width, main.height, true, Minecraft.ON_OSX);
            target.setClearColor(0, 0, 0, 0);
            if (stencil) {
                target.enableStencil();
            }
        }

        if (target.width != main.width || target.height != main.height) {
            target.resize(main.width, main.height, Minecraft.ON_OSX);
        }

        return target;
    }
}
