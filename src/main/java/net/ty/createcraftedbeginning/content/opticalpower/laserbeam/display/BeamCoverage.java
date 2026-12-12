package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import com.mojang.blaze3d.pipeline.RenderTarget;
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
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.FoldedLaserMesh.Range;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL30;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@EventBusSubscriber(modid = CCBAPI.MOD_ID, value = Dist.CLIENT)
final class BeamCoverage {
    private static @Nullable BeamCoverageTarget target;

    private final Map<BlockPos, List<Piece>> sources = new LinkedHashMap<>();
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
        BeamCoverageTarget previous = target;
        if (previous == null) {
            return;
        }

        target = null;
        BeamInk.setMoteDepth(null);
        previous.close();
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    private static void render(RenderLevelStageEvent event) {
        Stage stage = event.getStage();
        if (stage != Stage.AFTER_BLOCK_ENTITIES && stage != Stage.AFTER_LEVEL) {
            return;
        }

        BeamClouds.foreground(null);
        if (target != null) {
            BeamInk.setMoteDepth(null);
        }
        if (stage == Stage.AFTER_LEVEL) {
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

        sources.computeIfAbsent(owner, ignored -> new ArrayList<>()).add(new Piece(brush.skin(), bounds, brush.tileBounds(), brush, List.of()));
    }

    void slices(BlockPos owner, @Nullable BeamSkin skin, AABB bounds, FoldedLaserBatch batch, int base, List<Range> ranges, List<AABB> tileBounds) {
        if (ranges.isEmpty() || !visible(bounds)) {
            return;
        }

        List<Slice> slices = ranges.stream().map(range -> new Slice(batch, base + range.first(), base + range.end())).toList();
        sources.computeIfAbsent(owner, ignored -> new ArrayList<>()).add(new Piece(skin, bounds, tileBounds, null, slices));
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

    private List<List<Piece>> straightRuns() {
        List<List<Piece>> runs = new ArrayList<>(sources.size());
        for (Entry<BlockPos, List<Piece>> entry : sources.entrySet().stream().sorted(Entry.comparingByKey()).toList()) {
            List<Piece> pieces = entry.getValue();
            int count = pieces.size();
            if (count == 1) {
                runs.add(pieces);
                continue;
            }

            pieces.sort(Piece.BY_TRAVEL);
            for (int start = 0; start < count; ) {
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

    private void drawBodies(RenderTarget destination, int cloudDepth) {
        int width = destination.width;
        int height = destination.height;
        List<Group> families = new ArrayList<>();
        BeamScissor bounds = null;
        for (List<Piece> run : straightRuns()) {
            List<Placement> parts = new ArrayList<>();
            BeamScissor region = null;
            for (Piece piece : run) {
                BeamScissor area = BeamScissor.project(piece.bounds, eye, clip, width, height);
                if (area == null) {
                    continue;
                }

                parts.add(new Placement(piece, area, List.of()));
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
            return;
        }

        List<Group> groups = families;
        if (families.size() > 1) {
            groups = new ArrayList<>();
            for (int i = 0; i < families.size(); i++) {
                List<Group> layers = new ArrayList<>();
                for (Placement part : families.get(i).parts) {
                    Group layer = Group.available(layers, part.region, i);
                    layer.parts.add(part.projectFootprint(eye, clip, width, height));
                    layer.regions.add(part.region);
                }
                groups.addAll(layers);
            }
            for (int i = 0; i < groups.size(); i++) {
                groups.get(i).rank = i;
            }
        }
        ShaderInstance shader = BeamInk.coverageShader(cloudDepth);
        BeamCoverageTarget coverageTarget = target;
        if (coverageTarget == null || !coverageTarget.matches(destination)) {
            release();
            coverageTarget = new BeamCoverageTarget(destination, shader);
            target = coverageTarget;
        }
        Minecraft minecraft = Minecraft.getInstance();
        boolean captureMotes = destination == minecraft.getMainRenderTarget() && minecraft.options.particles().get() != ParticleStatus.MINIMAL;
        RenderTarget moteDepth = coverageTarget.begin(destination, groups.size() > 1, captureMotes);
        RenderSystem.depthMask(false);
        RenderSystem.clearColor(0, 0, 0, 0);
        drawTile(destination, coverageTarget, shader, bounds, groups);
        if (moteDepth == null) {
            return;
        }

        BeamInk.setMoteDepth(moteDepth);
    }

    private void drawTile(RenderTarget destination, BeamCoverageTarget coverageTarget, ShaderInstance shader, BeamScissor tile, List<Group> groups) {
        if (groups.size() > 1) {
            groups = Group.clip(groups, tile);
        }
        if (groups.isEmpty()) {
            return;
        }

        if (groups.size() == 1) {
            Group group = groups.getFirst();
            drawGroup(coverageTarget, shader, group);
            destination.bindWrite(true);
            RenderSystem.enableBlend();
            coverageTarget.composite(group.regions);
            return;
        }

        int count = groups.size();
        tile = groups.getFirst().bounds();
        for (int i = 1; i < count; i++) {
            tile = tile.union(groups.get(i).bounds());
        }
        RenderTarget atlas = coverageTarget.depthAtlas(tile, count);
        int width = tile.width();
        int height = tile.height() + 1;
        int columns = Math.min(count, atlas.width / width);
        if (columns * (atlas.height / height) < count) {
            BeamScissor first;
            BeamScissor second;
            if (width >= tile.height()) {
                int middle = tile.left() + width / 2;
                first = new BeamScissor(tile.left(), tile.bottom(), middle, tile.top());
                second = new BeamScissor(middle, tile.bottom(), tile.right(), tile.top());
            }
            else {
                int middle = tile.bottom() + tile.height() / 2;
                first = new BeamScissor(tile.left(), tile.bottom(), tile.right(), middle);
                second = new BeamScissor(tile.left(), middle, tile.right(), tile.top());
            }
            drawTile(destination, coverageTarget, shader, first, groups);
            drawTile(destination, coverageTarget, shader, second, groups);
            return;
        }

        atlas.bindWrite(true);
        RenderSystem.clearColor(0, 0, 0, 0);
        RenderSystem.enableScissor(0, 0, columns * width, Math.ceilDiv(count, columns) * height);
        RenderSystem.clear(GL11.GL_COLOR_BUFFER_BIT, Minecraft.ON_OSX);
        for (int i = 0; i < count; i++) {
            Group group = groups.get(i);
            BeamScissor area = drawGroup(coverageTarget, shader, group);
            RenderSystem.disableBlend();
            int cellX = i % columns * width;
            int cellY = i / columns * height;
            coverageTarget.store(atlas, area, tile.left() - cellX, tile.bottom() - cellY);
            RenderSystem.enableScissor(cellX, cellY + tile.height(), 1, 1);
            GL30.glClearBufferfv(GL11.GL_COLOR, 0, new float[]{group.family, group.rank, 0, 0});
        }
        destination.bindWrite(true);
        RenderSystem.enableBlend();
        coverageTarget.resolve(atlas, tile, columns, count);
    }

    private BeamScissor drawGroup(BeamCoverageTarget coverageTarget, ShaderInstance shader, Group group) {
        BeamScissor area = group.bounds();
        coverageTarget.clearGroup(area);
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.enableCull();
        RenderSystem.enableBlend();
        RenderSystem.blendEquation(GL14.GL_MAX);
        for (Placement part : group.parts) {
            for (Slice slice : part.piece.slices) {
                slice.draw(eye, view, projection, shader);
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
        for (Slice wall : walls) {
            wall.draw(eye, view, projection, shader);
        }
        shader.clear();
    }

    private static final class Group {
        private final List<Placement> parts = new ArrayList<>();
        private final List<BeamScissor> regions = new ArrayList<>();
        private final int family;
        private int rank;

        private Group(int family) {
            this.family = family;
        }

        private static Group available(List<Group> groups, BeamScissor region, int family) {
            for (Group candidate : groups) {
                if (candidate.regions.stream().anyMatch(region::overlaps)) {
                    continue;
                }

                return candidate;
            }
            Group added = new Group(family);
            groups.add(added);
            return added;
        }

        private static List<Group> clip(List<Group> groups, BeamScissor tile) {
            List<Group> clipped = new ArrayList<>();
            for (Group group : groups) {
                Group result = new Group(group.family);
                result.rank = group.rank;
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

        private BeamScissor bounds() {
            BeamScissor bounds = regions.getFirst();
            for (int i = 1; i < regions.size(); i++) {
                bounds = bounds.union(regions.get(i));
            }
            return bounds;
        }
    }

    private record Piece(@Nullable BeamSkin skin, AABB bounds, List<AABB> tileBounds, @Nullable BeamBrush brush, List<Slice> slices) {
        private static final Comparator<Piece> BY_TRAVEL = Comparator.comparing(Piece::skin, Comparator.nullsFirst(Comparator.comparingDouble(BeamSkin::travel)));
        private static final double RAY_TOLERANCE_SQUARED = 1.0E-10;

        private boolean sameRay(Piece other) {
            BeamSkin next = other.skin;
            if (skin == next) {
                return true;
            }

            if (skin == null || next == null) {
                return false;
            }

            Vec3 direction = skin.direction();
            if (direction.distanceToSqr(next.direction()) > RAY_TOLERANCE_SQUARED) {
                return false;
            }

            Vec3 expected = skin.start().add(direction.scale(next.travel() - skin.travel()));
            return expected.distanceToSqr(next.start()) <= RAY_TOLERANCE_SQUARED;
        }
    }

    private record Placement(Piece piece, BeamScissor region, List<BeamScissor> footprint) {
        private Placement projectFootprint(Vec3 eye, Matrix4f clip, int width, int height) {
            List<BeamScissor> projected = new ArrayList<>(piece.tileBounds.size());
            for (AABB slab : piece.tileBounds) {
                BeamScissor area = BeamScissor.project(slab, eye, clip, width, height);
                if (area == null || !area.overlaps(region)) {
                    continue;
                }

                projected.add(area.intersect(region));
            }
            return new Placement(piece, region, projected);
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

            return new Placement(piece, occupied, footprint);
        }
    }

    private record Slice(FoldedLaserBatch batch, int first, int end) {
        private void draw(Vec3 eye, Matrix4f view, Matrix4f projection, ShaderInstance shader) {
            batch.draw(first, end, eye, view, projection, shader);
        }
    }
}
