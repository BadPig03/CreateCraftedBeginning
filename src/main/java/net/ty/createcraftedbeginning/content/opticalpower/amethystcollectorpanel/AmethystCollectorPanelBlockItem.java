package net.ty.createcraftedbeginning.content.opticalpower.amethystcollectorpanel;

import net.createmod.catnip.placement.PlacementHelpers;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public final class AmethystCollectorPanelBlockItem extends BlockItem {
    static {
        PlacementHelpers.register(new AmethystCollectorPanelPlacementHelper());
    }

    public AmethystCollectorPanelBlockItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        Level level = context.getLevel();
        BlockPos origin = context.getClickedPos();
        if (player == null || !(level.getBlockState(origin).getBlock() instanceof AmethystCollectorPanelBlock)) {
            return super.useOn(context);
        }

        BlockHitResult ray = new BlockHitResult(context.getClickLocation(), context.getClickedFace(), origin, context.isInside());
        BlockPlaceContext placement = AmethystCollectorPanelPlacementHelper.findPlacement(player, level, origin, ray, context.getHand(), context.getItemInHand());
        if (placement == null) {
            return super.useOn(context);
        }

        return place(placement);
    }
}
