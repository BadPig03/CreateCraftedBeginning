package net.ty.createcraftedbeginning.content.opticalpower.amethystcollectorpanel;

import net.createmod.catnip.placement.IPlacementHelper;
import net.createmod.catnip.placement.PlacementOffset;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.ty.createcraftedbeginning.registry.CCBBlocks;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;
import java.util.function.Predicate;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class AmethystCollectorPanelPlacementHelper implements IPlacementHelper {
    static @Nullable BlockPlaceContext findPlacement(Player player, Level level, BlockPos origin, BlockHitResult ray, InteractionHand hand, ItemStack stack) {
        if (player.isShiftKeyDown() || !player.mayBuild() || !level.isLoaded(origin)) {
            return null;
        }

        BlockPlaceContext clicked = new BlockPlaceContext(level, player, hand, stack, ray);
        Direction face = ray.getDirection();
        BlockState panel = CCBBlocks.AMETHYST_COLLECTOR_PANEL_BLOCK.getDefaultState();
        List<Direction> directions = IPlacementHelper.orderedByDistanceExceptAxis(origin, ray.getLocation(), Axis.Y);
        for (Direction direction : directions) {
            BlockPos target = origin.relative(direction);
            if (!canExtendArray(level, origin, target) || !level.mayInteract(player, target) || !player.mayUseItemAt(target, face, stack)) {
                continue;
            }

            BlockPlaceContext placement = BlockPlaceContext.at(clicked, target, face);
            if (!placement.getClickedPos().equals(target) || !level.isUnobstructed(panel, target, CollisionContext.of(player))) {
                continue;
            }

            return placement;
        }
        return null;
    }

    static boolean canExtendArray(Level level, BlockPos origin, BlockPos placementPos) {
        int y = origin.getY();
        if (y != placementPos.getY() || origin.distManhattan(placementPos) != 1 || !level.isLoaded(origin) || !level.isLoaded(placementPos)) {
            return false;
        }

        WorldBorder worldBorder = level.getWorldBorder();
        if (!worldBorder.isWithinBounds(placementPos) || level.isOutsideBuildHeight(placementPos) || !(level.getBlockState(origin).getBlock() instanceof AmethystCollectorPanelBlock) || !level.getBlockState(placementPos).canBeReplaced()) {
            return false;
        }

        AmethystCollectorPanelRectangle bounds = AmethystCollectorPanelGeometry.findPlacementBounds(level, origin, placementPos);
        if (bounds == null) {
            return false;
        }

        for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(bounds.minX(), y, bounds.minZ()), new BlockPos(bounds.maxX(), y, bounds.maxZ()))) {
            if (!level.isLoaded(pos) || !worldBorder.isWithinBounds(pos)) {
                return false;
            }

            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof AmethystCollectorPanelBlock || state.canBeReplaced()) {
                continue;
            }

            return false;
        }
        return true;
    }

    @Override
    public Predicate<ItemStack> getItemPredicate() {
        return CCBBlocks.AMETHYST_COLLECTOR_PANEL_BLOCK::isIn;
    }

    @Override
    public Predicate<BlockState> getStatePredicate() {
        return state -> state.getBlock() instanceof AmethystCollectorPanelBlock;
    }

    @Override
    public PlacementOffset getOffset(Player player, Level level, BlockState state, BlockPos pos, BlockHitResult ray) {
        ItemStack held = player.getMainHandItem();
        if (!matchesItem(held)) {
            held = player.getOffhandItem();
        }

        return getOffset(player, level, state, pos, ray, held);
    }

    @Override
    public PlacementOffset getOffset(Player player, Level level, BlockState state, BlockPos pos, BlockHitResult ray, ItemStack held) {
        InteractionHand hand = held == player.getOffhandItem() ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        BlockPlaceContext placement = findPlacement(player, level, pos, ray, hand, held);
        if (placement == null) {
            return PlacementOffset.fail();
        }

        return PlacementOffset.success(placement.getClickedPos());
    }
}
