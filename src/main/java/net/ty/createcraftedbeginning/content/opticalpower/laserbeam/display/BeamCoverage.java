package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.shaders.Uniform;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import dev.engine_room.flywheel.lib.util.ShadersModHelper;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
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
import net.ty.createcraftedbeginning.content.opticalpower.amethystmirror.AmethystMirrorGeometry;
import net.ty.createcraftedbeginning.platform.access.client.ParticleEngineAccess;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL30;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@EventBusSubscriber(modid = CCBAPI.MOD_ID, value = Dist.CLIENT)
final class BeamCoverage {
    private static @Nullable BeamCoverageTarget target;
    private static @Nullable ShaderPackLayer pending;

    private final Map<BlockPos, List<Piece>> sources = new LinkedHashMap<>();
    private final List<Slice> walls = new ArrayList<>();
    private final boolean shaderPack = ShadersModHelper.isShaderPackInUse();
    private double minY = Double.POSITIVE_INFINITY;
    private double maxY = Double.NEGATIVE_INFINITY;
    private final Vec3 eye;
    private final Frustum frustum;
    private final Pose pose;
    private final Matrix4f modelView;
    private final Matrix4f view;
    private final Matrix4f batchView = new Matrix4f();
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
        pending = null;
        BeamCoverageTarget previous = target;
        if (previous == null) {
            return;
        }

