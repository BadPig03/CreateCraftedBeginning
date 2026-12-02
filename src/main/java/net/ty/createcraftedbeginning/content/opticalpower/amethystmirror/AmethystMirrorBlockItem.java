package net.ty.createcraftedbeginning.content.opticalpower.amethystmirror;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.ty.createcraftedbeginning.content.opticalpower.OpticalPlatePlacement;
import org.joml.Quaternionf;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class AmethystMirrorBlockItem extends BlockItem {
    public AmethystMirrorBlockItem(Block block, Properties properties) {
        super(block, properties);
    }

    private static Quaternionf placementRotation(BlockPlaceContext context, BlockState state) {
        Direction mounting = state.getValue(AmethystMirrorBlock.FACING);
        Direction normal = OpticalPlatePlacement.getNormal(context);
        Quaternionf initial = AmethystMirrorGeometry.faceDirection(mounting.getRotation(), Vec3.atLowerCornerOf(normal.getNormal()));
        CustomData data = context.getItemInHand().getOrDefault(DataComponents.BLOCK_ENTITY_DATA, CustomData.EMPTY);
        if (data.isEmpty()) {
            return initial;
        }

        BlockItemStateProperties properties = context.getItemInHand().getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY);
        return AmethystMirrorSerialization.placementRotation(properties.apply(state).getValue(AmethystMirrorBlock.FACING), initial, data);
    }

    @Override
    protected boolean canPlace(BlockPlaceContext context, BlockState state) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (mustSurvive() && !state.canSurvive(level, pos)) {
            return false;
        }

        AmethystMirrorCollisionShape shape = new AmethystMirrorCollisionShape(AmethystMirrorGeometry.create(placementRotation(context, state)));
        return level.isUnobstructed(null, shape.move(pos.getX(), pos.getY(), pos.getZ()));
    }

    @Override
    protected boolean placeBlock(BlockPlaceContext context, BlockState state) {
        if (!super.placeBlock(context, state)) {
            return false;
        }

        if (!(context.getLevel().getBlockEntity(context.getClickedPos()) instanceof AmethystMirrorBlockEntity mirror)) {
            return true;
        }

        mirror.setPlacementRotation(placementRotation(context, state));
        return true;
    }
}
