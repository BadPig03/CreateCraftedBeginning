package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexBuffer.Usage;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class BeamCoverageTarget implements AutoCloseable {
    private final RenderTarget[] layers = new RenderTarget[4];
    private final VertexBuffer screen = new VertexBuffer(Usage.STATIC);
    private @Nullable ShaderInstance configuredShader;

    BeamCoverageTarget(RenderTarget scene) {
        int width = scene.width;
        int height = scene.height;
        for (int i = 0; i < layers.length; i++) {
            layers[i] = new TextureTarget(width, height, i == 0, Minecraft.ON_OSX);
        }
        if (scene.isStencilEnabled()) {
            layers[0].enableStencil();
        }
        bind();
        for (int i = 1; i < layers.length; i++) {
            GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0 + i, GL11.GL_TEXTURE_2D, layers[i].getColorTextureId(), 0);
        }

        VertexFormat format = DefaultVertexFormat.BLIT_SCREEN;
        screen.bind();
        try (ByteBufferBuilder storage = new ByteBufferBuilder(4 * format.getVertexSize())) {
            BufferBuilder builder = new BufferBuilder(storage, Mode.QUADS, format);
            builder.addVertex(0, 0, 0);
            builder.addVertex(1, 0, 0);
            builder.addVertex(1, 1, 0);
            builder.addVertex(0, 1, 0);
            screen.upload(builder.buildOrThrow());
        }
        finally {
            VertexBuffer.unbind();
        }
    }

    @Override
    public void close() {
        screen.close();
        for (RenderTarget layer : layers) {
            layer.destroyBuffers();
        }
    }

    boolean matches(RenderTarget scene) {
        RenderTarget first = layers[0];
        return first.width == scene.width && first.height == scene.height && first.isStencilEnabled() == scene.isStencilEnabled();
    }

    void bind() {
        layers[0].bindWrite(true);
    }

    void begin(RenderTarget scene, ShaderInstance shader) {
        RenderTarget framebuffer = layers[0];
        if (configuredShader != shader) {
            bind();
            int firstOutput = GL30.glGetFragDataLocation(shader.getId(), "coverage[0]");
            int[] outputs = new int[firstOutput + layers.length];
            for (int i = 0; i < layers.length; i++) {
                outputs[firstOutput + i] = GL30.GL_COLOR_ATTACHMENT0 + i;
            }
            GL20.glDrawBuffers(outputs);
            framebuffer.checkStatus();
            configuredShader = shader;
        }
        framebuffer.copyDepthFrom(scene);
    }

    void composite() {
        ShaderInstance shader = BeamInk.compositeShader(layers);
        shader.apply();
        try {
            screen.bind();
            screen.draw();
        }
        finally {
            shader.clear();
        }
    }
}
