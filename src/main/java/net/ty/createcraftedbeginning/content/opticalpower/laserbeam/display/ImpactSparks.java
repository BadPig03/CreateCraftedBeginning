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
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent.Post;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage;
import net.neoforged.neoforge.event.level.LevelEvent.Unload;
import net.ty.createcraftedbeginning.api.CCBAPI;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@EventBusSubscriber(modid = CCBAPI.MOD_ID, value = Dist.CLIENT)
final class ImpactSparks {
    private static final double REACH_SQR = 1024;

    private static final Map<BlockPos, Source> SOURCES = new HashMap<>();
    private static final List<Spark> LIVE = new ArrayList<>();
    private static @Nullable ClientLevel world;

    private ImpactSparks() {
    }

    static void receive(ClientLevel level, ImpactPacket packet) {
        if (world != level) {
            resetWorld(level);
        }

        ImpactSite site = packet.site();
        if (site != null) {
            setSite(packet.source(), site, packet.brightness(), false);
            return;
        }

        Source source = SOURCES.get(packet.source());
        if (source == null) {
            return;
        }

        ImpactSite currentSite = source.site;
        if (currentSite == null || currentSite.column() != packet.column()) {
            return;
        }

        source.site = null;
    }

    static void axial(ClientLevel level, BlockPos pos, ImpactSite site, short brightness) {
        if (world != level) {
            resetWorld(level);
        }

        setSite(pos, site, brightness, true);
    }

    static void removeAxial(BlockPos pos, ImpactSite site) {
        Source source = SOURCES.get(pos);
        if (source == null || source.site != site) {
            return;
        }

        source.site = null;
        LIVE.removeIf(spark -> spark.source == source);
        source.liveCount = 0;
    }

    @SubscribeEvent
    private static void unload(Unload event) {
        if (event.getLevel() != world) {
            return;
        }

        resetWorld(null);
    }

    private static void setSite(BlockPos pos, ImpactSite site, short brightness, boolean axial) {
        Source source = SOURCES.computeIfAbsent(pos, Source::new);
        source.site = site;
        source.brightness = brightness;
        source.axial = axial;
    }

    private static void resetWorld(@Nullable ClientLevel level) {
        SOURCES.clear();
        LIVE.clear();
        world = level;
    }

    @SubscribeEvent
    private static void tick(Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (world == null || minecraft.level != world || minecraft.isPaused() || SOURCES.isEmpty()) {
            return;
        }

        long tick = minecraft.levelRenderer.getTicks();
        ParticleStatus setting = minecraft.options.particles().get();
        boolean minimal = setting == ParticleStatus.MINIMAL;
        LIVE.removeIf(spark -> {
            if (!minimal && tick - spark.birth <= spark.lifetime) {
                return false;
            }

            spark.source.liveCount--;
            return true;
        });
        Vec3 eye = minecraft.gameRenderer.getMainCamera().getPosition();
        int interval = setting == ParticleStatus.DECREASED ? 8 : 4;
        int tickPhase = Math.floorMod(tick, interval);
        SOURCES.values().removeIf(source -> {
            ImpactSite site = source.site;
            if (site == null) {
                return source.liveCount == 0 && (source.lastEmissionTick == Long.MIN_VALUE || tick - source.lastEmissionTick >= 8);
            }

            if (!minimal && source.liveCount < 6 && site.point().distanceToSqr(eye) <= REACH_SQR && tickPhase == Math.floorMod(source.seed ^ source.seed >>> 32, interval) && (source.lastEmissionTick == Long.MIN_VALUE || tick - source.lastEmissionTick >= interval)) {
                source.emit(site, tick);
            }
            return false;
        });
    }

    @SubscribeEvent
    private static void render(RenderLevelStageEvent event) {
        if (event.getStage() != Stage.AFTER_PARTICLES || LIVE.isEmpty()) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level != world || minecraft.options.particles().get() == ParticleStatus.MINIMAL) {
            return;
        }

