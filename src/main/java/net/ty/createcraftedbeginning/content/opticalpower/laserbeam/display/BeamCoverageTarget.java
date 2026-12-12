package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexBuffer.Usage;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class BeamCoverageTarget implements AutoCloseable {
    private static final int ATLAS_SIDE_BUDGET = 2048;
    private static final int LOCAL_DEPTH_AREA_DIVISOR = 2;
    private static final float[] CLEAR_DEPTHS = {0, 0, 0, 0};
    private final RenderTarget[] layers = new RenderTarget[3];
    private final VertexBuffer screen = new VertexBuffer(Usage.STATIC);
    private final int firstOutput;
    private final long localDepthLimit;
    private int outputCount;
    private @Nullable RenderTarget depthAtlas;
    private @Nullable RenderTarget nearDepth;
    private @Nullable BeamScissor particleWrites;

    BeamCoverageTarget(RenderTarget scene, ShaderInstance shader) {
        firstOutput = GL30.glGetFragDataLocation(shader.getId(), "coverage[0]");
        int width = scene.width;
        int height = scene.height;
        localDepthLimit = (long) width * height / LOCAL_DEPTH_AREA_DIVISOR;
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
        if (nearDepth != null) {
            nearDepth.destroyBuffers();
        }
        if (depthAtlas == null) {
            return;
        }

        depthAtlas.destroyBuffers();
    }

    boolean matches(RenderTarget scene) {
        RenderTarget first = layers[0];
        return first.width == scene.width && first.height == scene.height && first.isStencilEnabled() == scene.isStencilEnabled();
    }

    @Nullable RenderTarget begin(RenderTarget scene, boolean overlapping, boolean captureParticles, BeamScissor bounds) {
        RenderTarget framebuffer = layers[0];
        RenderTarget depth = nearDepth;
        if ((overlapping || captureParticles) && depth == null) {
            depth = new TextureTarget(scene.width, scene.height, false, Minecraft.ON_OSX);
            int texture = depth.getColorTextureId();
            RenderSystem.bindTexture(texture);
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL30.GL_RG32F, scene.width, scene.height, 0, GL30.GL_RG, GL11.GL_FLOAT, 0L);
            bind();
            GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0 + layers.length, GL11.GL_TEXTURE_2D, texture, 0);
            nearDepth = depth;
        }
        int count = depth == null ? layers.length : layers.length + 1;
        if (outputCount != count) {
            bind();
            int[] outputs = new int[firstOutput + count];
            for (int i = 0; i < count; i++) {
                outputs[firstOutput + i] = GL30.GL_COLOR_ATTACHMENT0 + i;
            }
            GL20.glDrawBuffers(outputs);
            framebuffer.checkStatus();
            outputCount = count;
        }

        if (bounds.area() > localDepthLimit) {
            framebuffer.copyDepthFrom(scene);
        }
        else {
            int left = bounds.left();
            int bottom = bounds.bottom();
            int right = bounds.right();
            int top = bounds.top();
            GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, scene.frameBufferId);
            GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, framebuffer.frameBufferId);
            GlStateManager._glBlitFrameBuffer(left, bottom, right, top, left, bottom, right, top, GL11.GL_DEPTH_BUFFER_BIT, GL11.GL_NEAREST);
            GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, 0);
        }

        BeamScissor dirty = particleWrites;
        if (!captureParticles) {
            if (dirty != null && !dirty.contains(bounds)) {
                particleWrites = dirty.union(bounds);
            }
            return null;
        }

        bind();
        if (dirty != null && dirty.area() <= localDepthLimit) {
            RenderSystem.enableScissor(dirty.left(), dirty.bottom(), dirty.width(), dirty.height());
        }
        GL30.glClearBufferfv(GL11.GL_COLOR, firstOutput + layers.length, CLEAR_DEPTHS);
        RenderSystem.disableScissor();
        particleWrites = bounds;
        return depth;
    }

    void clearGroup(BeamScissor area) {
        bind();
        RenderSystem.enableScissor(area.left(), area.bottom(), area.width(), area.height());
        if (nearDepth == null) {
            RenderSystem.clear(GL11.GL_COLOR_BUFFER_BIT, Minecraft.ON_OSX);
            return;
        }

        int depthOutput = firstOutput + layers.length;
        GL30.glColorMaski(depthOutput, true, false, true, true);
        try {
            RenderSystem.clear(GL11.GL_COLOR_BUFFER_BIT, Minecraft.ON_OSX);
        }
        finally {
            GL30.glColorMaski(depthOutput, true, true, true, true);
        }
    }

    void composite(List<BeamScissor> regions) {
        ShaderInstance shader = BeamInk.compositeShader(layers, false);
        shader.apply();
        try {
            if (regions.size() == 1) {
                screen.bind();
                screen.draw();
                return;
            }

            RenderTarget first = layers[0];
            float width = first.width;
            float height = first.height;
            BufferBuilder builder = RenderSystem.renderThreadTesselator().begin(Mode.QUADS, DefaultVertexFormat.BLIT_SCREEN);
            for (BeamScissor region : regions) {
                float x0 = region.left() / width;
                float x1 = region.right() / width;
                float y0 = region.bottom() / height;
                float y1 = region.top() / height;
                builder.addVertex(x0, y0, 0);
                builder.addVertex(x1, y0, 0);
                builder.addVertex(x1, y1, 0);
                builder.addVertex(x0, y1, 0);
            }
            BufferUploader.draw(builder.buildOrThrow());
        }
        finally {
            shader.clear();
        }
    }

    RenderTarget depthAtlas(BeamScissor tile, int count) {
        int budget = Math.min(ATLAS_SIDE_BUDGET, RenderSystem.maxSupportedTextureSize());
        double pixels = (double) tile.width() * (tile.height() + 1) * count;
        int requested = (int) Math.ceil(Math.sqrt(Math.min(pixels, (double) budget * budget)));
        int minimum = 2 * (int) Math.ceil(Math.sqrt(count / 2.0));
        int side = Math.max(Mth.smallestEncompassingPowerOfTwo(requested), minimum);
        if (depthAtlas != null && depthAtlas.width >= side) {
            return depthAtlas;
        }

        if (depthAtlas != null) {
            depthAtlas.destroyBuffers();
        }
        RenderTarget atlas = new TextureTarget(side, side, false, Minecraft.ON_OSX);
        RenderSystem.bindTexture(atlas.getColorTextureId());
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL30.GL_RGBA32F, side, side, 0, GL11.GL_RGBA, GL11.GL_FLOAT, 0L);
        depthAtlas = atlas;
        return atlas;
    }

    void store(RenderTarget atlas, BeamScissor region, int offsetX, int offsetY) {
        RenderTarget depth = nearDepth;
        if (depth == null) {
            throw new IllegalStateException("Storing overlapping beam coverage requires an initialized near-depth target.");
        }

        atlas.bindWrite(true);
        RenderSystem.enableScissor(region.left() - offsetX, region.bottom() - offsetY, region.width(), region.height());
        ShaderInstance shader = BeamInk.compositeShader(layers, true);
        shader.setSampler("NearDepth", depth);
        shader.safeGetUniform("SourceOffset").set(offsetX, offsetY);
        drawScreen(shader);
    }

    void resolve(RenderTarget atlas, BeamScissor tile, int columns, int count) {
        RenderSystem.enableScissor(tile.left(), tile.bottom(), tile.width(), tile.height());
        ShaderInstance shader = BeamInk.depthResolveShader(atlas);
        shader.safeGetUniform("TileOrigin").set(tile.left(), tile.bottom());
        shader.safeGetUniform("TileSize").set(tile.width(), tile.height());
        shader.safeGetUniform("Columns").set(columns);
        shader.safeGetUniform("SurfaceCount").set(count);
        drawScreen(shader);
    }

    private void bind() {
        layers[0].bindWrite(true);
    }

    private void drawScreen(ShaderInstance shader) {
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
