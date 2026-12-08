package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage;
import net.ty.createcraftedbeginning.api.CCBAPI;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@EventBusSubscriber(modid = CCBAPI.MOD_ID, value = Dist.CLIENT)
final class BeamCoverage {
    private static @Nullable BeamCoverageTarget target;

    private final Map<BlockPos, Source> sources = new LinkedHashMap<>();
    private final List<Slice> walls = new ArrayList<>();
    private double minY = Double.POSITIVE_INFINITY;
    private double maxY = Double.NEGATIVE_INFINITY;
    private final Vec3 eye;
    private final Frustum frustum;
    private final Pose pose;
    private final Matrix4f modelView;
    private final Matrix4f view;
    private final Matrix4f projection;
    private final Matrix4f clip;

    private BeamCoverage(RenderLevelStageEvent event) {
        eye = event.getCamera().getPosition();
        frustum = event.getFrustum();
        pose = event.getPoseStack().last().copy();
        modelView = new Matrix4f(RenderSystem.getModelViewMatrix());
        view = new Matrix4f(modelView).mul(pose.pose());
        projection = new Matrix4f(RenderSystem.getProjectionMatrix());
        clip = new Matrix4f(projection).mul(view);
    }

    static void release() {
        if (target == null) {
            return;
        }

        target.close();
        target = null;
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    private static void render(RenderLevelStageEvent event) {
        if (event.getStage() != Stage.AFTER_BLOCK_ENTITIES) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        BeamClouds.foreground(null);
        if (level == null) {
            return;
        }

        BeamCoverage coverage = new BeamCoverage(event);
        LensAndFoldedBeamDisplay.collect(level, event.getPartialTick().getGameTimeDeltaPartialTick(false), coverage);
        StraightLaserRenderer.collect(level, coverage);
        MirrorLaserRenderer.collect(level, coverage);
        WallSpots.collect(level, coverage);
        if (coverage.sources.isEmpty() && coverage.walls.isEmpty()) {
            return;
        }

        minecraft.renderBuffers().bufferSource().endLastBatch();
        coverage.draw(minecraft.getMainRenderTarget(), -1);
        if (minecraft.options.getCloudsType() == CloudStatus.OFF) {
            return;
        }

        double cloudBase = level.effects().getCloudHeight();
        if (Double.isNaN(cloudBase)) {
            return;
        }

        double cloudTop = cloudBase + 4.33;
        double cameraY = coverage.eye.y;
        if (cameraY < cloudBase && coverage.maxY <= cameraY || cameraY > cloudTop && coverage.minY >= cameraY) {
            return;
        }

        BeamClouds.foreground(coverage);
    }

    boolean visible(AABB bounds) {
        if (!frustum.isVisible(bounds)) {
            return false;
        }

        minY = Math.min(minY, bounds.minY);
        maxY = Math.max(maxY, bounds.maxY);
        return true;
    }

    void wall(FoldedLaserBatch batch, int first, int end) {
        walls.add(new Slice(batch, first, end));
    }

    void brush(BlockPos owner, BeamBrush brush) {
        AABB bounds = brush.bounds();
        if (!visible(bounds)) {
            return;
        }

        source(owner, bounds).brushes.add(brush);
    }

    void slice(BlockPos owner, AABB bounds, FoldedLaserBatch batch, int first, int end) {
        if (first == end || !visible(bounds)) {
            return;
        }

        source(owner, bounds).slices.add(new Slice(batch, first, end));
    }

    void draw(RenderTarget destination, int cloudDepth) {
        try (CloudDrawState ignored = new CloudDrawState()) {
            RenderSystem.activeTexture(GL13.GL_TEXTURE0);
            RenderSystem.disableScissor();
            RenderSystem.colorMask(true, true, true, true);
            RenderSystem.depthMask(true);
            if (!sources.isEmpty()) {
                drawBodies(destination, cloudDepth);
            }
            if (walls.isEmpty()) {
                return;
            }

            drawWalls(destination, cloudDepth);
        }
        finally {
            VertexBuffer.unbind();
        }
    }

    private Source source(BlockPos owner, AABB bounds) {
        Source source = sources.get(owner);
        if (source == null) {
            source = new Source(bounds);
            sources.put(owner, source);
            return source;
        }

        source.bounds = source.bounds.minmax(bounds);
        return source;
    }

    private void drawBodies(RenderTarget destination, int cloudDepth) {
        Window window = Minecraft.getInstance().getWindow();
        ShaderInstance shader = BeamInk.coverageShader(cloudDepth);
        BeamCoverageTarget coverageTarget = target;
        if (coverageTarget == null || !coverageTarget.matches(destination)) {
            release();
            coverageTarget = new BeamCoverageTarget(destination);
            target = coverageTarget;
        }
        coverageTarget.begin(destination, shader);
        RenderSystem.depthMask(false);
        RenderSystem.clearColor(0, 0, 0, 0);
        RenderSystem.enableBlend();
        int width = destination.width;
        int height = destination.height;
        for (Source source : sources.values()) {
            if (!BeamScissor.apply(source.bounds, eye, clip, width, height)) {
                continue;
            }

            coverageTarget.bind();
            RenderSystem.clear(GL11.GL_COLOR_BUFFER_BIT, Minecraft.ON_OSX);
            RenderSystem.enableDepthTest();
            RenderSystem.depthFunc(GL11.GL_LEQUAL);
            RenderSystem.enableCull();
            RenderSystem.blendEquation(GL14.GL_MAX);
            for (Slice slice : source.slices) {
                slice.draw(eye, view, projection, shader);
            }
            if (!source.brushes.isEmpty()) {
                BufferBuilder builder = RenderSystem.renderThreadTesselator().begin(Mode.QUADS, DefaultVertexFormat.POSITION_COLOR_LIGHTMAP);
                for (BeamBrush brush : source.brushes) {
                    brush.draw(builder, pose, eye);
                }
                MeshData mesh = builder.build();
                if (mesh != null) {
                    shader.setDefaultUniforms(Mode.QUADS, modelView, projection, window);
                    shader.apply();
                    BufferUploader.draw(mesh);
                }
            }
            shader.clear();
            destination.bindWrite(true);
            RenderSystem.disableDepthTest();
            RenderSystem.disableCull();
            RenderSystem.blendEquation(GL14.GL_FUNC_ADD);
            RenderSystem.blendFuncSeparate(GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
            coverageTarget.composite();
        }
    }

    private void drawWalls(RenderTarget destination, int cloudDepth) {
        destination.bindWrite(true);
        RenderSystem.disableScissor();
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.depthMask(false);
        RenderSystem.enableCull();
        RenderSystem.enableBlend();
        RenderSystem.blendEquation(GL14.GL_FUNC_ADD);
        RenderSystem.blendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
        ShaderInstance shader = BeamInk.wallShader(cloudDepth);
        for (Slice wall : walls) {
            wall.draw(eye, view, projection, shader);
        }
        shader.clear();
    }

    private static final class Source {
        private final List<BeamBrush> brushes = new ArrayList<>();
        private final List<Slice> slices = new ArrayList<>();
        private AABB bounds;

        private Source(AABB bounds) {
            this.bounds = bounds;
        }
    }

    private record Slice(FoldedLaserBatch batch, int first, int end) {
        private void draw(Vec3 eye, Matrix4f view, Matrix4f projection, ShaderInstance shader) {
            batch.draw(first, end, eye, view, projection, shader);
        }
    }
}
