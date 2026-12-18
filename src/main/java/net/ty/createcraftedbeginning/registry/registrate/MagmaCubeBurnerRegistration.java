package net.ty.createcraftedbeginning.registry.registrate;

import com.simibubi.create.api.behaviour.interaction.ConductorBlockInteractionBehavior.BlazeBurner;
import com.simibubi.create.api.behaviour.interaction.MovingInteractionBehaviour;
import com.simibubi.create.api.behaviour.movement.MovementBehaviour;
import com.simibubi.create.api.boiler.BoilerHeater;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.foundation.data.AssetLookup;
import com.simibubi.create.foundation.data.CreateRegistrate;
import com.tterrag.registrate.builders.BlockBuilder;
import com.tterrag.registrate.util.nullness.NonNullUnaryOperator;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Plane;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.client.model.generators.ModelFile;
import net.neoforged.neoforge.client.model.generators.VariantBlockStateBuilder;
import net.ty.createcraftedbeginning.content.magmacubeburner.MagmaCubeBurnerBlockItem;
import net.ty.createcraftedbeginning.content.magmacubeburner.animation.MagmaCubeBurnerMovement;
import net.ty.createcraftedbeginning.foundation.block.CCBSharedProperties;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class MagmaCubeBurnerRegistration {
    private MagmaCubeBurnerRegistration() {
    }

    public static <B extends Block> NonNullUnaryOperator<BlockBuilder<B, CreateRegistrate>> empty() {
        return builder -> cage(builder).item(MagmaCubeBurnerBlockItem::new).model(AssetLookup.customBlockItemModel("magma_cube_burner", "block")).build();
    }

    public static <B extends Block> NonNullUnaryOperator<BlockBuilder<B, CreateRegistrate>> burner() {
        return builder -> cage(builder).properties(properties -> properties.lightLevel(state -> switch (state.getValue(BlazeBurnerBlock.HEAT_LEVEL)) {
            case SEETHING -> 12;
            case KINDLED -> 8;
            case SMOULDERING -> 4;
            default -> 0;
        })).onRegister(block -> BoilerHeater.REGISTRY.register(block, BoilerHeater.BLAZE_BURNER)).onRegister(MovementBehaviour.movementBehaviour(new MagmaCubeBurnerMovement())).onRegister(MovingInteractionBehaviour.interactionBehaviour(new BlazeBurner())).item().model(AssetLookup.customBlockItemModel("magma_cube_burner", "item")).build();
    }

    private static <B extends Block> BlockBuilder<B, CreateRegistrate> cage(BlockBuilder<B, CreateRegistrate> builder) {
        return builder.initialProperties(CCBSharedProperties::hardMetal).tag(BlockTags.MINEABLE_WITH_PICKAXE).properties(properties -> properties.mapColor(MapColor.COLOR_ORANGE).noOcclusion()).blockstate((context, provider) -> {
            ModelFile model = provider.models().getExistingFile(provider.modLoc("block/magma_cube_burner/block"));
            VariantBlockStateBuilder variants = provider.getVariantBuilder(context.getEntry());
            for (Direction facing : Plane.HORIZONTAL) {
                variants.partialState().with(BlockStateProperties.HORIZONTAL_FACING, facing).modelForState().modelFile(model).rotationY(BlockModelRotation.horizontal(facing)).addModel();
            }
        });
    }
}
