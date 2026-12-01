package net.ty.createcraftedbeginning.content.airtights.airtighttank;

import com.simibubi.create.foundation.block.connected.CTModel;
import com.simibubi.create.foundation.block.connected.ConnectedTextureBehaviour;
import net.createmod.catnip.data.Iterate;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelData.Builder;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import net.ty.createcraftedbeginning.gas.multiblock.GasTankMultiblockConnectivity;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class AirtightTankModel extends CTModel {
    private static final ModelProperty<Integer> INTERNAL_FACES = new ModelProperty<>();
    private static final int ALL_FACES = (1 << Iterate.directions.length) - 1;

    private AirtightTankModel(BakedModel original, ConnectedTextureBehaviour behaviour) {
        super(original, behaviour);
    }

    public static AirtightTankModel vertical(BakedModel original) {
        return new AirtightTankModel(original, new AirtightTankCTBehaviour());
    }

    public static AirtightTankModel horizontal(BakedModel original) {
        return new AirtightTankModel(original, new HorizontalAirtightTankCTBehaviour());
    }

    @Override
    protected Builder gatherModelData(Builder builder, BlockAndTintGetter world, BlockPos pos, BlockState state, ModelData blockEntityData) {
        Builder data = super.gatherModelData(builder, world, pos, state, blockEntityData);
        int mask = 0;
        for (Direction face : Iterate.directions) {
            BlockPos neighbor = pos.relative(face);
            if (!world.getBlockState(neighbor).is(state.getBlock()) || !GasTankMultiblockConnectivity.isConnected(world, pos, neighbor)) {
                continue;
            }

            mask |= 1 << face.get3DDataValue();
        }
        return data.with(INTERNAL_FACES, mask);
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random, ModelData data, @Nullable RenderType renderType) {
        Integer mask = data.get(INTERNAL_FACES);
        if (mask == null || mask == 0) {
            return super.getQuads(state, side, random, data, renderType);
        }

        if (mask == ALL_FACES || side != null && (mask & 1 << side.get3DDataValue()) != 0) {
            return List.of();
        }

        List<BakedQuad> quads = super.getQuads(state, side, random, data, renderType);
        if (side != null || quads.isEmpty()) {
            return quads;
        }

        return quads.stream().filter(quad -> (mask & 1 << quad.getDirection().get3DDataValue()) == 0).toList();
    }
}
