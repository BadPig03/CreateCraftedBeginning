package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import com.mojang.blaze3d.vertex.PoseStack.Pose;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.StraightLaserBeam;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.FlowTrack.Sink;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.ImpactSparks.Source;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.ImpactSparks.Spark;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;

@Internal
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class PonderBeamMesh {
    private final List<FoldedLaserMesh> sections = new ArrayList<>();
    private final List<Spark> sparks = new ArrayList<>();
    private @Nullable ImpactSite site;
    private @Nullable FoldedLaserMesh wall;
    private short particleBrightness;
    private int lastTick = -1;

    public void update(StraightLaserBeam beam, BlockGetter blocks) {
        sections.clear();
        short brightness = BeamBrightness.of(beam.fluxLm());
        particleBrightness = BeamBrightness.standard(brightness);
        BlockPos emitter = beam.emitter();
        if (!beam.hit().opticalSections().isEmpty()) {
            FoldedLaserMesh clipped = OpticalLaserMesh.project(emitter, beam, column -> true);
            wall = null;
            site = clipped == null ? null : OpticalLaserMesh.impact(emitter, beam.hit().opticalSections());
            if (clipped != null) {
                clipped.brightness = brightness;
                sections.add(clipped);
            }
            return;
        }

        for (FoldedLaserColumn part : FoldedLaserColumn.split(beam, null, blocks).values()) {
            FoldedLaserMesh mesh = FoldedLaserMesh.of(emitter, part.faces(), part.runs());
            mesh.brightness = brightness;
            sections.add(mesh);
        }
        site = ImpactSite.of(beam);
        wall = site == null ? null : FoldedLaserMesh.wall(site);
        if (wall == null) {
            return;
        }

        wall.brightness = particleBrightness;
    }

    public void draw(Pose pose, MultiBufferSource buffers, BlockPos source, int tick, float partial) {
        if (!sections.isEmpty()) {
            VertexConsumer body = buffers.getBuffer(BeamInk.BODY);
            for (FoldedLaserMesh mesh : sections) {
                mesh.drawScene(body, pose);
            }
        }
        if (wall != null) {
            wall.drawScene(buffers.getBuffer(BeamInk.WALL), pose);
        }

        ParticleStatus setting = Minecraft.getInstance().options.particles().get();
        if (setting == ParticleStatus.MINIMAL) {
            sparks.clear();
            return;
        }

        boolean reduced = setting == ParticleStatus.DECREASED;
        Dots dots = new Dots(pose.pose(), buffers.getBuffer(BeamInk.MOTES));
        double exposure = particleBrightness / (double) BeamBrightness.FULL;
        for (FoldedLaserMesh mesh : sections) {
            mesh.flow().draw(dots, source, tick, reduced, partial, exposure);
        }
        if (tick != lastTick) {
            sparks.removeIf(spark -> {
                long birth = spark.birth();
                return tick < birth || tick - birth > spark.lifetime();
            });
            int interval = reduced ? 8 : 4;
            long seed = source.asLong();
            if (site != null && sparks.size() < 6 && Math.floorMod(tick, interval) == Math.floorMod(seed ^ seed >>> 32, interval)) {
                new Source(source).emit(site, tick, sparks, particleBrightness);
            }
            lastTick = tick;
        }
        for (Spark spark : sparks) {
            float age = spark.age(tick, partial);
            if (age < 0) {
                continue;
            }

            Vec3 point = spark.origin().add(spark.velocity().scale(spark.travel(age)));
            dots.point(point.x, point.y, point.z, spark.size(), spark.alpha(age));
        }
    }

    private static final class Dots implements Sink {
        private final Matrix4f pose;
        private final VertexConsumer vertices;
        private final Vector3f center = new Vector3f();
        private final float scale;

        private Dots(Matrix4f pose, VertexConsumer vertices) {
            this.pose = pose;
            this.vertices = vertices;
            scale = pose.getScale(center).x;
        }

        @Override
        public void point(double x, double y, double z, double halfSize, int alpha) {
            pose.transformPosition((float) x, (float) y, (float) z, center);
            float radius = scale * (float) halfSize;
            for (int i = 0; i < 4; i++) {
                int u = i == 0 || i == 3 ? -1 : 1;
                int v = i < 2 ? -1 : 1;
                vertices.addVertex(center.x + u * radius, center.y + v * radius, center.z).setUv(u, v).setColor(0, 0, 255, alpha);
            }
        }
    }
}
