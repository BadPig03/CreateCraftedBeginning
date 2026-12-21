package net.ty.createcraftedbeginning.content.end.endwarpgate;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.MultiBufferSource.BufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage;
import net.neoforged.neoforge.event.level.LevelEvent.Unload;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.content.end.endwarpgate.GateSurfaceCache.Surface;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.Collection;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@EventBusSubscriber(modid = CCBAPI.MOD_ID, value = Dist.CLIENT)
public final class EndWarpGateRenderer implements BlockEntityRenderer<EndWarpGateBlockEntity> {
    private static final float NEAR_FACE = 0.375f;
    private static final float FAR_FACE = 0.625f;
    private static final int VIEW_DISTANCE = 64;

    private static @Nullable GateSurfaceCache cache;

    public EndWarpGateRenderer(Context ignoredContext) {
    }

    static void track(EndWarpGateBlockEntity gate) {
        Level level = gate.getLevel();
        if (level == null || gate.isRemoved() || level != Minecraft.getInstance().level) {
            return;
        }

        if (cache == null || cache.level != level) {
            cache = new GateSurfaceCache(level);
        }
        cache.track(gate);
    }

    static void untrack(EndWarpGateBlockEntity gate) {
        if (cache == null || cache.level != gate.getLevel()) {
            return;
        }

        cache.untrack(gate);
    }

    static void invalidate(LevelReader level, BlockPos pos, Axis axis) {
        if (cache == null || cache.level != level) {
            return;
        }

        cache.invalidate(pos, axis);
    }

    @SubscribeEvent
    private static void onLevelUnload(Unload event) {
        LevelAccessor level = event.getLevel();
        if (!level.isClientSide() || cache == null || cache.level != level) {
            return;
        }

        cache = null;
    }

    @SubscribeEvent
    private static void renderBeforeEntities(RenderLevelStageEvent event) {
        if (event.getStage() != Stage.AFTER_CUTOUT_BLOCKS || cache == null) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        Level level = cache.level;
        if (level != minecraft.level) {
            return;
        }

        Collection<Surface> surfaces = cache.surfaces();
        if (surfaces.isEmpty()) {
            return;
        }

        Vec3 camera = event.getCamera().getPosition();
        Frustum frustum = event.getFrustum();
        long gameTime = level.getGameTime();
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        BufferSource buffers = minecraft.renderBuffers().bufferSource();
        Matrix4f pose = new Matrix4f();
        Matrix4f view = event.getModelViewMatrix();
        for (Surface surface : surfaces) {
            AABB bounds = surface.bounds();
            if (bounds.distanceToSqr(camera) >= VIEW_DISTANCE * VIEW_DISTANCE || !frustum.isVisible(bounds)) {
                continue;
            }

            if (surface.canMerge(gameTime)) {
                position(pose, view, surface.origin(), camera);
                renderRectangle(pose, buffers.getBuffer(RenderType.endPortal()), surface.axis(), 0, surface.width(), 0, surface.height());
                continue;
            }

            for (EndWarpGateBlockEntity gate : surface.tiles()) {
                position(pose, view, gate.getBlockPos(), camera);
                renderSurface(gate, partialTick, pose, buffers);
            }
        }
        buffers.endBatch(RenderType.endPortal());
    }

    private static void position(Matrix4f pose, Matrix4f view, BlockPos pos, Vec3 camera) {
        pose.set(view).translate((float) (pos.getX() - camera.x), (float) (pos.getY() - camera.y), (float) (pos.getZ() - camera.z));
    }

    private static void renderRectangle(Matrix4f pose, VertexConsumer vertices, Axis axis, float left, float right, float bottom, float top) {
        if (axis == Axis.X) {
            vertices.addVertex(pose, left, bottom, FAR_FACE);
            vertices.addVertex(pose, right, bottom, FAR_FACE);
            vertices.addVertex(pose, right, top, FAR_FACE);
            vertices.addVertex(pose, left, top, FAR_FACE);
            vertices.addVertex(pose, left, bottom, NEAR_FACE);
            vertices.addVertex(pose, left, top, NEAR_FACE);
            vertices.addVertex(pose, right, top, NEAR_FACE);
            vertices.addVertex(pose, right, bottom, NEAR_FACE);
            return;
        }

        vertices.addVertex(pose, NEAR_FACE, bottom, left);
        vertices.addVertex(pose, NEAR_FACE, bottom, right);
        vertices.addVertex(pose, NEAR_FACE, top, right);
        vertices.addVertex(pose, NEAR_FACE, top, left);
        vertices.addVertex(pose, FAR_FACE, bottom, left);
        vertices.addVertex(pose, FAR_FACE, top, left);
        vertices.addVertex(pose, FAR_FACE, top, right);
        vertices.addVertex(pose, FAR_FACE, bottom, right);
    }

    private static void renderSurface(EndWarpGateBlockEntity gate, float partialTick, Matrix4f pose, MultiBufferSource buffers) {
        Axis axis = gate.getBlockState().getValue(EndWarpGateBlock.AXIS);
        EndWarpGateOpening opening = gate.getOpening();
        Level level = gate.getLevel();
        long age = opening == null || level == null ? EndWarpGateOpening.DURATION_TICKS : level.getGameTime() - opening.startTick();
        if (opening == null || age < 0 || age >= EndWarpGateOpening.DURATION_TICKS) {
            renderRectangle(pose, buffers.getBuffer(RenderType.endPortal()), axis, 0, 1, 0, 1);
            return;
        }

        float progress = (age + partialTick) / EndWarpGateOpening.DURATION_TICKS;
        float radius = opening.radius() * progress;
        BlockPos pos = gate.getBlockPos();
        float u = (float) (opening.horizontal() - pos.get(axis));
        float v = (float) (opening.vertical() - pos.getY());
        float left = Math.max(0, u - radius);
        float right = Math.min(1, u + radius);
        float bottom = Math.max(0, v - radius);
        float top = Math.min(1, v + radius);
        if (left >= right || bottom >= top) {
            return;
        }

        renderRectangle(pose, buffers.getBuffer(RenderType.endPortal()), axis, left, right, bottom, top);
    }

    @Override
    public void render(EndWarpGateBlockEntity gate, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int packedLight, int packedOverlay) {
        if (cache != null && cache.contains(gate)) {
            return;
        }

        renderSurface(gate, partialTick, poseStack.last().pose(), buffers);
    }
}
