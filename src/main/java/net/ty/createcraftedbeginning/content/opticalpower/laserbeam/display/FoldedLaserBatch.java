package net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.shaders.Uniform;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexBuffer.Usage;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat.IndexType;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.content.opticalpower.laserbeam.display.LensAndFoldedBeamDisplay.DrawUnit;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Objects;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class FoldedLaserBatch implements AutoCloseable {
    private final Vec3 origin;
    private final VertexFormat format;

    private BlockPos[] owners = {};
    private FoldedLaserMesh[] meshes = {};
    private boolean dirty = true;
    private @Nullable VertexBuffer buffer;

    FoldedLaserBatch(BlockPos anchor) {
        this(anchor, DefaultVertexFormat.POSITION_COLOR_LIGHTMAP);
    }

    FoldedLaserBatch(BlockPos anchor, VertexFormat format) {
        origin = Vec3.atCenterOf(anchor);
        this.format = format;
    }

    @Override
    public void close() {
        if (buffer == null) {
            return;
        }

        buffer.close();
        buffer = null;
    }

    int groups() {
        return meshes.length;
    }

    void invalidate() {
        dirty = true;
    }

    void prepare(Map<BlockPos, List<DrawUnit>> members) {
        if (!dirty) {
            return;
        }

        List<Entry<BlockPos, FoldedLaserMesh>> paths = new ArrayList<>();
        for (Entry<BlockPos, List<DrawUnit>> member : members.entrySet()) {
            if (!(member.getValue().getFirst() instanceof FoldedLaserMesh mesh)) {
                continue;
            }

            paths.add(Map.entry(member.getKey(), mesh));
        }
        paths.sort(Entry.comparingByKey(Comparator.comparingLong(BlockPos::asLong)));
        int groupCount = paths.size();
        BlockPos[] sources = new BlockPos[groupCount];
        FoldedLaserMesh[] geometry = new FoldedLaserMesh[groupCount];
        for (int i = 0; i < groupCount; i++) {
            Entry<BlockPos, FoldedLaserMesh> path = paths.get(i);
            sources[i] = path.getKey();
            geometry[i] = path.getValue();
        }
        if (groupCount == 0) {
            owners = sources;
            meshes = geometry;
            dirty = false;
            return;
        }

        try (Packed packed = pack(sources, geometry)) {
            upload(packed);
        }
    }

    Packed pack(BlockPos[] sources, FoldedLaserMesh[] geometry) {
        return pack(sources, geometry, (short) -1);
    }

    Packed pack(BlockPos[] sources, FoldedLaserMesh[] geometry, short tint) {
        int vertices = 0;
        for (FoldedLaserMesh mesh : geometry) {
            vertices = Math.addExact(vertices, mesh.vertexCount());
        }

        ByteBufferBuilder storage = new ByteBufferBuilder(Math.multiplyExact(vertices, format.getVertexSize()));
        try {
            BufferBuilder builder = new BufferBuilder(storage, Mode.QUADS, format);
            for (FoldedLaserMesh mesh : geometry) {
                mesh.write(builder, origin, tint < 0 ? mesh.brightness : tint);
            }
            return new Packed(sources, geometry, storage, builder.buildOrThrow());
        }
        catch (RuntimeException | Error failure) {
            storage.close();
            throw failure;
        }
    }

    void upload(Packed packed) {
        RenderSystem.assertOnRenderThread();
        if (buffer == null) {
            buffer = new VertexBuffer(Usage.STATIC);
        }

        buffer.bind();
        try {
            buffer.upload(packed.data);
            owners = packed.owners;
            meshes = packed.meshes;
            dirty = false;
        }
        finally {
            VertexBuffer.unbind();
        }
    }

    void collect(BeamCoverage coverage) {
        for (int i = 0, first = 0; i < meshes.length; i++) {
            FoldedLaserMesh mesh = meshes[i];
            int end = first + Mode.QUADS.indexCount(mesh.vertexCount());
            mesh.collect(coverage, owners[i], this, first);
            first = end;
        }
    }

    void draw(int first, int end, Vec3 eye, Matrix4f view, Matrix4f batchView, ShaderInstance shader) {
        Objects.requireNonNull(buffer, "Drawing a folded laser batch requires a prepared vertex buffer.").bind();
        Uniform model = shader.MODEL_VIEW_MATRIX;
        if (model != null) {
            batchView.set(view).translate((float) (origin.x - eye.x), (float) (origin.y - eye.y), (float) (origin.z - eye.z));
            model.set(batchView);
            model.upload();
        }

        IndexType indexType = RenderSystem.getSequentialBuffer(Mode.QUADS).type();
        GlStateManager._drawElements(Mode.QUADS.asGLMode, end - first, indexType.asGLType, (long) first * indexType.bytes);
    }

    void collectWalls(BeamCoverage coverage) {
        int cursor = 0;
        int start = -1;
        for (FoldedLaserMesh mesh : meshes) {
            if (coverage.visible(mesh.bounds())) {
                if (start < 0) {
                    start = cursor;
                }
            }
            else if (start >= 0) {
                coverage.wall(this, start, cursor);
                start = -1;
            }
            cursor += Mode.QUADS.indexCount(mesh.vertexCount());
        }
        if (start < 0) {
            return;
        }

        coverage.wall(this, start, cursor);
    }

    static final class UploadBuffers implements AutoCloseable {
        private final ArrayDeque<VertexBuffer> retired = new ArrayDeque<>();

        void retire(FoldedLaserBatch batch) {
            if (batch.buffer != null) {
                retired.addLast(batch.buffer);
                batch.buffer = null;
            }
        }

        void upload(FoldedLaserBatch batch, Packed packed) {
            batch.buffer = retired.pollFirst();
            batch.upload(packed);
        }

        @Override
        public void close() {
            retired.forEach(VertexBuffer::close);
        }
    }

    record Packed(BlockPos[] owners, FoldedLaserMesh[] meshes, ByteBufferBuilder storage, MeshData data) implements AutoCloseable {
        @Override
        public void close() {
            data.close();
            storage.close();
        }
    }
}
