package net.ty.createcraftedbeginning.content.opticalpower.amethystcollectorpanel;

import com.simibubi.create.foundation.model.BakedModelWrapperWithData;
import com.simibubi.create.foundation.model.BakedQuadHelper;
import net.createmod.catnip.data.Iterate;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.SimpleBakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelData.Builder;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import net.ty.createcraftedbeginning.content.opticalpower.amethystcollectorpanel.AmethystCollectorPanelLayout.Part;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.Unmodifiable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class AmethystCollectorPanelModel extends BakedModelWrapperWithData {
    private static final double PANEL_MID_Y = 0.5625;
    private static final double UV_VERTEX_WEIGHT = 0.9999;
    private static final double UV_CENTER_WEIGHT = 0.0001;
    private static final ModelProperty<AmethystCollectorPanelLayout> LAYOUT = new ModelProperty<>();
    private final Map<Projection, List<BakedQuad>> fixedQuads = new ConcurrentHashMap<>();

    public AmethystCollectorPanelModel(BakedModel originalModel) {
        super(originalModel);
    }

    private static @Unmodifiable List<BakedQuad> build(AmethystCollectorPanelLayout layout, List<BakedQuad> source) {
        Map<Direction, BakedQuad> templates = new EnumMap<>(Direction.class);
        for (BakedQuad quad : source) {
            Direction direction = quad.getDirection();
            if (templates.containsKey(direction) || !spansPanelFace(quad, direction.getAxis())) {
                continue;
            }

            templates.put(direction, quad);
        }
        List<BakedQuad> result = new ArrayList<>();
        for (Part part : layout.parts()) {
            for (Direction face : Iterate.directions) {
                if (!part.panel() && face == Direction.UP) {
                    continue;
                }

                if (onInternalBoundary(layout, part, face)) {
                    continue;
                }

                BakedQuad template = templates.get(face);
                if (template == null) {
                    continue;
                }

                result.add(project(template, part, layout, face));
            }
        }
        return List.copyOf(result);
    }

    private static boolean spansPanelFace(BakedQuad quad, Axis normal) {
        int corners = 0;
        int[] vertices = quad.getVertices();
        for (int i = 0; i < 4; i++) {
            Vec3 vertex = BakedQuadHelper.getXYZ(vertices, i);
            int x = vertex.x < 0.5 ? 0 : 1;
            int y = vertex.y < PANEL_MID_Y ? 0 : 1;
            int z = vertex.z < 0.5 ? 0 : 1;
            int corner = switch (normal) {
                case X -> y * 2 + z;
                case Y -> x * 2 + z;
                case Z -> x * 2 + y;
            };
            corners |= 1 << corner;
        }
        return Integer.bitCount(corners) == 4;
    }

    private static boolean onInternalBoundary(AmethystCollectorPanelLayout layout, Part part, Direction face) {
        return !layout.edge(face) && switch (face) {
            case WEST -> part.minX() == 0;
            case EAST -> part.maxX() == 16;
            case NORTH -> part.minZ() == 0;
            case SOUTH -> part.maxZ() == 16;
            default -> false;
        };
    }

    private static BakedQuad project(BakedQuad template, Part part, AmethystCollectorPanelLayout layout, Direction face) {
        BakedQuad quad = BakedQuadHelper.clone(template);
        int[] vertices = quad.getVertices();
        double[] us = new double[4];
        double[] vs = new double[4];
        int width = layout.width();
        int depth = layout.depth();
        int layoutX = layout.x();
        int layoutZ = layout.z();
        int reversedZ = depth - 1 - layoutZ;
        for (int i = 0; i < 4; i++) {
            Vec3 old = BakedQuadHelper.getXYZ(vertices, i);
            double x = old.x < 0.5 ? part.minX() : part.maxX();
            double y = old.y < PANEL_MID_Y ? part.minY() : part.maxY();
            double z = old.z < 0.5 ? part.minZ() : part.maxZ();
            BakedQuadHelper.setXYZ(vertices, i, new Vec3(x / 16, y / 16, z / 16));
            if (face == Direction.UP) {
                us[i] = AmethystCollectorPanelTextureMapping.topU(layoutX, width, depth, x);
                vs[i] = AmethystCollectorPanelTextureMapping.topV(layoutZ, width, depth, z);
                continue;
            }

            if (face == Direction.DOWN) {
                us[i] = AmethystCollectorPanelTextureMapping.bottomU(layoutX, width, depth, x);
                vs[i] = AmethystCollectorPanelTextureMapping.bottomV(reversedZ, width, depth, 16 - z);
                continue;
            }

            int index = switch (face) {
                case NORTH -> width - 1 - layoutX;
                case SOUTH -> layoutX;
                case WEST -> layoutZ;
                default -> reversedZ;
            };
            double horizontal = switch (face) {
                case NORTH -> 16 - x;
                case SOUTH -> x;
                case WEST -> z;
                default -> 16 - z;
            };
            us[i] = AmethystCollectorPanelTextureMapping.sideU(index, face.getAxis() == Axis.Z ? width : depth, horizontal);
            vs[i] = 64 - y;
        }
        double centerU = (us[0] + us[1] + us[2] + us[3]) / 4;
        double centerV = (vs[0] + vs[1] + vs[2] + vs[3]) / 4;
        TextureAtlasSprite sprite = quad.getSprite();
        for (int i = 0; i < 4; i++) {
            BakedQuadHelper.setU(vertices, i, sprite.getU((float) ((us[i] * UV_VERTEX_WEIGHT + centerU * UV_CENTER_WEIGHT) / 128)));
            BakedQuadHelper.setV(vertices, i, sprite.getV((float) ((vs[i] * UV_VERTEX_WEIGHT + centerV * UV_CENTER_WEIGHT) / 128)));
        }
        return quad;
    }

    @Override
    protected Builder gatherModelData(Builder builder, BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData blockEntityData) {
        AmethystCollectorPanelGeometry geometry = AmethystCollectorPanelGeometry.scanGeometry(level, pos);
        return builder.with(LAYOUT, AmethystCollectorPanelLayout.at(geometry, pos));
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random, ModelData data, @Nullable RenderType renderType) {
        AmethystCollectorPanelLayout layout = data.get(LAYOUT);
        if (layout == null || layout.equals(AmethystCollectorPanelLayout.SINGLE)) {
            return super.getQuads(state, side, random, data, renderType);
        }

        if (state == null) {
            return List.of();
        }

        if (renderType != null && !getRenderTypes(state, random, data).contains(renderType)) {
            return List.of();
        }

        List<BakedQuad> source = super.getQuads(state, side, random, data, renderType);
        if (source.isEmpty()) {
            return List.of();
        }

        if (originalModel.getClass() != SimpleBakedModel.class) {
            return build(layout, source);
        }

        return fixedQuads.computeIfAbsent(new Projection(layout, side), key -> build(key.layout(), source));
    }

    private record Projection(AmethystCollectorPanelLayout layout, @Nullable Direction cullFace) {
    }
}
