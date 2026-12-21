package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import com.mojang.blaze3d.vertex.PoseStack.Pose;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource.BufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage;
import net.neoforged.neoforge.event.level.LevelEvent.Unload;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.FlowTrack.Sink;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.LensAndFoldedBeamDisplay.DrawUnit;
import net.ty.createcraftedbeginning.platform.SubLevelBridge;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.HashMap;
import java.util.Map;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@EventBusSubscriber(modid = CCBAPI.MOD_ID, value = Dist.CLIENT)
final class BeamFlow implements Sink {
    private static final double REACH_SQUARED = 4096;
    private static final double COLUMN_REACH = 96;
    private static final int SWEEP_INTERVAL_TICKS = 64;
    private static final int RETENTION_TICKS = 64;
    private static final Map<BlockPos, Visible> VISIBLE = new HashMap<>();
    private static long lastSweep;
    private final ClientLevel level;
    private final Vec3 eye;
    private final Frustum frustum;
    private final Pose pose;
    private final BufferSource buffers;
    private final boolean reduced;
    private final long tick;
    private final float partial;
    private @Nullable VertexConsumer vertices;

    private BeamFlow(RenderLevelStageEvent event, Minecraft minecraft, ClientLevel level, boolean reduced) {
        this.level = level;
        eye = event.getCamera().getPosition();
        frustum = event.getFrustum();
        pose = event.getPoseStack().last();
        buffers = minecraft.renderBuffers().bufferSource();
        this.reduced = reduced;
        tick = minecraft.levelRenderer.getTicks();
        partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
    }

    @SubscribeEvent
    private static void render(RenderLevelStageEvent event) {
        if (event.getStage() != Stage.AFTER_PARTICLES) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        ParticleStatus setting = minecraft.options.particles().get();
        if (level == null || setting == ParticleStatus.MINIMAL) {
            return;
        }

        new BeamFlow(event, minecraft, level, setting == ParticleStatus.DECREASED).drawNearby();
    }

    @SubscribeEvent
    private static void unload(Unload event) {
        if (!event.getLevel().isClientSide()) {
            return;
        }

        VISIBLE.clear();
        lastSweep = 0;
    }

    @Override
    public void point(double x, double y, double z, double halfSize, int alpha) {
        VertexConsumer consumer = vertices;
        if (consumer == null) {
            consumer = buffers.getBuffer(BeamInk.MOTES);
            vertices = consumer;
        }
        BeamMote.draw(consumer, pose, (float) (x - eye.x), (float) (y - eye.y), (float) (z - eye.z), halfSize, alpha);
    }

    void draw(BlockPos source, DrawUnit unit) {
        if (!frustum.isVisible(unit.bounds())) {
            return;
        }

        if (source.distToCenterSqr(eye) > REACH_SQUARED) {
            Vec3 center = Vec3.atCenterOf(source);
            if (SubLevelBridge.createRenderTransform(level, center, partial).transformPosition(center).distanceToSqr(eye) > REACH_SQUARED) {
                return;
            }
        }

        Visible visible = VISIBLE.computeIfAbsent(source, ignored -> new Visible());
        double fade = visible.updateFade(tick, partial);
        unit.flow().draw(this, source, tick, reduced, partial, fade * BeamBrightness.standard(unit.brightness) / BeamBrightness.FULL);
    }

    private void drawNearby() {
        if (tick - lastSweep >= SWEEP_INTERVAL_TICKS || tick < lastSweep) {
            long cutoff = tick - RETENTION_TICKS;
            VISIBLE.values().removeIf(visible -> visible.lastTick < cutoff);
            lastSweep = tick;
        }
        int minX = Mth.floor(eye.x - COLUMN_REACH) >> 4;
        int maxX = Mth.floor(eye.x + COLUMN_REACH) >> 4;
        int minZ = Mth.floor(eye.z - COLUMN_REACH) >> 4;
        int maxZ = Mth.floor(eye.z + COLUMN_REACH) >> 4;
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                long column = ChunkPos.asLong(x, z);
                StraightLaserRenderer.flow(column, this);
                MirrorLaserRenderer.flow(column, this);
                LensAndFoldedBeamDisplay.flow(column, this);
            }
        }
        LensAndFoldedBeamDisplay.projectedFlow(this);
        AxialLaserDisplay.flow(this);
        if (vertices == null) {
            return;
        }

        buffers.endBatch(BeamInk.MOTES);
    }

    private static final class Visible {
        private static final double FADE_IN_TICKS = 8;
        private long firstTick;
        private long lastTick = Long.MIN_VALUE;

        private double updateFade(long tick, float partial) {
            long previousTick = lastTick;
            if (previousTick == Long.MIN_VALUE || tick - previousTick > 1 || tick < previousTick) {
                firstTick = tick;
            }
            lastTick = tick;
            double progress = Math.clamp((tick - firstTick + partial) / FADE_IN_TICKS, 0, 1);
            return progress * progress * (3 - 2 * progress);
        }
    }
}
