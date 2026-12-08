package net.ty.createcraftedbeginning.content.airtights.airtighttank;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public abstract class AbstractAirtightTankItem extends BlockItem {
    protected AbstractAirtightTankItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult place(BlockPlaceContext context) {
        InteractionResult placementResult = placePrimaryTank(context);
        if (!placementResult.consumesAction()) {
            return placementResult;
        }

        tryMultiPlace(context);
        return placementResult;
    }

    @Override
    protected boolean updateCustomBlockEntityTag(BlockPos blockPos, Level level, @Nullable Player player, ItemStack itemStack, BlockState blockState) {
        if (level.getServer() == null) {
            return false;
        }

        CustomData blockEntityData = itemStack.get(DataComponents.BLOCK_ENTITY_DATA);
        if (blockEntityData == null) {
            return super.updateCustomBlockEntityTag(blockPos, level, player, itemStack, blockState);
        }

        CompoundTag blockEntityTag = blockEntityData.copyTag();
        stripPlacementData(blockEntityTag);
        itemStack.set(DataComponents.BLOCK_ENTITY_DATA, CustomData.of(blockEntityTag));
        return super.updateCustomBlockEntityTag(blockPos, level, player, itemStack, blockState);
    }

    protected void stripPlacementData(CompoundTag blockEntityTag) {
        blockEntityTag.remove(AirtightTankSerializationSupport.COMPOUND_KEY_WIDTH);
        blockEntityTag.remove(AirtightTankSerializationSupport.COMPOUND_KEY_HEIGHT);
        blockEntityTag.remove(AirtightTankSerializationSupport.COMPOUND_KEY_CONTROLLER_POS);
        blockEntityTag.remove(AirtightTankSerializationSupport.COMPOUND_KEY_LAST_KNOWN_POS);
    }

    InteractionResult placePrimaryTank(BlockPlaceContext context) {
        return super.place(context);
    }

    void tryMultiPlace(BlockPlaceContext context) {
        Player player = context.getPlayer();
        if (player == null || player.isShiftKeyDown()) {
            return;
        }

        Direction clickedFace = context.getClickedFace();
        if (!clickedFace.getAxis().isVertical()) {
            return;
        }

        Level level = context.getLevel();
        BlockPos placementPos = context.getClickedPos();
        BlockPos placedOnPos = placementPos.relative(clickedFace.getOpposite());
        if (level.getBlockState(placedOnPos).getBlock() != getBlock()) {
            return;
        }

        if (!(level.getBlockEntity(placedOnPos) instanceof AbstractAirtightTankBlockEntity placedOnTank) || placedOnTank.isRemoved()) {
            return;
        }

        AbstractAirtightTankBlockEntity controller = placedOnTank.getControllerBE();
        if (controller == null) {
            return;
        }

        int width = controller.getWidth();
        if (width == 1 || controller.getHeight() >= controller.getMaxLength(controller.getMainConnectionAxis(), width)) {
            return;
        }

        BlockPos controllerPos = controller.getBlockPos();
        BlockPos layerStartPos = clickedFace == Direction.DOWN ? controllerPos.below() : controllerPos.above(controller.getHeight());
        if (layerStartPos.getY() != placementPos.getY()) {
            return;
        }

        placeTankLayer(context, player, layerStartPos, Axis.Y, width);
    }

    final void placeTankLayer(BlockPlaceContext context, Player player, BlockPos startPos, Axis axis, int width) {
        Level level = context.getLevel();
        Direction face = context.getClickedFace();
        ItemStack stack = context.getItemInHand();
        List<BlockPos> targets = new ArrayList<>();
        for (int u = 0; u < width; u++) {
            for (int v = 0; v < width; v++) {
                BlockPos pos = AirtightTankBlockEntity.offsetInMulti(startPos, axis, 0, u, v);
                if (!level.isLoaded(pos)) {
                    return;
                }

                BlockState state = level.getBlockState(pos);
                if (state.is(getBlock())) {
                    if (axis.isHorizontal() && state.getValue(HorizontalAirtightTankBlock.HORIZONTAL_AXIS) != axis) {
                        return;
                    }

                    continue;
                }

                if (!state.canBeReplaced() || !level.mayInteract(player, pos) || !player.mayUseItemAt(pos, face, stack)) {
                    return;
                }

                targets.add(pos);
            }
        }
        if (!player.isCreative() && stack.getCount() < targets.size()) {
            return;
        }

        for (BlockPos pos : targets) {
            if (stack.isEmpty() || !level.isLoaded(pos) || !level.mayInteract(player, pos) || !player.mayUseItemAt(pos, face, stack) || !level.getBlockState(pos).canBeReplaced()) {
                continue;
            }

            BlockPlaceContext placement = BlockPlaceContext.at(context, pos, face);
            if (!pos.equals(placement.getClickedPos())) {
                continue;
            }

            super.place(placement);
        }
    }
}
