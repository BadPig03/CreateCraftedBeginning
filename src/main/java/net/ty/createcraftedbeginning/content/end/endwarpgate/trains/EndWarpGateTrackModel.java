package net.ty.createcraftedbeginning.content.end.endwarpgate.trains;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.Create;
import com.simibubi.create.content.trains.track.TrackBlock;
import com.simibubi.create.content.trains.track.TrackShape;
import com.simibubi.create.foundation.model.BakedQuadHelper;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent.ModifyBakingResult;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import net.ty.createcraftedbeginning.api.CCBAPI;
import net.ty.createcraftedbeginning.registry.CCBBlocks;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
@EventBusSubscriber(modid = CCBAPI.MOD_ID, value = Dist.CLIENT)
final class EndWarpGateTrackModel extends BakedModelWrapper<BakedModel> {
    private static final ModelProperty<Boolean> END_GATE = new ModelProperty<>();
    private static final String PALETTE_SUFFIX = "_ccb_end_warp_gate";
    private final Direction towardsGate;
    private final Map<ResourceLocation, TextureAtlasSprite> sprites;

    private EndWarpGateTrackModel(BakedModel original, Direction towardsGate, Map<ResourceLocation, TextureAtlasSprite> sprites) {
        super(original);
        this.towardsGate = towardsGate;
        this.sprites = sprites;
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    private static void onModelBake(ModifyBakingResult event) {
        Function<Material, TextureAtlasSprite> texture = event.getTextureGetter();
        ResourceLocation track = Create.asResource("block/portal_track");
        ResourceLocation mip = Create.asResource("block/portal_track_mip");
        TextureAtlasSprite tealTrack = texture.apply(new Material(InventoryMenu.BLOCK_ATLAS, track.withSuffix(PALETTE_SUFFIX)));
        TextureAtlasSprite tealMip = texture.apply(new Material(InventoryMenu.BLOCK_ATLAS, mip.withSuffix(PALETTE_SUFFIX)));
        Map<ResourceLocation, TextureAtlasSprite> sprites = Map.of(track, tealTrack, mip, tealMip);
        Map<ModelResourceLocation, BakedModel> models = event.getModels();
        for (BlockState state : AllBlocks.TRACK.get().getStateDefinition().getPossibleStates()) {
            TrackShape shape = state.getValue(TrackBlock.SHAPE);
            if (!shape.isPortal()) {
                continue;
            }

            Direction towardsGate = Direction.getNearest(shape.getAxes().getFirst());
            models.computeIfPresent(BlockModelShaper.stateToModelLocation(state), (id, original) -> new EndWarpGateTrackModel(original, towardsGate, sprites));
        }
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData modelData) {
        ModelData data = super.getModelData(level, pos, state, modelData);
        if (!CCBBlocks.END_WARP_GATE.has(level.getBlockState(pos.relative(towardsGate)))) {
            return data;
        }

        return data.derive().with(END_GATE, true).build();
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random, ModelData data, @Nullable RenderType renderType) {
        List<BakedQuad> quads = super.getQuads(state, side, random, data, renderType);
        if (quads.isEmpty() || !data.has(END_GATE)) {
            return quads;
        }

        return quads.stream().map(this::retexture).toList();
    }

    private BakedQuad retexture(BakedQuad quad) {
        TextureAtlasSprite source = quad.getSprite();
        TextureAtlasSprite target = sprites.get(source.contents().name());
        if (target == null) {
            return quad;
        }

        int[] vertices = quad.getVertices().clone();
        for (int i = 0; i < 4; i++) {
            BakedQuadHelper.setU(vertices, i, target.getU(source.getUOffset(BakedQuadHelper.getU(vertices, i))));
            BakedQuadHelper.setV(vertices, i, target.getV(source.getVOffset(BakedQuadHelper.getV(vertices, i))));
        }
        return new BakedQuad(vertices, quad.getTintIndex(), quad.getDirection(), target, quad.isShade(), quad.hasAmbientOcclusion());
    }
}