        target = null;
        BeamInk.setParticleDepth(null);
        previous.close();
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    private static void render(RenderLevelStageEvent event) {
        Stage stage = event.getStage();
        if (stage != Stage.AFTER_BLOCK_ENTITIES && stage != Stage.AFTER_LEVEL) {
            return;
        }

        if (ShadersModHelper.isRenderingShadowPass()) {
            return;
        }

        ShaderPackLayer layer = pending;
        pending = null;
        BeamClouds.foreground(null);
        if (target != null) {
            BeamInk.setParticleDepth(null);
        }
        if (stage == Stage.AFTER_LEVEL) {
            if (layer != null) {
                layer.composite(Minecraft.getInstance().getMainRenderTarget());
            }
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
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

        if (!coverage.shaderPack) {
            minecraft.renderBuffers().bufferSource().endLastBatch();
        }
        coverage.draw(minecraft.getMainRenderTarget(), -1);
        if (coverage.shaderPack || minecraft.options.getCloudsType() == CloudStatus.OFF) {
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

        sources.computeIfAbsent(owner, ignored -> new ArrayList<>()).add(new Piece(owner, brush.skin(), bounds, brush.tileBounds(), brush, null));
    }

    void slice(BlockPos owner, @Nullable BeamSkin skin, AABB bounds, List<AABB> tileBounds, FoldedLaserBatch batch, int first, int end) {
        if (!visible(bounds)) {
            return;
        }

        sources.computeIfAbsent(owner, ignored -> new ArrayList<>()).add(new Piece(owner, skin, bounds, tileBounds, null, new Slice(batch, first, end)));
    }

    void draw(RenderTarget scene, int cloudDepth) {
        try (CloudDrawState ignored = new CloudDrawState()) {
            RenderSystem.activeTexture(GL13.GL_TEXTURE0);
            RenderSystem.disableScissor();
            RenderSystem.colorMask(true, true, true, true);
            RenderSystem.depthMask(true);
            RenderTarget destination = scene;
            boolean hasWalls = !walls.isEmpty();
            if (shaderPack) {
                destination = BeamClouds.prepareForeground(scene);
                destination.bindWrite(true);
                RenderSystem.clearColor(0, 0, 0, 0);
                RenderSystem.clear(GL11.GL_COLOR_BUFFER_BIT, Minecraft.ON_OSX);
                if (hasWalls) {
                    destination.copyDepthFrom(scene);
                }
            }
            BeamScissor bounds = sources.isEmpty() ? null : drawBodies(scene, destination, cloudDepth);
            if (hasWalls) {
                drawWalls(destination, cloudDepth);
            }
            if (!shaderPack) {
                return;
            }

            if (hasWalls) {
                bounds = new BeamScissor(0, 0, scene.width, scene.height);
            }
            if (bounds == null) {
                return;
            }

            pending = new ShaderPackLayer(scene, destination, bounds);
        }
        finally {
            VertexBuffer.unbind();
        }
    }

    private List<List<Piece>> straightRuns() {
        List<List<Piece>> runs = new ArrayList<>(sources.size());
        for (Entry<BlockPos, List<Piece>> entry : sources.entrySet().stream().sorted(Entry.comparingByKey()).toList()) {
            List<Piece> pieces = entry.getValue();
            int count = pieces.size();
            if (count == 1) {
                runs.add(pieces);
                continue;
            }

            pieces.sort(Piece::compareTravel);
            int start = 0;
            while (start < count) {
                Piece first = pieces.get(start);
                int end = start + 1;
                while (end < count && first.sameRay(pieces.get(end))) {
                    end++;
                }
                runs.add(start == 0 && end == count ? pieces : pieces.subList(start, end));
                start = end;
            }
        }
        return runs;
    }

    private @Nullable BeamScissor drawBodies(RenderTarget scene, RenderTarget destination, int cloudDepth) {
        int width = destination.width;
        int height = destination.height;
        List<Group> families = new ArrayList<>();
        BeamScissor bounds = null;
        List<List<Piece>> runs = straightRuns();
        BeamSkin entry = null;
        int linkedRuns = 0;
        for (int i = 0, count = runs.size(); i < count; i++) {
            List<Piece> run = runs.get(i);
            BeamSkin exit = i + 1 < count ? run.getLast().mirrorTo(runs.get(i + 1).getFirst()) : null;
            MirrorLinks links = MirrorLinks.NONE;
            if ((entry != null || exit != null) && linkedRuns < MirrorLinks.RUN_CAPACITY) {
                links = new MirrorLinks(entry, exit, linkedRuns++);
            }
            entry = exit;
            List<Placement> parts = new ArrayList<>();
            BeamScissor region = null;
            for (Piece piece : run) {
                BeamScissor area = BeamScissor.project(piece.bounds, eye, clip, width, height);
                if (area == null) {
                    continue;
                }

                parts.add(new Placement(piece, area, List.of(), links));
                region = region == null ? area : region.union(area);
            }
            if (region == null) {
                continue;
            }

            bounds = bounds == null ? region : bounds.union(region);
            Group family = Group.available(families, region, -1);
            family.parts.addAll(parts);
            family.regions.add(region);
        }
        if (bounds == null) {
            return null;
        }

        List<Group> groups = families;
        int familyCount = families.size();
        if (familyCount > 1) {
            groups = new ArrayList<>();
            for (int i = 0; i < familyCount; i++) {
                List<Group> layers = new ArrayList<>();
                for (Placement part : families.get(i).parts) {
                    Group layer = Group.available(layers, part.region, i);
                    layer.parts.add(part.projectFootprint(eye, clip, width, height));
                    layer.regions.add(part.region);
                }
                groups.addAll(layers);
            }
        }
        ShaderInstance shader = BeamInk.coverageShader(cloudDepth);
        BeamCoverageTarget coverageTarget = target;
        if (coverageTarget == null || !coverageTarget.matches(scene)) {
            release();
            coverageTarget = new BeamCoverageTarget(scene, shader);
            target = coverageTarget;
        }
        Minecraft minecraft = Minecraft.getInstance();
        boolean captureParticles = scene == minecraft.getMainRenderTarget() && (minecraft.options.particles().get() != ParticleStatus.MINIMAL || ((ParticleEngineAccess) minecraft.particleEngine).ccb$hasRenderableParticles());
        RenderTarget particleDepth = coverageTarget.begin(scene, groups.size() > 1, captureParticles, bounds);
        RenderSystem.depthMask(false);
        RenderSystem.clearColor(0, 0, 0, 0);
        drawTile(destination, coverageTarget, shader, bounds, groups);
        if (particleDepth != null) {
            BeamInk.setParticleDepth(particleDepth);
        }
        return bounds;
    }

    private void drawTile(RenderTarget destination, BeamCoverageTarget coverageTarget, ShaderInstance shader, BeamScissor tile, List<Group> groups) {
        int count = groups.size();
        if (count > 1) {
            groups = Group.clip(groups, tile);
            count = groups.size();
        }
        if (count == 0) {
            return;
        }

        if (count == 1) {
            drawDirect(destination, coverageTarget, shader, groups.getFirst());
            return;
        }

        tile = groups.getFirst().bounds();
        for (int i = 1; i < count; i++) {
            tile = tile.union(groups.get(i).bounds());
        }
        BeamScissor depth = Group.depthBounds(groups, tile);
        if (!tile.equals(depth)) {
            drawDirect(destination, coverageTarget, shader, Group.outside(groups, tile, depth));
            if (depth == null) {
                return;
            }

            drawTile(destination, coverageTarget, shader, depth, groups);
            return;
        }

        RenderTarget atlas = coverageTarget.depthAtlas(tile, count);
        int left = tile.left();
        int bottom = tile.bottom();
        int width = tile.width();
        int height = tile.height();
        int rowStride = height + 1;
        int columns = Math.min(count, atlas.width / width);
        if (columns * (atlas.height / rowStride) < count) {
            BeamScissor first;
            BeamScissor second;
            int right = tile.right();
            int top = tile.top();
            if (width >= height) {
                int middle = left + width / 2;
                first = new BeamScissor(left, bottom, middle, top);
                second = new BeamScissor(middle, bottom, right, top);
            }
            else {
                int middle = bottom + height / 2;
                first = new BeamScissor(left, bottom, right, middle);
                second = new BeamScissor(left, middle, right, top);
            }
            drawTile(destination, coverageTarget, shader, first, groups);
            drawTile(destination, coverageTarget, shader, second, groups);
            return;
        }

        atlas.bindWrite(true);
        RenderSystem.clearColor(0, 0, 0, 0);
        RenderSystem.enableScissor(0, 0, columns * width, Math.ceilDiv(count, columns) * rowStride);
        RenderSystem.clear(GL11.GL_COLOR_BUFFER_BIT, Minecraft.ON_OSX);
        for (int i = 0; i < count; i++) {
            Group group = groups.get(i);
            BeamScissor area = drawGroup(coverageTarget, shader, group);
            RenderSystem.disableBlend();
            int cellX = i % columns * width;
            int cellY = i / columns * rowStride;
            coverageTarget.store(atlas, area, left - cellX, bottom - cellY);
            RenderSystem.enableScissor(cellX, cellY + height, 1, 1);
            GL30.glClearBufferfv(GL11.GL_COLOR, 0, new float[]{group.family, 0, 0, 0});
        }
        destination.bindWrite(true);
        RenderSystem.enableBlend();
        coverageTarget.resolve(atlas, tile, columns, count);
    }

    private void drawDirect(RenderTarget destination, BeamCoverageTarget coverageTarget, ShaderInstance shader, Group group) {
        drawGroup(coverageTarget, shader, group);
        destination.bindWrite(true);
        RenderSystem.enableBlend();
        coverageTarget.composite(group.regions);
    }

    private BeamScissor drawGroup(BeamCoverageTarget coverageTarget, ShaderInstance shader, Group group) {
        BeamScissor area = group.bounds();
        coverageTarget.clearGroup(area);
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.enableCull();
        RenderSystem.enableBlend();
        RenderSystem.blendEquation(GL14.GL_MAX);
        MirrorLinks active = MirrorLinks.NONE;
        boolean bound = false;
        try {
            for (Placement part : group.parts) {
                Slice slice = part.piece.slice;
                if (slice == null) {
                    continue;
                }

                if (!bound) {
                    bindBatch(shader);
                    bound = true;
                }
                if (active != part.links) {
                    active = part.links;
                    active.apply(shader);
                }
                slice.draw(eye, view, batchView, shader);
            }
        }
        finally {
            if (active != MirrorLinks.NONE) {
                MirrorLinks.NONE.apply(shader);
            }
        }

        BufferBuilder builder = null;
        for (Placement part : group.parts) {
            BeamBrush brush = part.piece.brush;
            if (brush == null) {
                continue;
            }

            if (builder == null) {
                builder = RenderSystem.renderThreadTesselator().begin(Mode.QUADS, DefaultVertexFormat.POSITION_COLOR_LIGHTMAP);
            }
            brush.draw(builder, pose, eye);
        }
        if (builder != null) {
            MeshData mesh = builder.build();
            if (mesh != null) {
                shader.setDefaultUniforms(Mode.QUADS, modelView, projection, Minecraft.getInstance().getWindow());
                shader.apply();
                BufferUploader.draw(mesh);
            }
        }
        shader.clear();
        RenderSystem.disableDepthTest();
        RenderSystem.disableCull();
        RenderSystem.blendEquation(GL14.GL_FUNC_ADD);
        RenderSystem.blendFuncSeparate(GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
        return area;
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
        bindBatch(shader);
        for (Slice wall : walls) {
            wall.draw(eye, view, batchView, shader);
        }
        shader.clear();
    }

    private void bindBatch(ShaderInstance shader) {
        shader.setDefaultUniforms(Mode.QUADS, view, projection, Minecraft.getInstance().getWindow());
        shader.apply();
    }

    private record ShaderPackLayer(RenderTarget scene, RenderTarget color, BeamScissor bounds) {
        private void composite(RenderTarget main) {
            if (scene != main || color.width != main.width || color.height != main.height) {
                return;
            }

            try (CloudDrawState ignored = new CloudDrawState()) {
                main.bindWrite(true);
                RenderSystem.enableScissor(bounds.left(), bounds.bottom(), bounds.width(), bounds.height());
                RenderSystem.disableCull();
                RenderSystem.enableBlend();
                RenderSystem.blendEquation(GL14.GL_FUNC_ADD);
                RenderSystem.blendFuncSeparate(GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
                color.blitToScreen(main.width, main.height, false);
            }
        }
    }

    private static final class Group {
        private final List<Placement> parts = new ArrayList<>();
        private final List<BeamScissor> regions = new ArrayList<>();
        private final int family;

        private Group(int family) {
            this.family = family;
        }

        private static Group available(List<Group> groups, BeamScissor region, int family) {
            for (Group candidate : groups) {
                if (candidate.overlaps(region)) {
                    continue;
                }

                return candidate;
            }
            Group added = new Group(family);
            groups.add(added);
            return added;
        }

        private boolean overlaps(BeamScissor region) {
            for (BeamScissor other : regions) {
                if (region.overlaps(other)) {
                    return true;
                }
            }
            return false;
        }

        private static List<Group> clip(List<Group> groups, BeamScissor tile) {
            List<Group> clipped = new ArrayList<>();
            for (Group group : groups) {
                Group result = new Group(group.family);
                for (Placement part : group.parts) {
                    Placement visible = part.clipTo(tile);
                    if (visible == null) {
                        continue;
                    }

                    result.regions.add(visible.region);
                    result.parts.add(visible);
                }
                if (result.parts.isEmpty()) {
                    continue;
                }

                clipped.add(result);
            }
            return clipped;
        }

        private static @Nullable BeamScissor depthBounds(List<Group> groups, BeamScissor tile) {
            long limit = tile.area() / 4;
            int previousFamily = -1;
            BeamScissor occupied = null;
            BeamScissor earlierFamilies = null;
            BeamScissor depth = null;
            for (Group group : groups) {
                int family = group.family;
                if (family != previousFamily) {
                    earlierFamilies = occupied;
                    previousFamily = family;
                }
                for (BeamScissor region : group.regions) {
                    occupied = occupied == null ? region : occupied.union(region);
                    if (earlierFamilies == null || !earlierFamilies.overlaps(region)) {
                        continue;
                    }

                    BeamScissor shared = earlierFamilies.intersect(region);
                    depth = depth == null ? shared : depth.union(shared);
                    if (depth.area() <= limit) {
                        continue;
                    }

                    return tile;
                }
            }
            return depth;
        }

        private static Group outside(List<Group> groups, BeamScissor tile, @Nullable BeamScissor depth) {
            Group direct = new Group(-1);
            tile.addOutside(depth, direct.regions);
            for (Group group : groups) {
                for (Placement part : group.parts) {
                    if (depth != null && depth.contains(part.region)) {
                        continue;
                    }

                    direct.parts.add(part);
                }
            }
            return direct;
        }

        private BeamScissor bounds() {
            BeamScissor bounds = regions.getFirst();
            for (int i = 1; i < regions.size(); i++) {
                bounds = bounds.union(regions.get(i));
            }
            return bounds;
        }
    }

    private record Piece(BlockPos owner, @Nullable BeamSkin skin, AABB bounds, List<AABB> tileBounds, @Nullable BeamBrush brush, @Nullable Slice slice) {
        private static final double RAY_TOLERANCE_SQUARED = 1.0E-10;

        private static int compareTravel(Piece first, Piece second) {
            BeamSkin left = first.skin;
            BeamSkin right = second.skin;
            if (left == right) {
                return 0;
            }

            if (left == null) {
                return -1;
            }

            if (right == null) {
                return 1;
            }

            return Double.compare(left.travel(), right.travel());
        }

        private static boolean reaches(BeamSkin from, BeamSkin to) {
            Vec3 expected = from.start().add(from.direction().scale(to.travel() - from.travel()));
            return expected.distanceToSqr(to.start()) <= RAY_TOLERANCE_SQUARED;
        }

        private boolean sameRay(Piece other) {
            BeamSkin next = other.skin;
            return skin == next || skin != null && next != null && !(skin.direction().distanceToSqr(next.direction()) > RAY_TOLERANCE_SQUARED) && reaches(skin, next);
        }

        private @Nullable BeamSkin mirrorTo(Piece other) {
            BeamSkin next = other.skin;
            if (slice == null || other.slice == null || !owner.equals(other.owner) || skin == null || next == null || skin.reflected() == next.reflected()) {
                return null;
            }

            if (next.travel() <= skin.travel() || !reaches(skin, next)) {
                return null;
            }

            return next;
        }
    }

    private record MirrorLinks(float entryEnd, float exitStart, int run) {
        private static final int RUN_PART_BITS = 7;
        private static final int RUN_PART_MASK = 127;
        private static final int RUN_CAPACITY = 16384;
        private static final double REACH = 2 * AmethystMirrorGeometry.MIRROR_HALF_SIZE;
        private static final MirrorLinks NONE = new MirrorLinks(-1, 2, 0);

        private MirrorLinks(@Nullable BeamSkin entry, @Nullable BeamSkin exit, int run) {
            this(entry == null ? NONE.entryEnd : limit(entry, REACH), exit == null ? NONE.exitStart : limit(exit, -REACH), run);
        }

        private static float limit(BeamSkin mirror, double offset) {
            return (float) ((mirror.travel() + offset) / mirror.boundary().path().range());
        }

        private void apply(ShaderInstance shader) {
            Uniform uniform = shader.getUniform("MirrorLinks");
            if (uniform == null) {
                return;
            }

            uniform.set(entryEnd, exitStart, run & RUN_PART_MASK, run >> RUN_PART_BITS);
            uniform.upload();
        }
    }

    private record Placement(Piece piece, BeamScissor region, List<BeamScissor> footprint, MirrorLinks links) {
        private Placement projectFootprint(Vec3 eye, Matrix4f clip, int width, int height) {
            List<BeamScissor> projected = new ArrayList<>(piece.tileBounds.size());
            for (AABB slab : piece.tileBounds) {
                BeamScissor area = BeamScissor.project(slab, eye, clip, width, height);
                if (area == null || !area.overlaps(region)) {
                    continue;
                }

                projected.add(area.intersect(region));
            }
            return new Placement(piece, region, projected, links);
        }

        private @Nullable Placement clipTo(BeamScissor tile) {
            if (!region.overlaps(tile)) {
                return null;
            }

            BeamScissor area = region.intersect(tile);
            BeamScissor occupied = null;
            for (BeamScissor slab : footprint) {
                if (!slab.overlaps(area)) {
                    continue;
                }

                BeamScissor overlap = slab.intersect(area);
                occupied = occupied == null ? overlap : occupied.union(overlap);
            }
            if (occupied == null) {
                return null;
            }

            return occupied.equals(region) ? this : new Placement(piece, occupied, footprint, links);
        }
    }

    private record Slice(FoldedLaserBatch batch, int first, int end) {
        private void draw(Vec3 eye, Matrix4f view, Matrix4f batchView, ShaderInstance shader) {
            batch.draw(first, end, eye, view, batchView, shader);
        }
    }
}