        Vec3 eye = event.getCamera().getPosition();
        long tick = minecraft.levelRenderer.getTicks();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Pose pose = event.getPoseStack().last();
        BufferSource buffers = minecraft.renderBuffers().bufferSource();
        Frustum frustum = event.getFrustum();
        VertexConsumer vertices = null;
        for (Spark spark : LIVE) {
            Vec3 origin = spark.origin;
            if (origin.distanceToSqr(eye) > REACH_SQR || !frustum.isVisible(spark.bounds)) {
                continue;
            }

            float age = spark.age(tick, partial);
            if (age < 0) {
                continue;
            }

            if (vertices == null) {
                vertices = buffers.getBuffer(BeamInk.MOTES);
            }
            double travel = spark.travel(age);
            Vec3 velocity = spark.velocity;
            int alpha = spark.alpha(age);
            BeamMote.draw(vertices, pose, (float) (origin.x - eye.x + velocity.x * travel), (float) (origin.y - eye.y + velocity.y * travel), (float) (origin.z - eye.z + velocity.z * travel), spark.size, alpha);
        }
        if (vertices == null) {
            return;
        }

        buffers.endBatch(BeamInk.MOTES);
    }

    static final class Source {
        private static final double SIZE_TO_WIDTH_RATIO = 0.15;
        private static final double MIN_BASE_SIZE = 0.008;
        private static final double MAX_BASE_SIZE = 0.022;
        private static final double REBOUND_SPEED = 0.008;
        private static final double TANGENTIAL_SPEED = 0.025;

        private final long seed;
        private @Nullable ImpactSite site;
        private long lastEmissionTick = Long.MIN_VALUE;
        private int liveCount;
        private boolean axial;
        private short brightness = BeamBrightness.FULL;

        Source(BlockPos pos) {
            seed = pos.asLong();
        }

        void emit(ImpactSite hit, long tick, List<Spark> sparks, short effectBrightness) {
            RandomSource random = RandomSource.create(seed ^ tick * 0x9E3779B97F4A7C15L);
            Vec3 normal = hit.normal();
            Vec3 noise = new Vec3(random.nextDouble() - 0.5, random.nextDouble() - 0.5, random.nextDouble() - 0.5);
            Vec3 tangent = noise.subtract(normal.scale(noise.dot(normal)));
            double width = hit.surface().width();
            double size = Math.clamp(width * SIZE_TO_WIDTH_RATIO, MIN_BASE_SIZE, MAX_BASE_SIZE) * (0.7 + random.nextDouble() * 0.3);
            Vec3 velocity = normal.scale(REBOUND_SPEED).subtract(hit.incoming().scale(REBOUND_SPEED)).add(tangent.scale(TANGENTIAL_SPEED));
            double inward = Math.min(0, velocity.dot(normal));
            Vec3 origin = hit.point().add(normal.scale(size + 0.004));
            if (!axial) {
                origin = origin.add(tangent.scale(size));
            }

            double opacity = Math.min(1, 2 * effectBrightness / (double) BeamBrightness.FULL * 0.0625 / width);
            sparks.add(new Spark(this, tick, 10 + random.nextInt(7), origin, new AABB(origin, origin).inflate(0.5), velocity.subtract(normal.scale(inward)), size, opacity));
        }

        private void emit(ImpactSite hit, long tick) {
            emit(hit, tick, LIVE, brightness);
            liveCount++;
            lastEmissionTick = tick;
        }
    }

    record Spark(Source source, long birth, int lifetime, Vec3 origin, AABB bounds, Vec3 velocity, double size, double opacity) {
        private static final double SPEED_RETENTION = 0.92;
        private static final double[] DISTANCES = new double[18];

        static {
            double speed = 1;
            for (int i = 1; i < DISTANCES.length; i++) {
                DISTANCES[i] = DISTANCES[i - 1] + speed;
                speed *= SPEED_RETENTION;
            }
        }

        float age(long tick, float partial) {
            return tick - birth - 1 + partial;
        }

        int alpha(float age) {
            double fade = Math.clamp(1 - age / lifetime, 0, 1);
            return (int) Math.round(Math.round(230 * fade * fade * (3 - 2 * fade)) * opacity);
        }

        double travel(float age) {
            float time = Math.clamp(age - 1, 0, lifetime);
            int whole = (int) time;
            return Mth.lerp(time - whole, DISTANCES[whole], DISTANCES[whole + 1]);
        }
    }
}
