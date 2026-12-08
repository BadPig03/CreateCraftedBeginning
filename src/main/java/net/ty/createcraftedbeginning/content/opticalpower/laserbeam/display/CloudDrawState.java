package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.MethodsReturnNonnullByDefault;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.system.MemoryStack;

import javax.annotation.ParametersAreNonnullByDefault;
import java.nio.ByteBuffer;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class CloudDrawState implements AutoCloseable {
    private final boolean depthTestEnabled = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
    private final boolean cullEnabled = GL11.glIsEnabled(GL11.GL_CULL_FACE);
    private final boolean blendEnabled = GL11.glIsEnabled(GL11.GL_BLEND);
    private final boolean scissorEnabled = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
    private final boolean depthWrite = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
    private final int depthFunction = GL11.glGetInteger(GL11.GL_DEPTH_FUNC);
    private final int equationRgb = GL11.glGetInteger(GL20.GL_BLEND_EQUATION_RGB);
    private final int equationAlpha = GL11.glGetInteger(GL20.GL_BLEND_EQUATION_ALPHA);
    private final int sourceRgb = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB);
    private final int destinationRgb = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
    private final int sourceAlpha = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA);
    private final int destinationAlpha = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
    private final int readFramebuffer = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
    private final int drawFramebuffer = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
    private final int program = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
    private final int activeTextureUnit = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
    private final int[] viewport = new int[4];
    private final int[] scissorBox = new int[4];
    private final float[] clearColor = new float[4];
    private final boolean[] colorWrite = new boolean[4];
    private final int[] textureBindings = new int[4];

    CloudDrawState() {
        GL11.glGetIntegerv(GL11.GL_VIEWPORT, viewport);
        GL11.glGetIntegerv(GL11.GL_SCISSOR_BOX, scissorBox);
        GL11.glGetFloatv(GL11.GL_COLOR_CLEAR_VALUE, clearColor);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer mask = stack.malloc(4);
            GL11.glGetBooleanv(GL11.GL_COLOR_WRITEMASK, mask);
            for (int channel = 0; channel < 4; channel++) {
                colorWrite[channel] = mask.get(channel) != 0;
            }
        }

        try {
            for (int unit = 0; unit < textureBindings.length; unit++) {
                RenderSystem.activeTexture(GL13.GL_TEXTURE0 + unit);
                textureBindings[unit] = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
            }
        }
        finally {
            RenderSystem.activeTexture(activeTextureUnit);
        }
    }

    @Override
    public void close() {
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, readFramebuffer);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, drawFramebuffer);
        RenderSystem.viewport(viewport[0], viewport[1], viewport[2], viewport[3]);
        RenderSystem.enableScissor(scissorBox[0], scissorBox[1], scissorBox[2], scissorBox[3]);
        GL20.glBlendEquationSeparate(equationRgb, equationAlpha);
        RenderSystem.blendFuncSeparate(sourceRgb, destinationRgb, sourceAlpha, destinationAlpha);
        RenderSystem.depthFunc(depthFunction);
        RenderSystem.depthMask(depthWrite);
        RenderSystem.colorMask(colorWrite[0], colorWrite[1], colorWrite[2], colorWrite[3]);
        RenderSystem.clearColor(clearColor[0], clearColor[1], clearColor[2], clearColor[3]);
        for (int unit = 0; unit < textureBindings.length; unit++) {
            RenderSystem.activeTexture(GL13.GL_TEXTURE0 + unit);
            GlStateManager._bindTexture(textureBindings[unit]);
        }
        RenderSystem.activeTexture(activeTextureUnit);
        GlStateManager._glUseProgram(program);
        if (depthTestEnabled) {
            RenderSystem.enableDepthTest();
        }
        else {
            RenderSystem.disableDepthTest();
        }

        if (cullEnabled) {
            RenderSystem.enableCull();
        }
        else {
            RenderSystem.disableCull();
        }

        if (blendEnabled) {
            RenderSystem.enableBlend();
        }
        else {
            RenderSystem.disableBlend();
        }

        if (!scissorEnabled) {
            RenderSystem.disableScissor();
            return;
        }

        GlStateManager._enableScissorTest();
    }
}
